package cn.cqxy.newec.business.dto;

import com.baomidou.mybatisplus.annotation.TableField;
import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.io.Serializable;
import java.util.Date;

/**
 * 高级钩子任务对应的设备配置(HookTaskDeviceConfig)实体类
 *
 * @author TGH
 * @since 2026-02-04 21:48:44
 */
@Data
public class UpdateHookTaskDeviceConfigReq implements Serializable {
    private static final long serialVersionUID = -86585677376478860L;
    /**
     * 任务id
     */
    @NotNull(message = "taskId 不能为空")
    private String taskId;
    /**
     * 设备id
     */
    @NotNull(message = "deviceId 不能为空")
    private String deviceId;

    /**
     * 状态 0 生效，1失效
     */
    @NotNull(message = "status 不能为空")
    private String status;
}

