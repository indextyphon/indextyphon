package com.dkd.manage.service.impl;

import java.time.Duration;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.dkd.common.constant.DkdContants;
import com.dkd.common.exception.ServiceException;
import com.dkd.common.utils.DateUtils;
import com.dkd.manage.domain.Emp;
import com.dkd.manage.domain.TaskDetails;
import com.dkd.manage.domain.VendingMachine;
import com.dkd.manage.domain.dto.TaskDetailsDto;
import com.dkd.manage.domain.dto.TaskDto;
import com.dkd.manage.domain.vo.TaskVo;
import com.dkd.manage.service.IEmpService;
import com.dkd.manage.service.ITaskDetailsService;
import com.dkd.manage.service.IVendingMachineService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import com.dkd.manage.mapper.TaskMapper;
import com.dkd.manage.domain.Task;
import com.dkd.manage.service.ITaskService;
import org.springframework.transaction.annotation.Transactional;

/**
 * 工单Service业务层处理
 * 
 * @author itpercy
 * @date 2026-07-06
 */
@Service
@Transactional
public class TaskServiceImpl implements ITaskService 
{
    @Autowired
    private TaskMapper taskMapper;

    @Autowired
    private IVendingMachineService vendingMachineService;

    @Autowired
    private IEmpService empService;

    @Autowired
    private RedisTemplate redisTemplate;

    @Autowired
    private ITaskDetailsService taskDetailsService;
    /**
     * 查询工单
     * 
     * @param taskId 工单主键
     * @return 工单
     */
    @Override
    public Task selectTaskByTaskId(Long taskId)
    {
        return taskMapper.selectTaskByTaskId(taskId);
    }

    /**
     * 查询工单列表
     * 
     * @param task 工单
     * @return 工单
     */
    @Override
    public List<Task> selectTaskList(Task task)
    {
        return taskMapper.selectTaskList(task);
    }

    /**
     * 新增工单
     * 
     * @param task 工单
     * @return 结果
     */
    @Override
    public int insertTask(Task task)
    {
        task.setCreateTime(DateUtils.getNowDate());
        return taskMapper.insertTask(task);
    }

    /**
     * 修改工单
     * 
     * @param task 工单
     * @return 结果
     */
    @Override
    public int updateTask(Task task)
    {
        task.setUpdateTime(DateUtils.getNowDate());
        return taskMapper.updateTask(task);
    }

    /**
     * 批量删除工单
     * 
     * @param taskIds 需要删除的工单主键
     * @return 结果
     */
    @Override
    public int deleteTaskByTaskIds(Long[] taskIds)
    {
        return taskMapper.deleteTaskByTaskIds(taskIds);
    }

    /**
     * 删除工单信息
     * 
     * @param taskId 工单主键
     * @return 结果
     */
    @Override
    public int deleteTaskByTaskId(Long taskId)
    {
        return taskMapper.deleteTaskByTaskId(taskId);
    }

    @Override
    public List<TaskVo> selectTaskVoList(Task task) {
        return taskMapper.selectTaskVoList(task);
    }

