package cn.cqxy.newec.business.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.io.Serializable;
import java.util.Date;

@Data
public class DeviceMsgSync implements Serializable {
    private static final long serialVersionUID = 1L;

    /**
     * 设备ID
     */
    @TableField("device_id")
    private String deviceId;

    /**
     * 发往前端的消息
     */
    @TableField("msg_to_frontend")
    private String msgToFrontend;

    /**
     * 前端消息更新时间
     */
    @TableField("to_frotend_up_time")
    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date toFrotendUpTime;

    /**
     * 前端消息是否已读（0:未读, 1:已读）
     */
    @TableField("to_frotend_is_read")
    private Integer toFrotendIsRead;

    /**
     * 发往设备的消息
     */
    @TableField("msg_to_device")
    private String msgToDevice;

    /**
     * 设备消息更新时间
     */
    @TableField("to_device_up_time")
    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date toDeviceUpTime;

    /**
     * 设备消息是否已读（0:未读, 1:已读）
     */
    @TableField("to_device_is_read")
    private Integer toDeviceIsRead;
}
