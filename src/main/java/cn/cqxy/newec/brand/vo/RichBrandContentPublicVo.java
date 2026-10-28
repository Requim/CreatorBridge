package cn.cqxy.newec.brand.vo;

import java.util.Date;
import java.io.Serializable;

import cn.cqxy.newec.common.base.mvc.Vo;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;
import com.fasterxml.jackson.annotation.JsonFormat;

@Data
public class RichBrandContentPublicVo extends Vo implements Serializable {
    private static final long serialVersionUID = -66731314748664361L;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;
    /**
     * 标题
     */
    private String title;
    /**
     * 内容
     */
    private String content;
    /**
     * 发送时间
     */
    private String sendTime;
    /**
     * 提交结果
     */
    private String submitRes;
    /**
     * 发布平台
     */
    private String platformType;
    /**
     * 发送图片或视频链接
     */
    private String sendPath;
    /**
     * 备注
     */
    private String remark;
    /**
     * 业务类型 1图片发布，2 视频发布
     */
    private String bussType;
    /**
     * 业务id
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long bussId;
    /**
     * 发布的话题
     */
    private String topic;
    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date createdTime;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long createdId;
    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date updatedTime;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long updatedId;

    /**
     * 发布源头
     */
    private String publishSource;

    /**
     * GEO 分析任务id
     */
    private String geoTaskId;

    /**
     * 执行状态 0：未执行，1：执行中，2：执行完成，3：执行异常
     */
    private Integer status;

    /**
     * 发布账号总数
     */
    private String totalCount;
    /**
     * 发布成功
     */
    private String successCount;
}

