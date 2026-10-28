package cn.cqxy.newec.brand.task;

import cn.cqxy.newec.brand.entity.RichBrandAccountExpandDailySnapshot;
import cn.cqxy.newec.brand.entity.RichBrandContentDailySnapshot;
import cn.cqxy.newec.brand.entity.RichBrandContentPublicDetails;
import cn.cqxy.newec.brand.entity.account.RichBrandAccount;
import cn.cqxy.newec.brand.mapper.RichBrandAccountExpandDailySnapshotMapper;
import cn.cqxy.newec.brand.mapper.RichBrandContentDailySnapshotMapper;
import cn.cqxy.newec.brand.mapper.RichBrandContentPublicDetailsMapper;
import cn.cqxy.newec.brand.service.RichBrandAccountService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * @author 12515
 * @version 1.0
 * @date 2026/2/12 15:16
 * @description: TODO
 */
@Slf4j
@Component
public class DailySnapshotSchduler {
    private static final int BATCH_SIZE = 2000;
    private static final long SLEEP_MILLIS = 100;

    @Autowired
    private RichBrandContentPublicDetailsMapper detailMapper;

    @Autowired
    private RichBrandContentDailySnapshotMapper snapshotMapper;

    @Autowired
    private RichBrandAccountExpandDailySnapshotMapper expandSnapshotMapper;
    @Autowired
    private RichBrandAccountService richBrandAccountService;

    @Scheduled(cron = "0 10 0 * * ?")// 每天凌晨10分执行
    //@Scheduled(fixedRate = 30*60*1000)
    public void generateDailySnapshot() {
        log.info("开始执行每日快照任务...");
        try {
            generatePublicDetailDailySnapshot();
        } catch (Exception e) {
            log.error("执行每日PublicDetai快照任务出错：{}", e.getMessage(), e);
        }
        try {
            saveFansWithIncrement();
        } catch (Exception e) {
            log.error("执行每日saveFansWithIncrement快照任务出错：{}", e.getMessage(), e);
        }
    }

