package com.dkd.manage.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

@Mapper
public interface FaultScanMapper {

    /** 近 N 小时内出货失败 >= times 次的设备编号 */
    @Select("SELECT inner_code AS innerCode FROM tb_order "
            + "WHERE status = 3 AND trade_time >= DATE_SUB(NOW(), INTERVAL #{hours} HOUR) "
            + "GROUP BY inner_code HAVING COUNT(*) >= #{times}")
    List<String> findFaultDevices(@Param("hours") int hours, @Param("times") int times);

    /** 近 N 小时内同一货道失败 >= times 次的（设备 + 货道） */
    @Select("SELECT inner_code AS innerCode, channel_code AS channelCode FROM tb_order "
            + "WHERE status = 3 AND trade_time >= DATE_SUB(NOW(), INTERVAL #{hours} HOUR) "
            + "AND channel_code IS NOT NULL AND channel_code <> '' "
            + "GROUP BY inner_code, channel_code HAVING COUNT(*) >= #{times}")
    List<Map<String, Object>> findFaultChannels(@Param("hours") int hours, @Param("times") int times);

    /** 维修工单类型ID：按名称匹配，避免 type=1 取到「投放工单」 */
    @Select("SELECT type_id FROM tb_task_type WHERE type_name LIKE '%维修%' "
            + "ORDER BY type_id LIMIT 1")
    Long getRepairTypeId();


    /** 该设备是否已有未完成工单（3已完成 4已取消 之外都算未完成） */
    @Select("SELECT COUNT(*) FROM tb_task WHERE inner_code = #{innerCode} "
            + "AND (task_status IS NULL OR task_status NOT IN (3, 4))")
    int countOpenRepairTask(@Param("innerCode") String innerCode);


    /** 设备所属区域与地址 */
    @Select("SELECT region_id AS regionId, addr AS addr FROM tb_vending_machine "
            + "WHERE inner_code = #{innerCode} LIMIT 1")
    Map<String, Object> getVmInfo(@Param("innerCode") String innerCode);

    /** 插入维修工单（desc 是 MySQL 保留字，必须加反引号） */
    @Insert("INSERT INTO tb_task (task_code, task_status, create_type, inner_code, "
            + "region_id, addr, `desc`, product_type_id, create_time, update_time) "
            + "VALUES (#{taskCode}, 1, 0, #{innerCode}, #{regionId}, #{addr}, #{desc}, "
            + "#{productTypeId}, NOW(), NOW())")
    int insertTask(@Param("taskCode") String taskCode,
                   @Param("innerCode") String innerCode,
                   @Param("regionId") Long regionId,
                   @Param("addr") String addr,
                   @Param("desc") String desc,
                   @Param("productTypeId") Long productTypeId);
}
