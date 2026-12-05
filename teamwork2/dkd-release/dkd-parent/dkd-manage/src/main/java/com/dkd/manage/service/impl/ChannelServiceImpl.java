package com.dkd.manage.service.impl;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

import com.dkd.common.utils.DateUtils;
import com.dkd.manage.domain.dto.ChannelConfigDto;
import com.dkd.manage.domain.dto.ChannelSkuDto;
import com.dkd.manage.domain.vo.ChannelVo;
import com.dkd.manage.service.ChannelPriceSyncer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.dkd.manage.mapper.ChannelMapper;
import com.dkd.manage.domain.Channel;
import com.dkd.manage.service.IChannelService;

/**
 * 售货机货道Service业务层处理
 * 
 * @author itpercy
 * @date 2026-06-09
 */
@Service
public class ChannelServiceImpl implements IChannelService 
{
    @Autowired
    private ChannelMapper channelMapper;

    private ChannelPriceSyncer channelPriceSyncer;


    /**
     * 查询售货机货道
     * 
     * @param id 售货机货道主键
     * @return 售货机货道
     */
    @Override
    public Channel selectChannelById(Long id)
    {
        return channelMapper.selectChannelById(id);
    }

    /**
     * 查询售货机货道列表
     * 
     * @param channel 售货机货道
     * @return 售货机货道
     */
    @Override
    public List<Channel> selectChannelList(Channel channel)
    {
        return channelMapper.selectChannelList(channel);
    }

    /**
     * 新增售货机货道
     * 
     * @param channel 售货机货道
     * @return 结果
     */
    @Override
    public int insertChannel(Channel channel)
    {
        channel.setCreateTime(DateUtils.getNowDate());
        return channelMapper.insertChannel(channel);
    }

    /**
     * 修改售货机货道
     * 
     * @param channel 售货机货道
     * @return 结果
     */
    @Override
    public int updateChannel(Channel channel)
    {
        channel.setUpdateTime(DateUtils.getNowDate());
        return channelMapper.updateChannel(channel);
    }

    /**
     * 批量删除售货机货道
     * 
     * @param ids 需要删除的售货机货道主键
     * @return 结果
     */
    @Override
    public int deleteChannelByIds(Long[] ids)
    {
        return channelMapper.deleteChannelByIds(ids);
    }

    /**
     * 删除售货机货道信息
     * 
     * @param id 售货机货道主键
     * @return 结果
     */
    @Override
    public int deleteChannelById(Long id)
    {
        return channelMapper.deleteChannelById(id);
    }

    /**
     * 批量新增售货机货道
     * @param channelList
     * @return 结果
     */
    @Override
    public int batchInsertChannel(List<Channel> channelList) {
        return channelMapper.batchInsertChannel(channelList);
    }

    @Override
    public int countChannelBySkuIds(Long[] skuIds) {
        return channelMapper.countChannelBySkuIds(skuIds);
    }

    @Override
    public List<ChannelVo> selectChannelVoListByInnerCode(String innerCode) {
        return channelMapper.selectChannelVoListByInnerCode(innerCode);
    }

    @Override
/**
 * 货道关联商品
 * @param channelConfigDto
 * @return 结果
 */
    public int setChannel(ChannelConfigDto channelConfigDto) {
        // 1. dto 转 po
        List<Channel> list = new ArrayList<>();
        List<Channel> resetList = new ArrayList<>();

        for (ChannelSkuDto c : channelConfigDto.getChannelList()) {
            // 根据售货机编号和货道编号查询货道
            Channel channel = channelMapper.getChannelInfo(c.getInnerCode(), c.getChannelCode());
            if (channel == null) {
                continue;
            }

            // 换品判断：转成字符串比，避开 skuId 是 Long 还是 Integer 的坑
            String oldSku = channel.getSkuId() == null ? "0" : String.valueOf(channel.getSkuId());
            String newSku = c.getSkuId() == null ? "0" : String.valueOf(c.getSkuId());

            // 货道更新skuId
            channel.setSkuId(c.getSkuId());
            // 货道更新时间
            channel.setUpdateTime(DateUtils.getNowDate());

            // 商品变了 → 库存属于上一个商品，待会儿清零
            if (!newSku.equals(oldSku)) {
                resetList.add(channel);
            }

            list.add(channel);
        }

        if (list.isEmpty()) {
            return 0;
        }

        // 2. 批量修改货道
        int rows = channelMapper.batchUpdateChannel(list);

        // 3. 换过商品的货道，库存强制归零
        for (Channel channel : resetList) {
            channelMapper.resetCapacity(channel.getInnerCode(), channel.getChannelCode());
        }
        channelPriceSyncer.sync(resetList);

        return rows;
    }

}
