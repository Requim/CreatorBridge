package cn.cqxy.newec.business.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import jakarta.validation.constraints.*;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Data
public class InsertHookTaskRequest {
    /**
     * 任务id
     */
    @JsonProperty("task_id")
    private int taskId = 0;

    /**
     * 谁的任务 登录账号
     */
    @JsonProperty("owner_id")
    private String ownerId = "";

    /**
     * 任务参数 {"product":"", "advantages":"", "competitors":""}
     */
    @JsonProperty("task_parameters")
    @NotNull(message = "task_parameters 不能为空")
    private Map<String, String> taskParameters;

    /**
     * 1->视频链接 2->爬虫视频 3->指定账号
     */
    @JsonProperty("task_type")
    @NotNull(message = "task_type 不能为空")
    @Min(value = 1, message = "task_type 必须为 1、2 或 3")
    @Max(value = 3, message = "task_type 必须为 1、2 或 3")
    private Integer taskType;

    /**
     * 任务目标 1->主账号回复 2->整个评论区
     */
    @JsonProperty("task_object")
    @NotNull(message = "task_object 不能为空")
    @Min(value = 1, message = "task_object 必须为 1 或 2")
    @Max(value = 2, message = "task_object 必须为 1 或 2")
    private Integer taskObject;

    /**
     * 任务状态 0->未开始 1->执行中 3->视频监控完成 6->已完成 4->意外情况
     */
    @NotNull(message = "status 不能为空")
    @Pattern(regexp = "^([01346])$ ", message = "status 必须是 0、1、3、4 或 6")
    private String status; // 注意：前端传数字字符串或整数都可，但用 String 更兼容；也可用 Integer + 自定义校验

    /**
     * 创建时间（通常由后端生成，前端可不传）
     */
    @JsonProperty("create_time")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    /**
     * 初始条件 视频链接 or 指定账号
     */
    @JsonProperty("initial_conditions")
    private String initialConditions = "";

    /**
     * 任务名称
     */
    @JsonProperty("task_name")
    @NotBlank(message = "task_name 不能为空")
    private String taskName;

    /**
     * 所属项目
     */
    @JsonProperty("belong_uid")
    private String belongUid = "";

    /**
     * 每日种草数量（默认 25）
     */
    @JsonProperty("daily_grass_count")
    @NotNull(message = "daily_grass_count 不能为空")
    @Min(value = 1, message = "daily_grass_count 必须大于等于1")
    private Integer dailyGrassCount = 25;

    /**
     * 二级评论回复量
     */
    @JsonProperty("secondary_reply_count")
    @NotNull(message = "secondary_reply_count 不能为空")
    private Integer secondaryReplyCount;

    /**
     * 时间范围 ["06:00:00", "10:00:00"]
     */
    @JsonProperty("time_range")
    @NotNull(message = "time_range 不能为空")
    @Size(min = 2, max = 2, message = "time_range 必须包含两个时间点")
    private List<@NotBlank String> timeRange;

    /**
     * 抖音id
     */
    @JsonProperty("douyin_id")
//    @NotBlank(message = "douyin_id 不能为空")
    private String douyinId;

    /**
     * 抖音名称
     */
    @JsonProperty("douyin_name")
//    @NotBlank(message = "douyin_name 不能为空")
    private String douyinName;
}
