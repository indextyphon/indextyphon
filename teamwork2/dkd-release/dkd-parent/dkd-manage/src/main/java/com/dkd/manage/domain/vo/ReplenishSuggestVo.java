package com.dkd.manage.domain.vo;

/** 单条补货建议（接口返回给前端） */
public class ReplenishSuggestVo {

    private String channelCode;
    private String skuName;
    private Long maxCapacity;
    private Long currentCapacity;
    private Integer sales7;
    private Integer replenishQty;
    private String priority;   // 紧急 / 关注 / 充足 / 空货道
    private String reason;

    public String getChannelCode() { return channelCode; }
    public void setChannelCode(String channelCode) { this.channelCode = channelCode; }
    public String getSkuName() { return skuName; }
    public void setSkuName(String skuName) { this.skuName = skuName; }
    public Long getMaxCapacity() { return maxCapacity; }
    public void setMaxCapacity(Long maxCapacity) { this.maxCapacity = maxCapacity; }
    public Long getCurrentCapacity() { return currentCapacity; }
    public void setCurrentCapacity(Long currentCapacity) { this.currentCapacity = currentCapacity; }
    public Integer getSales7() { return sales7; }
    public void setSales7(Integer sales7) { this.sales7 = sales7; }
    public Integer getReplenishQty() { return replenishQty; }
    public void setReplenishQty(Integer replenishQty) { this.replenishQty = replenishQty; }
    public String getPriority() { return priority; }
    public void setPriority(String priority) { this.priority = priority; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}