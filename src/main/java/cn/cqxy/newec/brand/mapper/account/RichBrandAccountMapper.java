package cn.cqxy.newec.brand.mapper.account;

    
    


import cn.cqxy.newec.common.base.mvc.RichBaseMapper;
import org.apache.ibatis.annotations.Mapper;
import cn.cqxy.newec.brand.entity.account.RichBrandAccount;
import cn.cqxy.newec.brand.bo.account.RichBrandAccountQuery;
import cn.cqxy.newec.brand.vo.account.RichBrandAccountVo;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;


/**
 * 品宣账号矩阵表Mapper接口
 */
@Mapper
public interface RichBrandAccountMapper extends RichBaseMapper<RichBrandAccount,RichBrandAccountVo> {

/**
     * 自定义SQL分页查询 - 基于注解方式
     *
     * @param page 分页参数
     * @param query 查询条件
     * @return 分页结果
     */
    @Select("""
        <script>
        SELECT t.`id`,
               t.`platform_type` AS platformType,
               t.`avatar_url` AS avatarUrl,
               t.`avatar_image` AS avatarImage,
               t.`user_id` AS userId,
               t.`user_name` AS userName,
               t.`publish_status` AS publishStatus,
               t.`task_status` AS taskStatus,
               t.fans,
               t.account_type AS accountType,
               t.`created_time` AS createdTime,
               t.`updated_time` AS updatedTime,
               t.`created_id` AS createdId,
               t.`updated_id` AS updatedId
        FROM rich_brand_account t 
        <where> 
        
                                                                  <if test='query.id != null and query.id != "" '>
                                AND t.id = #{query.id} 
                            </if> 
                                                      <if test='query.platformType != null and query.platformType != "" '>
                                AND t.platform_type = #{query.platformType} 
                            </if> 
                                                      <if test='query.avatarUrl != null and query.avatarUrl != "" '>
                                AND t.avatar_url = #{query.avatarUrl} 
                            </if> 
                                                      <if test='query.userId != null and query.userId != "" '>
                                AND t.user_id = #{query.userId} 
                            </if> 
                                                      <if test='query.userName != null and query.userName != ""'>
                                AND t.user_name LIKE CONCAT('%', #{query.userName}, '%') 
                            </if> 
                                                      <if test='query.publishStatus != null and query.publishStatus != "" '>
                                AND t.publish_status = #{query.publishStatus} 
                            </if> 
                                                      <if test='query.taskStatus != null and query.taskStatus != "" '>
                                AND t.task_status = #{query.taskStatus} 
                            </if> 
                                                      <if test='query.cookie != null and query.cookie != "" '>
                                AND t.cookie = #{query.cookie} 
                            </if> 
                                                      <if test='query.createdTime != null and query.createdTime != "" '>
                                AND t.created_time = #{query.createdTime} 
                            </if> 
                                                      <if test='query.updatedTime != null and query.updatedTime != "" '>
                                AND t.updated_time = #{query.updatedTime} 
                            </if> 
                                                      <if test='query.createdId != null and query.createdId != "" '>
                                AND t.created_id = #{query.createdId} 
                            </if> 
                                                      <if test='query.updatedId != null and query.updatedId != "" '>
                                AND t.updated_id = #{query.updatedId} 
                            </if> 
        </where> 
        ORDER BY t.created_time DESC 
        </script>
        """)
    Page<RichBrandAccountVo> selectPageByQuery(Page<RichBrandAccountVo> page, @Param("query") RichBrandAccountQuery query,@Param("orderByClause") String orderByClause);

    /**
     * 统计数据
     */
    @Select("""
<script>
            SELECT 
    COUNT(CASE WHEN publish_status = '1' THEN 1 END) AS onLineCount,
    SUM(fans) AS fansTotal,
    SUM(CASE WHEN account_type = '1' THEN fans ELSE 0 END) AS firmTotal
            FROM rich_brand_account 
            <where> 
                   <if test='createdId != null '>
                        created_id = #{createdId} 
                   </if> 
            </where>  
</script>
""")
    HashMap<String,Object> statistics(@Param("createdId") Long createdId);


    @Select("""
<script>
   SELECT id,platform_type, cookie, updated_time
    FROM (
        SELECT id,
            platform_type,
            cookie,
             updated_time,
             ROW_NUMBER() OVER (PARTITION BY platform_type ORDER BY updated_time DESC) AS rn
         FROM rich_brand_account
         WHERE publish_status = '1'
     ) t
     WHERE rn = 1;
</script>
""")
    List< HashMap<String,Object>> getPlatformLastOnlineAccount();
    //统计每个平台能发布的账号数
    @Select("""
        <script>
        SELECT platform_type  platformType, count(*) accountCount  
        FROM `rich_brand_account`
     
          <where> 
               publish_status='1' 
                
                   <if test='createdId != null and createdId != "" '>
                       and created_id = #{createdId} 
                   </if> 
               <if test="platformTypes != null and platformTypes.size() > 0">
                           AND platform_type IN
                           <foreach collection="platformTypes" item="type" open="(" separator="," close=")">
                               #{type}
                           </foreach>
                       </if>
            </where>
         GROUP BY  platform_type
        </script>
        """)
    List<HashMap<String,Object>> getPlatformPublishAccountCount(@Param("createdId") Long createdId,@Param("platformTypes") List<String> platformTypes);

