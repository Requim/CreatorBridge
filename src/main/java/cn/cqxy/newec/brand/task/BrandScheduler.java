package cn.cqxy.newec.brand.task;

import cn.cqxy.newec.brand.entity.RichBrandAccountExpandDailySnapshot;
import cn.cqxy.newec.brand.entity.RichBrandContentDailySnapshot;
import cn.cqxy.newec.brand.entity.RichBrandContentPublicDetails;
import cn.cqxy.newec.brand.entity.account.RichBrandAccount;
import cn.cqxy.newec.brand.mapper.RichBrandAccountExpandDailySnapshotMapper;
import cn.cqxy.newec.brand.mapper.RichBrandContentDailySnapshotMapper;
import cn.cqxy.newec.brand.service.DouYinService;
import cn.cqxy.newec.brand.service.KuaiShouService;
import cn.cqxy.newec.brand.service.RichBrandAccountService;
import cn.cqxy.newec.brand.service.RichBrandContentPublicDetailsService;
import cn.cqxy.newec.brand.service.XiaoHongShuService;
import cn.cqxy.newec.common.PublicEnums;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * @author 12515
 * @version 1.0
 * @date 2026/2/10 17:58
 * @description: TODO
 */
@Slf4j
@Component
public class BrandScheduler {
    @Resource
    private RedisTemplate<String, Object> redisTemplate;
    @Resource
    private DouYinService douYinService;
    @Resource
    private XiaoHongShuService xiaoHongShuService;
    @Resource
    private KuaiShouService kuaiShouService;
    @Resource
    private RichBrandContentPublicDetailsService richBrandContentPublicDetailsService;
    @Autowired
    private RichBrandAccountService richBrandAccountService;
    @Resource
    private RichBrandContentDailySnapshotMapper richBrandContentDailySnapshotMapper;
    @Resource
    private RichBrandAccountExpandDailySnapshotMapper brandAccountExpandDailySnapshotMapper;

    //这里执行很频繁，只处理redis中的任务
    @Scheduled(fixedRate = 60*1000,initialDelay = 60 * 1000) // 从上次任务开始算起，每1分钟执行,
    public void PublicDetailsAddInfo() {
        try {
            DyPublicDetailsAddInfo();
            XhsPublicDetailsAddInfo();
            KsPublicDetailsAddInfo();
        } catch (Exception e) {
            log.error("定时补充需要补充的发布详情信息  异常：{} - " + LocalDateTime.now(), e.getMessage());
        }
    }

    @Scheduled(fixedRate = 30*60*1000,initialDelay = 30*60*1000) // 从上次任务开始算起，每30分钟执行,
    public void UpdateInfo() {
        try {
            DyPublicDetailsUpdateInfo();
            XhsPublicDetailsUpdateInfo();
            XhsPublicDetailsUpdateInfoNoXsecToken();
            KsPublicDetailsUpdateInfo();
            log.info("定时更新发布详情的点赞等信息  完成 | 时间: {}", LocalDateTime.now());
        } catch (Exception e) {
            log.error("定时更新发布详情的点赞等信息  异常：{}" , e);
        }

        try {
            accountUpdateInfo();
            log.info("定时更新账号信息  完成 | 时间: {}", LocalDateTime.now());
        } catch (Exception e) {
            log.error("定时更新账号信息  异常：{}" , e);
        }

    }

    private void DyPublicDetailsAddInfo() {
        String key = "rick:dyPublicDetailsAdd";
        Set<Object> members = redisTemplate.opsForHash().keys(key);
        if (members == null || members.isEmpty()) {
            log.debug("无待补充的抖音作品详情");
            return;
        }

        List<String> stringList = members.stream()
                .map(Object::toString)
                .collect(Collectors.toList());

        HashMap<String, Object> reqData = new HashMap<>();
        reqData.put("ids", stringList);

        List<HashMap<String, Object>> awemeDetails = douYinService.getAwemeDetails(reqData);
        if (awemeDetails == null) {
            awemeDetails = Collections.emptyList();
        }

        // 构建成功ID集合
        Set<String> successIds = new HashSet<>();
        List<RichBrandContentPublicDetails> publicDetailsList = new ArrayList<>();

        for (HashMap<String, Object> detail : awemeDetails) {
            try {
                String awemeId = Objects.toString(detail.get("aweme_id"), "").trim();
                if (awemeId.isEmpty()) continue;

                successIds.add(awemeId);

                RichBrandContentPublicDetails pub = new RichBrandContentPublicDetails();
                pub.setPlatformContentId(awemeId);
                pub.setSharedCount(safeParseLong(detail.get("share_count"), 0L));
                pub.setCollectedCount(safeParseLong(detail.get("collect_count"), 0L));
                pub.setCommentsCount(safeParseLong(detail.get("comment_count"), 0L));
                pub.setLikeCount(safeParseLong(detail.get("digg_count"), 0L));
                pub.setContentUrl(Objects.toString(detail.get("share_url"), ""));

                publicDetailsList.add(pub);
            } catch (Exception e) {
                log.warn("解析抖音作品数据异常: {}", detail, e);
            }
        }

        // 批量更新数据库
        if (!publicDetailsList.isEmpty()) {
            richBrandContentPublicDetailsService.batchUpdateByPlatformContentIdWithBatch(publicDetailsList);
        }

        // 更新 Redis 重试状态
        for (String id : stringList) {
            if (successIds.contains(id)) {
                redisTemplate.opsForHash().delete(key, id); // 成功，移除
            } else {
                int retryCount = 0;
                if (redisTemplate.opsForHash().hasKey(key, id)) {
                    Object val = redisTemplate.opsForHash().get(key, id);
                    if (val instanceof Number) {
                        retryCount = ((Number) val).intValue();
                    }
                }

                if (retryCount >= 5) {
                    redisTemplate.opsForHash().delete(key, id);
                    log.warn("抖音作品 {} 补充详情失败已达5次，已放弃", id);
                } else {
                    redisTemplate.opsForHash().put(key, id, retryCount + 1);
                }
            }
        }

        log.info("抖音发布详情补充完成 | 请求ID数: {}, 成功数: {}, 时间: {}",
                stringList.size(), successIds.size(), LocalDateTime.now());
    }

