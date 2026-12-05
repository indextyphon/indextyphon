package com.dkd.manage.agent;

import com.dkd.manage.domain.vo.ChannelSalesVo;
import com.dkd.manage.domain.vo.ReplenishSuggestVo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Agent 统一调度
 *
 * 双轨结构：
 *   决策轨（永远执行）  ReplenishRuleEngine  → 数量、优先级、基础理由，零延迟、可复现
 *   解释轨（可关闭）    QwenClient            → 改写理由、给出整机洞察与异常提示
 *
 * 任何情况下决策轨都会产出结果，模型只是给结果「加说明」。
 * 模型不可用时返回的仍是同一套数量，页面上不会出现「AI 挂了就没建议」。
 */
@Component
public class AgentOrchestrator {

    private static final Logger log = LoggerFactory.getLogger(AgentOrchestrator.class);

    /** 规则引擎的模型标识，用于写入 ai_record.model_name 区分来源 */
    public static final String RULE_MODEL = "rule-engine-v1";

    @Autowired
    private QwenClient qwenClient;

    /** 是否启用大模型解释。false 时纯规则运行，接口形状完全一致 */
    @Value("${ai.qwen.enabled:true}")
    private boolean enabled;

    /** 演示用的强制离线开关，优先级高于 enabled */
    @Value("${ai.agent.mock-enabled:false}")
    private boolean mockEnabled;

    public Outcome runReplenish(String innerCode, String addr, List<ChannelSalesVo> rows) {
        long start = System.currentTimeMillis();
        Outcome outcome = new Outcome();

        // ========== 第一轨：规则决策，无条件执行 ==========
        List<ReplenishSuggestVo> items = ReplenishRuleEngine.decideAll(rows);
        outcome.setItems(items);
        outcome.setEngineOnly(true);
        outcome.setModelName(RULE_MODEL);

        if (!enabled) {
            outcome.setErrorMsg("ai.qwen.enabled=false，仅规则引擎决策");
            outcome.setCostMs(System.currentTimeMillis() - start);
            return outcome;
        }
        if (mockEnabled) {
            outcome.setErrorMsg("mock-enabled，强制离线演示");
            outcome.setCostMs(System.currentTimeMillis() - start);
            return outcome;
        }

        // ========== 第二轨：模型解释 ==========
        String user = null;
        try {
            String system = ReplenishPromptBuilder.buildExplainSystem();
            user = ReplenishPromptBuilder.buildExplainUser(innerCode, addr, items);
            outcome.setPromptContext(user);

            QwenClient.QwenResponse resp = qwenClient.chat(system, user);
            outcome.setRaw(resp.getContent());
            outcome.setTokenInput(resp.getTokenInput());
            outcome.setTokenOutput(resp.getTokenOutput());

            ReplenishExplainerParser.Explain ex = ReplenishExplainerParser.parse(resp.getContent());
            outcome.setInsight(ex.getInsight());
            outcome.setRisks(ex.getRisks());

            if (!ex.isUsable()) {
                outcome.setValid(false);
                outcome.setErrorMsg(ex.getError() == null ? "模型解释不可用" : ex.getError());
            } else {
                int applied = ReplenishExplainerParser.merge(items, ex);
                outcome.setExplainApplied(applied);
                if (applied > 0) {
                    outcome.setValid(true);
                    outcome.setEngineOnly(false);
                    outcome.setModelName(qwenClient.getModel());
                    outcome.setErrorMsg(null);
                } else {
                    // 解释一条都没过校验，数量仍然保留，只是文案退回规则版
                    outcome.setValid(false);
                    outcome.setErrorMsg("模型理由未通过数字一致性校验，已使用规则文案");
                }
            }
        } catch (Exception ex) {
            log.error("补货 Agent 解释调用失败，数量仍由规则引擎保证", ex);
            outcome.setValid(false);
            outcome.setErrorMsg(trim(ex.getMessage(), 400));
        }

        outcome.setCostMs(System.currentTimeMillis() - start);
        return outcome;
    }

    private static String trim(String s, int max) {
        if (s == null) {
            return null;
        }
        return s.length() > max ? s.substring(0, max) : s;
    }

    public String getModelName() {
        return qwenClient.getModel();
    }

    /** 一次调用的完整结果 */
    public static class Outcome {
        private List<ReplenishSuggestVo> items;
        private String raw;
        private String promptContext;
        /** 模型解释是否被采纳（false 不代表没有建议） */
        private boolean valid;
        /** true = 本次数量来自规则引擎，模型未参与或未采纳 */
        private boolean engineOnly;
        private int explainApplied;
        private String insight;
        private List<String> risks = new ArrayList<>();
        private String errorMsg;
        private long costMs;
        private String modelName;
        private Integer tokenInput;
        private Integer tokenOutput;

        public List<ReplenishSuggestVo> getItems() { return items; }
        public void setItems(List<ReplenishSuggestVo> items) { this.items = items; }
        public String getRaw() { return raw; }
        public void setRaw(String raw) { this.raw = raw; }
        public String getPromptContext() { return promptContext; }
        public void setPromptContext(String promptContext) { this.promptContext = promptContext; }
        public boolean isValid() { return valid; }
        public void setValid(boolean valid) { this.valid = valid; }
        public boolean isEngineOnly() { return engineOnly; }
        public void setEngineOnly(boolean engineOnly) { this.engineOnly = engineOnly; }
        public int getExplainApplied() { return explainApplied; }
        public void setExplainApplied(int explainApplied) { this.explainApplied = explainApplied; }
        public String getInsight() { return insight; }
        public void setInsight(String insight) { this.insight = insight; }
        public List<String> getRisks() { return risks; }
        public void setRisks(List<String> risks) { this.risks = risks == null ? new ArrayList<>() : risks; }
        public String getErrorMsg() { return errorMsg; }
        public void setErrorMsg(String errorMsg) { this.errorMsg = errorMsg; }
        public long getCostMs() { return costMs; }
        public void setCostMs(long costMs) { this.costMs = costMs; }
        public String getModelName() { return modelName; }
        public void setModelName(String modelName) { this.modelName = modelName; }
        public Integer getTokenInput() { return tokenInput; }
        public void setTokenInput(Integer tokenInput) { this.tokenInput = tokenInput; }
        public Integer getTokenOutput() { return tokenOutput; }
        public void setTokenOutput(Integer tokenOutput) { this.tokenOutput = tokenOutput; }
    }
}
