package cn.cqxy.newec.brand.task;

import cn.cqxy.newec.brand.entity.account.RichBrandAccount;
import cn.cqxy.newec.brand.service.PlatformTypeBaseService;
import cn.cqxy.newec.brand.service.RichBrandAccountService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.*;

/**
 * @author 12515
 * @version 1.0
 * @date 2025/12/25 10:07
 * @description: TODO
 */
@Slf4j
@Component
public class LoginCheckScheduler {
    @Autowired
    RichBrandAccountService richBrandAccountService;
    /**
     * 每 5 秒执行一次
     */
   // @Scheduled(fixedRate = 5000) // 从上次任务开始算起，每5秒执行
    // 或用 fixedDelay = 5000：上次任务结束后等待5秒再执行
    public void checkLoginEvery5Seconds() {
        System.out.println("【定时任务】每5秒检查一次登录状态 - " + LocalDateTime.now());
        // 调用你的 checkLoginState 逻辑
        performLoginCheck();
    }

    /**
     * 每天凌晨 2:00 执行（cron 表达式）
     */
   // @Scheduled(cron = "0 0 2 * * ?") // 秒 分 时 日 月 周
    public void dailyLoginCheckAt2AM() {
        System.out.println("【定时任务】每日凌晨2点全平台登录状态检查 - " + LocalDateTime.now());
        performLoginCheck();
    }

    /**
     * 每小时整点执行（例如 9:00, 10:00...）
     */
    @Scheduled(cron = "0 0 * * * ?")
    public void hourlyCheck() {
        System.out.println("【定时任务】整点检查 - " + LocalDateTime.now());
        performLoginCheck();
    }

    // 实际业务逻辑
    private void performLoginCheck() {
        long current = 1;
        long size = 100;
        while (true) {
            try {
                LambdaQueryWrapper<RichBrandAccount> queryWrapper = new LambdaQueryWrapper<>();
                queryWrapper.eq(RichBrandAccount::getTaskStatus, 1);
                // 切换连接符为OR
                queryWrapper.or();
                // 第二个条件：publishStatus = 1
                queryWrapper.eq(RichBrandAccount::getPublishStatus, 1);
                IPage<Map<String, Object>> page = richBrandAccountService.pageMaps(new Page<>(current, size),queryWrapper);
                List<Map<String, Object>> records = page.getRecords();

                if (records.isEmpty()) break;
                checkAllPlatforms(records);
                if (records.size() < size) break;
                current++;
            } catch (Exception e) {
                log.error("分页检查登录状态时发生异常，当前页: {}", current, e);
                break; // 避免死循环
            }
        }
        log.info("【定时任务】整点登录状态检查完成 - {}", LocalDateTime.now());
    }

    // Spring 会自动注入所有 PlatformTypeBaseService 的实现 Bean
    @Autowired
    private List<PlatformTypeBaseService> platformServices;
    public void checkAllPlatforms(List<Map<String, Object>> list) {
        for (Map<String, Object> item : list) {
            try {
                checkSinglePlatforms(item);
            } catch (Exception e) {
                log.error("检查单个账号失败: {}", item.getOrDefault("accountId", "未知"), e);
            }
        }
    }

    public void checkSinglePlatforms(Map<String, Object>  params) {
        String platformType =params.getOrDefault("platform_type","").toString();
        String userId =  params.getOrDefault("user_id", "").toString();
        log.info("开始检查 {}平台,account:{},登录状态",platformType,userId);
        String userName = (String) params.get("user_name");
        if (platformType == null || platformType.trim().isEmpty()) {
            log.warn("跳过无效账号（无 platform_type）: userId={}, userName={}", userId, userName);
            return;
        }

        // 找到对应的平台服务
        Optional<PlatformTypeBaseService> serviceOpt = platformServices.stream()
                .filter(service -> {
                    String simpleName = service.getPlatformType().getCode();
                    return platformType.equals(simpleName);
                })
                .findFirst();

        if (serviceOpt.isEmpty()) {
            log.warn("未找到平台 {} 对应的服务实现，userId={}", platformType, userId);
            return;
        }

        PlatformTypeBaseService service = serviceOpt.get();
        try {
            Boolean result = service.checkLoginState(params);
            if ( result!=null && !result){
                updateTaskStatusToReLogin(params);
            }

        } catch (Exception e) {
            log.error("调用 " + service.getClass().getSimpleName() + " 失败: " + e.getMessage(), e);
        }
    }

    /**
     * 更新 task_status 为 0（请重新登录）, publish_status task_status 为 0
     */
    private void updateTaskStatusToReLogin(Map<String, Object> account) {
        Object idObj = account.get("id");
        if (idObj == null) {
            log.warn("无法更新 task_status，缺少 id 字段: {}", account);
            return;
        }
        richBrandAccountService.updateTaskStatusToReLogin(Long.parseLong(idObj.toString()));
    }
}