    /**
     * 补充快手发布后暂缺的作品详情。
     */
    private void KsPublicDetailsAddInfo() {
        String key = "rick:ksPublicDetailsAdd";
        Set<Object> members = redisTemplate.opsForHash().keys(key);
        if (members == null || members.isEmpty()) {
            log.debug("无待补充的快手作品详情");
            return;
        }

        List<String> ids = members.stream().map(Object::toString).collect(Collectors.toList());
        HashMap<String, Object> reqData = new HashMap<>();
        reqData.put("ids", ids);
        List<HashMap<String, Object>> details = kuaiShouService.getAwemeDetails(reqData);
        List<RichBrandContentPublicDetails> updateList = buildKsPlatformContentUpdates(details);
        if (!updateList.isEmpty()) {
            richBrandContentPublicDetailsService.batchUpdateByPlatformContentIdWithBatch(updateList);
        }

        Set<String> successIds = updateList.stream()
                .map(RichBrandContentPublicDetails::getPlatformContentId)
                .collect(Collectors.toSet());
        refreshRetryHash(key, ids, successIds, "快手");
        log.info("快手发布详情补充完成 | 请求ID数: {}, 成功数: {}, 时间: {}",
                ids.size(), successIds.size(), LocalDateTime.now());
    }

    /**
     * 刷新作品详情补全队列的重试次数。
     *
     * @param key Redis Hash 键
     * @param ids 待处理作品ID
     * @param successIds 已成功作品ID
     * @param platformName 平台名称
     */
    private void refreshRetryHash(String key, List<String> ids, Set<String> successIds, String platformName) {
        for (String id : ids) {
            if (successIds.contains(id)) {
                redisTemplate.opsForHash().delete(key, id);
                continue;
            }
            int retryCount = 0;
            Object val = redisTemplate.opsForHash().get(key, id);
            if (val instanceof Number number) retryCount = number.intValue();
            if (retryCount >= 5) {
                redisTemplate.opsForHash().delete(key, id);
                log.warn("{}作品 {} 补充详情失败已达5次，已放弃", platformName, id);
            } else {
                redisTemplate.opsForHash().put(key, id, retryCount + 1);
            }
        }
    }

    private void accountUpdateInfo() {
        final int pageSize = 20;
        long current = 1;
        int totalUpdated = 0;

        // 先查总数，避免无效循环
        long total = richBrandAccountService.count();
        if (total == 0) {
            log.warn("账号表为空，跳过更新");
            return;
        }

        while (true) {
            Page<RichBrandAccount> page = new Page<>(current, pageSize);
            Page<RichBrandAccount> accountPage = richBrandAccountService.page(page, new QueryWrapper<>());

            List<RichBrandAccount> records = accountPage.getRecords();
            if (records.isEmpty()) {
                break; // 无更多数据
            }
            List<Long> ids = records.stream()
                    .map(RichBrandAccount::getId)
                    .collect(Collectors.toList());
            LambdaQueryWrapper<RichBrandAccountExpandDailySnapshot> lambdaQueryWrapper = new LambdaQueryWrapper<>();
            lambdaQueryWrapper.in(RichBrandAccountExpandDailySnapshot::getId, ids);

            lambdaQueryWrapper.eq(RichBrandAccountExpandDailySnapshot::getSnapshotDate,    LocalDate.now().minusDays(1));

            List<RichBrandAccountExpandDailySnapshot> richBrandAccountExpandDailySnapshots = brandAccountExpandDailySnapshotMapper.selectList(lambdaQueryWrapper);
            List<RichBrandAccount> updateAccounts = new ArrayList<>();

            for (RichBrandAccount account : records) {
                try {
                    RichBrandAccount updated = fetchAndUpdateAccount(account);
                    if (updated != null) {
                        List<RichBrandAccountExpandDailySnapshot>  list=  richBrandAccountExpandDailySnapshots.stream().filter(item -> item.getAccountId().equals(account.getId())).toList();
                        RichBrandAccountExpandDailySnapshot yesterdayItem=null;
                        if (!list.isEmpty()){
                            yesterdayItem = list.getFirst();
                        }
                        updated.setFansInc(calcIncrement(updated.getFans(), yesterdayItem == null ? null : yesterdayItem.getFansCount()));
                        updateAccounts.add(updated);
                    }
                } catch (Exception e) {
                    log.error("更新账号 [{}] 失败: {}", account.getId(), e.getMessage(), e);
                    // 可选：记录失败ID，后续重试
                }
            }

            if (!updateAccounts.isEmpty()) {
                // 注意：updateBatchById 要求实体必须有 @TableId
                richBrandAccountService.updateBatchById(updateAccounts);
                totalUpdated += updateAccounts.size();
            }


            // 判断是否最后一页
            if (current * pageSize >= total) {
                break;
            }
            current++;
        }

        log.info("账户信息更新完成 | 更新数量: {}, 总账号数: {}, 时间: {}",
                totalUpdated, total, LocalDateTime.now());
    }

