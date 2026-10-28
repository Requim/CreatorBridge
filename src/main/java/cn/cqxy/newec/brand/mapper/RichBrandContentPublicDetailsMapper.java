package cn.cqxy.newec.brand.mapper;

    
    


import cn.cqxy.newec.brand.entity.RichBrandContentDailySnapshot;
import cn.cqxy.newec.common.base.mvc.RichBaseMapper;
import org.apache.ibatis.annotations.Mapper;
import cn.cqxy.newec.brand.entity.RichBrandContentPublicDetails;
import cn.cqxy.newec.brand.bo.RichBrandContentPublicDetailsQuery;
import cn.cqxy.newec.brand.vo.RichBrandContentPublicDetailsVo;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Update;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;


/**
 * Mapper接口
 */
@Mapper
public interface RichBrandContentPublicDetailsMapper extends RichBaseMapper<RichBrandContentPublicDetails,RichBrandContentPublicDetailsVo> {

/**
     * 自定义SQL分页查询 - 基于注解方式
     *
     * @param page 分页参数
     * @param query 查询条件
     * @return 分页结果
     */
    @Select("""
        <script>
      				SELECT * FROM (
            SELECT 
                t.`id`, t.`submit_res`, t.`platform_type`, t.`remark`, t.`buss_id`, t.`topic`, 
                t.`created_time`, t.`created_id`, t.`updated_time`, t.`updated_id`,
                t.`status`, t.account_id, t.title, t.content,a.buss_type,a.content publish_content,
                   CASE 
                            WHEN t.`status` = '0' THEN '1'             
                            WHEN t.`status` LIKE '3%' THEN '3'         
                            ELSE t.`status`                            
                        END AS publish_status,
                t.xsec_token,
                t.platform_content_id, t.content_url, t.shared_count, t.view_count, 
                t.collected_count, t.comments_count, t.like_count, t.recommend_count,(t.shared_count+t.like_count+t.collected_count+t.comments_count) heat,
                b.user_name, b.user_id, b.mobile AS userMobile,b.avatar_image, 
                t.is_del
            FROM rich_brand_content_public_details t  
            LEFT JOIN rich_brand_account b ON b.id = t.account_id 
        		LEFT JOIN rich_brand_content_public a on a.buss_id=t.buss_id
                    ) AS t
        <where> 
                t.is_del='0'  
                            <if test='query.id != null and query.id != "" '>
                                AND t.id = #{query.id} 
                            </if> 
                                                      <if test='query.submitRes != null and query.submitRes != "" '>
                                AND t.submit_res = #{query.submitRes} 
                            </if> 
                                                      <if test='query.platformType != null and query.platformType != "" '>
                                AND t.platform_type = #{query.platformType} 
                            </if> 
                                                      <if test='query.remark != null and query.remark != "" '>
                                AND t.remark = #{query.remark} 
                            </if> 
                                                      <if test='query.bussId != null and query.bussId != "" '>
                                AND t.buss_id = #{query.bussId} 
                            </if> 
                                                      <if test='query.topic != null and query.topic != "" '>
                                AND t.topic = #{query.topic} 
                            </if> 
                                                      <if test='query.createdTime != null and query.createdTime != "" '>
                                AND t.created_time = #{query.createdTime} 
                            </if> 
                                                      <if test='query.createdId != null and query.createdId != "" '>
                                AND t.created_id = #{query.createdId} 
                            </if> 
                                                      <if test='query.updatedTime != null and query.updatedTime != "" '>
                                AND t.updated_time = #{query.updatedTime} 
                            </if> 
                                                      <if test='query.updatedId != null and query.updatedId != "" '>
                                AND t.updated_id = #{query.updatedId} 
                            </if> 
                                                      <if test='query.status != null and query.status != "" '>
                                AND t.status = #{query.status} 
                            </if> 
              <if test='query.publishStatus != null and query.publishStatus != "" '>
                                AND t.publish_status = #{query.publishStatus} 
                            </if> 
                   
             
               <if test='query.accountId != null and query.accountId != "" '>
                                AND t.account_id = #{query.accountId} 
                            </if> 
        </where> 
                <if test="orderByClause != null and orderByClause != ''">
                      ${orderByClause}
                  </if>
              <if test="orderByClause == null or orderByClause == ''">
                          ORDER BY t.created_time DESC
                </if>
        </script>
        """)
    Page<RichBrandContentPublicDetailsVo> selectPageByQuery(Page<RichBrandContentPublicDetailsVo> page, @Param("query") RichBrandContentPublicDetailsQuery query,@Param("orderByClause") String orderByClause);

