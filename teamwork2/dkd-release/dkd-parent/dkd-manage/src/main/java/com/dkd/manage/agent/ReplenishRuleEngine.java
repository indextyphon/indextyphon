package com.dkd.manage.agent;

import com.dkd.manage.domain.vo.ChannelSalesVo;
import com.dkd.manage.domain.vo.ReplenishSuggestVo;

import java.util.ArrayList;
import java.util.List;

/**
 * 补货规则引擎（纯代码，零网络依赖）
 *
 * 为什么把数量从模型搬到代码里：
 * 1. 同样输入必须得到同样输出。模型偶尔会把「库存 0/10」算成补 2 件，答辩时无法解释。
 * 2. 延迟。规则算 30 个货道 < 5ms，模型要 8~20 秒。
 * 3. 可复核。每条 reason 都带算式，现场能当场验算。
 *
 * 算法：目标库存法
 *   目标库存 T = max(近7天销量, 容量 × 60%)，且 T ≤ 容量
 *   补货量 Q = T - 当前库存，再用剩余容量封顶
 * 覆盖规则（优先于算法）：
 *   畅销：近7天销量 ≥ 容量 × 70% → 直接补满
 *   滞销：近7天销量 = 0 且 库存 > 容量 × 60% → 不补
 */
public class ReplenishRuleEngine {

    /** 目标库存占比：一次补货够卖一周，同时不让货道太空 */
    public static final double TARGET_RATIO = 0.6D;

    /** 畅销阈值：近7天销量达到容量的 70% 视为畅销 */
    public static final double HOT_RATIO = 0.7D;

    /** 滞销阈值：库存超过容量的 60% 且无销量，不补 */
    public static final double SLOW_RATIO = 0.6D;

    private ReplenishRuleEngine() {
    }

    /** 批量决策，顺序与入参一致 */
    public static List<ReplenishSuggestVo> decideAll(List<ChannelSalesVo> rows) {
        List<ReplenishSuggestVo> list = new ArrayList<>();
        if (rows == null || rows.isEmpty()) {
            return list;
        }
        for (ChannelSalesVo r : rows) {
            if (r == null) {
                continue;
            }
            list.add(decide(r));
        }
        return list;
    }

    /** 单条决策：数量、优先级、理由全部在这里定死 */
    public static ReplenishSuggestVo decide(ChannelSalesVo r) {
        long max = r.getMaxCapacity() == null ? 0L : r.getMaxCapacity();
        long cur = r.getCurrentCapacity() == null ? 0L : Math.max(0L, r.getCurrentCapacity());
        int sales7 = r.getSales7() == null ? 0 : r.getSales7();
        String skuName = r.getSkuName();

        ReplenishSuggestVo vo = new ReplenishSuggestVo();
        vo.setChannelCode(r.getChannelCode());
        vo.setSkuName(skuName);
        vo.setMaxCapacity(max);
        vo.setCurrentCapacity(cur);
        vo.setSales7(sales7);

        // 规则 1：空货道不补
        if (skuName == null || skuName.trim().isEmpty()) {
            vo.setReplenishQty(0);
            vo.setPriority("空货道");
            vo.setReason("空货道，未配置商品");
            return vo;
        }

        // 规则 2：容量非法
        if (max <= 0) {
            vo.setReplenishQty(0);
            vo.setPriority("充足");
            vo.setReason("容量为0，无法补货");
            return vo;
        }

        // 规则 3：已装满
        long room = max - cur;
        if (room <= 0) {
            vo.setReplenishQty(0);
            vo.setPriority("充足");
            vo.setReason("已装满(" + cur + "/" + max + ")，无剩余容量");
            return vo;
        }

        long hotLine = (long) Math.ceil(max * HOT_RATIO);
        long targetRatioQty = Math.round(max * TARGET_RATIO);
        int qty;
        String reason;

        if (sales7 >= hotLine) {
            // 规则 4：畅销补满
            qty = (int) room;
            reason = "畅销(7天售" + sales7 + "≥" + hotLine + ")，补满" + qty;
        } else if (sales7 == 0 && cur > max * SLOW_RATIO) {
            // 规则 5：滞销不补
            qty = 0;
            reason = "滞销(7天0销量)且库存" + stockRate(cur, max) + "成，不补";
        } else {
            // 规则 6：目标库存法
            long target = Math.max(sales7, targetRatioQty);
            if (target > max) {
                target = max;
            }
            long need = target - cur;
            if (need < 0) {
                need = 0;
            }
            if (need > room) {
                need = room;
            }
            qty = (int) need;
            if (qty == 0) {
                // 现有库存已经达到或超过目标，不需要动
                reason = "库存" + cur + "件已达目标" + target + "件，不补";
            } else {
                reason = "目标" + target + "件(7天售" + sales7 + "，6成=" + targetRatioQty
                        + ")-现有" + cur + "=补" + qty;
            }
        }

        vo.setReplenishQty(qty);
        vo.setPriority(computePriority(max, cur));
        vo.setReason(reason);
        return vo;
    }

    /** 优先级只看库存率，不看销量，避免和补货量口径打架 */
    public static String computePriority(long max, long cur) {
        if (max <= 0) {
            return "充足";
        }
        double rate = (double) cur / (double) max;
        if (rate <= 0.20D) {
            return "紧急";
        }
        if (rate <= 0.45D) {
            return "关注";
        }
        return "充足";
    }

    /** 库存百分比，四舍五入到「成」，用于文案 */
    private static long stockRate(long cur, long max) {
        if (max <= 0) {
            return 0L;
        }
        return Math.round(cur * 10.0D / (double) max);
    }
}
