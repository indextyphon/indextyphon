package com.dkd.manage.service.impl;

import com.dkd.common.constant.DkdContants;
import com.dkd.common.exception.ServiceException;
import com.dkd.common.utils.uuid.UUIDUtils;
import com.dkd.manage.agent.AgentOrchestrator;
import com.dkd.manage.domain.AiRecord;
import com.dkd.manage.domain.Channel;
import com.dkd.manage.domain.Emp;
import com.dkd.manage.domain.VendingMachine;
import com.dkd.manage.domain.dto.ReplenishAdoptDto;
import com.dkd.manage.domain.dto.ReplenishReqDto;
import com.dkd.manage.domain.dto.TaskDetailsDto;
import com.dkd.manage.domain.dto.TaskDto;
import com.dkd.manage.domain.vo.ChannelSalesVo;
import com.dkd.manage.domain.vo.ReplenishResultVo;
import com.dkd.manage.domain.vo.ReplenishSuggestVo;
import com.dkd.manage.mapper.AiRecordMapper;
import com.dkd.manage.mapper.ChannelMapper;
import com.dkd.manage.service.IEmpService;
import com.dkd.manage.service.IReplenishAgentService;
import com.dkd.manage.service.ITaskService;
import com.dkd.manage.service.IVendingMachineService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Service
public class ReplenishAgentServiceImpl implements IReplenishAgentService {

    private static final String AI_TYPE = "REPLENISH";

    @Autowired
    private IVendingMachineService vendingMachineService;

    @Autowired
    private ChannelMapper channelMapper;

    @Autowired
    private AiRecordMapper aiRecordMapper;

    @Autowired
    private AgentOrchestrator orchestrator;

    @Autowired
    private ITaskService taskService;

    @Autowired
    private IEmpService empService;

    // ==================================================================
    // 1. 生成建议
    // ==================================================================
    @Override
    public ReplenishResultVo suggest(ReplenishReqDto req) {
        String innerCode = req == null ? null : req.getInnerCode();
        if (innerCode == null || innerCode.trim().isEmpty()) {
            throw new ServiceException("设备编号不能为空");
        }

        // 货道 + 销量聚合
        List<ChannelSalesVo> rows = channelMapper.selectChannelSales(innerCode);
        if (rows == null || rows.isEmpty()) {
            throw new ServiceException("该设备暂无货道数据");
        }

        VendingMachine vm = vendingMachineService.selectVendingMachineByInnerCode(innerCode);
        String addr = (vm != null && vm.getAddr() != null) ? vm.getAddr() : "";

        // 规则定量 + 模型写理由，任何异常都不影响数量
        AgentOrchestrator.Outcome outcome = orchestrator.runReplenish(innerCode, addr, rows);

        // 落库留痕，失败不影响业务
        String recordId = UUIDUtils.getUUID();
        try {
            AiRecord record = new AiRecord();
            record.setRecordId(recordId);
            record.setAiType(AI_TYPE);
            record.setBizKey(innerCode);
            record.setModelName(outcome.getModelName());
            record.setPromptContext(outcome.getPromptContext());
            record.setAiResponse(outcome.getRaw());
            record.setIsValid(outcome.isValid() ? 1 : 0);
            record.setIsAdopted(0);
            record.setCostMs(outcome.getCostMs());
            record.setTokenInput(outcome.getTokenInput());
            record.setTokenOutput(outcome.getTokenOutput());
            record.setErrorMsg(outcome.getErrorMsg());
            aiRecordMapper.insert(record);
        } catch (Exception ignored) {
        }

        List<ReplenishSuggestVo> items = outcome.getItems() == null
                ? new ArrayList<>() : outcome.getItems();
        int total = 0;
        for (ReplenishSuggestVo i : items) {
            total += (i.getReplenishQty() == null ? 0 : i.getReplenishQty());
        }

        ReplenishResultVo vo = new ReplenishResultVo();
        vo.setAiRecordId(recordId);
        vo.setInnerCode(innerCode);
        vo.setDeviceAddr(addr);
        vo.setModelName(outcome.getModelName());
        vo.setCostMs(outcome.getCostMs());
        vo.setFromFallback(outcome.isEngineOnly());
        vo.setExplainApplied(outcome.getExplainApplied());
        vo.setInsight(outcome.getInsight());
        vo.setRisks(outcome.getRisks());
        vo.setTotalSuggest(total);
        vo.setItems(items);
        return vo;
    }

