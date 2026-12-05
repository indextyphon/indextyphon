package com.dkd.manage.agent;

import com.dkd.manage.mapper.FaultScanMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 维修工单触发规则引擎 —— 只扫描、只提示，不写库。
 *
 * 规则1：1 小时内出货失败 >= 2 次        -> 判为整机故障，高优先级
 * 规则2：24 小时内出货失败 >= 3 次       -> 判为整机故障，高优先级
 * 规则3：同一货道 24 小时内失败 >= 2 次  -> 判为货道故障，中优先级
 *
 * 产出交给运维人员在后台确认后再手工提交工单。
 *
 * @author itpercy
 */
@Slf4j
@Component
public class VmFaultRuleEngine {

    private static final int R1_HOURS = 1,  R1_TIMES = 2;
    private static final int R2_HOURS = 24, R2_TIMES = 3;
    private static final int R3_HOURS = 24, R3_TIMES = 2;

    @Autowired
    private FaultScanMapper faultScanMapper;

    /**
     * 扫描近 24 小时出货失败订单，返回异常设备清单（不创建任何工单）
     */
    public Map<String, Object> scanFaults() {

        Long repairTypeId = faultScanMapper.getRepairTypeId();
        if (repairTypeId == null) {
            throw new RuntimeException("未配置维修工单类型：tb_task_type 中不存在 type=1 的记录");
        }

        // 设备编号 -> 命中的原因列表
        Map<String, List<String>> reasonMap = new LinkedHashMap<>();
        // 命中整机级规则的设备（优先级高）
        Set<String> highPriority = new HashSet<>();

        // 规则1：1 小时内失败 >= 2 次
        for (String code : faultScanMapper.findFaultDevices(R1_HOURS, R1_TIMES)) {
            if (code == null) continue;
            reasonMap.computeIfAbsent(code, k -> new ArrayList<>())
                    .add("1小时内出货失败 " + R1_TIMES + " 次以上");
            highPriority.add(code);
        }

        // 规则2：24 小时内失败 >= 3 次
        for (String code : faultScanMapper.findFaultDevices(R2_HOURS, R2_TIMES)) {
            if (code == null) continue;
            List<String> rs = reasonMap.computeIfAbsent(code, k -> new ArrayList<>());
            String r = R2_HOURS + "小时内出货失败 " + R2_TIMES + " 次以上";
            if (!rs.contains(r)) rs.add(r);
            highPriority.add(code);
        }

        // 规则3：同一货道 24 小时内失败 >= 2 次
        for (Map<String, Object> row : faultScanMapper.findFaultChannels(R3_HOURS, R3_TIMES)) {
            Object c = row.get("innerCode");
            if (c == null) continue;
            String code = String.valueOf(c);
            String r = row.get("channelCode") + " 号货道" + R3_HOURS + "小时内失败 " + R3_TIMES + " 次以上";
            List<String> rs = reasonMap.computeIfAbsent(code, k -> new ArrayList<>());
            if (!rs.contains(r)) rs.add(r);
        }

        // 组装清单
        List<Map<String, Object>> devices = new ArrayList<>();
        for (Map.Entry<String, List<String>> entry : reasonMap.entrySet()) {
            String innerCode = entry.getKey();
            Map<String, Object> vm = faultScanMapper.getVmInfo(innerCode);

            Map<String, Object> item = new LinkedHashMap<>();
            item.put("innerCode", innerCode);                              // 回填字段1
            item.put("productTypeId", repairTypeId);                       // 回填字段2
            item.put("reason", String.join("；", entry.getValue()));       // 给备注做预填建议
            item.put("priority", highPriority.contains(innerCode) ? "高" : "中");
            item.put("hasOpenTask",
                    faultScanMapper.countOpenRepairTask(innerCode) > 0);
            item.put("regionId", vm == null ? null : vm.get("regionId"));
            item.put("addr", vm == null ? null : vm.get("addr"));
            devices.add(item);
        }

        long pending = devices.stream()
                .filter(d -> !Boolean.TRUE.equals(d.get("hasOpenTask")))
                .count();

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("total", devices.size());
        result.put("pending", pending);
        result.put("devices", devices);
        result.put("message", devices.isEmpty()
                ? "近24小时未发现异常设备"
                : "发现异常设备 " + devices.size() + " 台，待处理 " + pending + " 台，请选择后手动填写工单");
        return result;
    }
}
