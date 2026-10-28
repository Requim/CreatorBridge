package cn.cqxy.newec.brand.service.impl;

import cn.cqxy.newec.brand.bo.account.AccountOnlyBindRequest;
import cn.cqxy.newec.brand.entity.account.RichBrandAccount;
import cn.cqxy.newec.brand.service.AccountOnlyBindService;
import cn.cqxy.newec.brand.service.DouYinService;
import cn.cqxy.newec.brand.service.RichBrandAccountService;
import cn.cqxy.newec.common.PublicEnums;
import cn.cqxy.newec.common.base.response.BaseEnums;
import cn.cqxy.newec.common.exception.ServiceException;
import cn.cqxy.newec.utils.SecurityUtil;
import cn.cqxy.newec.utils.UserProfileAnalyzeUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Bind or unbind account ids without platform login.
 */
@Service
public class AccountOnlyBindServiceImpl implements AccountOnlyBindService {

    private static final Pattern ACCOUNT_ID_SPLITTER = Pattern.compile("[,\\s\\uFF0C]+");

    @Resource
    private RichBrandAccountService richBrandAccountService;
    @Resource
    private UserProfileAnalyzeUtil userProfileAnalyzeUtil;
    @Resource
    private DouYinService douYinService;

    @Override
    public List<RichBrandAccount> onlyBind(String platformType, String accountIds) {
        return onlyBind(platformType, parseRequiredAccountItems(accountIds));
    }

    @Override
    public List<RichBrandAccount> onlyBind(String platformType, List<AccountOnlyBindRequest.AccountItem> accountItems) {
        String cleanPlatformType = validatePlatformType(platformType);
        Long currentUserId = requireCurrentUserId();
        List<AccountOnlyBindRequest.AccountItem> items = validateAccountItems(accountItems);

        List<RichBrandAccount> result = new ArrayList<>();

        for (AccountOnlyBindRequest.AccountItem item : items) {
            String userId = item.userId().trim();
            RichBrandAccount account = new RichBrandAccount();
            account.setPlatformType(cleanPlatformType);
            account.setUserId(userId);
            fillImportedProfile(item, account);
            fillDouyinProfile(cleanPlatformType, item, account);
            setDouyinSpecialData(item, cleanPlatformType, account);

            RichBrandAccount exist = findExistingAccount(currentUserId, cleanPlatformType, userId, account.getUserId());
            if (exist != null) {
                refreshExistingProfile(exist, account, userId, currentUserId);
                result.add(exist);
                continue;
            }

            account.setPublishStatus(0);
            account.setTaskStatus(0);
            account.setCookie("");
            account.setCreatedId(currentUserId);

            boolean saved = richBrandAccountService.save(account);
            if (!saved) {
                throw new ServiceException(BaseEnums.FAILURE_BUSINESS, "账号绑定失败");
            }
            result.add(account);
        }

        submitCurrentDouyinAccountsAnalyze(cleanPlatformType, currentUserId);

        return result;
    }

    @Override
    public List<RichBrandAccount> unbind(String platformType, String accountIds) {
        String cleanPlatformType = validatePlatformType(platformType);
        Long currentUserId = requireCurrentUserId();
        Set<String> userIds = parseRequiredAccountIds(accountIds);

        LambdaQueryWrapper<RichBrandAccount> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(RichBrandAccount::getCreatedId, currentUserId);
        queryWrapper.eq(RichBrandAccount::getPlatformType, cleanPlatformType);
        queryWrapper.in(RichBrandAccount::getUserId, userIds);

        List<RichBrandAccount> existingAccounts = richBrandAccountService.list(queryWrapper);
        if (existingAccounts == null || existingAccounts.isEmpty()) {
            return List.of();
        }

        List<Long> ids = existingAccounts.stream()
                .map(RichBrandAccount::getId)
                .filter(Objects::nonNull)
                .toList();
        if (!ids.isEmpty() && !richBrandAccountService.removeBatchByIds(ids)) {
            throw new ServiceException(BaseEnums.FAILURE_BUSINESS, "取消绑定失败");
        }

        submitCurrentDouyinAccountsAnalyze(cleanPlatformType, currentUserId);

        return existingAccounts;
    }