    @Select("""
        <script>
        SELECT t.* 
        FROM `rich_brand_account` t
        WHERE t.id in (select account_id from rich_brand_content_public_details where is_del='0' and  buss_id = #{publicDescBussId} and platform_type=#{platformType})
        </script>
        """)
    List<RichBrandAccount> getAccountByPublicDescBussId(@Param("publicDescBussId") Long publicDescBussId,@Param("platformType") String platformType);

    @Select(
            """
       SELECT 
    -- 1. 基础数据 (处理 NULL 为 0)
    COALESCE(t1.total_fans, 0) AS total_fans,
    COALESCE(t1.inc_fans, 0) AS inc_fans,
    COALESCE(t2.old_total_fans, 0) AS old_total_fans,
    COALESCE(t2.old_inc_fans, 0) AS old_inc_fans,

    -- 2. 增量较昨日的变化量 (绝对值)
    -- 公式：今日增量 - 昨日增量
    (COALESCE(t1.inc_fans, 0) - COALESCE(t2.old_inc_fans, 0)) AS fans_diff_inc,

    -- 3. 增量较昨日的增长百分比 (%)
    -- 公式：(今日增量 - 昨日增量) / 昨日增量 * 100
    CASE 
        -- 情况 A: 昨日增量为 0 (分母为 0，无法计算比例)
        WHEN COALESCE(t2.old_inc_fans, 0) = 0 THEN 0
        WHEN (COALESCE(t1.inc_fans, 0) - COALESCE(t2.old_inc_fans, 0)) <= 0 THEN 0
        -- 情况 B: 正常计算
        ELSE ROUND(
            (COALESCE(t1.inc_fans, 0) - COALESCE(t2.old_inc_fans, 0)) * 100.0 / t2.old_inc_fans, 
            2
        )
    END AS fans_growth_rate

FROM (
    -- 子查询 1: 获取实时数据
    SELECT 
        SUM(fans) AS total_fans, 
        SUM(fans_inc) AS inc_fans   
    FROM rich_brand_account 
    WHERE platform_type =#{platformType} 
      AND created_id = #{accountId}
) AS t1
CROSS JOIN (
    -- 子查询 2: 获取昨日快照数据
    SELECT 
        SUM(t.fans_count) AS old_total_fans, 
        SUM(t.fans_increment) AS old_inc_fans
    FROM rich_brand_account_expand_daily_snapshot t
    LEFT JOIN rich_brand_account r ON r.id = t.account_id
    WHERE t.snapshot_date = CURDATE() - 1 
      AND t.platform_type = #{platformType} 
      AND r.created_id = #{accountId}
) AS t2;
"""
    )
    HashMap<String, Object> dayGrowthRate(@Param("platformType") String platformType, @Param("accountId") Long accountId);


    @Select("""
    <script>
    SELECT 
        SUM(fans_count) AS total_fans,
        SUM(fans_inc) AS inc_fans
    FROM (
        SELECT 
            account_id,
            platform_type,
            fans_count,
            fans_inc,
            snapshot_date
        FROM (
            SELECT 
                account_id,
                platform_type,
                fans_count,
                fans_inc,
                snapshot_date,
                ROW_NUMBER() OVER (
                    PARTITION BY account_id, snapshot_date 
                    ORDER BY source_priority
                ) AS rn
            FROM (
                -- 主表：今日数据
                SELECT 
                    id AS account_id,
                    platform_type,
                    fans AS fans_count,
                    fans_inc,
                    CURDATE() AS snapshot_date,
                    1 AS source_priority
                FROM rich_brand_account
                
                UNION ALL   
                
                -- 快照表：历史数据
                SELECT 
                    account_id,
                    platform_type,
                    fans_count,
                    fans_increment AS fans_inc,
                    DATE(snapshot_date) AS snapshot_date,
                    2 AS source_priority
                FROM rich_brand_account_expand_daily_snapshot
            ) merged
        ) ranked
        WHERE rn = 1
    ) t  left join (select id,created_id from rich_brand_account) r on r.id= t.account_id
    <where>
        r.created_id = #{accountId}
        AND t.platform_type = #{platformType}
        <if test="snapshotDate != null">
            AND t.snapshot_date >= #{snapshotDate}
        </if>
    </where>
    </script>
    """)
    HashMap<String, Object> selectGrowthByDate(@Param("platformType") String platformType, @Param("accountId") Long accountId, @Param("snapshotDate") LocalDate snapshotDate);

}

