package cn.cqxy.newec.brand.entity;

import java.io.Serializable;

import cn.cqxy.newec.common.base.mvc.BaseEntity;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableLogic;

/**
 * (RichBrandContentPublicDetails)实体类
 *
 * @author TGH
 * @since 2026-01-05 20:35:36
 */
@Data
public class RichBrandContentPublicDetails extends BaseEntity implements Serializable {
    private static final long serialVersionUID = 790133465815748272L;

    /**
     * 提交结果
     */
    @TableField("submit_res")
    private String submitRes;
    /**
     * 发布平台
     */
    @TableField("platform_type")
    private String platformType;
    /**
     * 备注
     */
    @TableField("remark")
    private String remark;
    /**
     * 业务id
     */
    @JsonSerialize(using = ToStringSerializer.class)
    @TableField("buss_id")
    private Long bussId;
    /**
     * 发布的话题
     */
    @TableField("topic")
    private String topic;

    /**
     * 发布状态 2：执行完成，3：执行异常
     */
    @TableField("status")
    private Integer status;
    @JsonSerialize(using = ToStringSerializer.class)
    @TableField("account_id")
    private Long accountId;

    @TableField("title")
    private String title;

    @TableField("content")
    private String content;

    @TableField("send_path")
    private String sendPath;

    /**
     * 发布后平台返回的视频或者图片id
     */
    @TableField("platform_content_id")
    private String platformContentId;
    /**
     * 小红书发布内容后对应的值
     */
    @TableField("xsec_token")
    private String xsecToken;

    /**
     * 视频/图片的url
     */
    @TableField("content_url")
    private String contentUrl;

    /**
     * 分享数
     */
    @JsonSerialize(using = ToStringSerializer.class)
    @TableField("shared_count")
    private Long sharedCount;

    /**
     * 浏览数
     */
    @JsonSerialize(using = ToStringSerializer.class)
    @TableField("view_count")
    private Long viewCount;

    /**
     * 收藏数
     */
    @JsonSerialize(using = ToStringSerializer.class)
    @TableField("collected_count")
    private Long collectedCount;

    /**
     * 评论数
     */
    @JsonSerialize(using = ToStringSerializer.class)
    @TableField("comments_count")
    private Long commentsCount;

    /**
     * 点赞数
     */
    @JsonSerialize(using = ToStringSerializer.class)
    @TableField("like_count")
    private Long likeCount;

    /**
     * 推荐数
     */
    @JsonSerialize(using = ToStringSerializer.class)
    @TableField("recommend_count")
    private Long recommendCount;




    /**
     * 删除状态 0：正常，1：删除
     */
    @TableLogic(value = "0",delval = "1")
    @TableField("is_del")
    private Integer isDel;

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
}

