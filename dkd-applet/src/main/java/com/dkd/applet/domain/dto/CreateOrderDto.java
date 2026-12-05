package com.dkd.applet.domain.dto;

import lombok.Data;

@Data
public class CreateOrderDto {

    /** 设备编号（扫码得到） */
    private String innerCode;

    /** 商品ID */
    private Long skuId;

    /** 购买数量，不传默认 1 */
    private Integer qty;
}