    // 抽离平台处理逻辑
    private RichBrandAccount fetchAndUpdateAccount(RichBrandAccount account) {
        String platformType = account.getPlatformType();
        String specialData = account.getSpecialData();
        JSONObject json = StrUtil.isBlank(specialData) ? new JSONObject() : JSONUtil.parseObj(specialData);
        RichBrandAccount updateEntity = new RichBrandAccount();
        updateEntity.setId(account.getId()); // 必须设置 ID

        if (PublicEnums.PlatformType.DY.getCode().equals(platformType)) {
            String secUserId = json.getStr("sec_user_id");
            if (StrUtil.isBlank(secUserId)) {
                log.warn("抖音账号 {} 缺少 secUserId", account.getId());
                return null;
            }
            RichBrandAccount dyData = douYinService.getUserDataBySecUserIdDirect(secUserId);
            if (dyData == null) {
                log.warn("抖音 API 返回空数据 for 账号 {}", account.getId());
                return null;
            }
            // 只拷贝需要更新的字段（避免覆盖 platformType 等）
            copyRelevantFields(updateEntity, dyData);

        } else if (PublicEnums.PlatformType.XHS.getCode().equals(platformType)) {
            String userId = json.getStr("user_id");
            if (StrUtil.isBlank(userId)) {
                log.warn("小红书账号 {} 缺少 user_id", account.getId());
                return null;
            }
            RichBrandAccount xhsData = xiaoHongShuService.getUserDetail(userId);
            if (xhsData == null) {
                log.warn("小红书 API 返回空数据 for 账号 {}", account.getId());
                return null;
            }
            copyRelevantFields(updateEntity, xhsData);
        } else if (PublicEnums.PlatformType.KS.getCode().equals(platformType)) {
            String userId = StrUtil.blankToDefault(json.getStr("user_id"), account.getUserId());
            if (StrUtil.isBlank(userId)) {
                log.warn("快手账号 {} 缺少 user_id", account.getId());
                return null;
            }
            RichBrandAccount ksData = kuaiShouService.getUserDetail(userId, account.getCookie());
            if (ksData == null) {
                log.warn("快手 API 返回空数据 for 账号 {}", account.getId());
                return null;
            }
            copyRelevantFields(updateEntity, ksData);
        } else {
            log.debug("跳过不支持的平台: {}", platformType);
            return null;
        }

        return updateEntity;
    }