    private String validatePlatformType(String platformType) {
        if (StrUtil.isBlank(platformType)) {
            throw new ServiceException(BaseEnums.FAILURE_PARAMS, "平台类型不能为空");
        }

        String cleanPlatformType = platformType.trim();
        if (!PublicEnums.PlatformType.DY.getCode().equals(cleanPlatformType)
                && !PublicEnums.PlatformType.KS.getCode().equals(cleanPlatformType)
                && !PublicEnums.PlatformType.XHS.getCode().equals(cleanPlatformType)) {
            throw new ServiceException(BaseEnums.FAILURE_PARAMS, "平台类型错误");
        }
        return cleanPlatformType;
    }

    private Long requireCurrentUserId() {
        Long currentUserId = SecurityUtil.getCurrentUserId();
        if (currentUserId == null) {
            throw new ServiceException(BaseEnums.UN_AUTHORIZATION, "请先登录");
        }
        return currentUserId;
    }

    private Set<String> parseRequiredAccountIds(String accountIds) {
        if (StrUtil.isBlank(accountIds)) {
            throw new ServiceException(BaseEnums.FAILURE_PARAMS, "账号ID不能为空");
        }

        Set<String> userIds = new LinkedHashSet<>();
        for (String item : ACCOUNT_ID_SPLITTER.split(accountIds.trim())) {
            if (StrUtil.isNotBlank(item)) {
                userIds.add(item.trim());
            }
        }
        if (userIds.isEmpty()) {
            throw new ServiceException(BaseEnums.FAILURE_PARAMS, "账号ID不能为空");
        }
        return userIds;
    }

    private List<AccountOnlyBindRequest.AccountItem> parseRequiredAccountItems(String accountIds) {
        return parseRequiredAccountIds(accountIds).stream()
                .map(userId -> new AccountOnlyBindRequest.AccountItem(userId, null, null, null, null))
                .toList();
    }

    private List<AccountOnlyBindRequest.AccountItem> validateAccountItems(List<AccountOnlyBindRequest.AccountItem> accountItems) {
        if (accountItems == null || accountItems.isEmpty()) {
            throw new ServiceException(BaseEnums.FAILURE_PARAMS, "璐﹀彿ID涓嶈兘涓虹┖");
        }
        List<AccountOnlyBindRequest.AccountItem> items = accountItems.stream()
                .filter(Objects::nonNull)
                .filter(item -> StrUtil.isNotBlank(item.userId()))
                .toList();
        if (items.isEmpty()) {
            throw new ServiceException(BaseEnums.FAILURE_PARAMS, "璐﹀彿ID涓嶈兘涓虹┖");
        }
        return items;
    }

    private RichBrandAccount findExistingAccount(Long currentUserId, String platformType, String inputUserId, String profileUserId) {
        LambdaQueryWrapper<RichBrandAccount> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(RichBrandAccount::getPlatformType, platformType);
        queryWrapper.and(wrapper -> {
            wrapper.eq(RichBrandAccount::getUserId, inputUserId);
            if (StrUtil.isNotBlank(profileUserId) && !profileUserId.equals(inputUserId)) {
                wrapper.or().eq(RichBrandAccount::getUserId, profileUserId);
            }
        });
        return richBrandAccountService.getOne(queryWrapper, false);
    }

    private void fillImportedProfile(AccountOnlyBindRequest.AccountItem item, RichBrandAccount account) {
        if (item == null) {
            return;
        }
        if (StrUtil.isNotBlank(item.userName())) {
            account.setUserName(item.userName().trim());
        }
        if (StrUtil.isNotBlank(item.avatarUrl())) {
            account.setAvatarUrl(item.avatarUrl().trim());
        }
        if (StrUtil.isNotBlank(item.avatarImage())) {
            account.setAvatarImage(item.avatarImage().trim());
        }
    }

