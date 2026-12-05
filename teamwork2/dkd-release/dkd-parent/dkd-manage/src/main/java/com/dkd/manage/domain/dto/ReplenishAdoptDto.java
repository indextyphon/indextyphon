package com.dkd.manage.domain.dto;

import java.util.List;

public class ReplenishAdoptDto {

    private String aiRecordId;
    private String innerCode;
    private List<Item> items;

    public String getAiRecordId() { return aiRecordId; }
    public void setAiRecordId(String aiRecordId) { this.aiRecordId = aiRecordId; }
    public String getInnerCode() { return innerCode; }
    public void setInnerCode(String innerCode) { this.innerCode = innerCode; }
    public List<Item> getItems() { return items; }
    public void setItems(List<Item> items) { this.items = items; }

    public static class Item {
        private String channelCode;
        private Integer qty;

        public String getChannelCode() { return channelCode; }
        public void setChannelCode(String channelCode) { this.channelCode = channelCode; }
        public Integer getQty() { return qty; }
        public void setQty(Integer qty) { this.qty = qty; }
    }
}