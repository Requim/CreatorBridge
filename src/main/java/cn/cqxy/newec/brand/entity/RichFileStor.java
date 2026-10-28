package cn.cqxy.newec.brand.entity;

import java.util.Date;
import java.io.Serializable;

import com.baomidou.mybatisplus.annotation.TableId;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableLogic;
import org.springframework.format.annotation.DateTimeFormat;
import com.fasterxml.jackson.annotation.JsonFormat;

/**
 * 富小易文件存储(RichFileStor)实体类
 *
 * @author TGH
 * @since 2025-12-25 16:41:34
 */
@Data
public class RichFileStor implements Serializable {
    private static final long serialVersionUID = 488322765351349906L;
    /**
     * 唯一标识
     */
    @JsonSerialize(using = ToStringSerializer.class)
    @TableId("id")
    private Long id;
    /**
     * 文件名称
     */
    @TableField("file_name")
    private String fileName;
    /**
     * 文件大小格式化后()
     */
    @TableField("file_size")
    private String fileSize;
    /**
     * 文件大小数值
     */
    @TableField("file_size_num")
    private Long fileSizeNum;
    /**
     * 文件类型
     */
    @TableField("file_type")
    private String fileType;
    /**
     * 文件服务(本地还是华为云)
     */
    @TableField("file_server")
    private String fileServer;
    /**
     * 文件url 华为云使用
     */
    @TableField("file_url")
    private String fileUrl;
    /**
     * 文件路径
     */
    @TableField("file_path")
    private String filePath;
    /**
     * 文件签名
     */
    @TableField("md5")
    private String md5;
    /**
     * 版本
     */
    @TableField("versions")
    private String versions;
    /**
     * 描述
     */
    @TableField("remarks")
    private String remarks;
    /**
     * 创建者
     */
    @TableField("created_id")
    private String createdId;
    /**
     * 创建时间
     */
    @TableField("created_time")
    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date createdTime;
    /**
     * 更新者
     */
    @TableField("updated_id")
    private String updatedId;
    /**
     * 更新时间
     */
    @TableField("updated_time")
    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date updatedTime;
    /**
     * 删除标识
     */
    @TableField("del_flag")
    private String delFlag;
    /**
     * 授权码
     */
    @TableField("auth_key")
    private String authKey;
    /**
     * 是否需要授权信息
     */
    @TableField("is_auth")
    private String isAuth;
    @TableField("document_type")
    private String documentType;


}

