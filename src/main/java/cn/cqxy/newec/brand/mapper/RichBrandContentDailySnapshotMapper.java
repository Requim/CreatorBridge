package cn.cqxy.newec.brand.mapper;

    
    


import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import cn.cqxy.newec.brand.entity.RichBrandContentDailySnapshot;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;
import java.util.List;

/**
 * 品牌内容每日数据快照表（用于统计日增量）Mapper接口
 */
@Mapper
public interface RichBrandContentDailySnapshotMapper extends BaseMapper<RichBrandContentDailySnapshot> {

    @Select("SELECT MAX(snapshot_date) FROM rich_brand_content_daily_snapshot")
    LocalDate selectMaxSnapshotDate();

    @Select({
            "<script>",
            "SELECT platform_content_id, shared_count, view_count, collected_count, " +
                    "comments_count, like_count, recommend_count " +
                    "FROM rich_brand_content_daily_snapshot " +
                    "WHERE snapshot_date = #{yesterday} " +
                    "AND platform_content_id IN ",
            "<foreach collection='platformContentIds' item='id' open='(' separator=',' close=')'>",
            "#{id}",
            "</foreach>",
            "</script>"
    })
    List<RichBrandContentDailySnapshot> selectSnapshotsByPlatformIdsAndDate(
            @Param("platformContentIds") List<String> platformContentIds,
            @Param("yesterday") LocalDate yesterday);

    @Insert({
            "<script>",
            "INSERT INTO rich_brand_content_daily_snapshot (",
            "details_id, account_id, platform_content_id, platform_type, ",
            "shared_count, view_count, collected_count, comments_count, like_count, recommend_count, ",
            "shared_count_inc, view_count_inc, collected_count_inc, comments_count_inc, like_count_inc, recommend_count_inc, ",
            "snapshot_date",
            ") VALUES ",
            "<foreach collection='list' item='item' separator=','>",
            "(#{item.detailsId}, #{item.accountId}, #{item.platformContentId}, #{item.platformType}, ",
            "#{item.sharedCount}, #{item.viewCount}, #{item.collectedCount}, #{item.commentsCount}, #{item.likeCount}, #{item.recommendCount}, ",
            "#{item.sharedCountInc}, #{item.viewCountInc}, #{item.collectedCountInc}, #{item.commentsCountInc}, #{item.likeCountInc}, #{item.recommendCountInc}, ",
            "#{item.snapshotDate})",
            "</foreach>",
            "ON DUPLICATE KEY UPDATE ",
            "details_id = VALUES(details_id), ",
            "shared_count = VALUES(shared_count), ",
            "shared_count_inc = VALUES(shared_count_inc), ",
            "created_time = CURRENT_TIMESTAMP",
            "</script>"
    })
    void batchInsertOrUpdate(@Param("list") List<RichBrandContentDailySnapshot> list);

}

