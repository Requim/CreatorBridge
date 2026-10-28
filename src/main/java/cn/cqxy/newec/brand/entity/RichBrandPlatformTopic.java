package cn.cqxy.newec.brand.entity;

import java.io.Serializable;
import java.util.Date;

import com.baomidou.mybatisplus.annotation.TableId;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableLogic;
import org.springframework.format.annotation.DateTimeFormat;
import com.fasterxml.jackson.annotation.JsonFormat;

/**
 * (RichBrandPlatformTopic)实体类
 *
 * @author TGH
 * @since 2025-12-30 19:02:03
 */
@Data
public class RichBrandPlatformTopic implements Serializable {
    private static final long serialVersionUID = 881977675871444229L;
    @TableId("id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;
    @TableField("name")
    private String name;
    @TableField("content")
    private String content;
    @TableField("platform_type")
    private String platformType;
    @TableField("batch_id")
    private Long batchId;
    @TableField("buss_id")
    private String bussId;
    @TableField("created_time")
    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date createdTime;

}

