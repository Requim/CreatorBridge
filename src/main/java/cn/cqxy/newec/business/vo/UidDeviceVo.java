package cn.cqxy.newec.business.vo;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.io.Serializable;
import java.util.Date;

@Data // 显式指定表名（可选，若类名与表名不一致）
public class UidDeviceVo implements Serializable {
    private static final long serialVersionUID = 113547126846443L;

    /**
     * 设备id
     */
    private String deviceId;

    /**
     * 设备所属账号
     */
    private String uid;

    /**
     * 设备的基础信息
     */
    private String deviceInformation;

    /**
     * 设备授权到期时间
     */
    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date deviceExpirationTime;

    /**
     * 设备名称
     */

    private String deviceName;
    /**
     * 设备编号
     */
    private String deviceCode;


    /**
     * 设备系统版本
     */
    private String deviceOsVersion;

    /**
     * 设备外部标识
     */
    private String deviceBiaoshi;

    /**
     * 设备的任务信息
     */
    private String deviceTask;

    /**
     * 设备绑定时间
     */
    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date deviceBindTime;

    /**
     * 种草状态
     */
    private String hookStatus;

    /**
     * 设备状态  先判断 device_msg_sync表中 to_frotend_up_time 和当前时间对比 是否小于60s,
     * 自动化服务器  如果小于60s 就判断msg_to_frontend中 device_server_ok 是否为true,如果为tru
     */
    private String deviceStatus;

    private String msgToFrontend;
}
