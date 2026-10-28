package cn.cqxy.newec.task.QueueTask;

import cn.cqxy.newec.brand.entity.RichBrandContentPublic;
import cn.cqxy.newec.brand.service.PublicContentService;
import cn.cqxy.newec.common.PublicEnums;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * @author 12515
 * @version 1.0
 * @date 2026/1/12 09:52
 * @description: TODO
 */
@Component
@Slf4j
public class TaskRecoveryRunner implements ApplicationRunner {
    @Autowired
    private TaskQueueManager taskQueueManager;
    @Autowired
    PublicContentService service;
    @Override
    public void run(ApplicationArguments args) {
        if (1==1){
            return;
        }
        log.info("开始恢复未执行的任务...");
        try {
            List<TaskInfo> pendingTasks = loadPendingTasks();
            log.info("共加载 {} 个待执行任务", pendingTasks.size());

            for (TaskInfo task : pendingTasks) {
                // 注意：这里不要用 submitTask 的阻塞 put，避免启动卡死！
                // 改用 offer + 超时 或 异步提交
                boolean offered = taskQueueManager.offerTask(task);
                if (!offered) {
                    log.warn("队列已满，无法恢复任务: id={}", task.getTaskId());
                    // 可选：记录失败任务，后续重试 or 报警
                }
            }

            log.info("未执行任务恢复完成");
        } catch (Exception e) {
            log.error("恢复未执行任务时发生异常", e);
        }
    }

    public List<TaskInfo> loadPendingTasks() {
        LambdaQueryWrapper<RichBrandContentPublic> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(RichBrandContentPublic::getStatus, Integer.parseInt(PublicEnums.PublishRunStatus.NO.getCode()))
                .orderByDesc(RichBrandContentPublic::getCreatedTime)
                .last("LIMIT 1000"); // 注意：MySQL 兼容，其他数据库可能需调整

        List<RichBrandContentPublic> list = service.list(queryWrapper);

        if (list.isEmpty()) {
            log.debug("未发现待执行的发布任务");
            return Collections.emptyList();
        }

        List<TaskInfo> taskInfoList = new ArrayList<>(list.size());

        for (RichBrandContentPublic item : list) {
            String bussType = item.getBussType();
            String taskName;

            // 统一映射业务类型到任务名称
            if (PublicEnums.PublishBussTypeEnum.IMAGE.getCode().equals(bussType)) {
                taskName = "图片发布任务";
            } else if (PublicEnums.PublishBussTypeEnum.VIDEO.getCode().equals(bussType)) {
                taskName = "视频发布任务";
            } else {
                log.warn("跳过不支持的业务类型任务: taskId={}, bussType={}", item.getBussId(), bussType);
                continue;
            }

            TaskInfo taskInfo = new TaskInfo(
                    item.getBussId().toString(),
                    taskName,
                    TaskType.TaskTypeEnum.PublicContentTask.getCode(),
                    item
            );
            taskInfoList.add(taskInfo);
        }

        log.info("成功加载 {} 个待执行发布任务", taskInfoList.size());
        return taskInfoList;
    }
}
