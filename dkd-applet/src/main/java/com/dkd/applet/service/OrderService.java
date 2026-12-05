package com.dkd.applet.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.dkd.applet.domain.Order;

public interface OrderService extends IService<Order> {

    /** 正常下单：扣库存 → 生成出货成功订单 */
    Order createOrder(String innerCode, Long skuId, Integer qty);

    /** 模拟出货失败：扣库存后立即回补 → 生成出货失败订单（库存净变化 0） */
    Order createFailedOrder(String innerCode, Long skuId, Integer qty);
}
