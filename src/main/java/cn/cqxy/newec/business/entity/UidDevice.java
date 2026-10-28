package cn.cqxy.newec.business.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.io.Serializable;
import java.util.Date;

@Data
@TableName("uid_device") // 显式指定表名（可选，若类名与表名不一致）
public class UidDevice implements Serializable {
    private static final long serialVersionUID = 113547126846443L;

    /**
     * 设备id
     */
    @TableField("device_id")
    private String deviceId;

    /**
     * 设备所属账号
     */
    @TableField("uid")
    private String uid;

    /**
     * 设备的基础信息
     */
    @TableField("device_information")
    private String deviceInformation;

    /**
     * 设备授权到期时间
     */
    @TableField("device_expiration_time")
    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date deviceExpirationTime;

    /**
     * 设备名称
     */
    @TableField("device_name")
    private String deviceName;

    /**
     * 设备编号
     */
    @TableField("device_code")
    private String deviceCode;


    /**
     * 设备系统版本
     */
    @TableField("device_os_version")
    private String deviceOsVersion;

    /**
     * 设备外部标识
     */
    @TableField("device_biaoshi")
    private String deviceBiaoshi;

    /**
     * 设备的任务信息
     */
    @TableField("device_task")
    private String deviceTask;

    /**
     * 设备绑定时间
     */
    @TableField("device_bind_time")
    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date deviceBindTime;
}
