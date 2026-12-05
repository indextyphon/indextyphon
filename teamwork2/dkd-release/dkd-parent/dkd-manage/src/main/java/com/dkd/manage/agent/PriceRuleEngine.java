package com.dkd.manage.agent;

import com.dkd.manage.domain.vo.PriceSuggestVo;

import java.util.ArrayList;
import java.util.List;

/**
 * 智能定价规则引擎 —— 纯规则，不访问数据库、不调用大模型。
 *
 * 为什么数量由代码算而不是交给模型：
 *   同样输入必须得到同样输出。模型偶尔会把「动销率 80%」判成「该降价」，答辩时无法解释。
 *   规则算 200 个货道 < 10ms，且每条理由都带算式，现场能当场验算。
 *
 * ============================================================
 * 决策依据是两个比率的组合，不是一个绝对数：
 *   动销率 sellThrough = 近7天销量 / 货道容量
 *   库存水位 stockRatio = 当前库存 / 货道容量
 *
 * 四象限：
 *                     库存高(积压)        库存低(见底)
 *   动销高(卖得快)     小幅涨价            大幅涨价
 *   动销低(卖得慢)     降价                不动（不是价格问题）
 *
 * 两条优先规则（短路，优先于四象限）：
 *   1. 近7天出货失败 >= 3 次 → 设备有故障，先修机器，别动价
 *   2. 零销量且几乎没库存 → 缺货导致的没销量，先补货，别动价
 * ============================================================
 *
 * 【重要】调价是在「当前价格系数」上做相对调整，不是在标准价上取固定档位。
 *
 * 为什么必须这样：
 *   如果写死「降价 = 85%」，而当前已经是 80%（8折），
 *   那么"降价"的结果 85% 反而比现价更高 —— 屏幕上会出现
 *   「决策：降价，建议价 ¥1.70，当前价 ¥1.60」这种自相矛盾的显示。
 *   同理「维持 = 100%」会把 8 折的机器直接弹回原价，等于借"维持"之名涨价。
 *
 *   改成相对调整后：当前 80% 降价 → 70%，当前 100% 降价 → 88%。
 *   无论起点在哪，方向永远正确。
 *
 * @author itpercy
 */
public class PriceRuleEngine {

    /** 动销率高线：7天卖掉 70% 的容量 */
    private static final double HIGH_SELL = 0.7D;

    /** 动销率低线 */
    private static final double LOW_SELL = 0.3D;

    /** 库存见底：低于容量的 30% */
    private static final double LOW_STOCK = 0.3D;

    /** 库存积压：高于容量的 50% */
    private static final double HIGH_STOCK = 0.5D;

    /** 出货失败达到该次数视为设备故障 */
    private static final int FAIL_SKIP = 3;

    /** 调整幅度：都作用在当前系数上 */
    private static final double UP_STRONG_FACTOR = 1.15D;  // 供不应求
    private static final double UP_MILD_FACTOR   = 1.08D;  // 需求旺盛
    private static final double DOWN_FACTOR      = 0.88D;  // 滞销积压

    /** 原价（系数 100 = 不打折不加价） */
    private static final int RATE_KEEP = 100;

    /** 系数安全区，防止失控 */
    private static final int RATE_MIN = 70;
    private static final int RATE_MAX = 150;

    /** 最小调整步长（百分点）：保证"涨价"一定比现价高，不会因为四舍五入变成没变 */
    private static final int MIN_STEP = 3;

    private PriceRuleEngine() {
    }

    /** 批量决策，顺序与入参一致 */
    public static List<PriceSuggestVo> decideAll(List<PriceSuggestVo> rows) {
        List<PriceSuggestVo> list = new ArrayList<>();
        if (rows == null || rows.isEmpty()) {
            return list;
        }
        for (PriceSuggestVo r : rows) {
            if (r != null) {
                list.add(decide(r));
            }
        }
        return list;
    }

