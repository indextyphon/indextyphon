package com.dkd.manage.service;

import com.dkd.manage.domain.Channel;
import com.dkd.manage.mapper.PriceSuggestMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 价签同步器 —— 换品后给新商品补价签
 *
 * 为什么单独抽一个类，而不是直接写在 ChannelServiceImpl 里：
 *   你只要在 setChannel 里加两行（一个注入 + 一次调用），
 *   不需要替换整个方法，改动面最小，也不会和老代码冲突。
 *
 * 为什么必须补：
 *   改造后算价只认价签（tb_vm_sku_price），
 *   换上去的新商品没有价签就会按原价卖，把原来配的折扣丢掉。
 *
 * 补齐策略：系数取该设备绑的整机策略折扣，取不到按 100（原价）。
 * 写入方式：INSERT IGNORE，已存在就不动，避免冲掉 AI 调过的价格。
 *
 * @author itpercy
 */
@Slf4j
@Component
public class ChannelPriceSyncer {

    @Autowired
    private PriceSuggestMapper priceSuggestMapper;

    /**
     * 批量补价签（换品后调用）
     *
     * @param changedChannels 商品发生变化的货道列表
     */
    public void sync(List<Channel> changedChannels) {
        if (changedChannels == null || changedChannels.isEmpty()) {
            return;
        }
        for (Channel channel : changedChannels) {
            if (channel == null) {
                continue;
            }
            syncOne(channel.getInnerCode(), channel.getSkuId());
        }
    }

    /**
     * 单个货道补价签
     *
     * @param innerCode 设备编号
     * @param skuIdRaw  商品id（类型不确定，统一走 Number 转换）
     */
    public void syncOne(String innerCode, Object skuIdRaw) {

        if (innerCode == null || innerCode.trim().isEmpty()) {
            return;
        }

        Long skuId = toLong(skuIdRaw);
        if (skuId == null || skuId <= 0) {
            // 货道被清空（sku_id 置 0 或 null），不需要价签
            return;
        }

        try {
            Integer discount = priceSuggestMapper.getPolicyDiscount(innerCode);
            int rate = (discount == null || discount <= 0) ? 100 : discount;
            priceSuggestMapper.insertIfAbsent(innerCode, skuId, rate);
        } catch (Exception e) {
            // 补价签失败不阻断换品：最坏结果该商品按原价卖，不会算错钱
            log.warn("补价签失败 innerCode={}, skuId={}", innerCode, skuId, e);
        }
    }

    /** 类型兜底：skuId 在不同实体里可能是 Long 也可能是 Integer */
    private Long toLong(Object o) {
        if (o == null) {
            return null;
        }
        if (o instanceof Number) {
            return ((Number) o).longValue();
        }
        try {
            return Long.valueOf(String.valueOf(o).trim());
        } catch (Exception e) {
            return null;
        }
    }
}
