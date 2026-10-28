package cn.cqxy.newec.brand.mapper;


import cn.cqxy.newec.brand.entity.RichBrandAccountExpandDailySnapshot;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;


/**
 * 账号扩展指标每日快照表（含粉丝数等）Mapper接口
 */
@Mapper
public interface RichBrandAccountExpandDailySnapshotMapper extends BaseMapper<RichBrandAccountExpandDailySnapshot> {

    @Insert({
            "<script>",
            "INSERT INTO rich_brand_account_expand_daily_snapshot ",
            "(account_id, platform_type, fans_count, fans_increment, snapshot_date) VALUES ",
            "<foreach collection='list' item='item' separator=','>",
            "(#{item.accountId}, #{item.platformType}, #{item.fansCount}, #{item.fansIncrement}, #{item.snapshotDate})",
            "</foreach>",
            "ON DUPLICATE KEY UPDATE ",
            "fans_count = VALUES(fans_count), ",
            "fans_increment = VALUES(fans_increment), ",
            "created_time = CURRENT_TIMESTAMP",
            "</script>"
    })
    void batchInsertOrUpdate(@Param("list") List<RichBrandAccountExpandDailySnapshot> list);
}

