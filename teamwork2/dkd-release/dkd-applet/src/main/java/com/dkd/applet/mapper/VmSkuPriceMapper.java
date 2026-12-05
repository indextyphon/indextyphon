package com.dkd.applet.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 价签表读取（applet 侧，只读，供下单算价时用）
 *
 * @author itpercy
 */
@Mapper
public interface VmSkuPriceMapper {

    /**
     * 查本设备本商品的价格系数
     *
     * @return 100=原价 80=8折 120=溢价20%；没有配置返回 null
     */
    @Select("SELECT price_rate FROM tb_vm_sku_price "
            + "WHERE inner_code = #{innerCode} AND sku_id = #{skuId} LIMIT 1")
    Integer selectRate(@Param("innerCode") String innerCode, @Param("skuId") Long skuId);
}
