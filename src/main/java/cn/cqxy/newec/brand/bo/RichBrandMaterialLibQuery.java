package cn.cqxy.newec.brand.bo;

import java.util.Date;
import java.io.Serializable;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class RichBrandMaterialLibQuery implements Serializable {
    private static final long serialVersionUID = 499863416977621122L;
/**
     * 唯一标识
     */    private Long id;
/**
     * 库类型,1：数字人形象库，2：音频库，3:视频素材库，4：已生成视频
     */
    @NotNull
    private String libType;
/**
     * 文件名称
     */    private String fileName;
/**
     * 文件id
     */    private Long fileId;
/**
     * 文件url
     */    private String fileUrl;
/**
     * 文件封面id
     */    private String fileCoverId;
/**
     * 文件封面url
     */    private String fileCoverUrl;
/**
     * 描述
     */    private String remarks;
/**
     * 创建者
     */    private Long createdId;
/**
     * 创建时间
     */    private Date createdTime;
/**
     * 更新者
     */    private Long updatedId;
/**
     * 更新时间
     */    private Date updatedTime;



}

