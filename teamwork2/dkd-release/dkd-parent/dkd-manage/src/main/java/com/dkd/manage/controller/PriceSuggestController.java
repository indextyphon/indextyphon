package com.dkd.manage.controller;

import com.dkd.common.core.domain.AjaxResult;
import com.dkd.manage.agent.PriceRuleEngine;
import com.dkd.manage.domain.vo.PriceSuggestVo;
import com.dkd.manage.mapper.PriceSuggestMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 智能定价 —— 分析建议 + 建议落地
 *
 * 分析不写库，只有"采纳"才写 tb_vm_sku_price。
 *
 * @author itpercy
 */
@RestController
@RequestMapping("/manage/price")
public class PriceSuggestController {

    @Autowired
    private PriceSuggestMapper priceSuggestMapper;

    /**
     * 分析：返回每个货道的定价建议（只读，不写库）
     *
     * body: { "innerCode": "A1000001" }   // 不传则分析全部设备
     */
    @PostMapping("/scan")
    public AjaxResult scan(@RequestBody(required = false) Map<String, Object> body) {

        String innerCode = body == null ? null : toStr(body.get("innerCode"));

        List<PriceSuggestVo> rows = priceSuggestMapper.listCandidates(innerCode);
        List<PriceSuggestVo> list = PriceRuleEngine.decideAll(rows);

        long needChange = 0L;
        for (PriceSuggestVo v : list) {
            if (Boolean.TRUE.equals(v.getNeedChange())) {
                needChange++;
            }
        }

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("total", list.size());
        data.put("needChange", needChange);
        data.put("list", list);

        String msg = "分析完成：共 " + list.size() + " 个货道，其中 "
                + needChange + " 个建议调价";
        return AjaxResult.success(msg, data);
    }

    /**
     * 采纳单条建议：写入价签，立即生效
     *
     * body: { "innerCode":"A1000001", "skuId":12, "priceRate":120 }
     */
    @PostMapping("/apply")
    public AjaxResult apply(@RequestBody Map<String, Object> body) {

        String innerCode = toStr(body.get("innerCode"));
        Long skuId = toLong(body.get("skuId"));
        Integer rate = toInt(body.get("priceRate"));

        String check = validate(innerCode, skuId, rate);
        if (check != null) {
            return AjaxResult.error(check);
        }

        priceSuggestMapper.upsertRate(innerCode, skuId, rate);
        return AjaxResult.success("已生效：设备 " + innerCode + " 商品 " + skuId
                + " 价格系数改为 " + rate + "%");
    }

    /**
     * 批量采纳
     *
     * body: { "items":[ {"innerCode":"A1000001","skuId":12,"priceRate":120}, ... ] }
     */
    @SuppressWarnings("unchecked")
    @PostMapping("/applyBatch")
    public AjaxResult applyBatch(@RequestBody Map<String, Object> body) {

        Object raw = body.get("items");
        if (!(raw instanceof List)) {
            return AjaxResult.error("items 必须是数组");
        }

        List<Map<String, Object>> items = (List<Map<String, Object>>) raw;
        if (items.isEmpty()) {
            return AjaxResult.error("没有可采纳的建议");
        }

        int ok = 0;
        int skip = 0;
        for (Map<String, Object> item : items) {
            String innerCode = toStr(item.get("innerCode"));
            Long skuId = toLong(item.get("skuId"));
            Integer rate = toInt(item.get("priceRate"));

            if (validate(innerCode, skuId, rate) != null) {
                skip++;
                continue;
            }
            try {
                priceSuggestMapper.upsertRate(innerCode, skuId, rate);
                ok++;
            } catch (Exception e) {
                skip++;
            }
        }

        return AjaxResult.success("已生效 " + ok + " 条，跳过 " + skip + " 条",
                buildCount(ok, skip));
    }

    /**
     * 把策略模板重新下发到价签
     *
     * 用途：策略页改完折扣后，价格不会自动变，必须点一次这个接口。
     * 注意：全量覆盖，会冲掉该设备已有的单品调价。
     *
     * body: { "policyId": 1 }
     */
    @PostMapping("/applyPolicy")
    public AjaxResult applyPolicy(@RequestBody Map<String, Object> body) {

        Long policyId = toLong(body.get("policyId"));
        if (policyId == null) {
            return AjaxResult.error("策略id不能为空");
        }

        int rows = priceSuggestMapper.applyPolicy(policyId);
        return AjaxResult.success("已按策略重新下发，影响 " + rows
                + " 个货道（该设备原有的单品调价已被覆盖）");
    }

    private Map<String, Object> buildCount(int ok, int skip) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("applied", ok);
        m.put("skipped", skip);
        return m;
    }

    /** 参数校验，通过返回 null */
    private String validate(String innerCode, Long skuId, Integer rate) {
        if (innerCode == null || innerCode.trim().isEmpty()) {
            return "设备编号不能为空";
        }
        if (skuId == null) {
            return "商品id不能为空";
        }
        if (rate == null) {
            return "价格系数不能为空";
        }
        if (rate < 70 || rate > 150) {
            return "价格系数必须在 70~150 之间（70=7折，150=溢价50%）";
        }
        return null;
    }

    private String toStr(Object o) {
        if (o == null) {
            return null;
        }
        String s = String.valueOf(o).trim();
        return s.isEmpty() ? null : s;
    }

    private Long toLong(Object o) {
        if (o == null) {
            return null;
        }
        if (o instanceof Number) {
            return ((Number) o).longValue();
        }
        try {
            return Long.valueOf(String.valueOf(o).trim());
        } catch (Exception e) {
            return null;
        }
    }

    private Integer toInt(Object o) {
        if (o == null) {
            return null;
        }
        if (o instanceof Number) {
            return ((Number) o).intValue();
        }
        try {
            return Integer.valueOf(String.valueOf(o).trim());
        } catch (Exception e) {
            return null;
        }
    }
}
