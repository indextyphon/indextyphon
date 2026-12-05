package com.dkd.manage.domain.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.util.Date;

/** 货道 + 销量聚合，供补货 Agent 使用 */
public class ChannelSalesVo {

    private Long id;
    private String channelCode;
    private Long skuId;
    private String skuName;
    private Long maxCapacity;
    private Long currentCapacity;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private Date lastSupplyTime;

    private Integer sales7;
    private Integer sales15;
    private Integer sales30;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getChannelCode() { return channelCode; }
    public void setChannelCode(String channelCode) { this.channelCode = channelCode; }
    public Long getSkuId() { return skuId; }
    public void setSkuId(Long skuId) { this.skuId = skuId; }
    public String getSkuName() { return skuName; }
    public void setSkuName(String skuName) { this.skuName = skuName; }
    public Long getMaxCapacity() { return maxCapacity; }
    public void setMaxCapacity(Long maxCapacity) { this.maxCapacity = maxCapacity; }
    public Long getCurrentCapacity() { return currentCapacity; }
    public void setCurrentCapacity(Long currentCapacity) { this.currentCapacity = currentCapacity; }
    public Date getLastSupplyTime() { return lastSupplyTime; }
    public void setLastSupplyTime(Date lastSupplyTime) { this.lastSupplyTime = lastSupplyTime; }
    public Integer getSales7() { return sales7; }
    public void setSales7(Integer sales7) { this.sales7 = sales7; }
    public Integer getSales15() { return sales15; }
    public void setSales15(Integer sales15) { this.sales15 = sales15; }
    public Integer getSales30() { return sales30; }
    public void setSales30(Integer sales30) { this.sales30 = sales30; }
}