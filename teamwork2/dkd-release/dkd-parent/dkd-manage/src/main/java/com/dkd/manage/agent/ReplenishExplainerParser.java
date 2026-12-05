package com.dkd.manage.agent;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import com.dkd.manage.domain.vo.ReplenishSuggestVo;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 模型解释解析与合并
 *
 * 关键约束：模型只能改 reason，绝对不能改 replenishQty。
 * 所以这里的 merge 只从模型输出里挑 reason，数量字段一律忽略。
 * 如果模型的 reason 里出现了和「建议补货量」不一致的数字，这条 reason 直接丢弃，退回规则文案。
 */
public class ReplenishExplainerParser {

    private static final int MAX_REASON = 40;
    private static final int MAX_INSIGHT = 60;
    private static final int MAX_RISK = 40;
    private static final int MAX_RISKS = 3;

    /** 解析模型的 JSON，任何异常都返回 usable=false，调用方保留规则结果 */
    public static Explain parse(String raw) {
        Explain ex = new Explain();
        if (raw == null || raw.trim().isEmpty()) {
            ex.error = "模型返回为空";
            return ex;
        }

        String json = raw.trim();
        int s = json.indexOf('{');
        int e = json.lastIndexOf('}');
        if (s < 0 || e <= s) {
            ex.error = "模型返回不含 JSON 对象";
            return ex;
        }
        json = json.substring(s, e + 1);

        JSONObject obj;
        try {
            obj = JSON.parseObject(json);
        } catch (Exception x) {
            ex.error = "模型返回 JSON 解析失败";
            return ex;
        }
        if (obj == null) {
            ex.error = "模型返回 JSON 为空对象";
            return ex;
        }

        // explanations 为主；模型偶尔会沿用 suggestions 这个旧字段名，兼容一下
        JSONArray arr = obj.getJSONArray("explanations");
        if (arr == null) {
            arr = obj.getJSONArray("suggestions");
        }
        if (arr != null) {
            for (int i = 0; i < arr.size(); i++) {
                JSONObject o = arr.getJSONObject(i);
                if (o == null) {
                    continue;
                }
                String code = o.getString("channelCode");
                String reason = o.getString("reason");
                if (code == null || reason == null || reason.trim().isEmpty()) {
                    continue;
                }
                ex.reasons.put(code.trim(), cut(reason.trim(), MAX_REASON));
            }
        }

        ex.insight = cut(obj.getString("insight"), MAX_INSIGHT);

        JSONArray riskArr = obj.getJSONArray("risks");
        if (riskArr != null) {
            for (int i = 0; i < riskArr.size() && ex.risks.size() < MAX_RISKS; i++) {
                String r = riskArr.getString(i);
                if (r != null && !r.trim().isEmpty()) {
                    ex.risks.add(cut(r.trim(), MAX_RISK));
                }
            }
        }

        if (ex.reasons.isEmpty()) {
            ex.error = "模型未返回任何可用理由";
        }
        return ex;
    }

    /**
     * 把解释合并进规则结果（只动 reason）
     * @return 实际采纳的条数
     */
    public static int merge(List<ReplenishSuggestVo> items, Explain ex) {
        if (items == null || items.isEmpty() || ex == null || ex.reasons.isEmpty()) {
            return 0;
        }
        int applied = 0;
        for (ReplenishSuggestVo it : items) {
            if (it == null || it.getChannelCode() == null) {
                continue;
            }
            String reason = ex.reasons.get(it.getChannelCode());
            if (reason == null || reason.isEmpty()) {
                continue;
            }
            int qty = it.getReplenishQty() == null ? 0 : it.getReplenishQty();

            // 数字一致性：要补货就必须在理由里提到这个数量，防止「补6件」被写成「补2件」
            if (qty > 0 && !reason.contains(String.valueOf(qty))) {
                continue;
            }
            // 不补货却写「补N件」同样矛盾
            if (qty == 0 && containsReplenishClaim(reason)) {
                continue;
            }

            it.setReason(reason);
            applied++;
        }
        return applied;
    }

    /** 粗判理由里是否声称要补货 */
    private static boolean containsReplenishClaim(String reason) {
        if (!reason.contains("补")) {
            return false;
        }
        // 「不补」「无需补」这类否定表达不算
        return !(reason.contains("不补") || reason.contains("无需补") || reason.contains("不用补"));
    }

    private static String cut(String s, int max) {
        if (s == null) {
            return null;
        }
        String t = s.trim().replace("\n", " ");
        return t.length() > max ? t.substring(0, max) : t;
    }

    /** 一次解释结果 */
    public static class Explain {
        private final Map<String, String> reasons = new HashMap<>();
        private final List<String> risks = new ArrayList<>();
        private String insight;
        private String error;

        public Map<String, String> getReasons() { return reasons; }
        public List<String> getRisks() { return risks; }
        public String getInsight() { return insight; }
        public void setInsight(String insight) { this.insight = insight; }
        public String getError() { return error; }
        public void setError(String error) { this.error = error; }

        public boolean isUsable() {
            return error == null && !reasons.isEmpty();
        }
    }
}
