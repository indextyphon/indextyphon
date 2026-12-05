package com.dkd.manage.mapper;

import java.util.List;
import com.dkd.manage.domain.Channel;
import com.dkd.manage.domain.vo.ChannelSalesVo;
import com.dkd.manage.domain.vo.ChannelVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/**
 * 售货机货道Mapper接口
 * 
 * @author itpercy
 * @date 2026-06-09
 */
@Mapper
public interface ChannelMapper 
{
    /**
     * 查询售货机货道
     * 
     * @param id 售货机货道主键
     * @return 售货机货道
     */
    public Channel selectChannelById(Long id);

    /**
     * 查询售货机货道列表
     * 
     * @param channel 售货机货道
     * @return 售货机货道集合
     */
    public List<Channel> selectChannelList(Channel channel);

    /**
     * 新增售货机货道
     * 
     * @param channel 售货机货道
     * @return 结果
     */
    public int insertChannel(Channel channel);

    /**
     * 修改售货机货道
     * 
     * @param channel 售货机货道
     * @return 结果
     */
    public int updateChannel(Channel channel);

    /**
     * 删除售货机货道
     * 
     * @param id 售货机货道主键
     * @return 结果
     */
    public int deleteChannelById(Long id);

    /**
     * 批量删除售货机货道
     * 
     * @param ids 需要删除的数据主键集合
     * @return 结果
     */
    public int deleteChannelByIds(Long[] ids);

    /**
     * 批量新增售货机货道
     * @param channelList
     * @return 结果
     */
    public int batchInsertChannel(List<Channel> channelList);

    int countChannelBySkuIds(Long[] skuIds);

    /**
     * 根据售货机编号查询货道列表
     *
     * @param innerCode
     * @return ChannelVo集合
     */
    List<ChannelVo> selectChannelVoListByInnerCode(String innerCode);

    /**
     * 根据售货机编号和货道编号查询货道信息
     * @param innerCode
     * @param channelCode
     * @return 售货机货道
     */
    @Select("select * from tb_channel where inner_code =#{innerCode} and channel_code=#{channelCode}")
    Channel getChannelInfo(@Param("innerCode") String innerCode, @Param("channelCode") String channelCode);

    /**
     * 批量修改货道
     * @param list
     * @return 结果
     */
    int batchUpdateChannel(List<Channel> list);

    /** 货道 + 近30天销量聚合，供补货 Agent 使用 */
    @Select("SELECT c.id AS id, c.channel_code AS channelCode, c.sku_id AS skuId, " +
            "       s.sku_name AS skuName, c.max_capacity AS maxCapacity, " +
            "       c.current_capacity AS currentCapacity, c.last_supply_time AS lastSupplyTime, " +
            "       COALESCE(SUM(CASE WHEN o.trade_time >= DATE_SUB(NOW(), INTERVAL 7 DAY) " +
            "                         THEN 1 ELSE 0 END), 0) AS sales7, " +
            "       COALESCE(SUM(CASE WHEN o.trade_time >= DATE_SUB(NOW(), INTERVAL 15 DAY) " +
            "                         THEN 1 ELSE 0 END), 0) AS sales15, " +
            "       COALESCE(SUM(CASE WHEN o.trade_time >= DATE_SUB(NOW(), INTERVAL 30 DAY) " +
            "                         THEN 1 ELSE 0 END), 0) AS sales30 " +
            "FROM tb_channel c " +
            "LEFT JOIN tb_sku s ON s.sku_id = c.sku_id " +
            "LEFT JOIN tb_order o ON o.inner_code = c.inner_code " +
            "                    AND o.channel_code = c.channel_code " +
            "                    AND o.status = 2 " +
            "                    AND o.trade_time >= DATE_SUB(NOW(), INTERVAL 30 DAY) " +
            "WHERE c.inner_code = #{innerCode} " +
            "GROUP BY c.id, c.channel_code, c.sku_id, s.sku_name, " +
            "         c.max_capacity, c.current_capacity, c.last_supply_time " +
            "ORDER BY c.channel_code")
    List<ChannelSalesVo> selectChannelSales(@Param("innerCode") String innerCode);

    /** 采纳补货：库存增加并封顶 */
    @Update("update tb_channel " +
            "set current_capacity = LEAST(current_capacity + #{add}, max_capacity), " +
            "    last_supply_time = now(), update_time = now() " +
            "where inner_code = #{innerCode} and channel_code = #{channelCode}")
    int increaseCapacity(@Param("innerCode") String innerCode,
                         @Param("channelCode") String channelCode,
                         @Param("add") int add);



    @Update("update tb_channel set current_capacity = 0 where inner_code = #{innerCode} and channel_code = #{channelCode}")
    int resetCapacity(@Param("innerCode") String innerCode, @Param("channelCode") String channelCode);

}
