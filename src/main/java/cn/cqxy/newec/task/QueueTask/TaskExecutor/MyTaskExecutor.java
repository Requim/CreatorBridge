package cn.cqxy.newec.task.QueueTask.TaskExecutor;

import cn.cqxy.newec.task.QueueTask.TaskInfo;

/**
 * @author 12515
 * @version 1.0
 * @date 2026/1/9 15:24
 * @description: TODO
 */
public interface MyTaskExecutor {
    void execute(TaskInfo task) throws Exception;

}
