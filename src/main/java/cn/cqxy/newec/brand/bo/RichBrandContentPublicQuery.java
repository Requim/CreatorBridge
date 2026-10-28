package cn.cqxy.newec.brand.bo;

import java.util.Date;
import java.io.Serializable;
import lombok.Data;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableLogic;
import org.springframework.format.annotation.DateTimeFormat;
import com.fasterxml.jackson.annotation.JsonFormat;

@Data
public class RichBrandContentPublicQuery implements Serializable {
    private static final long serialVersionUID = -31840006741022351L;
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
    private Long bussId;
    /**
     * 发布的话题
     */
    private String topic;
    private Date createdTime;
    private Long createdId;
    private Date updatedTime;
    private Long updatedId;

    /**
     * 排序方式
     */
    private String resSortOrder ;
}