    // 安全拷贝字段（避免覆盖主键、平台类型等）
    private void copyRelevantFields(RichBrandAccount target, RichBrandAccount source) {
        // 示例：只更新昵称、粉丝数、头像等
        target.setFans(source.getFans());
        target.setAvatarImage(source.getAvatarImage());
        target.setAvatarUrl(source.getAvatarUrl());
    }
    private void XhsPublicDetailsAddInfo(){
        //定时补充抖音需要补充的发布详情信息
        String key = "rick:xhsPublicDetailsAdd";
        Set<Object> members = redisTemplate.opsForHash().keys(key);
        List<String> stringList = members.stream()
                .map(Object::toString)      // 或 item -> String.valueOf(item)
                .collect(Collectors.toList());

        if (stringList.isEmpty())
            return;
        List<HashMap<String, Object>> hashMapList = richBrandContentPublicDetailsService.selectWithAccountCookie(stringList, PublicEnums.PlatformType.XHS.getCode());
       if (hashMapList.isEmpty()){
           log.warn("定时补充小红书需要补充的发布详情信息,未查询到数据  作品ids：{} - " + LocalDateTime.now(), JSONUtil.toJsonStr(stringList));
           return;
       }
        Map<String, List<HashMap<String, Object>>> grouped = hashMapList.stream()
                .collect(Collectors.groupingBy(
                        map -> String.valueOf(map.get("account_id")) // 避免 null，统一转 String
                ));

        HashMap<String, Object> reqData = new HashMap<>();
        List<RichBrandContentPublicDetails> publicDetailsList=new ArrayList<>();
        for (Map.Entry<String, List<HashMap<String, Object>>> entry : grouped.entrySet()) {
            HashMap<String, Object> item = entry.getValue().get(0);
            //获取这个账号的所有作品id
            List<String> platformContentIds = entry.getValue().stream().map(item1 -> item1.get("platform_content_id").toString()).toList();
            reqData.clear();
            reqData.put("cookie", item.getOrDefault("cookie", ""));
            reqData.put("brandAccountId", item.getOrDefault("account_id", ""));
            List<HashMap<String, Object>> awemeDetails = xiaoHongShuService.getNoteList(reqData);
            if (awemeDetails == null) {
                log.warn("定时补充小红书需要补充的发布详情信息,  accountId：{} cookie失效 - " + LocalDateTime.now(), item.getOrDefault("account_id", ""));
                for (String id : platformContentIds) {
                    redisTemplate.opsForHash().delete(key, id);
                }
            } else if (awemeDetails.isEmpty()) {
                log.warn("定时补充小红书需要补充的发布详情信息,  accountId：{} 未查询到数据 - " + LocalDateTime.now(), item.getOrDefault("account_id", ""));
                for (String id : platformContentIds) {
                    Integer object = 0;
                    if (redisTemplate.opsForHash().hasKey(key, id)) {
                        object = (Integer) redisTemplate.opsForHash().get(key, id);
                    }
                    if (object > 5) {
                        redisTemplate.opsForHash().delete(key, id);
                    }
                }
            } else
//                noteMap.put("xsec_token",note.path("xsec_token").asText());
//            noteMap.put("comments_count",note.path("comments_count").asText());
//            noteMap.put("likes",note.path("likes").asText());
//            noteMap.put("share_count",note.path("share_count").asText());
//            noteMap.put("view_count",note.path("view_count").asText());
//            noteMap.put("collected_count",note.path("collected_count").asText());
//            noteMap.put("id",note.path("id").asText());
                for (HashMap<String, Object> awemeDetail : awemeDetails) {
                    String platform_content_id = awemeDetail.get("id").toString();
                    if (!stringList.contains(platform_content_id)){
                        continue;
                    }
                    redisTemplate.opsForHash().delete(key, platform_content_id);
                    stringList.remove(platform_content_id);

                    List<HashMap<String, Object>> list = entry.getValue().stream().filter(item1 -> item1.get("platform_content_id").equals(platform_content_id)).toList();
                    if ( list.isEmpty()){
                        log.warn("定时补充小红书需要补充的发布详情信息,  platform_content_id：{} 未找到到数据 " , platform_content_id );
                    }
                    RichBrandContentPublicDetails publicDetails = new RichBrandContentPublicDetails();
                    publicDetails.setId(safeParseLong(list.getFirst().get("id").toString(),0l));
                    publicDetails.setPlatformContentId(awemeDetail.get("id").toString());
                    publicDetails.setSharedCount(safeParseLong(awemeDetail.get("share_count").toString(),0l));
                    publicDetails.setCollectedCount(safeParseLong(awemeDetail.get("collected_count").toString(),0l));
                    publicDetails.setCommentsCount(safeParseLong(awemeDetail.get("comments_count").toString(),0l));
                    publicDetails.setLikeCount(safeParseLong(awemeDetail.get("likes").toString(),0l));
                    publicDetails.setXsecToken(awemeDetail.get("xsec_token").toString());
                    publicDetailsList.add(publicDetails);
                }

        }
        log.info("定时补充小红书需要补充的发布详情信息,  更新数据条数：{} ,数据详情：{}  " , publicDetailsList.size(),JSONUtil.toJsonStr(publicDetailsList));
        richBrandContentPublicDetailsService.updateBatchById(publicDetailsList);
        Integer object=0;
        for (String id : stringList) {
            if (redisTemplate.opsForHash().hasKey(key, id)) {
                object = (Integer) redisTemplate.opsForHash().get(key, id);
            }
            if (object > 5) {
                redisTemplate.opsForHash().delete(key, id);
            }
            object++;
            redisTemplate.opsForHash().put(key, id,object);
        }
        System.out.println("定时补充小红书需要补充的发布详情信息 - " + LocalDateTime.now());
    }

