package cn.cqxy.newec.brand.service.impl;

import cn.cqxy.newec.brand.entity.account.RichBrandAccount;
import cn.cqxy.newec.brand.mapper.account.RichBrandAccountMapper;
import cn.cqxy.newec.brand.service.DouYinService;
import cn.cqxy.newec.brand.service.RichBrandAccountService;
import cn.cqxy.newec.common.PublicEnums;
import cn.cqxy.newec.utils.SecurityUtil;
import cn.cqxy.newec.brand.vo.account.RichBrandAccountVo;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;

/**
 * 品宣账号矩阵表(RichBrandAccount)表服务实现类
 *
 * @author makejava
 * @since 2025-12-22 19:19:52
 */
@Slf4j
@Service
public class RichBrandAccountServiceImpl extends BaseServiceImpl<RichBrandAccount, RichBrandAccountVo>
    implements RichBrandAccountService {

    private final RichBrandAccountMapper richBrandAccountMapper;

    @Lazy
    @Resource
    private DouYinService douYinService;

    @Resource
    @Qualifier("topicTaskExecutor")
    private ExecutorService topicTaskExecutor;

    private final Set<Long> refreshingAvatarAccountIds = ConcurrentHashMap.newKeySet();

    public RichBrandAccountServiceImpl(RichBrandAccountMapper mapper) {
        super(mapper);
        this.richBrandAccountMapper = mapper;
    }

    @Override
    public Map<String, Object> pageByQuery(int pageNum, int pageSize, Map<String, Object> mapQuery, java.util.TreeMap<String, String> sorter) {
        Map<String, Object> result = super.pageByQuery(pageNum, pageSize, mapQuery, sorter);
        refreshMissingAvatarForPage(result);
        return result;
    }

    @Override
    public boolean save(RichBrandAccount entity) {
        if (entity == null
                || StrUtil.isBlank(entity.getPlatformType())
                || StrUtil.isBlank(entity.getUserId())) {
            return super.save(entity);
        }

        if (entity.getCreatedId() == null) {
            entity.setCreatedId(SecurityUtil.getCurrentUserId());
        }
        fillMissingDouyinProfile(entity);

        LambdaQueryWrapper<RichBrandAccount> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(RichBrandAccount::getPlatformType, entity.getPlatformType());
        queryWrapper.eq(RichBrandAccount::getUserId, entity.getUserId());
        RichBrandAccount existing = getOne(queryWrapper, false);
        if (existing == null) {
            return super.save(entity);
        }

        entity.setId(existing.getId());
        RichBrandAccount update = buildAccountUpdate(existing, entity);
        if (update == null) {
            return true;
        }
        return updateById(update);
    }

    @SuppressWarnings("unchecked")
    private void refreshMissingAvatarForPage(Map<String, Object> result) {
        if (result == null || !(result.get("list") instanceof List<?> records)) {
            return;
        }
        for (Object record : records) {
            if (!(record instanceof RichBrandAccountVo vo)
                    || !PublicEnums.PlatformType.DY.getCode().equals(vo.getPlatformType())
                    || StrUtil.isBlank(vo.getUserId())
                    || hasRealAvatar(vo.getAvatarUrl())) {
                continue;
            }

            if (vo.getId() == null || !refreshingAvatarAccountIds.add(vo.getId())) {
                continue;
            }
            submitRefreshMissingAvatar(vo.getId(), vo.getPlatformType(), vo.getUserId(), vo.getUserName());
        }
    }

    private void submitRefreshMissingAvatar(Long accountId, String platformType, String userId, String userName) {
        topicTaskExecutor.submit(() -> {
            try {
                RichBrandAccount account = new RichBrandAccount();
                account.setPlatformType(platformType);
                account.setUserId(userId);
                fillMissingDouyinProfile(account);
                if (StrUtil.isBlank(account.getAvatarUrl()) && StrUtil.isBlank(account.getAvatarImage())) {
                    return;
                }

                RichBrandAccount update = new RichBrandAccount();
                update.setId(accountId);
                update.setAvatarUrl(account.getAvatarUrl());
                update.setAvatarImage(account.getAvatarImage());
                if (StrUtil.isBlank(userName) && StrUtil.isNotBlank(account.getUserName())) {
                    update.setUserName(account.getUserName());
                }
                updateById(update);
            } catch (Exception e) {
                log.warn("刷新抖音账号头像失败, accountId={}, userId={}", accountId, userId, e);
            } finally {
                refreshingAvatarAccountIds.remove(accountId);
            }
        });
    }

    private void fillMissingDouyinProfile(RichBrandAccount account) {
        if (!PublicEnums.PlatformType.DY.getCode().equals(account.getPlatformType())
                || StrUtil.isBlank(account.getUserId())
                || (StrUtil.isNotBlank(account.getUserName()) && hasRealAvatar(account.getAvatarUrl()))) {
            return;
        }

        RichBrandAccount profile = douYinService.getUserDataByUid(account.getUserId(), "");
        if (profile == null || StrUtil.isBlank(profile.getUserName())) {
            profile = douYinService.getUserDataByShortId(account.getUserId());
        }
        if (profile == null || StrUtil.isBlank(profile.getUserName())) {
            profile = douYinService.getUserDataBySecUserId(account.getUserId());
        }
        if (profile == null) {
            return;
        }
        applyProfile(account, profile);
    }

    private boolean hasRealAvatar(String avatarUrl) {
        if (StrUtil.isBlank(avatarUrl)) {
            return false;
        }
        String value = avatarUrl.trim().toLowerCase();
        return (value.startsWith("http://") || value.startsWith("https://") || value.startsWith("data:image/"))
                && !value.contains("example.com/avatar")
                && !value.contains("placeholder")
                && !value.contains("default-avatar");
    }

    private RichBrandAccount buildAccountUpdate(RichBrandAccount existing, RichBrandAccount source) {
        RichBrandAccount update = new RichBrandAccount();
        update.setId(existing.getId());
        boolean changed = false;

        if (StrUtil.isNotBlank(source.getUserName()) && !source.getUserName().equals(existing.getUserName())) {
            update.setUserName(source.getUserName());
            changed = true;
        }
        if (StrUtil.isNotBlank(source.getAvatarUrl()) && !source.getAvatarUrl().equals(existing.getAvatarUrl())) {
            update.setAvatarUrl(source.getAvatarUrl());
            changed = true;
        }
        if (StrUtil.isNotBlank(source.getAvatarImage()) && !source.getAvatarImage().equals(existing.getAvatarImage())) {
            update.setAvatarImage(source.getAvatarImage());
            changed = true;
        }
        if (source.getFans() != null && !source.getFans().equals(existing.getFans())) {
            update.setFans(source.getFans());
            changed = true;
        }
        if (StrUtil.isNotBlank(source.getAccountType()) && !source.getAccountType().equals(existing.getAccountType())) {
            update.setAccountType(source.getAccountType());
            changed = true;
        }
        if (source.getPublishStatus() != null && !source.getPublishStatus().equals(existing.getPublishStatus())) {
            update.setPublishStatus(source.getPublishStatus());
            changed = true;
        }
        if (source.getTaskStatus() != null && !source.getTaskStatus().equals(existing.getTaskStatus())) {
            update.setTaskStatus(source.getTaskStatus());
            changed = true;
        }
        if (StrUtil.isNotBlank(source.getCookie()) && !source.getCookie().equals(existing.getCookie())) {
            update.setCookie(source.getCookie());
            changed = true;
        }
        if (StrUtil.isNotBlank(source.getMobile()) && !source.getMobile().equals(existing.getMobile())) {
            update.setMobile(source.getMobile());
            changed = true;
        }
        if (StrUtil.isNotBlank(source.getSpecialData()) && !source.getSpecialData().equals(existing.getSpecialData())) {
            update.setSpecialData(source.getSpecialData());
            changed = true;
        }
        if (source.getCreatedId() != null && !source.getCreatedId().equals(existing.getCreatedId())) {
            update.setCreatedId(source.getCreatedId());
            changed = true;
        }

        return changed ? update : null;
    }

    private void applyProfile(RichBrandAccount account, RichBrandAccount profile) {
        if (StrUtil.isBlank(account.getUserName()) && StrUtil.isNotBlank(profile.getUserName())) {
            account.setUserName(profile.getUserName());
        }
        if (StrUtil.isBlank(account.getAvatarUrl()) && StrUtil.isNotBlank(profile.getAvatarUrl())) {
            account.setAvatarUrl(profile.getAvatarUrl());
        }
        if (StrUtil.isBlank(account.getAvatarImage()) && StrUtil.isNotBlank(profile.getAvatarImage())) {
            account.setAvatarImage(profile.getAvatarImage());
        }
        if (account.getFans() == null && profile.getFans() != null) {
            account.setFans(profile.getFans());
        }
    }

    /**
     * 统计账号信息
     * @return
     */
    public HashMap<String, Object> statistics() {
        Long createId= SecurityUtil.getCurrentUserId();
        return richBrandAccountMapper.statistics(createId);
    }

    /**
     * 获取每个平台最近上线且在线的账号
     * @return
     */

    public List< HashMap<String,Object>> getPlatformLastOnlineAccount() {
        return richBrandAccountMapper.getPlatformLastOnlineAccount();
    }

    /**
     * 统计每个平台能发布的账号数
     * @return
     */
//    public List< HashMap<String,Object>> getPlatformPublishAccountCount(List<String> platformTypes) {
//        Long createId= SecurityUtil.getCurrentUserId();
//        return richBrandAccountMapper.getPlatformPublishAccountCount(createId,platformTypes);
//    }

    public List< HashMap<String,Object>> getPlatformPublishAccountCount(Long cteatedId, List<String> platformTypes) {
        if (null == cteatedId){
             cteatedId= SecurityUtil.getCurrentUserId();
        }
        return richBrandAccountMapper.getPlatformPublishAccountCount(cteatedId,platformTypes);
    }

    /**
     * 更新账号任务状态为需重新登录
     * @param accountId
     */
    public void updateTaskStatusToReLogin(Long  accountId) {

        if (accountId == null) {
            log.warn("无法更新 task_status，account 为null" );
            return;
        }
        RichBrandAccount update = new RichBrandAccount();
        update.setId(accountId);
        update.setTaskStatus(0); // 0: 请重新登录
        update.setPublishStatus(0);
        boolean success = updateById(update);
        if (success) {
            log.info("已更新账号 id={} 的 task_status 为 0（需重新登录）", accountId);
        } else {
            log.warn("更新账号 id={} 的 task_status 失败", accountId);
        }
    }

    public List<Map<String,Object>> getAccountByCurrentId() {
        LambdaQueryWrapper<RichBrandAccount> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.select( RichBrandAccount::getId , RichBrandAccount::getUserId,
                RichBrandAccount::getUserName, RichBrandAccount::getPlatformType,
                RichBrandAccount::getPublishStatus, RichBrandAccount::getTaskStatus,
                RichBrandAccount::getAvatarImage);
        queryWrapper.eq(RichBrandAccount::getCreatedId, SecurityUtil.getCurrentUserId());
        queryWrapper.orderByDesc(RichBrandAccount::getCreatedTime);
        queryWrapper.last("limit 500");
        return this.listMaps(queryWrapper);

    }

    /**
     * 根据发布内容id获取账号
     * @param publicDescBussId
     * @return
     */
    public List<RichBrandAccount> getAccountByPublicDescBussId(Long publicDescBussId, String platformType) {
        return richBrandAccountMapper.getAccountByPublicDescBussId(publicDescBussId,  platformType);
    }
}
