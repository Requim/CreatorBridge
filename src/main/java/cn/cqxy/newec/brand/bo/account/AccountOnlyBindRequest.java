package cn.cqxy.newec.brand.bo.account;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Request body for binding account ids without platform login.
 */
public class AccountOnlyBindRequest {
    private String platformType;
    private Object accountIds;

    public String getPlatformType() {
        return platformType;
    }

    public void setPlatformType(String platformType) {
        this.platformType = platformType;
    }

    public String getAccountIds() {
        if (accountIds == null) {
            return "";
        }
        if (accountIds instanceof Collection<?> values) {
            return values.stream()
                    .map(String::valueOf)
                    .collect(Collectors.joining(","));
        }
        return String.valueOf(accountIds);
    }

    public void setAccountIds(Object accountIds) {
        this.accountIds = accountIds;
    }

    public List<AccountItem> getAccountItems() {
        if (accountIds == null) {
            return List.of();
        }
        if (accountIds instanceof Collection<?> values) {
            return values.stream()
                    .map(AccountItem::from)
                    .filter(Objects::nonNull)
                    .toList();
        }
        return List.of(String.valueOf(accountIds).trim().split("[,\\s\\uFF0C]+")).stream()
                .filter(value -> value != null && !value.isBlank())
                .map(value -> new AccountItem(value.trim(), null, null, null, null))
                .toList();
    }

    public record AccountItem(String userId, String secUserId, String userName, String avatarUrl, String avatarImage) {
        private static AccountItem from(Object value) {
            if (value == null) {
                return null;
            }
            if (value instanceof Map<?, ?> map) {
                String userId = firstValue(map, "userId", "user_id", "accountId", "account_id", "id");
                String secUserId = firstValue(map, "secUserId", "sec_user_id", "secUid", "sec_uid");
                String userName = firstValue(map, "userName", "user_name", "nickname", "nickName");
                String avatarUrl = firstValue(map, "avatarUrl", "avatar_url", "avatar");
                String avatarImage = firstValue(map, "avatarImage", "avatar_image");
                return new AccountItem(userId, secUserId, userName, avatarUrl, avatarImage);
            }
            return new AccountItem(String.valueOf(value), null, null, null, null);
        }

        private static String firstValue(Map<?, ?> map, String... keys) {
            for (String key : keys) {
                Object value = map.get(key);
                if (value != null && !String.valueOf(value).isBlank()) {
                    return String.valueOf(value).trim();
                }
            }
            return null;
        }
    }
}
