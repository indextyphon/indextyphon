package com.dkd.applet.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.dkd.applet.common.constant.VmSystemConstant;
import com.dkd.applet.common.exception.LogicException;
import com.dkd.applet.domain.Order;
import com.dkd.applet.domain.Sku;
import com.dkd.applet.domain.VendingMachine;
import com.dkd.applet.mapper.ChannelMapper;
import com.dkd.applet.mapper.OrderMapper;
import com.dkd.applet.mapper.VmSkuPriceMapper;
import com.dkd.applet.service.OrderService;
import com.dkd.applet.service.SkuService;
import com.dkd.applet.service.VendingMachineService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Date;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 下单 / 扣库存 / 写订单
 *
 * 【本次修复】算价来源统一为「价签表 + 商品标准价」。
 *
 * 原来这里是自己现算的：拿 vm.policyId → policy.discount → 原价 × discount / 100。
 * 但商品列表页 findSkuByInnerCode 已经改成查 tb_vm_sku_price 了，
 * 于是同一个商品出现两个价：页面显示 2.16（价签 108%），下单扣 1.60（策略 80%）。
 *
 * 现在两处都用同一套：原价 × price_rate / 100。
 * 后端仍然绝不采信前端传来的金额，价格只在服务端算一次。
 *
 * @author itpercy
 */
@Slf4j
@Service
public class OrderServiceImpl extends ServiceImpl<OrderMapper, Order> implements OrderService {

    private static final int MAX_QTY = 99;

    /** 默认价格系数：100 = 原价 */
    private static final int DEFAULT_RATE = 100;

    @Autowired
    private ChannelMapper channelMapper;

    @Autowired
    private SkuService skuService;

    @Autowired
    private VendingMachineService vendingMachineService;

    /** 价签读取，和 SkuServiceImpl.findSkuByInnerCode 用的是同一个 Mapper */
    @Autowired
    private VmSkuPriceMapper vmSkuPriceMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Order createOrder(String innerCode, Long skuId, Integer qty) {
        return doCreate(innerCode, skuId, qty, false);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Order createFailedOrder(String innerCode, Long skuId, Integer qty) {
        return doCreate(innerCode, skuId, qty, true);
    }

    /**
     * @param fail true=模拟出货失败
     */
    private Order doCreate(String innerCode, Long skuId, Integer qty, boolean fail) {

        if (innerCode == null || innerCode.trim().isEmpty()) {
            throw new LogicException("设备编号不能为空");
        }
        if (skuId == null) {
            throw new LogicException("商品不能为空");
        }
        if (qty == null || qty <= 0) {
            qty = 1;
        }
        if (qty > MAX_QTY) {
            throw new LogicException("单次购买数量不能超过 " + MAX_QTY);
        }

        String code = innerCode.trim();

        // 1. 设备校验
        VendingMachine vm = vendingMachineService.getVendingMachineByInnerCode(code);
        if (vm == null) {
            throw new LogicException("设备不存在：" + code);
        }
        Long vmStatus = vm.getVmStatus();
        if (vmStatus == null || vmStatus.intValue() != VmSystemConstant.VM_STATUS_RUNNING) {
            throw new LogicException("设备当前不是运营状态，无法下单");
        }

        // 2. 商品校验
        Sku sku = skuService.getById(skuId);
        if (sku == null) {
            throw new LogicException("商品不存在：" + skuId);
        }

        // 3. 服务端算价：和商品列表页完全同一套来源（价签表）
        //    绝不采信前端传来的金额，防止改包
        int unitPrice = sku.getPrice() == null ? 0 : sku.getPrice();
        Integer rateObj = vmSkuPriceMapper.selectRate(code, skuId);
        int rate = (rateObj == null || rateObj <= 0) ? DEFAULT_RATE : rateObj;

        // 用 long 中间计算，避免 int 溢出（价格单位是分）
        int realPrice = (int) ((long) unitPrice * rate / DEFAULT_RATE);
        int amount = realPrice * qty;      // 实付总额
        int price = unitPrice * qty;       // 原价总额

        // 4. 库存预校验
        int total = channelMapper.totalStock(code, skuId);
        if (total < qty) {
            throw new LogicException("该设备商品库存不足，当前仅剩 " + total + " 件");
        }

        // 5. 挑一个够扣的货道（一次出货只能同一货道，弹簧机/履带机都是这样）
        String channelCode = channelMapper.pickChannel(code, skuId, qty);
        if (channelCode == null) {
            throw new LogicException("库存不足，无法出货");
        }

        // 6. 原子扣减，影响行数为 0 说明被别人抢走了
        if (channelMapper.deduct(code, channelCode, qty) == 0) {
            throw new LogicException("库存不足，请重试");
        }

        // 7. 出货失败：货还在货道里，立即回补，库存净变化为 0
        if (fail) {
            int back = channelMapper.refill(code, channelCode, qty);
            if (back == 0) {
                log.warn("库存回补失败 innerCode={} channel={} qty={}", code, channelCode, qty);
            }
        }

        // 8. 写订单
        Order order = new Order();
        order.setOrderNo(genOrderNo());
        order.setTradeTime(new Date());
        order.setInnerCode(code);
        order.setChannelCode(channelCode);
        order.setSkuId(skuId);
        order.setSkuName(sku.getSkuName());
        order.setClassId(sku.getClassId());
        order.setStatus(fail
                ? VmSystemConstant.ORDER_STATUS_VENDOUT_FAIL        // 3 出货失败
                : VmSystemConstant.ORDER_STATUS_VENDOUT_SUCCESS);   // 2 出货成功
        order.setAmount(amount);
        order.setPrice(price);
        order.setBill(0);
        order.setPayType("alipay");
        order.setPayStatus(VmSystemConstant.PAY_STATUS_PAYED);
        order.setDataSource(1);
        order.setNodeId(vm.getNodeId());
        order.setAddr(vm.getAddr());
        order.setRegionId(vm.getRegionId());
        order.setOwnerId(vm.getPartnerId() == null ? null : vm.getPartnerId().intValue());
        order.setBusinessId(vm.getBusiness_type() == null ? null : vm.getBusiness_type().intValue());

        baseMapper.insert(order);

        log.info("{} orderNo={} 设备={} 货道={} sku={} qty={} 原价={} 系数={}% 实付={}分",
                fail ? "模拟出货失败" : "下单成功",
                order.getOrderNo(), code, channelCode, skuId, qty, price, rate, amount);
        return order;
    }

    private String genOrderNo() {
        return System.currentTimeMillis() + String.format("%04d", ThreadLocalRandom.current().nextInt(10000));
    }
}
