package cn.cqxy.newec.brand.vo;

import java.util.Date;
import java.io.Serializable;

import cn.cqxy.newec.common.PublicEnums;
import cn.cqxy.newec.common.base.mvc.Vo;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.annotation.TableField;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;
import com.fasterxml.jackson.annotation.JsonFormat;

@Data
public class RichBrandContentPublicDetailsVo extends Vo implements Serializable {
    private static final long serialVersionUID = 137787525184683895L;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;
    /**
     * 提交结果
     */
    private String submitRes;
    /**
     * 发布平台
     */
    private String platformType;
    /**
     * 备注
     */
    private String remark;

    public String getRemark() {
        if (StrUtil.isNotBlank( remark) && remark.contains("接口") && remark.contains("三方")){
            return "发送失败";
        }
        return remark;
    }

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

    private String sendPath;
    /**
     * 发布状态
     */
    private Integer status;

    private Long accountId;

    private String title;

    private String content;

    private String userName;

    private String userId;

    private String userMobile;

    private String userCookie;
    /**
     * 头像图片
     */
    private String avatarImage;
    /**
     * 发布后平台返回的视频或者图片id
     */
    private String platformContentId;
    /**
     * 抖音发布内容后对应的值
     */
    private String xsecToken;

    /**
     * 视频/图片的url
     */
    private String contentUrl;

    public String getContentUrl() {
        if (StrUtil.isBlank(contentUrl)) {
            return contentUrl;
        }else {
            if (StrUtil.isNotBlank(xsecToken) && platformType.equals(PublicEnums.PlatformType.XHS.getCode())){
                return contentUrl+"?xsec_token="+xsecToken+"&xsec_source=pc_user";
            }
            return contentUrl;
        }
    }

    /**
     * 分享数
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long sharedCount;

    /**
     * 浏览数
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long viewCount;

    /**
     * 收藏数
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long collectedCount;

    /**
     * 评论数
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long commentsCount;

    /**
     * 点赞数
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long likeCount;

    /**
     * 推荐数
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long recommendCount;

    /**
     * 发布原内容
     */
    private String publishContent;

    /**
     * 发布状态 1:正在执行 2：执行完成，3：失败
     */
    private String publishStatus;
    /**
     * 热度
     */
    private String heat;

    /**
     * 业务类型 1图片发布，2 视频发布
     */
    private String bussType;
}

