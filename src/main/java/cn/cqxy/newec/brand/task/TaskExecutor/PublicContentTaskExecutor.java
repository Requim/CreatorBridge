package cn.cqxy.newec.brand.task.TaskExecutor;

import cn.cqxy.newec.brand.entity.RichBrandContentPublic;
import cn.cqxy.newec.brand.service.PublicContentService;
import cn.cqxy.newec.task.QueueTask.TaskExecutor.MyTaskExecutor;
import cn.cqxy.newec.task.QueueTask.TaskInfo;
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
public class PublicContentTaskExecutor implements MyTaskExecutor {

    @Autowired
    PublicContentService service;
    @Override
    public void execute(TaskInfo task) throws Exception {
        RichBrandContentPublic richBrandContentPublic = (RichBrandContentPublic)task.getData();
        RichBrandContentPublic byId = service.getById(richBrandContentPublic.getId());
        if (byId == null || byId.getStatus() != 0){
            log.info("图片/视频发布任务不存在或正在执行或已执行完成,BussId:{}", richBrandContentPublic.getBussId());
            return;
        }
        // PublicContentService bean = context.getBean(PublicContentService.class);
        if (richBrandContentPublic.getBussType().equals("1")) {
            service.publicImage(richBrandContentPublic);
        } else if (richBrandContentPublic.getBussType().equals("2")) {
            service.publicVideo(richBrandContentPublic);
        }
    }
}