    private void fillDouyinProfile(String platformType, AccountOnlyBindRequest.AccountItem item, RichBrandAccount account) {
        if (douYinService == null || !PublicEnums.PlatformType.DY.getCode().equals(platformType)) {
            return;
        }
        String userId = item.userId().trim();
        RichBrandAccount profile = douYinService.getUserDataByUid(userId, "");
        if (profile == null || StrUtil.isBlank(profile.getUserName())) {
            profile = douYinService.getUserDataByShortId(userId);
        }
        if ((profile == null || StrUtil.isBlank(profile.getUserName())) && StrUtil.isNotBlank(item.secUserId())) {
            profile = douYinService.getUserDataBySecUserId(item.secUserId().trim());
        }
        if (profile == null || StrUtil.isBlank(profile.getUserName())) {
            profile = douYinService.getUserDataBySecUserId(userId);
        }
        if (profile == null) {
            return;
        }
        if (StrUtil.isNotBlank(profile.getUserName()) && !profile.getUserName().trim().equals(userId.trim())) {
            account.setUserName(profile.getUserName());
        }
        if (StrUtil.isNotBlank(profile.getAvatarUrl())) {
            account.setAvatarUrl(profile.getAvatarUrl());
        }
        if (StrUtil.isNotBlank(profile.getAvatarImage())) {
            account.setAvatarImage(profile.getAvatarImage());
        }
        if (profile.getFans() != null) {
            account.setFans(profile.getFans());
        }
    }

    private void setDouyinSpecialData(AccountOnlyBindRequest.AccountItem item, String platformType, RichBrandAccount account) {
        if (!PublicEnums.PlatformType.DY.getCode().equals(platformType) || StrUtil.isBlank(item.secUserId())) {
            return;
        }
        account.setSpecialData(JSONUtil.toJsonStr(Map.of(
                "user_id", item.userId().trim(),
                "sec_user_id", item.secUserId().trim()
        )));
    }

    private void refreshExistingProfile(RichBrandAccount existing, RichBrandAccount profileAccount, String inputUserId, Long currentUserId) {
        boolean changed = false;
        RichBrandAccount update = new RichBrandAccount();
        update.setId(existing.getId());

        if (currentUserId != null && !currentUserId.equals(existing.getCreatedId())) {
            update.setCreatedId(currentUserId);
            existing.setCreatedId(currentUserId);
            changed = true;
        }

        if (StrUtil.isNotBlank(profileAccount.getUserName())
                && !profileAccount.getUserName().trim().equals(inputUserId.trim())
                && !profileAccount.getUserName().equals(existing.getUserName())) {
            update.setUserName(profileAccount.getUserName());
            existing.setUserName(profileAccount.getUserName());
            changed = true;
        }
        if (StrUtil.isNotBlank(profileAccount.getAvatarUrl())
                && !profileAccount.getAvatarUrl().equals(existing.getAvatarUrl())) {
            update.setAvatarUrl(profileAccount.getAvatarUrl());
            existing.setAvatarUrl(profileAccount.getAvatarUrl());
            changed = true;
        }
        if (StrUtil.isNotBlank(profileAccount.getAvatarImage())
                && !profileAccount.getAvatarImage().equals(existing.getAvatarImage())) {
            update.setAvatarImage(profileAccount.getAvatarImage());
            existing.setAvatarImage(profileAccount.getAvatarImage());
            changed = true;
        }
        if (profileAccount.getFans() != null && !profileAccount.getFans().equals(existing.getFans())) {
            update.setFans(profileAccount.getFans());
            existing.setFans(profileAccount.getFans());
            changed = true;
        }
        if (StrUtil.isNotBlank(profileAccount.getSpecialData())
                && !profileAccount.getSpecialData().equals(existing.getSpecialData())) {
            update.setSpecialData(profileAccount.getSpecialData());
            existing.setSpecialData(profileAccount.getSpecialData());
            changed = true;
        }
        if (changed) {
            richBrandAccountService.updateById(update);
        }
    }

    private void submitCurrentDouyinAccountsAnalyze(String platformType, Long currentUserId) {
        if (userProfileAnalyzeUtil == null || !PublicEnums.PlatformType.DY.getCode().equals(platformType)) {
            return;
        }
        userProfileAnalyzeUtil.submitAnalyzeForCurrentUser(currentUserId);
    }

}
