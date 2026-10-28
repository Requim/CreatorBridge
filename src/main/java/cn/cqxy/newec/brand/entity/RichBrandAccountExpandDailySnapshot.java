package cn.cqxy.newec.brand.entity;

import java.time.LocalDate;
import java.util.Date;
import java.io.Serializable;
import lombok.Data;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableLogic;
import org.springframework.format.annotation.DateTimeFormat;
import com.fasterxml.jackson.annotation.JsonFormat;

/**
 * 账号扩展指标每日快照表（含粉丝数等）(RichBrandAccountExpandDailySnapshot)实体类
 *
 * @author TGH
 * @since 2026-02-12 19:09:01
 */
@Data
public class RichBrandAccountExpandDailySnapshot implements Serializable {
    private static final long serialVersionUID = 611576298226279232L;
    /**
     * 主键
     */
    @TableField("id")
    private Long id;
    /**
     * 账号ID（rich_brand_account.id）
     */
    @TableField("account_id")
    private Long accountId;
    /**
     * 平台类型，如 douyin、xiaohongshu
     */
    @TableField("platform_type")
    private String platformType;
    /**
     * 当日粉丝数
     */
    @TableField("fans_count")
    private Long fansCount;
    /**
     * 当日粉丝数增量
     */
    @TableField("fans_increment")
    private Long fansIncrement ;
    /**
     * 快照日期，格式 YYYY-MM-DD
     */
    @TableField("snapshot_date")
    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd")
    @DateTimeFormat(pattern = "yyyy-MM-dd")
    private LocalDate snapshotDate;
    @TableField("created_time")
    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date createdTime;


}

