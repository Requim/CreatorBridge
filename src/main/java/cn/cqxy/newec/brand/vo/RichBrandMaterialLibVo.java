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
public class RichBrandMaterialLibVo extends Vo implements Serializable {
    private static final long serialVersionUID = -34646397184231903L;
    /**
     * 唯一标识
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;
    /**
     * 库类型,1：数字人形象库，2：音频库，3:视频素材库，4：已生成视频
     */
    private String libType;
    /**
     * 文件名称
     */
    private String fileName;
    /**
     * 文件id
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long fileId;
    /**
     * 文件url
     */
    private String fileUrl;
    /**
     * 文件封面id
     */
    private String fileCoverId;
    /**
     * 文件封面url
     */
    private String fileCoverUrl;
    /**
     * 描述
     */
    private String remarks;
    /**
     * 创建者
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long createdId;
    /**
     * 创建时间
     */
    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date createdTime;
    /**
     * 更新者
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long updatedId;
    /**
     * 更新时间
     */
    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date updatedTime;

    /**
     * 是否模板  是否是模版 0：不是，1 是
     */
    private String isTemplate;

    /**
     * 性别   性别 1：男 ，2 女
     */
    private String gender;

}