    public void generatePublicDetailDailySnapshot() {
        log.info("开始执行每日快照任务（含日增量计算）...");
        // 获取 snapshotDate 最大值
        LocalDate maxDate = snapshotMapper.selectMaxSnapshotDate();
        if (maxDate != null && maxDate.equals(LocalDate.now())){
            log.info("今日快照已存在，跳过执行");
            return;
        }
        LocalDate today = LocalDate.now();
        LocalDate yesterday = today.minusDays(1);

        long lastId = 0;
        int totalProcessed = 0;

        while (true) {
            // 1. 分页查询今日活跃内容
            List<RichBrandContentDailySnapshot> todayBatch = detailMapper.selectActiveContentsAfterId(lastId, BATCH_SIZE);
            if (todayBatch.isEmpty()) break;

            // 2. 提取 platform_content_id 列表
            List<String> platformIds = todayBatch.stream()
                    .map(RichBrandContentDailySnapshot::getPlatformContentId)
                    .collect(Collectors.toList());

            // 3. 批量查询昨日快照
            List<RichBrandContentDailySnapshot> yesterdayList = snapshotMapper.selectSnapshotsByPlatformIdsAndDate(platformIds, yesterday);
            Map<String, RichBrandContentDailySnapshot> yesterdayMap = yesterdayList.stream()
                    .collect(Collectors.toMap(RichBrandContentDailySnapshot::getPlatformContentId, s -> s));

            // 4. 计算增量
            for (RichBrandContentDailySnapshot todayItem : todayBatch) {
                todayItem.setSnapshotDate(yesterday);

                RichBrandContentDailySnapshot yesterdayItem = yesterdayMap.get(todayItem.getPlatformContentId());

                todayItem.setSharedCountInc(calcIncrement(todayItem.getSharedCount(), yesterdayItem == null ? null : yesterdayItem.getSharedCount()));
                todayItem.setViewCountInc(calcIncrement(todayItem.getViewCount(), yesterdayItem == null ? null : yesterdayItem.getViewCount()));
                todayItem.setCollectedCountInc(calcIncrement(todayItem.getCollectedCount(), yesterdayItem == null ? null : yesterdayItem.getCollectedCount()));
                todayItem.setCommentsCountInc(calcIncrement(todayItem.getCommentsCount(), yesterdayItem == null ? null : yesterdayItem.getCommentsCount()));
                todayItem.setLikeCountInc(calcIncrement(todayItem.getLikeCount(), yesterdayItem == null ? null : yesterdayItem.getLikeCount()));
                todayItem.setRecommendCountInc(calcIncrement(todayItem.getRecommendCount(), yesterdayItem == null ? null : yesterdayItem.getRecommendCount()));
            }

            // 5. 批量插入/更新
            snapshotMapper.batchInsertOrUpdate(todayBatch);
            totalProcessed += todayBatch.size();
            lastId = todayBatch.get(todayBatch.size() - 1).getDetailsId();

            log.debug("已处理 {} 条（含增量计算）", totalProcessed);
            try {
                Thread.sleep(SLEEP_MILLIS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }

        log.info("每日快照任务完成，共处理 {} 条记录", totalProcessed);
    }


    public void saveFansWithIncrement() {
        log.info("【定时任务】开始保存粉丝快照并计算增量...");

        LocalDate today = LocalDate.now();
        LocalDate yesterday = today.minusDays(1);

        final int pageSize = 200;
        long current = 1;
        int totalSaved = 0;

        long total = richBrandAccountService.count();
        if (total == 0) {
            log.warn("账号表为空，跳过");
            return;
        }

        // 预加载昨日所有快照（用于快速查昨日粉丝数）
        Map<Long, Long> yesterdayFansMap = loadYesterdayFansMap(yesterday);

        while (true) {
            Page<RichBrandAccount> page = new Page<>(current, pageSize);
            Page<RichBrandAccount> result = richBrandAccountService.page(page, new QueryWrapper<>());

            if (result.getRecords().isEmpty()) break;

            List<RichBrandAccountExpandDailySnapshot> snapshots = new ArrayList<>();

            for (RichBrandAccount account : result.getRecords()) {
                if (account.getId() == null || account.getFans() == null) continue;

                Long todayFans = account.getFans();
                Long yesterdayFans = yesterdayFansMap.getOrDefault(account.getId(), 0L);
                long increment = todayFans - yesterdayFans;

                RichBrandAccountExpandDailySnapshot snap = new RichBrandAccountExpandDailySnapshot();
                snap.setAccountId(account.getId());
                snap.setPlatformType(account.getPlatformType());
                snap.setFansCount(todayFans);
                snap.setFansIncrement(increment); // ← 关键：计算增量
                snap.setSnapshotDate(yesterday);

                snapshots.add(snap);
            }

            if (!snapshots.isEmpty()) {
                expandSnapshotMapper.batchInsertOrUpdate(snapshots);
                totalSaved += snapshots.size();
            }

            if (current * pageSize >= total) break;
            current++;
        }

        log.info("【定时任务】粉丝快照+增量计算完成 | 日期: {}, 保存数量: {}", today, totalSaved);
    }

    /**
     * 加载昨日所有账号的粉丝数到内存 Map（accountId -> fansCount）
     */
    private Map<Long, Long> loadYesterdayFansMap(LocalDate yesterday) {
        List<RichBrandAccountExpandDailySnapshot> list = expandSnapshotMapper.selectList(
                new LambdaQueryWrapper<RichBrandAccountExpandDailySnapshot>()
                        .select(RichBrandAccountExpandDailySnapshot::getAccountId, RichBrandAccountExpandDailySnapshot::getFansCount)
                        .eq(RichBrandAccountExpandDailySnapshot::getSnapshotDate, yesterday)
        );

        return list.stream()
                .collect(Collectors.toMap(
                        RichBrandAccountExpandDailySnapshot::getAccountId,
                        RichBrandAccountExpandDailySnapshot::getFansCount,
                        (oldVal, newVal) -> oldVal // 理论上不会重复，但防万一
                ));
    }


    private long calcIncrement(Long today, Long yesterday) {
        long t = today != null ? today : 0L;
        long y = yesterday != null ? yesterday : 0L;
        long inc = t - y;
        return Math.max(0L, inc); // 防止负增长（按需调整）
    }
}