    @Override
    public int insertTaskDto(TaskDto taskDto) {
        //1. 查询售货机是否存在
        VendingMachine vm=vendingMachineService.selectVendingMachineByInnerCode(taskDto.getInnerCode());
        if(vm==null) {
            throw new ServiceException("设备不存在");
        }

        //2. 校验售货机状态与工单类型是否相符
        checkCreateTask(vm.getVmStatus(),taskDto.getProductTypeId());

        //3. 检查设备是否有未完成的同类型工单
        hasTask(taskDto);

        //4. 查询并校验员工是否存在
        Emp emp=empService.selectEmpById(taskDto.getUserId());
        if (emp==null){
            throw new ServiceException("员工不存在");
        }

        //5. 校验员工区域是否匹配
        if(!emp.getRegionId().equals(vm.getRegionId())){
            throw new ServiceException("员工区域与设备区域不一致，无法处理此工单");
        }

        //6. 将dto转为po并补充属性，保存工单
        Task task = BeanUtil.copyProperties(taskDto, Task.class);// 属性复制
        task.setTaskStatus(DkdContants.TASK_STATUS_CREATE);// 创建工单
        task.setUserName(emp.getUserName());// 执行人名称
        task.setRegionId(vm.getRegionId());// 所属区域id
        task.setAddr(vm.getAddr());// 地址
        task.setCreateTime(DateUtils.getNowDate());// 创建时间
        task.setTaskCode(generateTaskCode());// 工单编号
        int taskResult = taskMapper.insertTask(task);


        System.out.println("插入后 taskId: " + task.getTaskId());

        //7. 判断是否为补货工单
        if(taskDto.getProductTypeId().equals(DkdContants.TASK_TYPE_SUPPLY)){
            // 8.保存工单详情
            List<TaskDetailsDto> details=taskDto.getDetails();
            if(CollUtil.isEmpty(details)){
                throw new ServiceException("补货工单详情不能为空");
            }
            List<TaskDetails> taskDetailsList=details.stream().map(dto->{
                TaskDetails taskDetails=BeanUtil.copyProperties(dto,TaskDetails.class);
                taskDetails.setTaskId(task.getTaskId());
                return taskDetails;
                    }).collect(Collectors.toList());
            taskDetailsService.batchInsertTaskDetails(taskDetailsList);
        }
        return taskResult;
    }

    @Override
    public int cancelTask(Task task) {
        Task taskDb=taskMapper.selectTaskByTaskId(task.getTaskId());
        if(taskDb.getTaskStatus().equals(DkdContants.TASK_STATUS_FINISH)){
            throw new ServiceException("该工单已完成了，不能取消");
        }
        if(taskDb.getTaskStatus().equals(DkdContants.TASK_STATUS_CANCEL)){
            throw new ServiceException("该工单已取消了，不能再次取消");
        }
        task.setTaskStatus(DkdContants.TASK_STATUS_CANCEL);
        task.setUpdateTime(DateUtils.getNowDate());
        return taskMapper.updateTask(task);
    }

    public String generateTaskCode() {
        // 获取当前日期并格式化为"yyyyMMdd"
        String dateStr = DateUtils.getDate().replaceAll("-", "");
        // 根据日期生成redis的键
        String key = "dkd.task.code." + dateStr;
        // 判断key是否存在
        if (!redisTemplate.hasKey(key)) {
            // 如果key不存在，设置初始值为1，并指定过期时间为1天
            redisTemplate.opsForValue().set(key, 1, Duration.ofDays(1));
            // 返回工单编号（日期+0001）
            return dateStr + "0001";
        }
        // 如果key存在，计数器+1（0002），确保字符串长度为4位
        return dateStr+ StrUtil.padPre(redisTemplate.opsForValue().increment(key).toString(),4,'0');
    }


    private void hasTask(TaskDto taskDto) {
        Task taskParam=new Task();
        taskParam.setInnerCode(taskDto.getInnerCode());
        taskParam.setTaskStatus(DkdContants.TASK_STATUS_PROGRESS);
        taskParam.setProductTypeId(taskDto.getProductTypeId());
        List<Task> taskList=taskMapper.selectTaskList(taskParam);
        if(taskList!=null&&taskList.size()>0){
            throw new ServiceException("该设备已有未完成的工单，不能重复创建");
        }
    }

    private void checkCreateTask(Long vmStatus,Long productTypeId){
        if(productTypeId== DkdContants.TASK_TYPE_DEPLOY&&vmStatus==DkdContants.VM_STATUS_RUNNING){
            throw new ServiceException("该设备在运行中，无法投放");
        }
        if(productTypeId==DkdContants.TASK_TYPE_REPAIR&&vmStatus==DkdContants.VM_STATUS_NODEPLOY){
            throw new ServiceException("该设备不在运行中，无法维修");
        }
        if(productTypeId==DkdContants.TASK_TYPE_REVOKE&&vmStatus==DkdContants.VM_STATUS_NODEPLOY){
            throw new ServiceException("该设备不在运行中，无法撤机");
        }
        if(productTypeId==DkdContants.TASK_TYPE_SUPPLY&&vmStatus==DkdContants.VM_STATUS_NODEPLOY){
            throw new ServiceException("该设备不在运行中，无法补货");
        }
    }

}
