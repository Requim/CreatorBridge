package cn.cqxy.newec.brand.entity;

import java.io.Serializable;

import cn.cqxy.newec.common.base.mvc.BaseEntity;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;
import com.baomidou.mybatisplus.annotation.TableField;

/**
 * 素材库(RichBrandMaterialLib)实体类
 *
 * @author TGH
 * @since 2025-12-25 19:27:06
 */
@Data
public class RichBrandMaterialLib  extends BaseEntity implements Serializable {
    private static final long serialVersionUID = -18872758297384424L;

    /**
     * 库类型,1：数字人形象库，2：音频库，3:视频素材库，4：已生成视频
     */
    @TableField("lib_type")
    private String libType;
    /**
     * 文件名称
     */
    @TableField("file_name")
    private String fileName;
    /**
     * 文件id
     */
    @JsonSerialize(using = ToStringSerializer.class)
    @TableField("file_id")
    private Long fileId;
    /**
     * 文件url
     */
    @TableField("file_url")
    private String fileUrl;
    /**
     * 文件封面id
     */
    @TableField("file_cover_id")
    private String fileCoverId;
    /**
     * 文件封面url
     */
    @TableField("file_cover_url")
    private String fileCoverUrl;
    /**
     * 描述
     */
    @TableField("remarks")
    private String remarks;

    /**
     * 是否模板  是否是模版 0：不是，1 是
     */
    @TableField("is_template")
    private String isTemplate;

    /**
     *  性别   性别 1：男 ，2 女
     */
    @TableField("gender")
    private String gender;

}