    // ==================================================================
    // 2. 采纳 → 生成补货工单（tb_task + tb_task_details）
    //    完全不碰库存：库存只在工单完成时回写
    // ==================================================================
    @Override
    @Transactional(rollbackFor = Exception.class)
    public int adopt(ReplenishAdoptDto dto) {
        if (dto == null || dto.getInnerCode() == null
                || dto.getItems() == null || dto.getItems().isEmpty()) {
            throw new ServiceException("采纳内容不能为空");
        }
        String innerCode = dto.getInnerCode();

        VendingMachine vm = vendingMachineService.selectVendingMachineByInnerCode(innerCode);
        if (vm == null) {
            throw new ServiceException("设备不存在：" + innerCode);
        }

        // 2.1 组装工单明细，服务端按剩余容量二次封顶（不信前端传的量）
        List<TaskDetailsDto> details = new ArrayList<>();
        for (ReplenishAdoptDto.Item item : dto.getItems()) {
            if (item == null || item.getChannelCode() == null || item.getQty() == null) {
                continue;
            }
            Channel db = channelMapper.getChannelInfo(innerCode, item.getChannelCode());
            if (db == null) {
                continue;
            }
            long max = db.getMaxCapacity() == null ? 0L : db.getMaxCapacity();
            long cur = db.getCurrentCapacity() == null ? 0L : db.getCurrentCapacity();
            int room = (int) Math.max(0L, max - cur);
            int plan = Math.min(Math.max(item.getQty(), 0), room);
            if (plan <= 0) {
                continue;
            }
            details.add(buildDetail(item.getChannelCode(), db.getSkuId(), plan));
        }
        if (details.isEmpty()) {
            throw new ServiceException("所有货道剩余容量均为 0，无需补货");
        }

        // 2.2 选执行人：优先同区域，工单最少的人
        Emp emp = pickExecutor(vm);
        if (emp == null) {
            throw new ServiceException("设备所在区域没有可派单的运维人员，请先在【员工管理】中给该区域配置人员");
        }

        // 2.3 组装并插入工单
        //     insertTaskDto 内部会做三件校验：设备状态是否允许补货、是否有未完成同类型工单、员工区域是否匹配
        TaskDto taskDto = new TaskDto();
        taskDto.setInnerCode(innerCode);
        taskDto.setProductTypeId(DkdContants.TASK_TYPE_SUPPLY);
        taskDto.setUserId(empId(emp));
        taskDto.setDetails(details);

        taskService.insertTaskDto(taskDto);

        // 2.4 标记 AI 记录已被采纳
        if (dto.getAiRecordId() != null && !dto.getAiRecordId().isEmpty()) {
            aiRecordMapper.markAdopted(dto.getAiRecordId());
        }
        return details.size();
    }

    /**
     * 组装一条工单明细
     *
     * 字段名已按你的 TaskDetailsDto 核对：expectCapacity 是 Long。
     * 如果你还有 skuName / realCapacity 之类字段想一起带上，在这里加 set 即可。
     */
    private TaskDetailsDto buildDetail(String channelCode, Long skuId, int planQty) {
        TaskDetailsDto d = new TaskDetailsDto();
        d.setChannelCode(channelCode);
        d.setSkuId(skuId);
        d.setExpectCapacity((long) planQty);
        return d;
    }

    /**
     * 简易派单：同区域里挑当前工单最少的人
     *
     * 这一步就是「智能派单 Agent」的雏形，现在只用区域 + 负载两个维度。
     * 下一阶段接技能、距离、班次时，只替换这个方法，adopt 不用改。
     */
    private Emp pickExecutor(VendingMachine vm) {
        if (vm == null || vm.getRegionId() == null) {
            return null;
        }
        Emp query = new Emp();
        query.setRegionId(vm.getRegionId());
        List<Emp> emps = empService.selectEmpList(query);
        if (emps == null || emps.isEmpty()) {
            return null;
        }

        Emp best = null;
        int bestLoad = Integer.MAX_VALUE;
        for (Emp e : emps) {
            // 有的实现不会按 regionId 过滤，这里再判一次，避免被 insertTaskDto 抛区域不一致
            if (e == null || !Objects.equals(e.getRegionId(), vm.getRegionId())) {
                continue;
            }
            int load = loadOf(empId(e));
            if (load < bestLoad) {
                bestLoad = load;
                best = e;
            }
        }
        return best;
    }

    /** 进行中的工单数，作为负载指标 */
    private int loadOf(Long userId) {
        if (userId == null) {
            return 0;
        }
        try {
            com.dkd.manage.domain.Task q = new com.dkd.manage.domain.Task();
            q.setUserId(userId);
            q.setTaskStatus(DkdContants.TASK_STATUS_PROGRESS);
            List<com.dkd.manage.domain.Task> list = taskService.selectTaskList(q);
            return list == null ? 0 : list.size();
        } catch (Exception e) {
            return 0;
        }
    }

    /** Emp 主键是 id（tb_emp），Task.user_id 存的就是它 */
    private Long empId(Emp e) {
        return e.getId();
    }
}
