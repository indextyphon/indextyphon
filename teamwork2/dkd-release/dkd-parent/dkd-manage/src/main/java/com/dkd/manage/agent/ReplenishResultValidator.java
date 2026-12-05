package com.dkd.manage.agent;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import com.dkd.manage.domain.vo.ChannelSalesVo;
import com.dkd.manage.domain.vo.ReplenishSuggestVo;

import java.util.*;

/**
 * 三级校验：L1 结构 → L2 完整性 → L3 业务封顶
 * 返回 null 表示校验失败，调用方应走兜底
 */
public class ReplenishResultValidator {

    public static List<ReplenishSuggestVo> validate(String raw, List<ChannelSalesVo> inputs) {
        if (raw == null || raw.trim().isEmpty()) return null;

        // ---------- L1 结构 ----------
        String json = raw.trim();
        int s = json.indexOf('{');
        int e = json.lastIndexOf('}');
        if (s < 0 || e <= s) return null;
        json = json.substring(s, e + 1);

        JSONArray arr;
        try {
            JSONObject obj = JSON.parseObject(json);
            arr = obj.getJSONArray("suggestions");
        } catch (Exception ex) {
            return null;
        }
        if (arr == null || arr.isEmpty()) return null;

        // 输入索引：channelCode -> 数据
        Map<String, ChannelSalesVo> inputMap = new HashMap<>();
        for (ChannelSalesVo v : inputs) inputMap.put(v.getChannelCode(), v);

        // ---------- L2 完整性 + L3 封顶 ----------
        List<ReplenishSuggestVo> result = new ArrayList<>();
        for (int i = 0; i < arr.size(); i++) {
            JSONObject o = arr.getJSONObject(i);
            if (o == null) continue;
            String code = o.getString("channelCode");
            if (code == null || !inputMap.containsKey(code)) continue;   // 幻觉货道号，丢弃

            ChannelSalesVo in = inputMap.get(code);
            Integer qty = o.getInteger("replenishQty");
            if (qty == null) continue;

            long max = in.getMaxCapacity() == null ? 0 : in.getMaxCapacity();
            long cur = in.getCurrentCapacity() == null ? 0 : in.getCurrentCapacity();
            long room = Math.max(0, max - cur);

            long finalQty = Math.max(0, Math.min(qty, room));            // 业务封顶，不信模型

            ReplenishSuggestVo vo = new ReplenishSuggestVo();
            vo.setChannelCode(code);
            vo.setSkuName(in.getSkuName());
            vo.setMaxCapacity(max);
            vo.setCurrentCapacity(cur);
            vo.setSales7(in.getSales7() == null ? 0 : in.getSales7());
            vo.setReplenishQty((int) finalQty);
            vo.setPriority(computePriority(max, cur, in.getSkuName()));  // 优先级重算
            String reason = o.getString("reason");
            vo.setReason(reason == null ? "" : (reason.length() > 60 ? reason.substring(0, 60) : reason));
            result.add(vo);
        }

        // 有效条数不足一半 → 视为跑偏
        if (result.size() < inputs.size() / 2) return null;
        return result;
    }

    /** 规则兜底：不依赖网络 */
    public static List<ReplenishSuggestVo> fallback(List<ChannelSalesVo> inputs) {
        List<ReplenishSuggestVo> list = new ArrayList<>();
        for (ChannelSalesVo in : inputs) {
            long max = in.getMaxCapacity() == null ? 0 : in.getMaxCapacity();
            long cur = in.getCurrentCapacity() == null ? 0 : in.getCurrentCapacity();
            long room = Math.max(0, max - cur);
            int sales7 = in.getSales7() == null ? 0 : in.getSales7();
            long qty = Math.min(sales7, room);

            ReplenishSuggestVo vo = new ReplenishSuggestVo();
            vo.setChannelCode(in.getChannelCode());
            vo.setSkuName(in.getSkuName());
            vo.setMaxCapacity(max);
            vo.setCurrentCapacity(cur);
            vo.setSales7(sales7);
            vo.setReplenishQty((int) Math.max(0, qty));
            vo.setPriority(computePriority(max, cur, in.getSkuName()));
            vo.setReason("规则兜底：近7天售" + sales7 + "件，剩余容量" + room);
            list.add(vo);
        }
        return list;
    }

    private static String computePriority(long max, long cur, String skuName) {
        if (skuName == null || skuName.isEmpty()) return "空货道";
        if (max <= 0) return "充足";
        double rate = (double) cur / max;
        if (rate <= 0.20) return "紧急";
        if (rate <= 0.45) return "关注";
        return "充足";
    }
}