    @Select("""
        <script>
        SELECT t.`id`, t.`submit_res`, t.`platform_type`, t.`remark`, t.`buss_id`, t.`topic`, t.`created_time`, t.`created_id`, t.`updated_time`,
               t.`updated_id`, t.`status` ,t.account_id ,t.title,t.content ,b.user_name,b.user_id,b.mobile userMobile,b.cookie userCookie 
        FROM rich_brand_content_public_details t 
            left join 
          rich_brand_account b on b.id=t.account_id 
        <where> 
                t.is_del='0'  and t.id=#{id}
             </where> 
                   </script>
         """
    )
    RichBrandContentPublicDetailsVo getInfoById(Serializable id);

    /**
     * 批量更新内容的分享、收藏、评论、点赞数和内容链接
     * @param list 待更新的数据列表（必须包含platformContentId和要更新的字段值）
     */
    @Update({
            "<script>",
            // 前置判断：列表为空时不执行更新，避免SQL语法错误
            "<if test='list != null and list.size() > 0'>",
            "UPDATE rich_brand_content_public_details",
            "SET ",
            // 合并CASE WHEN，只遍历一次列表，提升性能
            "shared_count = CASE platform_content_id ",
            "<foreach collection='list' item='item'>",
            "WHEN #{item.platformContentId} THEN #{item.sharedCount}",
            "</foreach>",
            "END,",
            "collected_count = CASE platform_content_id ",
            "<foreach collection='list' item='item'>",
            "WHEN #{item.platformContentId} THEN #{item.collectedCount}",
            "</foreach>",
            "END,",
            "comments_count = CASE platform_content_id ",
            "<foreach collection='list' item='item'>",
            "WHEN #{item.platformContentId} THEN #{item.commentsCount}",
            "</foreach>",
            "END,",
            "like_count = CASE platform_content_id ",
            "<foreach collection='list' item='item'>",
            "WHEN #{item.platformContentId} THEN #{item.likeCount}",
            "</foreach>",
            "END,",
            "content_url = CASE platform_content_id ",
            "<foreach collection='list' item='item'>",
            "WHEN #{item.platformContentId} THEN #{item.contentUrl}",
            "</foreach>",
            "END",
            "WHERE platform_content_id IN ",
            "<foreach collection='list' item='item' open='(' separator=',' close=')'>",
            "#{item.platformContentId}",
            "</foreach>",
            "</if>",
            "</script>"
    })
    void batchUpdateByPlatformContentId(@Param("list") List<RichBrandContentPublicDetails> list);

    @Select({
            "<script>",
            "SELECT t.id, t.account_id, t.buss_id, t.platform_type,t.platform_content_id, a.cookie",
            "FROM rich_brand_content_public_details t",
            "LEFT JOIN rich_brand_account a ON a.id = t.account_id",
            "WHERE t.is_del = '0'",
            "AND a.publish_status='1' and a.task_status='1'",
            "AND t.platform_type = #{platformType}",
            "AND t.platform_content_id IN",
            "<foreach collection='platformContentIds' item='id' open='(' separator=',' close=')'>",
            "#{id}",
            "</foreach>",
            "</script>"
    })
    List<HashMap<String, Object>> selectWithAccountCookie(@Param("platformContentIds") List<String> platformContentIds,@Param("platformType") String platformType);