    private void DyPublicDetailsUpdateInfo() {
        log.info("抖音定时更新发布详情的点赞等信息 - " + LocalDateTime.now());
        LambdaQueryWrapper<RichBrandContentPublicDetails> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(RichBrandContentPublicDetails::getIsDel, 0)
                .eq(RichBrandContentPublicDetails::getPlatformType, PublicEnums.PlatformType.DY.getCode())
                .isNotNull(RichBrandContentPublicDetails::getPlatformContentId)
                .ne(RichBrandContentPublicDetails::getPlatformContentId, "")
                .orderByDesc(RichBrandContentPublicDetails::getId);

        final int pageSize = 20;
        long currentPage = 1;
        int totalUpdated = 0;

        while (true) {
            Page<RichBrandContentPublicDetails> page = new Page<>(currentPage, pageSize);
            Page<RichBrandContentPublicDetails> pageResult = richBrandContentPublicDetailsService.page(page, queryWrapper);
            List<RichBrandContentPublicDetails> records = pageResult.getRecords();

            if (records.isEmpty()) {
                break; // 无更多数据
            }

            // 构建当前页的 platformContentId -> entity 映射
            Map<String, RichBrandContentPublicDetails> idToEntityMap = records.stream()
                    .collect(Collectors.toMap(
                            RichBrandContentPublicDetails::getPlatformContentId,
                            Function.identity(),
                            (existing, replacement) -> existing // 防重复 key，取第一个
                    ));

            List<String> contentIds = new ArrayList<>(idToEntityMap.keySet());
            if (contentIds.isEmpty()) {
                currentPage++;
                continue;
            }

            // 调用抖音接口
            HashMap<String, Object> reqData = new HashMap<>();
            reqData.put("ids", contentIds);
            List<HashMap<String, Object>> awemeDetails = douYinService.getAwemeDetails(reqData);

            List<RichBrandContentPublicDetails> updateList = new ArrayList<>();
            LambdaQueryWrapper<RichBrandContentDailySnapshot> lambdaQueryWrapper = new LambdaQueryWrapper<>();
            lambdaQueryWrapper.in(RichBrandContentDailySnapshot::getPlatformContentId, idToEntityMap.keySet());

            lambdaQueryWrapper.eq(RichBrandContentDailySnapshot::getSnapshotDate,    LocalDate.now().minusDays(1));

            List<RichBrandContentDailySnapshot> richBrandContentDailySnapshots = richBrandContentDailySnapshotMapper.selectList(lambdaQueryWrapper);
            if (awemeDetails != null) {
                for (HashMap<String, Object> detail : awemeDetails) {
                    String awemeId = Objects.toString(detail.get("aweme_id"), "").trim();
                    if (awemeId.isEmpty()) continue;

                    RichBrandContentPublicDetails original = idToEntityMap.get(awemeId);
                    if (original == null) {
                        // 抖音返回了不在当前页的ID（理论上不该发生，但安全起见跳过）
                        continue;
                    }

                    RichBrandContentPublicDetails updated = new RichBrandContentPublicDetails();
                    updated.setId(original.getId());
                    updated.setPlatformContentId(awemeId);
                    updated.setSharedCount(safeParseLong(detail.get("share_count"), 0L));
                    updated.setCollectedCount(safeParseLong(detail.get("collect_count"), 0L));
                    updated.setCommentsCount(safeParseLong(detail.get("comment_count"), 0L));
                    updated.setLikeCount(safeParseLong(detail.get("digg_count"), 0L));
                    updated.setRecommendCount(safeParseLong(detail.get("recommend_count"), 0L));
                    updated.setViewCount(safeParseLong(detail.get("play_count"), 0L));
                    updated.setContentUrl(detail.get("share_url").toString());
                    // 注意：不要设置未变更字段（如 contentUrl），避免覆盖
                    List<RichBrandContentDailySnapshot>  richBrandContentDailySnapshotList=  richBrandContentDailySnapshots.stream().filter(item -> item.getPlatformContentId().equals(awemeId)).toList();
                    RichBrandContentDailySnapshot yesterdayItem=null;
                    if (richBrandContentDailySnapshotList.size() > 0){
                        yesterdayItem = richBrandContentDailySnapshotList.get(0);
                    }

                    updated.setRecommendCountInc(calcIncrement(updated.getRecommendCount(), yesterdayItem == null ? null : yesterdayItem.getRecommendCount()));
                    updated.setSharedCountInc(calcIncrement(updated.getSharedCount(), yesterdayItem == null ? null : yesterdayItem.getSharedCount()));
                    updated.setViewCountInc(calcIncrement(updated.getViewCount(), yesterdayItem == null ? null : yesterdayItem.getViewCount()));
                    updated.setCollectedCountInc(calcIncrement(updated.getCollectedCount(), yesterdayItem == null ? null : yesterdayItem.getCollectedCount()));
                    updated.setCommentsCountInc(calcIncrement(updated.getCommentsCount(), yesterdayItem == null ? null : yesterdayItem.getCommentsCount()));
                    updated.setLikeCountInc(calcIncrement(updated.getLikeCount(), yesterdayItem == null ? null : yesterdayItem.getLikeCount()));
                    updated.setRecommendCountInc(calcIncrement(updated.getRecommendCount(), yesterdayItem == null ? null : yesterdayItem.getRecommendCount()));
                    updateList.add(updated);
                }
            }

            if (!updateList.isEmpty()) {
                richBrandContentPublicDetailsService.updateBatchById(updateList);
                totalUpdated += updateList.size();
            }

            currentPage++;

            // 可选：防止请求过于频繁，加短暂休眠（如抖音有 QPS 限制）
            try {
                Thread.sleep(100);
            } catch (InterruptedException e) {
                throw new RuntimeException(e);
            }
        }

        log.info("抖音发布详情定时更新完成，共更新 {} 条记录", totalUpdated);
    }

    /**
     * 定时更新快手发布详情的互动数据。
     */
    private void KsPublicDetailsUpdateInfo() {
        log.info("快手定时更新发布详情的点赞等信息 - " + LocalDateTime.now());
        LambdaQueryWrapper<RichBrandContentPublicDetails> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(RichBrandContentPublicDetails::getIsDel, 0)
                .eq(RichBrandContentPublicDetails::getPlatformType, PublicEnums.PlatformType.KS.getCode())
                .isNotNull(RichBrandContentPublicDetails::getPlatformContentId)
                .ne(RichBrandContentPublicDetails::getPlatformContentId, "")
                .orderByDesc(RichBrandContentPublicDetails::getId);

        final int pageSize = 20;
        long currentPage = 1;
        int totalUpdated = 0;
        while (true) {
            Page<RichBrandContentPublicDetails> page = new Page<>(currentPage, pageSize);
            List<RichBrandContentPublicDetails> records =
                    richBrandContentPublicDetailsService.page(page, queryWrapper).getRecords();
            if (records.isEmpty()) break;

            HashMap<String, Object> reqData = new HashMap<>();
            reqData.put("ids", records.stream().map(RichBrandContentPublicDetails::getPlatformContentId).toList());
            List<HashMap<String, Object>> details = kuaiShouService.getAwemeDetails(reqData);
            List<RichBrandContentPublicDetails> updateList = buildKsRecordUpdates(records, details);
            if (!updateList.isEmpty()) {
                richBrandContentPublicDetailsService.updateBatchById(updateList);
                totalUpdated += updateList.size();
            }
            currentPage++;
            sleepQuietly(100);
        }
        log.info("快手发布详情定时更新完成，共更新 {} 条记录", totalUpdated);
    }

