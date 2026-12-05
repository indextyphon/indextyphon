package com.dkd.manage.domain.vo;

import java.util.ArrayList;
import java.util.List;

/** 补货建议整体返回结构 */
public class ReplenishResultVo {

    /** AI 调用记录ID，采纳时回传 */
    private String aiRecordId;

    /** 设备编号 */
    private String innerCode;

    /** 点位地址 */
    private String deviceAddr;

    /** 模型名称；纯规则时固定为 rule-engine-v1 */
    private String modelName;

    /** 耗时毫秒 */
    private Long costMs;

    /** true = 本次数量由规则引擎给出，模型未参与或解释未被采纳（不代表没有建议） */
    private Boolean fromFallback;

    /** 被采纳的模型解释条数 */
    private Integer explainApplied;

    /** 整机观察，模型给的全局结论，可为空 */
    private String insight;

    /** 异常提示，最多 3 条 */
    private List<String> risks = new ArrayList<>();

    /** 建议补货总件数 */
    private Integer totalSuggest;

    /** 逐条建议 */
    private List<ReplenishSuggestVo> items;

    public String getAiRecordId() { return aiRecordId; }
    public void setAiRecordId(String aiRecordId) { this.aiRecordId = aiRecordId; }
    public String getInnerCode() { return innerCode; }
    public void setInnerCode(String innerCode) { this.innerCode = innerCode; }
    public String getDeviceAddr() { return deviceAddr; }
    public void setDeviceAddr(String deviceAddr) { this.deviceAddr = deviceAddr; }
    public String getModelName() { return modelName; }
    public void setModelName(String modelName) { this.modelName = modelName; }
    public Long getCostMs() { return costMs; }
    public void setCostMs(Long costMs) { this.costMs = costMs; }
    public Boolean getFromFallback() { return fromFallback; }
    public void setFromFallback(Boolean fromFallback) { this.fromFallback = fromFallback; }
    public Integer getExplainApplied() { return explainApplied; }
    public void setExplainApplied(Integer explainApplied) { this.explainApplied = explainApplied; }
    public String getInsight() { return insight; }
    public void setInsight(String insight) { this.insight = insight; }
    public List<String> getRisks() { return risks; }
    public void setRisks(List<String> risks) { this.risks = risks == null ? new ArrayList<>() : risks; }
    public Integer getTotalSuggest() { return totalSuggest; }
    public void setTotalSuggest(Integer totalSuggest) { this.totalSuggest = totalSuggest; }
    public List<ReplenishSuggestVo> getItems() { return items; }
    public void setItems(List<ReplenishSuggestVo> items) { this.items = items; }
}
