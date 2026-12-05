package com.dkd.applet.controller;

import cn.elegent.pay.dto.PayResponse;
import com.dkd.applet.domain.Order;
import com.dkd.applet.domain.dto.CreateOrderDto;
import com.dkd.applet.domain.dto.PayDto;
import com.dkd.applet.service.OrderService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/order")
@Slf4j
public class OrderController {

    @Autowired
    private OrderService orderService;

    /** 正常下单：扣库存 + 出货成功订单 */
    @PostMapping("/create")
    public Order create(@RequestBody CreateOrderDto dto) {
        return orderService.createOrder(dto.getInnerCode(), dto.getSkuId(), dto.getQty());
    }

    /** 模拟出货失败：扣库存后回补，生成 status=3 的订单 */
    @PostMapping("/mock-fail")
    public Order mockFail(@RequestBody CreateOrderDto dto) {
        return orderService.createFailedOrder(dto.getInnerCode(), dto.getSkuId(), dto.getQty());
    }

    // 支付（原逻辑保留，暂未实现）
    @PostMapping("/requestPay/{tradeType}/{platform}")
    public PayResponse requestPay(@RequestBody PayDto payDto,
                                  @PathVariable("tradeType") String tradeType,
                                  @PathVariable("platform") String platform) {
        return null;
    }
}
