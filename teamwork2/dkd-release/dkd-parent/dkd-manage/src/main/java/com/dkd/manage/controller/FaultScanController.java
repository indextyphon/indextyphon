package com.dkd.manage.controller;

import com.dkd.common.core.domain.AjaxResult;
import com.dkd.manage.agent.VmFaultRuleEngine;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 维修工单自动生成 —— 手动触发入口
 *
 * @author itpercy
 */
@RestController
@RequestMapping("/manage/task/fault")
public class FaultScanController {

    @Autowired
    private VmFaultRuleEngine faultRuleEngine;

    /**
     * 扫描异常订单，自动生成维修工单
     *
     * 返回结构：{ code:200, msg:"扫描完成：...", data:{ faultDevices, created, skipped, devices, reasons } }
     */
    @PostMapping("/scan")
    public AjaxResult scan() {
        Map<String, Object> result = faultRuleEngine.scanFaults();

        // 关键：Map.get() 返回 Object，必须转成 String 才能匹配 success(String, Object)
        String msg = String.valueOf(result.get("message"));

        return AjaxResult.success(msg, result);
    }
}
