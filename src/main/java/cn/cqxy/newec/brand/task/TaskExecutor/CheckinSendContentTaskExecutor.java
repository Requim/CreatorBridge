package cn.cqxy.newec.brand.task.TaskExecutor;

import cn.cqxy.newec.brand.entity.RichBrandContentPublicDetails;
import cn.cqxy.newec.brand.service.DouYinService;
import cn.cqxy.newec.brand.service.RichBrandContentPublicDetailsService;
import cn.cqxy.newec.task.QueueTask.TaskExecutor.MyTaskExecutor;
import cn.cqxy.newec.task.QueueTask.TaskInfo;
import cn.cqxy.newec.task.QueueTask.TaskQueueManager;
import cn.cqxy.newec.task.QueueTask.TaskType;
import cn.cqxy.newec.common.PublicEnums;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.HashMap;

/**
 * @author 12515
 * @version 1.0
 * @date 2026/1/9 15:30
 * @description: TODO
 */
@Slf4j
@Component
public class CheckinSendContentTaskExecutor implements MyTaskExecutor {

    @Autowired
    RichBrandContentPublicDetailsService service;
    @Autowired
    DouYinService douYinService;
    @Autowired
    TaskQueueManager taskQueueManager;
    @Override
    public void execute(TaskInfo task) throws Exception {
        HashMap<String,Object> data = (HashMap<String,Object>)task.getData();
       // String type=data.get("type").toString();
        log.info("开始执行任务{},{}",task.getTaskName(), JSONUtil.toJsonStr( data));
        Thread.sleep(30*1000);//30s后执行
        String detailId=data.get("detailId").toString();
        Integer runCount =(Integer) data.getOrDefault("runCount",0);
        Integer runCountTotal =(Integer) data.getOrDefault("runCountTotal",3);
        RichBrandContentPublicDetails richBrandContentPublicDetails = service.getById(detailId);
        //RichBrandAccount brandAccount = accountService.getById(richBrandContentPublicDetails.getAccountId());
        if (richBrandContentPublicDetails==null){
            log.info("详情不存在{}",detailId);
        }
        if ( PublicEnums.PublishRunStatus.RUNED.getCode().equals(richBrandContentPublicDetails.getStatus().toString())) {
            log.info("校验抖音发送内容是否成功,任务已执行完成{}", detailId);
            return;
        }
        boolean isSuccess = douYinService.isPublicContent(data);
        if (isSuccess) {
            richBrandContentPublicDetails.getAccountId();
            LambdaUpdateWrapper<RichBrandContentPublicDetails> updateWrapper = new LambdaUpdateWrapper<>();
            updateWrapper.eq(RichBrandContentPublicDetails::getId, richBrandContentPublicDetails.getId())
                    .set(RichBrandContentPublicDetails::getStatus, PublicEnums.PublishRunStatus.RUNED.getCode());
            updateWrapper.set(RichBrandContentPublicDetails::getRemark, "验证成功后发布完成");
            service.update(updateWrapper);
        }else {
            if (runCount<runCountTotal){
                data.put("runCount",runCount+1);
                log.info("publicVerifyCode 抖音发布,内容检查发现未发布，继续加入任务中检查。检查次数：{}",runCount);
                taskQueueManager.submitTask(detailId, "校验抖音发送内容是否成功", TaskType.TaskTypeEnum.CheckinSendContentTask.getCode(), data);
            }else {
                LambdaUpdateWrapper<RichBrandContentPublicDetails> updateWrapper = new LambdaUpdateWrapper<>();
                updateWrapper.eq(RichBrandContentPublicDetails::getId, richBrandContentPublicDetails.getId())
                        .set(RichBrandContentPublicDetails::getStatus, PublicEnums.PublishRunStatus.RUNERR.getCode());
                updateWrapper.set(RichBrandContentPublicDetails::getRemark, "验证成功后发失败");
                        service.update(updateWrapper);
            }
        }

    }
}
