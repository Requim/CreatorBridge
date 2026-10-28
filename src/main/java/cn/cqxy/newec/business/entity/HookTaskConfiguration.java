package cn.cqxy.newec.business.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.io.Serializable;
import java.util.Date;

@Data
@TableName("hook_task_configuration")
public class HookTaskConfiguration implements Serializable {
    private static final long serialVersionUID = 1L;

    /**
     * 主键ID
     */
    @TableField("id")
    private Integer id;

    /**
     * 所有者ID
     */
    @TableField("owner_id")
    private String ownerId;

    /**
     * 任务类型
     */
    @TableField("task_type")
    private Integer taskType;

    /**
     * 任务参数（JSON格式）
     */
    @TableField("task_parameters")
    private String taskParameters; // 注意：MyBatis-Plus 不直接支持 JSON 类型，通常用 String 存储

    /**
     * 任务对象
     */
    @TableField("task_object")
    private Integer taskObject;

    /**
     * 任务状态（0/1 等状态标识）
     */
    @TableField("is_status")
    private Integer status; // 字段名映射为 status（与 SQL 别名一致）

    /**
     * 创建时间
     */
    @TableField("create_time")
    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date createTime;

    /**
     * 开始时间
     */
    @TableField("start_time")
    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date startTime;

    /**
     * 结束时间
     */
    @TableField("end_time")
    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date endTime;

    /**
     * 初始条件
     */
    @TableField("initial_conditions")
    private String initialConditions;

    /**
     * 任务名称
     */
    @TableField("task_name")
    private String taskName;

    /**
     * 所属用户ID
     */
    @TableField("belong_uid")
    private String belongUid;

    /**
     * 每日种草数量
     */
    @TableField("daily_grass_count")
    private Integer dailyGrassCount;

    /**
     * 二次回复数量
     */
    @TableField("secondary_reply_count")
    private Integer secondaryReplyCount;

    /**
     * 时间范围
     */
    @TableField("time_range")
    private String timeRange;

    /**
     * 抖音id
     */
    @TableField("douyin_id")
    private String douyinId;

    /**
     * 抖音昵称
     */
    @TableField("douyin_name")
    private String douyinName;

    /**
     * 上次执行的时间
     */
    @TableField("last_run_time")
    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date lastRunTime;
}