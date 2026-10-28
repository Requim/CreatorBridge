package cn.cqxy.newec.business.entity;

import java.util.Date;
import java.io.Serializable;
import lombok.Data;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableLogic;
import org.springframework.format.annotation.DateTimeFormat;
import com.fasterxml.jackson.annotation.JsonFormat;

/**
 * 高级钩子任务对应的设备配置(HookTaskDeviceConfig)实体类
 *
 * @author TGH
 * @since 2026-02-04 21:48:44
 */
@Data
public class HookTaskDeviceConfig implements Serializable {
    private static final long serialVersionUID = -86585677376478860L;
    /**
     * id
     */
    @TableField("id")
    private Integer id;
    /**
     * 任务id
     */
    @TableField("task_id")
    private String taskId;
    /**
     * 设备id
     */
    @TableField("device_id")
    private String deviceId;
    /**
     * 创建时间
     */
    @TableField("create_time")
    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date createTime;
    /**
     * 任务开始时间 被领取开始执行
     */
    @TableField("update_time")
    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date updateTime;
    /**
     * 创建者
     */
    @TableField("create_by")
    private String createBy;
    /**
     * 更新者
     */
    @TableField("update_by")
    private String updateBy;

    /**
     * 状态 0 生效，1失效
     */
    @TableField("status")
    private String status;
}

