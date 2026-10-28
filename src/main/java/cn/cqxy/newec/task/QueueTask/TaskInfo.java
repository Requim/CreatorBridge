package cn.cqxy.newec.task.QueueTask;

import lombok.Data;

/**
 * @author 12515
 * @version 1.0
 * @date 2026/1/5 20:08
 * @description: TODO
 */
@Data
public class TaskInfo {
    private String taskId;
    private String taskName;
    private String taskType;
    private Object Data;

    public TaskInfo(String taskId, String taskName, String taskType, Object data) {
        this.taskId = taskId;
        this.taskName = taskName;
        this.taskType = taskType;
        Data = data;
    }


}
