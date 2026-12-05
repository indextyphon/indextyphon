package com.dkd.manage.service;

import com.dkd.manage.domain.dto.ReplenishAdoptDto;
import com.dkd.manage.domain.dto.ReplenishReqDto;
import com.dkd.manage.domain.vo.ReplenishResultVo;
import com.dkd.manage.domain.vo.ReplenishSuggestVo;

import java.util.List;

public interface IReplenishAgentService {

    /** 生成补货建议 */
    ReplenishResultVo suggest(ReplenishReqDto req);

    /** 采纳建议，返回实际采纳件数 */
    int adopt(ReplenishAdoptDto dto);
}