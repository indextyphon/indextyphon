package com.dkd.manage.domain;

import java.util.Date;

/** AI 调用记录，对应 tb_ai_record */
public class AiRecord {

    private String recordId;
    private String aiType;
    private String bizKey;
    private String modelName;
    private String promptContext;
    private String aiResponse;
    private Integer isValid;
    private Integer isAdopted;
    private Long costMs;
    private Integer tokenInput;
    private Integer tokenOutput;
    private String errorMsg;
    private Date createTime;

    public String getRecordId() { return recordId; }
    public void setRecordId(String recordId) { this.recordId = recordId; }
    public String getAiType() { return aiType; }
    public void setAiType(String aiType) { this.aiType = aiType; }
    public String getBizKey() { return bizKey; }
    public void setBizKey(String bizKey) { this.bizKey = bizKey; }
    public String getModelName() { return modelName; }
    public void setModelName(String modelName) { this.modelName = modelName; }
    public String getPromptContext() { return promptContext; }
    public void setPromptContext(String promptContext) { this.promptContext = promptContext; }
    public String getAiResponse() { return aiResponse; }
    public void setAiResponse(String aiResponse) { this.aiResponse = aiResponse; }
    public Integer getIsValid() { return isValid; }
    public void setIsValid(Integer isValid) { this.isValid = isValid; }
    public Integer getIsAdopted() { return isAdopted; }
    public void setIsAdopted(Integer isAdopted) { this.isAdopted = isAdopted; }
    public Long getCostMs() { return costMs; }
    public void setCostMs(Long costMs) { this.costMs = costMs; }
    public Integer getTokenInput() { return tokenInput; }
    public void setTokenInput(Integer tokenInput) { this.tokenInput = tokenInput; }
    public Integer getTokenOutput() { return tokenOutput; }
    public void setTokenOutput(Integer tokenOutput) { this.tokenOutput = tokenOutput; }
    public String getErrorMsg() { return errorMsg; }
    public void setErrorMsg(String errorMsg) { this.errorMsg = errorMsg; }
    public Date getCreateTime() { return createTime; }
    public void setCreateTime(Date createTime) { this.createTime = createTime; }
}