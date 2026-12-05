package com.dkd.manage.domain.vo;

import lombok.Data;

/**
 * 单条定价建议
 *
 * 注意：所有价格字段单位是「分」，前端展示时除以 100。
 *
 * @author itpercy
 */
@Data
public class PriceSuggestVo {

    /** 设备编号 */
    private String innerCode;

    /** 货道编号 */
    private String channelCode;

    /** 商品id */
    private Long skuId;

    /** 商品名称 */
    private String skuName;

    /** 商品分类id */
    private Long classId;

    /** 原价（分） */
    private Integer basePrice;

    /** 货道最大容量 */
    private Integer maxCapacity;

    /** 当前库存 */
    private Integer currentCapacity;

    /** 近7天出货成功数 */
    private Integer sales7;

    /** 近7天出货失败数 */
    private Integer fail7;

    /** 当前价签系数（运行时真正生效的那个数） */
    private Integer currentRate;

    /**
     * 该设备绑定的整机策略折扣（100=无折扣）
     *
     * policyRate 与 currentRate 不一致，说明「策略模板」和「价签实例」已经分叉：
     * 要么策略改过没点「应用到设备」，要么这个商品被 AI 单独调过价。
     * 前端会把这个差异标出来，避免"我配了无折扣，为什么还在打折"的困惑。
     */
    private Integer policyRate;

    /** 建议价签系数 */
    private Integer suggestRate;

    /** 当前实际售价（分） */
    private Integer currentPrice;

    /** 建议实际售价（分） */
    private Integer suggestPrice;

    /** 动销率 = 7天销量 / 容量，两位小数 */
    private Double sellThrough;

    /** 库存水位 = 当前库存 / 容量，两位小数 */
    private Double stockRatio;

    /** 决策：涨价 / 降价 / 维持 */
    private String action;

    /** 优先级：高 / 中 / 低 / 忽略 */
    private String priority;

    /** 是否需要调整（建议系数 != 当前系数） */
    private Boolean needChange;

    /** 判断理由，带算式，可当场复核 */
    private String reason;
}
