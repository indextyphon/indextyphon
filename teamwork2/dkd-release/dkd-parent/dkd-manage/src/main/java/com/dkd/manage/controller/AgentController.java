package com.dkd.manage.controller;

import com.dkd.common.core.controller.BaseController;
import com.dkd.common.core.domain.AjaxResult;
import com.dkd.manage.domain.dto.ReplenishAdoptDto;
import com.dkd.manage.domain.dto.ReplenishReqDto;
import com.dkd.manage.service.IReplenishAgentService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/manage/agent")
public class AgentController extends BaseController {

    @Autowired
    private IReplenishAgentService replenishAgentService;

    /** 生成补货建议 */
    @PreAuthorize("@ss.hasPermi('manage:channel:list')")
    @PostMapping("/replenish")
    public AjaxResult replenish(@RequestBody ReplenishReqDto req) {
        return success(replenishAgentService.suggest(req));
    }

    /** 采纳补货建议 */
    @PreAuthorize("@ss.hasPermi('manage:channel:edit')")
    @PostMapping("/replenish/adopt")
    public AjaxResult adopt(@RequestBody ReplenishAdoptDto dto) {
        int added = replenishAgentService.adopt(dto);
        return success(added);
    }
}