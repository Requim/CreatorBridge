package cn.cqxy.newec.business.task;

import cn.cqxy.newec.brand.entity.RichBrandContentPublicDetails;
import cn.cqxy.newec.brand.entity.RichBrandPlatformTopic;
import cn.cqxy.newec.business.entity.UidDevice;
import cn.cqxy.newec.business.mapper.UidDeviceMapper;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Random;

/**
 * @author 12515
 * @version 1.0
 * @description: TODO
 */
@Slf4j
@Component
public class BusinessScheduler {

    @Resource
    private UidDeviceMapper uidDeviceMapper;
    /**
     * 每天凌晨 1:00 执行（cron 表达式）
     */
    @Scheduled(cron = "0 0 1 * * ?") // 秒 分 时 日 月 周
    //@Scheduled(fixedRate = 30000)
    public void updateUidDeviceTask() {
        log.info("【定时任务】每日凌晨1点重新随机生成发送私信数 - {}", LocalDateTime.now());

        try {
            LambdaQueryWrapper<UidDevice> wrapper = new LambdaQueryWrapper<>();
            final int pageSize = 20;
            long currentPage = 1;
            int totalUpdated = 0;
            Random random = new Random();
            while (true) {
                Page<UidDevice> page = new Page<>(currentPage, pageSize);
                Page<UidDevice> pageResult = uidDeviceMapper.selectPage(page, wrapper);
                List<UidDevice> records = pageResult.getRecords();

                if (records.isEmpty()) {
                    break;
                }

                for (UidDevice device : records) {
                    String deviceTaskStr = device.getDeviceTask();
                    if (deviceTaskStr == null || deviceTaskStr.trim().isEmpty()) {
                        continue;
                    }

                    try {
                        JSONObject jsonObject = JSONUtil.parseObj(deviceTaskStr);
                        if (!jsonObject.containsKey("dy")) {
                            continue;
                        }

                        JSONObject dy = jsonObject.getJSONObject("dy");
                        if (dy == null || !dy.containsKey("send_max_count")) {
                            continue;
                        }
                        if (dy == null || !dy.containsKey("send_max_count_base")) {
                             continue;
                        }
                        int sendMaxCount = dy.getInt("send_max_count", 0);
                        String sendMaxCountBase = dy.getStr("send_max_count_base", "");
                        log.info("【定时任务】设备 {} 的 send_max_count_base 为 {}", device.getDeviceId(), sendMaxCountBase);
                        if (sendMaxCountBase.isEmpty()) {
                            continue;
                        }
                        String[] split = sendMaxCountBase.split(",");
                        if (split.length != 2) {
                            continue;
                        }
                        int sendMaxCountBaseStart = 0;
                        int sendMaxCountBaseEnd   = 0;
                        try {
                            sendMaxCountBaseStart = Integer.parseInt(split[0]);
                            sendMaxCountBaseEnd = Integer.parseInt(split[1]);
                        } catch (Exception e) {
                            log.warn("处理设备 {} 的 send_max_count_base 时出错: {}", device.getDeviceId(), e.getMessage(), e);
                            continue;
                        }
                        if (sendMaxCountBaseStart >= sendMaxCountBaseEnd) {
                            log.warn("处理设备 {} 的 send_max_count_base 时发现不符合要求数据: {} ", device.getDeviceId(), "sendMaxCountBaseStart >= sendMaxCountBaseEnd");
                            continue;
                        }
                        // 在 [sendMaxCountBaseStart, sendMaxCountBaseEnd] 范围内生成随机数
                        int randomCount=0;
                        for (int i = 0; i < 3; i++) {
                             randomCount = random.nextInt(sendMaxCountBaseStart, sendMaxCountBaseEnd);
                            //如果等于原值，则重新随机
                            if (randomCount != sendMaxCount){
                                break;
                            }

                        }
                        if (randomCount == sendMaxCount){
                            randomCount++;
                        }
                        dy.put("send_max_count", randomCount);
                        // 构造更新
                        LambdaUpdateWrapper<UidDevice> updateWrapper = new LambdaUpdateWrapper<>();
                        updateWrapper.eq(UidDevice::getDeviceId, device.getDeviceId())
                                .set(UidDevice::getDeviceTask, jsonObject.toString());

                        // 执行更新 小范围
                        int updatedRows = uidDeviceMapper.update(updateWrapper);
                        if (updatedRows > 0) {
                            totalUpdated++;
                            log.info("【定时任务】设备 {} 更新 send_max_count 为 {}，累计更新：{}",
                                    device.getDeviceId(), randomCount, totalUpdated);
                        }

                    } catch (Exception e) {
                        log.warn("处理设备 {} 的 deviceTask 时出错: {}", device.getDeviceId(), e.getMessage(), e);
                    }
                }
                currentPage++;
            }

            log.info("【定时任务】每日凌晨2点随机生成发送私信数完成，共更新 {} 个设备", totalUpdated);
        } catch (Exception e) {
            log.error("每日凌晨1点重新随机生成发送私信数异常", e);
        }
    }

}
