package cn.cqxy.newec.brand.task;

import cn.cqxy.newec.brand.entity.RichBrandPlatformTopic;
import cn.cqxy.newec.brand.mapper.RichBrandPlatformTopicMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * @author 12515
 * @version 1.0
 * @date 2025/12/25 10:07
 * @description: TODO
 */
@Slf4j
@Component
public class TopicClearScheduler {

    @Autowired
    RichBrandPlatformTopicMapper richBrandPlatformTopicMapper;
    /**
     * 每天凌晨 2:00 执行（cron 表达式）
     */
    @Scheduled(cron = "0 0 2 * * ?") // 秒 分 时 日 月 周
    public void dailyLoginCheckAt2AM() {
        log.info("【定时任务】每日凌晨2点清理15天以前的话题缓存数据 - {}", LocalDateTime.now());
        try {
            LocalDateTime sevenDaysAgo = LocalDate.now().minusDays(15).atStartOfDay();
            int batchSize = 1000;
            long count;
            do {
                LambdaQueryWrapper<RichBrandPlatformTopic> wrapper = new LambdaQueryWrapper<>();
                wrapper.lt(RichBrandPlatformTopic::getCreatedTime, sevenDaysAgo)
                        .last("LIMIT " + batchSize);
                count = richBrandPlatformTopicMapper.delete(wrapper);
                log.info("本次删除 {} 条记录", count);
            } while (count > 0);
        } catch (Exception e) {
            log.error("清理话题缓存数据时发生异常", e);
        }
    }

}
