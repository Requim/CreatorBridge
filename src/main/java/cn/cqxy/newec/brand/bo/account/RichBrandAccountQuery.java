package cn.cqxy.newec.brand.bo.account;

import java.util.Date;
import java.io.Serializable;
import lombok.Data;

@Data
public class RichBrandAccountQuery implements Serializable {
    private static final long serialVersionUID = 925434274975570495L;
/**
     * 主键ID
     */    private Integer id;
/**
     * 平台类型，如: kuaishou, douyin
     */    private String platformType;
/**
     * 用户头像URL
     */    private String avatarUrl;
/**
     * 平台用户ID
     */    private String userId;
/**
     * 平台用户名
     */    private String userName;
/**
     * 发布权限(0:失败,1:正常)
     */    private Integer publishStatus;
/**
     * 任务状态(0:请重新登录,1:发布视频)
     */    private Integer taskStatus;
/**
     * 登录Cookie
     */    private String cookie;
    private Date createdTime;
    private Date updatedTime;
/**
     * 创建人ID
     */    private String createdId;
/**
     * 更新人ID
     */    private String updatedId;



}

