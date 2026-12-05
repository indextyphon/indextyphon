package com.dkd.applet.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.dkd.applet.domain.Sku;
import com.dkd.applet.domain.vo.SkuVo;
import com.dkd.applet.mapper.SkuMapper;
import com.dkd.applet.mapper.VmSkuPriceMapper;
import com.dkd.applet.service.SkuService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * 商品服务 —— 算价逻辑改为「查价签」
 *
 * 改动点只有一处：原来用「整机策略折扣」算，现在用「本设备本商品的价签」算。
 * tb_sku.price 一个字节都没动，realPrice 仍然是每次查询时现算的临时值。
 *
 * 前置条件：上线前必须执行 sql/智能定价-建表与初始化.sql 里的初始化语句，
 *          把现有策略折扣抄成价签，否则查不到价签会按原价卖。
 *
 * @author itpercy
 */
@Service
public class SkuServiceImpl extends ServiceImpl<SkuMapper, Sku> implements SkuService {

    @Autowired
    private VmSkuPriceMapper vmSkuPriceMapper;

    // 注意：如果你之前注入了 PolicyService，现在可以删掉了，
    // 因为算价不再读策略。保留也不影响运行，只是没用。

    @Override
    public List<SkuVo> findSkuByInnerCode(String innerCode) {

        List<SkuVo> skuVOList = baseMapper.findSkuByInnerCode(innerCode);
        if (skuVOList == null) {
            return new ArrayList<>();
        }

        for (SkuVo skuVO : skuVOList) {
            if (skuVO == null) {
                continue;
            }

            // 1. 取价签：本设备本商品的专属系数，没有就是原价
            int rate = 100;
            Integer saved = vmSkuPriceMapper.selectRate(innerCode, skuVO.getSkuId());
            if (saved != null) {
                rate = saved;
            }

            // 2. 现算真实价：原价 × 系数 / 100（用 long 中转，避免溢出）
            int price = skuVO.getPrice();
            int realPrice = (int) ((long) price * rate / 100);
            skuVO.setRealPrice(realPrice);

            // 3. 是否标「促销」角标：真实价低于原价就是促销
            skuVO.setDiscount(realPrice < price);
        }

        return skuVOList;
    }
}