    @Select(
            """
           SELECT id details_id, account_id, platform_content_id, platform_type,  
           COALESCE(shared_count, 0) AS shared_count, 
           COALESCE(view_count, 0) AS view_count,  
           COALESCE(collected_count, 0) AS collected_count,  
           COALESCE(comments_count, 0) AS comments_count, 
           COALESCE(like_count, 0) AS like_count,  
           COALESCE(recommend_count, 0) AS recommend_count  
           FROM rich_brand_content_public_details  
           WHERE is_del = '0' AND id > #{lastId}  
           ORDER BY id ASC LIMIT #{pageSize} 
           """
    )
    List<RichBrandContentDailySnapshot> selectActiveContentsAfterId(@Param("lastId") Long lastId, @Param("pageSize") int pageSize);

    @Select(
            """

                    SELECT\s
    -- 1. 实时累计数据
    COALESCE(t1.total_shared, 0) AS total_shared,
    COALESCE(t1.total_like, 0) AS total_like,
    COALESCE(t1.total_comments, 0) AS total_comments,

    -- 2. 实时增量数据
    COALESCE(t1.inc_shared, 0) AS inc_shared,
    COALESCE(t1.inc_like, 0) AS inc_like,
    COALESCE(t1.inc_comments, 0) AS inc_comments,

    -- 3. 昨日累计数据
    COALESCE(t2.old_total_shared, 0) AS old_total_shared,
    COALESCE(t2.old_total_like, 0) AS old_total_like,
    COALESCE(t2.old_total_comments, 0) AS old_total_comments,

    -- 4. 昨日增量数据
    COALESCE(t2.old_inc_shared, 0) AS old_inc_shared,
    COALESCE(t2.old_inc_like, 0) AS old_inc_like,
    COALESCE(t2.old_inc_comments, 0) AS old_inc_comments,

    -- 5. 增量较昨日的变化量 (绝对值)
    (COALESCE(t1.inc_shared, 0) - COALESCE(t2.old_inc_shared, 0)) AS diff_shared,
    (COALESCE(t1.inc_like, 0) - COALESCE(t2.old_inc_like, 0)) AS diff_like,
    (COALESCE(t1.inc_comments, 0) - COALESCE(t2.old_inc_comments, 0)) AS diff_comments,

    -- 6. 【核心】增量较昨日的增长百分比 (%) - 三项全加
    -- 分享增长率
    CASE\s
        WHEN COALESCE(t2.old_inc_shared, 0) = 0 THEN 0\s
        WHEN (COALESCE(t1.inc_shared, 0) - COALESCE(t2.old_inc_shared, 0)) <= 0 THEN 0
        ELSE ROUND((COALESCE(t1.inc_shared, 0) - COALESCE(t2.old_inc_shared, 0)) * 100.0 / t2.old_inc_shared, 2)\s
    END AS shared_growth_rate,

    -- 点赞增长率
    CASE\s
        WHEN COALESCE(t2.old_inc_like, 0) = 0 THEN 0\s
        WHEN (COALESCE(t1.inc_like, 0) - COALESCE(t2.old_inc_like, 0)) <= 0 THEN 0
        ELSE ROUND((COALESCE(t1.inc_like, 0) - COALESCE(t2.old_inc_like, 0)) * 100.0 / t2.old_inc_like, 2)\s
    END AS like_growth_rate,

    -- 评论增长率
    CASE\s
        WHEN COALESCE(t2.old_inc_comments, 0) = 0 THEN 0\s
        WHEN (COALESCE(t1.inc_comments, 0) - COALESCE(t2.old_inc_comments, 0)) <= 0 THEN 0
        ELSE ROUND((COALESCE(t1.inc_comments, 0) - COALESCE(t2.old_inc_comments, 0)) * 100.0 / t2.old_inc_comments, 2)\s
    END AS comments_growth_rate

FROM (
    -- 子查询 A: 实时数据
    SELECT\s
        SUM(shared_count) AS total_shared,
        SUM(like_count) AS total_like,
        SUM(comments_count) AS total_comments,
        SUM(shared_count_inc) AS inc_shared,
        SUM(like_count_inc) AS inc_like,
        SUM(comments_count_inc) AS inc_comments
    FROM rich_brand_content_public_details t
    JOIN rich_brand_account r ON r.id = t.account_id
    WHERE t.platform_type = #{platformType} \s
      AND r.created_id = #{accountId}
) AS t1
CROSS JOIN (
    -- 子查询 B: 昨日快照数据
    SELECT\s
        SUM(shared_count) AS old_total_shared,
        SUM(like_count) AS old_total_like,
        SUM(comments_count) AS old_total_comments,
        SUM(shared_count_inc) AS old_inc_shared,
        SUM(like_count_inc) AS old_inc_like,
        SUM(comments_count_inc) AS old_inc_comments
    FROM rich_brand_content_daily_snapshot t
    JOIN rich_brand_account r ON r.id = t.account_id
    WHERE t.snapshot_date = CURDATE() - 1\s
      AND t.platform_type = #{platformType}\s
      AND r.created_id = #{accountId}
) AS t2

"""
    )
    HashMap<String, Object> dayGrowthRate(@Param("platformType") String platformType, @Param("accountId") Long accountId);

