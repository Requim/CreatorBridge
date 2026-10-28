package cn.cqxy.newec.brand.entity;

import java.io.Serializable;

import cn.cqxy.newec.common.base.mvc.BaseEntity;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;
import com.baomidou.mybatisplus.annotation.TableField;

/**
 * (RichBrandContentPublic)实体类
 *
 * @author TGH
 * @since 2025-12-31 11:18:17
 */
@Data
public class RichBrandContentPublic extends BaseEntity implements Serializable {
    private static final long serialVersionUID = 914873677987777880L;
    /**
     * 标题
     */
    @TableField("title")
    private String title;
    /**
     * 内容
     */
    @TableField("content")
    private String content;
    /**
     * 发送时间
     */
    @TableField("send_time")
    private String sendTime;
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
     * 发送图片或视频链接
     */
    @TableField("send_path")
    private String sendPath;
    /**
     * 备注
     */
    @TableField("remark")
    private String remark;
    /**
     * 业务类型 1图片发布，2 视频发布
     */
    @TableField("buss_type")
    private String bussType;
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
     * 执行状态 0：未执行，1：执行中，2：执行完成，3：执行异常
     */
    @TableField("status")
    private Integer status;

    /**
     * 发布源头
     */
    @TableField("publish_source")
    private String publishSource;

    /**
     * GEO分析任务id
     */
    @TableField("geo_task_id")
    private String geoTaskId;
}