    private void XhsPublicDetailsUpdateInfo() {
        log.info("小红书定时更新发布详情的点赞等信息 - " + LocalDateTime.now());
        LambdaQueryWrapper<RichBrandContentPublicDetails> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(RichBrandContentPublicDetails::getIsDel, 0)
                .eq(RichBrandContentPublicDetails::getPlatformType, PublicEnums.PlatformType.XHS.getCode())
                .isNotNull(RichBrandContentPublicDetails::getPlatformContentId)
                .isNotNull(RichBrandContentPublicDetails::getXsecToken)
                .ne(RichBrandContentPublicDetails::getPlatformContentId, "")
                .ne(RichBrandContentPublicDetails::getXsecToken, "")
                .orderByDesc(RichBrandContentPublicDetails::getId);

        final int pageSize = 20;
        long currentPage = 1;
        int totalUpdated = 0;

        while (true) {
            Page<RichBrandContentPublicDetails> page = new Page<>(currentPage, pageSize);
            Page<RichBrandContentPublicDetails> pageResult = richBrandContentPublicDetailsService.page(page, queryWrapper);
            List<RichBrandContentPublicDetails> records = pageResult.getRecords();

            if (records.isEmpty()) {
                break; // 无更多数据
            }
            List<String> PlatformContentIdList = records.stream().map(item -> item.getPlatformContentId()).toList();
            LambdaQueryWrapper<RichBrandContentDailySnapshot> lambdaQueryWrapper = new LambdaQueryWrapper<>();
            lambdaQueryWrapper.in(RichBrandContentDailySnapshot::getPlatformContentId, PlatformContentIdList);

            lambdaQueryWrapper.eq(RichBrandContentDailySnapshot::getSnapshotDate,    LocalDate.now().minusDays(1));

            List<RichBrandContentDailySnapshot> richBrandContentDailySnapshots = richBrandContentDailySnapshotMapper.selectList(lambdaQueryWrapper);
            List<RichBrandContentPublicDetails> updateList = new ArrayList<>();
            //暂时轮训，如果没问题，在改成多线程并发请求
            for (RichBrandContentPublicDetails details : records){
                HashMap<String, Object> reqData = new HashMap<>();
                reqData.put("note_id", details.getPlatformContentId());
                reqData.put("xsec_token", details.getXsecToken());
                HashMap<String, Object> awemeDetails = xiaoHongShuService.getNoteDetail(reqData);
//                noteMap.put("xsec_token", note.path("xsec_token").asText());
//                noteMap.put("comments_count", StrUtil.isBlank(note.path("comments_count").asText()) ? "0" : note.path("comments_count").asText());
//                noteMap.put("likes", StrUtil.isBlank(note.path("liked_count").asText()) ? "0" : note.path("liked_count").asText());
//                noteMap.put("share_count", StrUtil.isBlank(note.path("share_count").asText()) ? "0" : note.path("share_count").asText());
//                //noteMap.put("view_count", note.path("view_count").asText()); 没有这个字段
//                noteMap.put("collected_count", StrUtil.isBlank(note.path("collected_count").asText()) ? "0" : note.path("collected_count").asText());
//                noteMap.put("id", note_id);
                if (awemeDetails != null) {
                    RichBrandContentPublicDetails updated = new RichBrandContentPublicDetails();
                    updated.setId(details.getId());
                    updated.setPlatformContentId(details.getPlatformContentId());
                    updated.setSharedCount(safeParseLong(awemeDetails.get("share_count"), 0L));
                    updated.setCollectedCount(safeParseLong(awemeDetails.get("collected_count"), 0L));
                    updated.setCommentsCount(safeParseLong(awemeDetails.get("comments_count"), 0L));
                    updated.setLikeCount(safeParseLong(awemeDetails.get("likes"), 0L));

                    List<RichBrandContentDailySnapshot>  richBrandContentDailySnapshotList=  richBrandContentDailySnapshots.stream().filter(item -> item.getPlatformContentId().equals(details.getPlatformContentId())).toList();
                    RichBrandContentDailySnapshot yesterdayItem=null;
                    if (!richBrandContentDailySnapshotList.isEmpty()){
                        yesterdayItem = richBrandContentDailySnapshotList.get(0);
                    }
                    updated.setRecommendCountInc(calcIncrement(updated.getRecommendCount(), yesterdayItem == null ? null : yesterdayItem.getRecommendCount()));
                    updated.setSharedCountInc(calcIncrement(updated.getSharedCount(), yesterdayItem == null ? null : yesterdayItem.getSharedCount()));
                    updated.setViewCountInc(calcIncrement(updated.getViewCount(), yesterdayItem == null ? null : yesterdayItem.getViewCount()));
                    updated.setCollectedCountInc(calcIncrement(updated.getCollectedCount(), yesterdayItem == null ? null : yesterdayItem.getCollectedCount()));
                    updated.setCommentsCountInc(calcIncrement(updated.getCommentsCount(), yesterdayItem == null ? null : yesterdayItem.getCommentsCount()));
                    updated.setLikeCountInc(calcIncrement(updated.getLikeCount(), yesterdayItem == null ? null : yesterdayItem.getLikeCount()));
                    updated.setRecommendCountInc(calcIncrement(updated.getRecommendCount(), yesterdayItem == null ? null : yesterdayItem.getRecommendCount()));

                    updateList.add( updated);
                }
            }

            if (!updateList.isEmpty()) {
                richBrandContentPublicDetailsService.updateBatchById(updateList);
                totalUpdated += updateList.size();
            }

            currentPage++;

            // 可选：防止请求过于频繁，加短暂休眠（如有 QPS 限制）
            try {
                Thread.sleep(100);
            } catch (InterruptedException e) {
                throw new RuntimeException(e);
            }
        }
        log.info("小红书发布详情定时更新完成，共更新 {} 条记录", totalUpdated);

    }

