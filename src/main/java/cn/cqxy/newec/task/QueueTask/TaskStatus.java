package cn.cqxy.newec.task.QueueTask;

import lombok.Data;

/**
 * @author 12515
 * @version 1.0
 * @date 2026/1/5 20:10
 * @description: TODO
 */
@Data
public class TaskStatus {
    private String status; // RUNNING, SUCCESS, FAILED
    private String result;
    public TaskStatus(String status, String result) {
        this.status = status;
        this.result = result;
    }
}
