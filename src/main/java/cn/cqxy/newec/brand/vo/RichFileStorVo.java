package cn.cqxy.newec.brand.vo;

import java.util.Date;
import java.io.Serializable;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableLogic;
import org.springframework.format.annotation.DateTimeFormat;
import com.fasterxml.jackson.annotation.JsonFormat;

@Data
public class RichFileStorVo implements Serializable {
    private static final long serialVersionUID = -90411127471031390L;
    /**
     * 唯一标识
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;
    /**
     * 文件名称
     */
    private String fileName;
    /**
     * 文件大小格式化后()
     */
    private String fileSize;
    /**
     * 文件大小数值
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long fileSizeNum;
    /**
     * 文件类型
     */
    private String fileType;
    /**
     * 文件服务(本地还是华为云)
     */
    private String fileServer;
    /**
     * 文件url 华为云使用
     */
    private String fileUrl;
    /**
     * 文件路径
     */
    private String filePath;
    /**
     * 文件签名
     */
    private String md5;
    /**
     * 版本
     */
    private String versions;
    /**
     * 描述
     */
    private String remarks;
    /**
     * 创建者
     */
    private String createdId;
    /**
     * 创建时间
     */
    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date createdTime;
    /**
     * 更新者
     */
    private String updatedId;
    /**
     * 更新时间
     */
    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date updatedTime;
    /**
     * 删除标识
     */
    private String delFlag;
    /**
     * 授权码
     */
    private String authKey;
    /**
     * 是否需要授权信息
     */
    private String isAuth;
    private String documentType;


}

