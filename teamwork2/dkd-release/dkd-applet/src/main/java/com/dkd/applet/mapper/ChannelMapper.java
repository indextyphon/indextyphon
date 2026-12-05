package com.dkd.applet.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface ChannelMapper {

    /** 一次出货必须来自同一货道：找第一个库存够扣的货道 */
    @Select("SELECT channel_code FROM tb_channel "
            + "WHERE inner_code = #{innerCode} AND sku_id = #{skuId} "
            + "AND current_capacity >= #{qty} "
            + "ORDER BY channel_code LIMIT 1")
    String pickChannel(@Param("innerCode") String innerCode,
                       @Param("skuId") Long skuId,
                       @Param("qty") Integer qty);

    /** 原子扣减，返回 0 行即库存不足 */
    @Update("UPDATE tb_channel SET current_capacity = current_capacity - #{qty}, update_time = NOW() "
            + "WHERE inner_code = #{innerCode} AND channel_code = #{channelCode} "
            + "AND current_capacity >= #{qty}")
    int deduct(@Param("innerCode") String innerCode,
               @Param("channelCode") String channelCode,
               @Param("qty") Integer qty);

    /** 回补库存（出货失败时货还在货道里），不能超过 max_capacity */
    @Update("UPDATE tb_channel SET current_capacity = current_capacity + #{qty}, update_time = NOW() "
            + "WHERE inner_code = #{innerCode} AND channel_code = #{channelCode} "
            + "AND current_capacity + #{qty} <= max_capacity")
    int refill(@Param("innerCode") String innerCode,
               @Param("channelCode") String channelCode,
               @Param("qty") Integer qty);

    /** 某设备某商品可用总库存 */
    @Select("SELECT IFNULL(SUM(current_capacity), 0) FROM tb_channel "
            + "WHERE inner_code = #{innerCode} AND sku_id = #{skuId}")
    int totalStock(@Param("innerCode") String innerCode,
                   @Param("skuId") Long skuId);
}
