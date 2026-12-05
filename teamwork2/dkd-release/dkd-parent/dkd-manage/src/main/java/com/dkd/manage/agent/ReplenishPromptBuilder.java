package com.dkd.manage.agent;

import com.dkd.manage.domain.vo.ReplenishSuggestVo;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;

/**
 * 补货 Agent 的 Prompt 拼装（解释器版本）
 *
 * 和前两版的区别：
 * 初版让模型算「近7天销量 - 当前库存」，结果 1-1 库存 0 只补 2 件；
 * 第二版让模型套「目标库存法」，数值对了，但本质还是让模型做算术，20 秒出结果还有跑偏风险。
 * 现在：补货量已经由 ReplenishRuleEngine 算好并一起喂给模型，
 *       模型只做两件代码做不了的事 —— 写人话理由、发现数据异常。
 */
public class ReplenishPromptBuilder {

    public static String buildExplainSystem() {
        StringBuilder sb = new StringBuilder();
        sb.append("你是无人售货机运营系统的补货说明撰写员。\n");
        sb.append("补货数量已经由后台规则引擎算好并写进数据里，你必须原样接受，一个数字都不许改。\n\n");

        sb.append("【你只做两件事】\n");
        sb.append("1. 为每条记录写一句给运营人员看的中文理由，8~30 字。\n");
        sb.append("   必须提到关键数字（补几件、库存几件、7天卖几件），不能空话套话。\n");
        sb.append("   不要照抄输入里的「规则依据」原句，要换成运营听得懂的话。\n");
        sb.append("2. 发现异常。看整机数据，找出规则引擎发现不了的问题，写进 risks，每条≤25字，最多3条。\n");
        sb.append("   典型异常示例（只在确实存在时才写）：\n");
        sb.append("   - 同一商品分散在多个货道且多数低库存 → 建议集中陈列\n");
        sb.append("   - 多个货道同一天补货、之后销量骤降 → 疑似补货后未及时上架\n");
        sb.append("   - 库存为0但近7天销量也为0 → 疑似货道故障或商品下架\n");
        sb.append("   - 某商品近7天销量占整机三成以上 → 建议增加陈列面\n");
        sb.append("   没有异常就给空数组 []，不要为了凑数编造。\n\n");

        sb.append("【绝对禁止】\n");
        sb.append("1. 禁止输出或改写补货数量，你的输出里不允许出现 replenishQty 字段。\n");
        sb.append("2. 禁止输出 priority、库存数字之外的任何统计量。\n");
        sb.append("3. 禁止编造输入里没有的货道号、商品名。\n");
        sb.append("4. 不要在理由里写与「建议补货量」矛盾的数字。\n\n");

        sb.append("【输出格式】\n");
        sb.append("严格输出 JSON 对象，不要 Markdown 代码块，不要任何解释性文字：\n");
        sb.append("{\"explanations\":[{\"channelCode\":\"1-1\",\"reason\":\"货道已空且一周卖出2件，补满可撑一周\"}],");
        sb.append("\"insight\":\"整机一句话总结，≤30字\",\"risks\":[\"异常描述\"]}\n");
        sb.append("explanations 必须覆盖输入的全部货道，顺序与输入一致，一个都不能漏。");
        return sb.toString();
    }

    /**
     * @param decisions 规则引擎算好的结果（数量已定）
     */
    public static String buildExplainUser(String innerCode, String addr, List<ReplenishSuggestVo> decisions) {
        StringBuilder sb = new StringBuilder();
        sb.append("设备编号：").append(innerCode).append("\n");
        sb.append("点位地址：").append(addr == null || addr.isEmpty() ? "未知" : addr).append("\n");
        sb.append("统计时间：")
                .append(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date()))
                .append("\n\n");

        sb.append("货道数据（共").append(decisions.size()).append("条，CSV 格式，列顺序：\n");
        sb.append("货道号|商品名|最大容量|当前库存|近7天销量|建议补货量|规则依据）\n");

        for (ReplenishSuggestVo d : decisions) {
            sb.append(d.getChannelCode()).append('|')
                    .append(d.getSkuName() == null ? "" : d.getSkuName()).append('|')
                    .append(d.getMaxCapacity() == null ? 0 : d.getMaxCapacity()).append('|')
                    .append(d.getCurrentCapacity() == null ? 0 : d.getCurrentCapacity()).append('|')
                    .append(d.getSales7() == null ? 0 : d.getSales7()).append('|')
                    .append(d.getReplenishQty() == null ? 0 : d.getReplenishQty()).append('|')
                    .append(d.getReason() == null ? "" : d.getReason())
                    .append('\n');
        }

        int need = 0;
        for (ReplenishSuggestVo d : decisions) {
            if (d.getReplenishQty() != null && d.getReplenishQty() > 0) {
                need++;
            }
        }
        sb.append("\n其中 ").append(need).append(" 个货道建议补货。请为全部 ")
                .append(decisions.size()).append(" 个货道撰写理由，并给出整机观察与异常提示。");
        return sb.toString();
    }
}
