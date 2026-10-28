package cn.cqxy.newec.brand.task.TaskExecutor;

import cn.cqxy.newec.brand.service.RichBrandAccountService;
import cn.cqxy.newec.task.QueueTask.TaskExecutor.MyTaskExecutor;
import cn.cqxy.newec.task.QueueTask.TaskInfo;
import cn.hutool.json.JSONUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * @author 12515
 * @version 1.0
 * @date 2026/1/9 15:30
 * @description: TODO
 */
@Slf4j
@Component
public class LoginStateTaskExecutor implements MyTaskExecutor {

    @Autowired
    RichBrandAccountService richBrandAccountService;
    @Override
    public void execute(TaskInfo task) throws Exception {

        if (task.getData() == null ){
            return;
        }
        Long accountId= null;
        if (task.getData() instanceof String){
            accountId = Long.parseLong((String) task.getData());
        }else if (task.getData() instanceof Long){
            accountId = (Long) task.getData();
        }else {
            log.error("LoginStateTaskExecutor execute task.getData() is not Long or String,TaskInfo:{}", JSONUtil.toJsonStr(task));
            return;
        }
        richBrandAccountService.updateTaskStatusToReLogin(accountId);
    }
}