    /** 单条决策：系数、理由、优先级全部在这里定死 */
    public static PriceSuggestVo decide(PriceSuggestVo r) {

        int max = r.getMaxCapacity() == null ? 0 : r.getMaxCapacity();
        int cur = r.getCurrentCapacity() == null ? 0 : Math.max(0, r.getCurrentCapacity());
        int sales7 = r.getSales7() == null ? 0 : r.getSales7();
        int fail7 = r.getFail7() == null ? 0 : r.getFail7();

        // 当前系数：价签表里查到的值，查不到按原价
        int curRate = r.getCurrentRate() == null ? RATE_KEEP : r.getCurrentRate();
        if (curRate <= 0) {
            curRate = RATE_KEEP;
        }
        r.setCurrentRate(curRate);

        // 容量非法，直接跳过
        if (max <= 0) {
            return build(r, curRate, "忽略", "维持",
                    "货道容量为 0，无法判断动销");
        }

        double sellThrough = (double) sales7 / max;
        double stockRatio = (double) cur / max;
        r.setSellThrough(round2(sellThrough));
        r.setStockRatio(round2(stockRatio));

        // ========== 优先规则 1：设备 / 货道故障 ==========
        if (fail7 >= FAIL_SKIP) {
            return build(r, curRate, "忽略", "维持",
                    "该货道近7天出货失败 " + fail7 + " 次，属于设备/货道故障，"
                            + "应先报修而不是调价（价格保持 " + rateText(curRate) + " 不变）");
        }

        // ========== 优先规则 2：缺货导致零销量 ==========
        if (sales7 == 0 && stockRatio < 0.2D) {
            return build(r, curRate, "忽略", "维持",
                    "7天零销量但库存仅剩 " + cur + "/" + max
                            + "，缺货导致的没销量，应先补货而不是降价"
                            + "（价格保持 " + rateText(curRate) + " 不变）");
        }

        // ========== 四象限：在当前系数上做相对调整 ==========
        if (sellThrough >= HIGH_SELL) {

            if (stockRatio < LOW_STOCK) {
                int target = raise(curRate, UP_STRONG_FACTOR);
                if (target <= curRate) {
                    return build(r, curRate, "忽略", "维持",
                            "动销率 " + pct(sellThrough) + "、库存仅 " + cur + "/" + max
                                    + "，供不应求，但系数已达上限 " + rateText(RATE_MAX) + "，不再涨价");
                }
                return build(r, target, "高", "涨价",
                        "7天卖 " + sales7 + " 件 / 容量 " + max
                                + " = 动销率 " + pct(sellThrough)
                                + "，库存只剩 " + cur + " 件（" + pct(stockRatio) + "）"
                                + "，供不应求 → " + rateText(curRate) + " 涨到 " + rateText(target));
            }

            int target = raise(curRate, UP_MILD_FACTOR);
            if (target <= curRate) {
                return build(r, curRate, "忽略", "维持",
                        "动销率 " + pct(sellThrough) + "，需求旺盛，但系数已达上限 "
                                + rateText(RATE_MAX) + "，不再涨价");
            }
            return build(r, target, "中", "涨价",
                    "7天卖 " + sales7 + " 件 / 容量 " + max
                            + " = 动销率 " + pct(sellThrough)
                            + "，需求旺盛、库存还有 " + cur + " 件"
                            + " → " + rateText(curRate) + " 涨到 " + rateText(target));

        } else if (sellThrough <= LOW_SELL) {

            if (stockRatio >= HIGH_STOCK) {
                int target = cut(curRate, DOWN_FACTOR);
                if (target >= curRate) {
                    return build(r, curRate, "忽略", "维持",
                            "动销率仅 " + pct(sellThrough) + "、库存积压 " + cur + "/" + max
                                    + "，但系数已到下限 " + rateText(RATE_MIN) + "，不再降价");
                }
                return build(r, target, "中", "降价",
                        "7天卖 " + sales7 + " 件 / 容量 " + max
                                + " = 动销率 " + pct(sellThrough)
                                + "，库存积压 " + cur + " 件（" + pct(stockRatio) + "）"
                                + " → " + rateText(curRate) + " 降到 " + rateText(target));
            }

            // 卖得慢 + 本来就没库存：不是价格问题，降价只会白送毛利
            return build(r, curRate, "忽略", "维持",
                    "动销率仅 " + pct(sellThrough) + "，但库存也只有 " + cur + " 件，"
                            + "不是价格问题（可能是选品或点位问题），降价无意义");

        } else {
            return build(r, curRate, "低", "维持",
                    "动销率 " + pct(sellThrough) + "，库存水位 " + pct(stockRatio)
                            + "，处于正常区间，无需调整");
        }
    }

    /**
     * 涨价：在当前系数上乘一个 >1 的因子，并保证至少涨 MIN_STEP 个点
     */
    private static int raise(int curRate, double factor) {
        int v = (int) Math.round(curRate * factor);
        if (v < curRate + MIN_STEP) {
            v = curRate + MIN_STEP;
        }
        return Math.min(RATE_MAX, v);
    }

    /**
     * 降价：在当前系数上乘一个 <1 的因子，并保证至少降 MIN_STEP 个点
     */
    private static int cut(int curRate, double factor) {
        int v = (int) Math.round(curRate * factor);
        if (v > curRate - MIN_STEP) {
            v = curRate - MIN_STEP;
        }
        return Math.max(RATE_MIN, v);
    }

    /** 填充结果字段 */
    private static PriceSuggestVo build(PriceSuggestVo r, int suggestRate,
                                        String priority, String action, String reason) {

        int basePrice = r.getBasePrice() == null ? 0 : r.getBasePrice();
        int curRate = r.getCurrentRate() == null ? RATE_KEEP : r.getCurrentRate();

        int currentPrice = (int) ((long) basePrice * curRate / 100);
        int suggestPrice = (int) ((long) basePrice * suggestRate / 100);

        r.setSuggestRate(suggestRate);
        r.setCurrentPrice(currentPrice);
        r.setSuggestPrice(suggestPrice);
        r.setPriority(priority);
        r.setAction(action);
        // 建议系数 == 当前系数 才算"不用调"，避免出现"维持但价格变了"
        r.setNeedChange(suggestRate != curRate);
        r.setReason(reason);
        return r;
    }

    /** 系数 → 人话：80 → 「8折」，85 → 「8.5折」，100 → 「原价」，120 → 「溢价20%」 */
    private static String rateText(int rate) {
        if (rate == 100) {
            return "原价";
        }
        if (rate > 100) {
            return "溢价" + (rate - 100) + "%";
        }
        if (rate % 10 == 0) {
            return (rate / 10) + "折";
        }
        return String.format("%.1f折", rate / 10.0D);
    }

    private static double round2(double v) {
        return Math.round(v * 100D) / 100D;
    }

    private static String pct(double v) {
        return String.format("%.0f%%", v * 100);
    }
}