    @Select("""
    <script>
    SELECT 
        SUM(shared_count_inc) AS total_shared,
        SUM(like_count) AS total_like,
        SUM(comments_count) AS total_comments,
        SUM(shared_count_inc) AS inc_shared,
        SUM(like_count_inc) AS inc_like,
        SUM(comments_count_inc) AS inc_comments
    FROM (
        SELECT 
            details_id,
            account_id,
            platform_type,
            platform_content_id,
            shared_count,
            like_count,
            comments_count,
            shared_count_inc,
            like_count_inc,
            comments_count_inc,
            snapshot_date
        FROM (
            SELECT 
                details_id,
                account_id,
                platform_type,
                platform_content_id,
                shared_count,
                like_count,
                comments_count,
                shared_count_inc,
                like_count_inc,
                comments_count_inc,
                snapshot_date,
                ROW_NUMBER() OVER (
                    PARTITION BY snapshot_date, details_id 
                    ORDER BY source_priority
                ) AS rn
            FROM (
                -- 主表（当前最新）→ 优先级 1
                SELECT 
                    id AS details_id,
                    account_id,
                    platform_type,
                    platform_content_id,
                    shared_count,
                    like_count,
                    comments_count,
                    shared_count_inc,
                    like_count_inc,
                    comments_count_inc,
                    CURDATE() AS snapshot_date,
                    1 AS source_priority
                FROM rich_brand_content_public_details
                
                UNION ALL
                
                -- 快照表 → 优先级 2
                SELECT 
                    details_id,
                    account_id,
                    platform_type,
                    platform_content_id,
                    shared_count,
                    like_count,
                    comments_count,
                    shared_count_inc,
                    like_count_inc,
                    comments_count_inc,
                    DATE(snapshot_date) AS snapshot_date,
                    2 AS source_priority
                FROM rich_brand_content_daily_snapshot
            ) merged_data
        ) ranked
        WHERE rn = 1
    ) t   left join (select id,created_id from rich_brand_account) r on r.id= t.account_id 
    <where>
        r.created_id = #{accountId}
        AND t.platform_type = #{platformType}
        <if test="snapshotDate != null  ">
            AND t.snapshot_date >= #{snapshotDate}
        </if>
    </where>
    </script>
    """)
    HashMap<String, Object> selectGrowthByDate(@Param("platformType") String platformType, @Param("accountId") Long accountId, @Param("snapshotDate") LocalDate snapshotDate);

}

