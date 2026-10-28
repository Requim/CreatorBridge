package cn.cqxy.newec.task.QueueTask;

import cn.cqxy.newec.brand.task.TaskExecutor.CheckinSendContentTaskExecutor;
import cn.cqxy.newec.brand.task.TaskExecutor.LoginStateTaskExecutor;
import cn.cqxy.newec.brand.task.TaskExecutor.PublicContentTaskExecutor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * @author 12515
 * @version 1.0
 * @date 2026/1/9 15:29
 * @description: TODO
 */
@Component
public class TaskExecutorRegistrar implements ApplicationRunner {
    @Autowired
    private TaskQueueManager taskQueueManager;
    @Autowired
    private LoginStateTaskExecutor loginStateTaskExecutor;
    @Autowired
    private PublicContentTaskExecutor publicContentTaskExecutor;
    @Autowired
    private CheckinSendContentTaskExecutor checkinSendContentTaskExecutor;
    @Override
    public void run(ApplicationArguments args) {
        taskQueueManager.registerTaskExecutor(TaskType.TaskTypeEnum.PublicContentTask.getCode(), publicContentTaskExecutor);
        taskQueueManager.registerTaskExecutor(TaskType.TaskTypeEnum.LoginStateTask.getCode(), loginStateTaskExecutor);
        taskQueueManager.registerTaskExecutor(TaskType.TaskTypeEnum.CheckinSendContentTask.getCode(), checkinSendContentTaskExecutor);
        // 可注册更多类型
    }

}
