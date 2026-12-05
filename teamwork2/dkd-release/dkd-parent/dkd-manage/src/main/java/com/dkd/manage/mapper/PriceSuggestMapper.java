package com.dkd.manage.mapper;

import com.dkd.manage.domain.vo.PriceSuggestVo;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 智能定价数据访问（parent 侧）
 *
 * 价签表 tb_vm_sku_price 以 (inner_code, sku_id) 为唯一键。
 * 这里既负责「分析候选集」，也负责「价签写入」，因为两者的 SQL 都围绕同一张表。
 *
 * @author itpercy
 */
@Mapper
public interface PriceSuggestMapper {

    /**
     * 候选集：所有已上架商品 + 容量 + 库存 + 当前价签 + 近7天销量/失败数
     *
     * 为什么要带 fail7：
     *   一台设备如果 7 天内出货失败 5 次，销量低根本不是价格问题，是机器坏了。
     *   不带这个字段，会把「故障导致的卖不动」误判成「该降价」。
     *
     * @param innerCode 为 null 时查全部设备
     */
    @Select("<script>"
            + "SELECT c.inner_code       AS innerCode, "
            + "       c.channel_code     AS channelCode, "
            + "       c.sku_id           AS skuId, "
            + "       s.sku_name         AS skuName, "
            + "       s.class_id         AS classId, "
            + "       s.price            AS basePrice, "
            + "       c.max_capacity     AS maxCapacity, "
            + "       c.current_capacity AS currentCapacity, "
            + "       IFNULL(q.price_rate, 100) AS currentRate, "
            + "       IFNULL(p.discount, 100)   AS policyRate, "
            + "       IFNULL(o.sales7, 0) AS sales7, "
            + "       IFNULL(o.fail7, 0)  AS fail7 "
            + "FROM tb_channel c "
            + "JOIN tb_sku s ON s.sku_id = c.sku_id "
            + "LEFT JOIN tb_vending_machine v ON v.inner_code = c.inner_code "
            + "LEFT JOIN tb_policy p ON p.policy_id = v.policy_id "
            + "LEFT JOIN tb_vm_sku_price q "
            + "       ON q.inner_code = c.inner_code AND q.sku_id = c.sku_id "
            + "LEFT JOIN ( "
            + "    SELECT inner_code, sku_id, "
            + "           SUM(CASE WHEN status = 2 THEN 1 ELSE 0 END) AS sales7, "
            + "           SUM(CASE WHEN status = 3 THEN 1 ELSE 0 END) AS fail7 "
            + "    FROM tb_order "
            + "    WHERE trade_time &gt;= DATE_SUB(NOW(), INTERVAL 7 DAY) "
            + "    GROUP BY inner_code, sku_id "
            + ") o ON o.inner_code = c.inner_code AND o.sku_id = c.sku_id "
            + "WHERE c.sku_id IS NOT NULL AND c.sku_id &gt; 0 AND c.max_capacity &gt; 0 "
            + "<if test=\"innerCode != null and innerCode != ''\"> "
            + "  AND c.inner_code = #{innerCode} "
            + "</if> "
            + "ORDER BY c.inner_code, c.channel_code"
            + "</script>")
    List<PriceSuggestVo> listCandidates(@Param("innerCode") String innerCode);

    /**
     * 写价签：存在则更新，不存在则插入（靠 uk_vm_sku 唯一索引保证幂等）
     */
    @Insert("INSERT INTO tb_vm_sku_price (inner_code, sku_id, price_rate, create_time, update_time) "
            + "VALUES (#{innerCode}, #{skuId}, #{priceRate}, NOW(), NOW()) "
            + "ON DUPLICATE KEY UPDATE price_rate = #{priceRate}, update_time = NOW()")
    int upsertRate(@Param("innerCode") String innerCode,
                   @Param("skuId") Long skuId,
                   @Param("priceRate") Integer priceRate);

    /**
     * 取该设备当前绑的策略折扣，作为「货道换品时」的默认价格系数。
     *
     * 换商品时新商品没有价签，价格系数取这台机器的整机折扣，
     * 保证"换上去的商品价格行为和改造前一致"，不会突然按原价卖。
     *
     * 查不到（没绑策略）返回 null，调用方按 100 处理。
     */
    @Select("SELECT p.discount FROM tb_vending_machine v "
            + "JOIN tb_policy p ON p.policy_id = v.policy_id "
            + "WHERE v.inner_code = #{innerCode} LIMIT 1")
    Integer getPolicyDiscount(@Param("innerCode") String innerCode);

    /**
     * 补价签（只在不存在时插入）。
     *
     * 用于「货道换品」：新上的商品还没有价签，按该设备的整机折扣补一条。
     * 用 INSERT IGNORE 而不是覆盖写，是为了避免把 AI 已经调过的价格冲掉。
     */
    @Insert("INSERT IGNORE INTO tb_vm_sku_price "
            + "(inner_code, sku_id, price_rate, create_time, update_time) "
            + "VALUES (#{innerCode}, #{skuId}, #{priceRate}, NOW(), NOW())")
    int insertIfAbsent(@Param("innerCode") String innerCode,
                       @Param("skuId") Long skuId,
                       @Param("priceRate") Integer priceRate);

    /**
     * 把某条策略的折扣，批量下发到绑了该策略的所有设备的所有货道。
     *
     * 用途：策略页改了折扣后，价格不会自动变（运行时只认价签），
     *      必须调这个接口重新下发一次，"整机 8 折"才真正生效。
     *
     * 注意：这是全量覆盖，会把这些设备的单品调价一起冲掉。
     * 返回值是 MySQL 的影响行数（新增算 1、修改算 2），不能当"货道数"精确使用。
     */
    @Insert("INSERT INTO tb_vm_sku_price (inner_code, sku_id, price_rate, create_time, update_time) "
            + "SELECT c.inner_code, c.sku_id, p.discount, NOW(), NOW() "
            + "FROM tb_channel c "
            + "JOIN tb_vending_machine v ON v.inner_code = c.inner_code "
            + "JOIN tb_policy            p ON p.policy_id  = v.policy_id "
            + "WHERE v.policy_id = #{policyId} "
            + "  AND c.sku_id IS NOT NULL AND c.sku_id > 0 AND p.discount IS NOT NULL "
            + "ON DUPLICATE KEY UPDATE price_rate = VALUES(price_rate), update_time = NOW()")
    int applyPolicy(@Param("policyId") Long policyId);
}
