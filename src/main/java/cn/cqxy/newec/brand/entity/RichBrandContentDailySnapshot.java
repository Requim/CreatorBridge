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
 * 品牌内容每日数据快照表（用于统计日增量）(RichBrandContentDailySnapshot)实体类
 *
 * @author TGH
 * @since 2026-02-12 15:06:32
 */
@Data
public class RichBrandContentDailySnapshot implements Serializable {
    private static final long serialVersionUID = -53223648112944662L;
    /**
     * 快照ID，自增主键
     */
    @TableField("id")
    private Long id;
    /**
     * 原内容表主键ID（rich_brand_content_public_details.id）
     */
    @TableField("details_id")
    private Long detailsId;
    /**
     * 账号ID，内容所属主体
     */
    @TableField("account_id")
    private Long accountId;
    /**
     * 平台内容唯一ID（如抖音视频ID、小红书笔记ID等）
     */
    @TableField("platform_content_id")
    private String platformContentId;
    /**
     * 平台类型，如 douyin、xiaohongshu、weibo 等
     */
    @TableField("platform_type")
    private String platformType;
    /**
     * 累计分享次数
     */
    @TableField("shared_count")
    private Long sharedCount;
    /**
     * 累计浏览次数
     */
    @TableField("view_count")
    private Long viewCount;
    /**
     * 累计收藏次数
     */
    @TableField("collected_count")
    private Long collectedCount;
    /**
     * 累计评论次数
     */
    @TableField("comments_count")
    private Long commentsCount;
    /**
     * 累计点赞次数
     */
    @TableField("like_count")
    private Long likeCount;
    /**
     * 累计推荐/转发次数
     */
    @TableField("recommend_count")
    private Long recommendCount;
    /**
     * 较昨日新增分享次数
     */
    @TableField("shared_count_inc")
    private Long sharedCountInc;
    /**
     * 较昨日新增浏览次数
     */
    @TableField("view_count_inc")
    private Long viewCountInc;
    /**
     * 较昨日新增收藏次数
     */
    @TableField("collected_count_inc")
    private Long collectedCountInc;
    /**
     * 较昨日新增评论次数
     */
    @TableField("comments_count_inc")
    private Long commentsCountInc;
    /**
     * 较昨日新增点赞次数
     */
    @TableField("like_count_inc")
    private Long likeCountInc;
    /**
     * 较昨日新增推荐/转发次数
     */
    @TableField("recommend_count_inc")
    private Long recommendCountInc;
    /**
     * 快照日期，格式 YYYY-MM-DD
     */
    @TableField("snapshot_date")
    @JsonFormat(pattern = "yyyy-MM-dd")      // 只输出日期
    @DateTimeFormat(pattern = "yyyy-MM-dd")
    private LocalDate snapshotDate;
    /**
     * 记录创建时间
     */
    @TableField("created_time")
    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date createdTime;


}

