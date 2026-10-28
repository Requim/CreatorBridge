package cn.cqxy.newec.utils;

import cn.cqxy.newec.brand.entity.account.RichBrandAccount;
import cn.cqxy.newec.brand.service.RichBrandAccountService;
import cn.cqxy.newec.common.PublicEnums;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.http.HttpRequest;
import cn.hutool.http.HttpResponse;
import cn.hutool.json.JSONUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;

import jakarta.annotation.Resource;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.concurrent.ExecutorService;

/**
 * 外部用户画像分析接口客户端
 */
@Slf4j
@Component
public class UserProfileAnalyzeUtil {

    private static final String ANALYZE_URL = "http://api2.ivreal.com:8888/geoai/tasks/user_profile_analyze";

    @Resource
    @Qualifier("topicTaskExecutor")
    private ExecutorService topicTaskExecutor;
    @Resource
    private RichBrandAccountService richBrandAccountService;

    public void submitAnalyze(Long userId, List<String> douyinIds) {
        if (userId == null || CollUtil.isEmpty(douyinIds)) {
            return;
        }
        String authorization = getCurrentAuthorization();
        if (StrUtil.isBlank(authorization)) {
            log.warn("user_profile_analyze skip, Authorization header is blank, userId={}, douyinIds={}",
                    userId, douyinIds);
            return;
        }

        topicTaskExecutor.submit(() -> {
            try {
                Map<String, Object> body = new HashMap<>();
                body.put("douyin_id", douyinIds);

                HttpResponse response = HttpRequest.post(ANALYZE_URL)
                        .header("Content-Type", "application/json")
                        .header("Authorization", authorization)
                        .body(JSONUtil.toJsonStr(body))
                        .timeout(100_000)
                        .execute();

                if (!response.isOk()) {
                    log.warn("user_profile_analyze 请求失败, status={}, body={}",
                            response.getStatus(), response.body());
                    return;
                }

                log.info("user_profile_analyze 请求成功, userId={}, douyinIds={}, body={}",
                        userId, douyinIds, response.body());
            } catch (Exception e) {
                log.error("user_profile_analyze 请求异常, userId={}, douyinIds={}, err={}",
                        userId, douyinIds, e.getMessage(), e);
            }
        });
    }

    public void submitAnalyze(Long userId, String douyinId) {
        if (StrUtil.isBlank(douyinId)) {
            return;
        }
        submitAnalyze(userId, List.of(douyinId));
    }

    /**
     * 绑定并获取发布权限成功后，触发当前用户已绑定的抖音账号画像分析。
     */
    public void submitAnalyzeForCurrentUser(Long userId) {
        if (userId == null) {
            return;
        }

        LambdaQueryWrapper<RichBrandAccount> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(RichBrandAccount::getCreatedId, userId);
        queryWrapper.eq(RichBrandAccount::getPlatformType, PublicEnums.PlatformType.DY.getCode());

        List<String> douyinIds = richBrandAccountService.list(queryWrapper)
                .stream()
                .map(RichBrandAccount::getUserId)
                .filter(StrUtil::isNotBlank)
                .distinct()
                .collect(Collectors.toList());

        if (CollUtil.isEmpty(douyinIds)) {
            return;
        }

        submitAnalyze(userId, douyinIds);
    }

    private String getCurrentAuthorization() {
        ServletRequestAttributes attributes =
                (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attributes == null || attributes.getRequest() == null) {
            return "";
        }
        String authorization = attributes.getRequest().getHeader("Authorization");
        if (StrUtil.isBlank(authorization)) {
            return "";
        }
        authorization = authorization.trim();
        if (!authorization.startsWith("Bearer ")) {
            return "Bearer " + authorization;
        }
        return authorization;
    }
}
