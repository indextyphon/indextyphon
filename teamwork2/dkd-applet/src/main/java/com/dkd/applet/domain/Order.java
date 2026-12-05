package com.dkd.applet.domain;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Date;

@Data
@TableName(value = "tb_order")
public class Order implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键，数据库自增 */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    @TableField(value = "order_no")
    private String orderNo;

    /** 交易时间，统计口径以此为准 */
    @TableField(value = "trade_time")
    private Date tradeTime;

    /** 支付流水号 */
    @TableField(value = "third_no")
    private String thirdNo;

    /** 机器编号 */
    @TableField(value = "inner_code")
    private String innerCode;

    /** 货道编号 */
    @TableField(value = "channel_code")
    private String channelCode;

    /** 点位地址 */
    @TableField(value = "addr")
    private String addr;

    @TableField(value = "sku_id")
    private Long skuId;

    @TableField(value = "sku_name")
    private String skuName;

    /** 商品类别Id */
    @TableField(value = "class_id")
    private Integer classId;

    /** 订单状态：0-创建 1-支付完成 2-出货成功 3-出货失败 4-失效 */
    @TableField(value = "status")
    private Integer status;

    /** 支付金额（分） */
    @TableField(value = "amount")
    private Integer amount;

    /** 分账金额（分） */
    @TableField(value = "bill")
    private Integer bill;

    /** 商品金额（分） */
    @TableField(value = "price")
    private Integer price;

    /** 支付类型，1支付宝 2微信 */
    @TableField(value = "pay_type")
    private String payType;

    /** 支付状态：0-未支付 1-支付完成 2-退款中 3-退款完成 */
    @TableField(value = "pay_status")
    private Integer payStatus;

    /** 数据来源：0真实设备 1模拟生成 */
    @TableField(value = "data_source")
    private Integer dataSource;

    /** 点位Id */
    @TableField(value = "node_id")
    private Long nodeId;

    /** 点位名称 */
    @TableField(value = "node_name")
    private String nodeName;

    /** 所属区域Id */
    @TableField(value = "region_id")
    private Long regionId;

    /** 所属区域名称 */
    @TableField(value = "region_name")
    private String regionName;

    /** 所属商圈Id（表列名 business_type） */
    @TableField(value = "business_type")
    private Integer businessId;

    /** 合作商Id（表列名 partner_id） */
    @TableField(value = "partner_id")
    private Integer ownerId;

    /** 微信用户openId */
    @TableField(value = "open_id")
    private String openId;

    /** 取消原因 */
    @TableField(value = "cancel_desc")
    private String cancelDesc;

    /** 创建时间 */
    @TableField(value = "create_time", fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 修改时间 */
    @TableField(value = "update_time", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