    /**
     * 小红书发布详情定时更新NoXsecToken的点赞等数据
     */
    private void XhsPublicDetailsUpdateInfoNoXsecToken() {
        log.info("小红书定时更新发布详情的点赞等信息NoXsecToken" + LocalDateTime.now());
        LambdaQueryWrapper<RichBrandContentPublicDetails> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(RichBrandContentPublicDetails::getIsDel, 0)
                .eq(RichBrandContentPublicDetails::getPlatformType, PublicEnums.PlatformType.XHS.getCode())
                .isNotNull(RichBrandContentPublicDetails::getPlatformContentId)
                .ne(RichBrandContentPublicDetails::getPlatformContentId, "")
                .and(w -> w.isNull(RichBrandContentPublicDetails::getXsecToken)
                        .or()
                        .eq(RichBrandContentPublicDetails::getXsecToken, ""))
                .orderByDesc(RichBrandContentPublicDetails::getId);

        final int pageSize = 50;
        long currentPage = 1;
        int totalUpdated = 0;
        final long maxPages = 1000; // 防止无限循环

        while (currentPage <= maxPages) {
            Page<RichBrandContentPublicDetails> page = new Page<>(currentPage, pageSize);
            Page<RichBrandContentPublicDetails> pageResult = richBrandContentPublicDetailsService.page(page, queryWrapper);
            List<RichBrandContentPublicDetails> records = pageResult.getRecords();

            if (records.isEmpty()) {
                break;
            }

            // 按 accountId 分组
            Map<Long, List<RichBrandContentPublicDetails>> groupedByAccount = records.stream()
                    .filter(r -> r.getAccountId() != null)
                    .collect(Collectors.groupingBy(RichBrandContentPublicDetails::getAccountId));

            if (groupedByAccount.isEmpty()) {
                currentPage++;
                continue;
            }

            // 查询有效的账号
            LambdaQueryWrapper<RichBrandAccount> accountWrapper = new LambdaQueryWrapper<>();
            accountWrapper.eq(RichBrandAccount::getPublishStatus, 1)
                    .eq(RichBrandAccount::getTaskStatus, 1)
                    .in(RichBrandAccount::getId, groupedByAccount.keySet());

            List<RichBrandAccount> validAccounts = richBrandAccountService.list(accountWrapper);
            Map<Long, RichBrandAccount> accountMap = validAccounts.stream()
                    .collect(Collectors.toMap(RichBrandAccount::getId, Function.identity()));

            // 遍历每个账号
            for (Map.Entry<Long, List<RichBrandContentPublicDetails>> entry : groupedByAccount.entrySet()) {
                Long accountId = entry.getKey();
                RichBrandAccount account = accountMap.get(accountId);
                if (account == null) continue;

                List<RichBrandContentPublicDetails> contentList = entry.getValue();
                List<String> noteIds = contentList.stream()
                        .map(RichBrandContentPublicDetails::getPlatformContentId)
                        .filter(Objects::nonNull)
                        .collect(Collectors.toList());

                if (noteIds.isEmpty()) continue;

                // 调用小红书接口（假设 getNoteList 支持批量）
                HashMap<String, Object> reqData = new HashMap<>();
                reqData.put("cookie", account.getCookie());
                reqData.put("brandAccountId", accountId);

                List<HashMap<String, Object>> noteDetails = xiaoHongShuService.getNoteList(reqData);
                if (noteDetails == null) noteDetails = Collections.emptyList();

                // 构建 noteId -> detail 映射
                Map<String, HashMap<String, Object>> noteIdToDetail = noteDetails.stream()
                        .filter(detail -> detail.get("id") != null)
                        .collect(Collectors.toMap(
                                detail -> detail.get("id").toString(),
                                Function.identity(),
                                (old, latest) -> latest
                        ));

                // 准备更新列表
                List<RichBrandContentPublicDetails> updateBatch = new ArrayList<>();
                for (RichBrandContentPublicDetails content : contentList) {
                    String noteId = content.getPlatformContentId();
                    HashMap<String, Object> detail = noteIdToDetail.get(noteId);
                    if (detail == null) continue;

                    RichBrandContentPublicDetails updated = new RichBrandContentPublicDetails();
                    updated.setId(content.getId());
                    updated.setPlatformContentId(noteId);
                    updated.setSharedCount(safeParseLong(detail.get("share_count"), 0L));
                    updated.setCollectedCount(safeParseLong(detail.get("collected_count"), 0L));
                    updated.setCommentsCount(safeParseLong(detail.get("comments_count"), 0L));
                    updated.setLikeCount(safeParseLong(detail.get("likes"), 0L));
                    updated.setXsecToken(Objects.toString(detail.get("xsec_token"), ""));

                    updateBatch.add(updated);
                }

                if (!updateBatch.isEmpty()) {
                    richBrandContentPublicDetailsService.updateBatchById(updateBatch);
                    totalUpdated += updateBatch.size();
                }

                // 防止请求过快
                try {
                    Thread.sleep(200);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }

            currentPage++;
        }

        log.info("小红书发布详情定时更新和补充完成，共更新 {} 条记录", totalUpdated);
    }

    /**
     * 构建按平台作品ID批量更新的快手详情列表。
     *
     * @param details 快手详情字段
     * @return 发布详情更新列表
     */
    private List<RichBrandContentPublicDetails> buildKsPlatformContentUpdates(List<HashMap<String, Object>> details) {
        List<RichBrandContentPublicDetails> updateList = new ArrayList<>();
        if (details == null || details.isEmpty()) return updateList;
        for (HashMap<String, Object> detail : details) {
            String contentId = Objects.toString(detail.get("photo_id"), "").trim();
            if (contentId.isEmpty()) continue;
            RichBrandContentPublicDetails updated = new RichBrandContentPublicDetails();
            updated.setPlatformContentId(contentId);
            applyKsDetailMetrics(updated, detail);
            updateList.add(updated);
        }
        return updateList;
    }

    /**
     * 构建按数据库ID更新的快手详情列表。
     *
     * @param records 数据库记录
     * @param details 快手详情字段
     * @return 发布详情更新列表
     */
    private List<RichBrandContentPublicDetails> buildKsRecordUpdates(
            List<RichBrandContentPublicDetails> records,
            List<HashMap<String, Object>> details) {
        Map<String, HashMap<String, Object>> detailMap = detailMapByKsId(details);
        List<RichBrandContentPublicDetails> updateList = new ArrayList<>();
        for (RichBrandContentPublicDetails record : records) {
            HashMap<String, Object> detail = detailMap.get(record.getPlatformContentId());
            if (detail == null) continue;
            RichBrandContentPublicDetails updated = new RichBrandContentPublicDetails();
            updated.setId(record.getId());
            updated.setPlatformContentId(record.getPlatformContentId());
            applyKsDetailMetrics(updated, detail);
            updateList.add(updated);
        }
        return updateList;
    }

    /**
     * 将快手详情字段回填到发布详情实体。
     *
     * @param updated 发布详情实体
     * @param detail 快手详情字段
     */
    private void applyKsDetailMetrics(RichBrandContentPublicDetails updated, HashMap<String, Object> detail) {
        updated.setSharedCount(safeParseLong(detail.get("share_count"), 0L));
        updated.setCollectedCount(safeParseLong(detail.get("collect_count"), 0L));
        updated.setCommentsCount(safeParseLong(detail.get("comment_count"), 0L));
        updated.setLikeCount(safeParseLong(detail.get("digg_count"), 0L));
        updated.setViewCount(safeParseLong(detail.get("play_count"), 0L));
        updated.setRecommendCount(safeParseLong(detail.get("recommend_count"), 0L));
        String contentUrl = Objects.toString(detail.get("share_url"), "");
        if (StrUtil.isNotBlank(contentUrl)) updated.setContentUrl(contentUrl);
    }

    /**
     * 将快手详情列表索引为作品ID到详情的映射。
     *
     * @param details 快手详情字段
     * @return 作品ID到详情的映射
     */
    private Map<String, HashMap<String, Object>> detailMapByKsId(List<HashMap<String, Object>> details) {
        if (details == null) return Collections.emptyMap();
        return details.stream()
                .filter(detail -> StrUtil.isNotBlank(Objects.toString(detail.get("photo_id"), "")))
                .collect(Collectors.toMap(
                        detail -> Objects.toString(detail.get("photo_id"), ""),
                        Function.identity(),
                        (old, latest) -> latest
                ));
    }

    /**
     * 低频调度请求间隔等待。
     *
     * @param millis 等待毫秒数
     */
    private void sleepQuietly(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private long safeParseLong(Object value, long defaultValue) {
        if (value == null) return defaultValue;
        try {
            return Long.parseLong(value.toString().trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    private long calcIncrement(Long today, Long yesterday) {
        long t = today != null ? today : 0L;
        long y = yesterday != null ? yesterday : 0L;
        long inc = t - y;
        return inc;
       // return Math.max(0L, inc); // 防止负增长（按需调整）
    }
}
