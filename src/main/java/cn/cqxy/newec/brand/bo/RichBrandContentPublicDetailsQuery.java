package cn.cqxy.newec.brand.bo;

import java.util.Date;
import java.io.Serializable;
import lombok.Data;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableLogic;
import org.springframework.format.annotation.DateTimeFormat;
import com.fasterxml.jackson.annotation.JsonFormat;

@Data
public class RichBrandContentPublicDetailsQuery implements Serializable {
    private static final long serialVersionUID = 815506287184129289L;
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
     * 发布状态
     */
    private Integer status;

    private Long accountId;

    private String title;


    private String content;

    private String publishStatus;

}

