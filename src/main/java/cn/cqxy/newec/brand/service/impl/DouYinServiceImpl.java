package cn.cqxy.newec.brand.service.impl;

import cn.cqxy.newec.brand.entity.RichBrandContentPublic;
import cn.cqxy.newec.brand.entity.RichBrandContentPublicDetails;
import cn.cqxy.newec.brand.entity.account.RichBrandAccount;
import cn.cqxy.newec.brand.mapper.RichBrandContentPublicMapper;
import cn.cqxy.newec.brand.service.*;
import cn.cqxy.newec.task.QueueTask.TaskQueueManager;
import cn.cqxy.newec.task.QueueTask.TaskType;
import cn.cqxy.newec.brand.vo.RichBrandContentPublicDetailsVo;
import cn.cqxy.newec.common.PublicEnums;
import cn.cqxy.newec.common.base.response.R;
import cn.cqxy.newec.config.PublicMoreApiConfig;
import cn.cqxy.newec.utils.*;
import cn.hutool.core.date.DateUnit;
import cn.hutool.core.date.DateUtil;
import cn.hutool.core.exceptions.ExceptionUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.http.HttpConfig;
import cn.hutool.http.HttpRequest;
import cn.hutool.http.HttpResponse;
import cn.hutool.http.HttpUtil;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PreDestroy;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * @author 12515
 * @version 1.0
 * @date 2025/12/22 15:13
 * @description: TODO
 */
@Slf4j
@Service
public class DouYinServiceImpl implements DouYinService, PlatformTypeBaseService {
    private static final String ACTIVE_QR_TOKEN_KEY_PREFIX = "rich:login:dy:activeQrToken:";
    private static final String QR_PROXY_KEY_PREFIX = "rich:proxyIp:";
    private static final long QR_SESSION_TTL_MINUTES = 8L;

    private final ObjectMapper objectMapper = new ObjectMapper();
    @Resource
    private RichBrandAccountService richBrandAccountService;
    @Resource
    private RichBrandContentPublicDetailsService richBrandContentPublicDetailsService;
    @Resource
    private TaskQueueManager taskQueueManager;
    @Resource
    private BrandUtils brandUtils;

    @Resource
    private RedisUtil redisUtil;
    @Resource
    private UserProfileAnalyzeUtil userProfileAnalyzeUtil;
    @Resource
    private RichBrandContentPublicMapper publicContentMapper;

    @Resource
    private RedisTemplate<String, Object> redisTemplate;

    /**
     * 获取二维码
     *
     * @return
     */
    public R<Object> getLoginQrCodeOld(String accountId) {
        log.info("getLoginQrCode 开始获取抖音登录二维码, accountId: {}", accountId);
        String oldCookie = "";
        if (StrUtil.isNotBlank(accountId)){
            RichBrandAccount brandAccount = richBrandAccountService.getById(accountId);
            if (brandAccount != null){
                //根据最后更新时间判断，如果大于1天的就oldCookie=“”
                if (brandAccount.getUpdatedTime() !=null && DateUtil.between(brandAccount.getUpdatedTime(), new Date(), DateUnit.DAY) > 1) {
                    log.info("getLoginQrCode 获取账号信息成功, 不用 oldCookie");
                }else {
                    oldCookie = brandAccount.getCookie();
                }
                log.info("getLoginQrCode 获取账号信息成功, oldCookie: {}", oldCookie);
            }else {
                return R.fail("当前账号不存在");
            }
        }
        String proxyIp = brandUtils.getProxyIp("", true);
        // 即使 proxyIp 为空，也按原逻辑继续（因为原代码未校验）
        System.out.println("proxyIp: " + proxyIp);
        String body = "";
        boolean success = false;
        try {
            Thread.sleep(5*1000);//等待5s 让ip生效
        } catch (InterruptedException e) {

        }
        for (int attempt = 0; attempt < 3; attempt++) {
            try (
                    // 核心改造：try-with-resources 声明请求，自动关闭 HttpResponse，无需手动管理
                    HttpResponse response = HttpRequest.post(PublicMoreApiConfig.getDouYinLoginQrCodeUrl())
                            .timeout(100_000)
                            .header("Connection", "close")
                            .header("cookie", oldCookie)
                            .form("proxy", proxyIp) // 原样传入，即使为空字符串
                            .execute()
            ) {
                body = response.body();
                if (response.isOk()) {
                    success = true;
                    break;
                }

                // 判断是否可重试
                int status = response.getStatus();
                if (status == 504 || (StrUtil.isNotBlank(body) &&
                        (body.contains("代理异常") || body.contains("网络连接错误")))) {
                    log.warn("getLoginQrCode 第 {} 次请求失败，准备重试。状态码: {}, body 片段: {}",
                            attempt + 1, status, body);
                    Thread.sleep(2000);
                } else {
                    log.error("getLoginQrCode 业务失败, status: {}, body: {}", status, body);
                    break; // 不可重试的业务错误
                }

            } catch (Exception e) {
                log.error("getLoginQrCode 第 {} 次请求异常", attempt + 1, e);
                if (attempt < 2) {
                    try {
                        Thread.sleep(2000);
                    } catch (InterruptedException ignored) {
                        Thread.currentThread().interrupt();
                    }
                }
            }
            // 移除原finally块：try-with-resources 会自动关闭 HttpResponse，无需手动close
        }

        if (!success) {
            log.error("getLoginQrCode 最终请求失败");
            return R.fail("获取抖音二维码失败，请稍后重试");
        }

        // 解析响应（原有逻辑完全保留）
        JsonNode root;
        try {
            log.info("getLoginQrCode 响应: {}", body);
            root = objectMapper.readTree(body);
        } catch (JsonProcessingException e) {
            log.error("getLoginQrCode JSON解析失败: {}", ExceptionUtil.getMessage(e), e);
            return R.fail("接口返回格式错误");
        }

        int code = root.path("code").asInt(-1);
        String msg = root.path("msg").asText("未知错误");

        if (code != 200) {
            log.warn("getLoginQrCode 业务失败, code: {}, msg: {}", code, msg);
            return R.fail("接口返回错误: " + msg + " (code=" + code + ")");
        }

        JsonNode dataNode = root.path("data");
        JsonNode innerData = dataNode.path("data");

        String cookie = dataNode.path("cookie").asText();
        String qrcode = innerData.path("qrcode").asText();
        String token = innerData.path("token").asText();

        if (StrUtil.isBlank(qrcode) || StrUtil.isBlank(token)) {
            log.warn("getLoginQrCode 返回数据缺失, qrcode 或 token 为空");
            return R.fail("二维码生成失败，请重试");
        }

        // 构造返回结果（原有逻辑完全保留）
        Map<String, Object> res = new HashMap<>();
        res.put("imageData", qrcode);
        res.put("token", token);
        res.put("cookie", cookie);
        res.put("accountId", accountId);

        // ⚠️ 严格保留原始 Redis key：rich:proxyIp:{token}
        String key = "rich:proxyIp:" + token;
        redisUtil.set(key, proxyIp, 8, TimeUnit.MINUTES);
        log.info("getLoginQrCode token:{},请求代理IP: {}", token,proxyIp);
        return R.ok(res);
    }

    // 【核心改动 1】创建虚拟线程执行器
    // 每个任务都是一个虚拟线程，阻塞时自动挂起，不占用物理线程
    private final ExecutorService virtualExecutor = Executors.newVirtualThreadPerTaskExecutor();

    public R<Object> getLoginQrCodeOld1(String accountId) {
        log.info("getLoginQrCode 开始获取抖音登录二维码, accountId: {}", accountId);

        // 1. 快速同步操作 (查库、判空) - 这些操作很快，直接在主线程做没问题
        String oldCookie = "";
        if (StrUtil.isNotBlank(accountId)) {
            RichBrandAccount brandAccount = richBrandAccountService.getById(accountId);
            if (brandAccount == null) {
                return R.fail("当前账号不存在");
            }

            if (brandAccount.getUpdatedTime() != null) {
                long daysBetween = DateUtil.between(brandAccount.getUpdatedTime(), new Date(), DateUnit.DAY);
                if (daysBetween <= 1) {
                    oldCookie = brandAccount.getCookie();
                }
            }
        }


        // 2. 获取代理IP (假设较快)
        String proxyIp = brandUtils.getProxyIp("", true);

        // 【核心改动 2】将耗时的“等待 + 网络请求”提交到虚拟线程
        // 主线程在这里会阻塞等待结果 (future.get)，但占用的是虚拟线程，成本极低
        try {
            String finalOldCookie = oldCookie;
            return virtualExecutor.submit(() -> {
                // 这里可以写完全同步的代码！
                // 即使 sleep 5 秒，也不会阻塞 Tomcat 的主线程池
                return executeWithRetrySync(accountId, finalOldCookie, proxyIp, 0);
            }).get(180, TimeUnit.SECONDS); // 设置总超时，防止无限等待

        } catch (Exception e) {
            log.error("getLoginQrCode 执行异常", e);
            // 判断是否是超时
            if (e.getCause() instanceof java.util.concurrent.TimeoutException) {
                return R.fail("获取二维码超时，请稍后重试");
            }
            return R.fail("获取二维码服务繁忙: " + e.getMessage());
        }
    }

    /**
     * 同步风格的重试逻辑
     * 在虚拟线程中运行，所以 Thread.sleep 是安全的
     */
    private R<Object> executeWithRetrySync(String accountId, String oldCookie, String proxyIp, int attempt) {
        final int maxAttempts = 3;

        // 等待逻辑：在虚拟线程中 sleep 几乎零成本
        if (attempt == 0) {
            try {
                log.debug("等待代理生效 5 秒... (虚拟线程挂起)");
                Thread.sleep(5000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return R.fail("任务被中断");
            }
        } else {
            try {
                Thread.sleep(2000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return R.fail("任务被中断");
            }
        }

        HttpResponse response = null;
        try {
            // 同步发起 HTTP 请求
            // 虚拟线程在等待网络 IO 时也会自动挂起
            response = HttpRequest.post(PublicMoreApiConfig.getDouYinLoginQrCodeUrl())
                    .timeout(100_000)
                    .header("Connection", "close")
                    .header("cookie", oldCookie)
                    .form("proxy", proxyIp)
                    .execute();

            String body = response.body();
            int status = response.getStatus();

            if (response.isOk()) {
                return processSuccessResponse(body, accountId, proxyIp);
            }

            // 重试判断
            boolean isRetryable = (status == 504 || status == 502 || status == 503) ||
                    (StrUtil.isNotBlank(body) && (body.contains("代理异常") || body.contains("网络连接错误")));

            if (isRetryable && attempt < maxAttempts - 1) {
                log.warn("第 {} 次请求失败，重试中...", attempt + 1);
                // 递归调用，依然是同步风格
                return executeWithRetrySync(accountId, oldCookie, proxyIp, attempt + 1);
            } else {
                log.error("最终失败，状态码: {}, body: {}", status, body);
                return R.fail("获取抖音二维码失败");
            }

        } catch (Exception e) {
            log.error("请求异常", e);
            if (attempt < maxAttempts - 1) {
                return executeWithRetrySync(accountId, oldCookie, proxyIp, attempt + 1);
            }
            return R.fail("网络异常");
        } finally {
            if (response != null) response.close();
        }
    }

    private R<Object> processSuccessResponse(String body, String accountId, String proxyIp) {
        // ... (保持原有的解析逻辑不变) ...
        try {
            JsonNode root = objectMapper.readTree(body);
            int code = root.path("code").asInt(-1);
            if (code != 200) {
                return R.fail("接口错误: " + root.path("msg").asText());
            }
            JsonNode dataNode = root.path("data");
            JsonNode innerData = dataNode.path("data");
            String qrcode = innerData.path("qrcode").asText();
            String token = innerData.path("token").asText();
            String cookie = dataNode.path("cookie").asText();

            if (StrUtil.isBlank(qrcode) || StrUtil.isBlank(token)) {
                return R.fail("数据缺失");
            }

            Map<String, Object> res = new HashMap<>();
            res.put("imageData", qrcode);
            res.put("token", token);
            res.put("cookie", cookie);
            res.put("accountId", accountId);

            redisUtil.set("rich:proxyIp:" + token, proxyIp, 8, TimeUnit.MINUTES);
            return R.ok(res);
        } catch (IOException e) {
            log.error("JSON解析失败", e);
            return R.fail("格式错误");
        }
    }

    // 建议在应用关闭时关闭线程池（虽然虚拟线程不需要像传统线程池那样严格管理，但好习惯）
    @PreDestroy
    public void destroy() {
        virtualExecutor.close();
    }

    /**
     * 通用的重试执行逻辑 (运行在虚拟线程中)
     * @param taskName 任务名称用于日志
     * @param action 具体的业务执行逻辑 (包含获取代理、发起请求、判断重试)
     * @return 业务结果 R<Object>
     */
    private R<Object> executeWithRetryLogic(String taskName, RetryableAction action) {
        final int maxAttempts = 3;
        for (int attempt = 0; attempt < maxAttempts; attempt++) {
            try {
                // 执行具体动作
                R<Object> result = action.execute(attempt);

                // 如果成功或明确失败（非重试类错误），直接返回
                if (result != null) {
                    return result;
                }

                // 如果 action 返回 null，表示需要重试 (根据原逻辑：网络错误或504)
                if (attempt < maxAttempts - 1) {
                    log.warn("{} 第 {} 次尝试失败/需重试，等待 2 秒...", taskName, attempt + 1);
                    Thread.sleep(2000); // 虚拟线程 sleep 无负担
                } else {
                    log.error("{} 最终失败，达到最大重试次数 {}", taskName, maxAttempts);
                    return R.fail(taskName + "失败，请稍后重试");
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return R.fail("任务被中断");
            } catch (Exception e) {
                log.error("{} 第 {} 次尝试发生异常", taskName, attempt + 1, e);
                if (attempt < maxAttempts - 1) {
                    try { Thread.sleep(2000); } catch (InterruptedException ie) { Thread.currentThread().interrupt(); }
                }
            }
        }
        return R.fail("未知错误");
    }

    @FunctionalInterface
    private interface RetryableAction {
        R<Object> execute(int attempt) throws Exception;
    }

    // --- 接口实现开始 ---

    public R<Object> getLoginQrCode(String accountId) {
        log.info("getLoginQrCode 开始, accountId: {}", accountId);
        Long currentUserId = SecurityUtil.getCurrentUserId();

        // 1. 快速同步检查 (DB/内存)
        String oldCookie = "";
        if (StrUtil.isNotBlank(accountId)) {
            RichBrandAccount brandAccount = richBrandAccountService.getById(accountId);
            if (brandAccount == null) return R.fail("当前账号不存在");
            if (brandAccount.getUpdatedTime() != null &&
                    DateUtil.between(brandAccount.getUpdatedTime(), new Date(), DateUnit.DAY) <= 1) {
                oldCookie = brandAccount.getCookie();
            }
        }
        String proxyIp = brandUtils.getProxyIp("", true);

        // 2. 提交到虚拟线程执行耗时任务
        try {
            String finalOldCookie = oldCookie;
            String finalProxyIp = proxyIp;
            return virtualExecutor.submit(() ->
                    executeGetQrCodeSync(accountId, finalOldCookie, finalProxyIp, currentUserId)
            ).get(180, TimeUnit.SECONDS);
        } catch (TimeoutException e) {
            return R.fail("获取二维码超时");
        } catch (Exception e) {
            log.error("getLoginQrCode 异常", e);
            return R.fail("服务繁忙: " + e.getMessage());
        }
    }

    private R<Object> executeGetQrCodeSync(String accountId, String oldCookie, String proxyIp,
                                           Long currentUserId) {
        // 首次等待 5 秒
        try { Thread.sleep(5000); } catch (InterruptedException e) { return R.fail("中断"); }

        // 复用重试逻辑
        return executeWithRetryLogic("getLoginQrCode", (attempt) -> {
            if (attempt > 0) Thread.sleep(2000); // 重试前等待

            try (HttpResponse response = HttpRequest.post(PublicMoreApiConfig.getDouYinLoginQrCodeUrl())
                    .timeout(100_000)
                    .header("Connection", "close")
                    .header("cookie", oldCookie)
                    .form("proxy", proxyIp)
                    .execute()) {

                String body = response.body();
                if (response.isOk()) {
                    return processQrSuccess(body, accountId, proxyIp, currentUserId);
                }

                int status = response.getStatus();
                boolean retryable = status == 504 || status == 502 || status == 503 ||
                        (StrUtil.isNotBlank(body) && (body.contains("代理异常") || body.contains("网络连接错误")));

                if (retryable) return null; // 返回 null 触发外层重试

                log.error("业务失败不可重试: {}", body);
                return R.fail("接口错误: " + body);
            }
        });
    }

    private R<Object> processQrSuccess(String body, String accountId, String proxyIp, Long currentUserId) {
        try {
            JsonNode root = objectMapper.readTree(body);
            int code = root.path("code").asInt(-1);
            if (code != 200) return R.fail("接口错误: " + root.path("msg").asText());

            JsonNode dataNode = root.path("data");
            JsonNode innerData = dataNode.path("data");
            String qrcode = innerData.path("qrcode").asText();
            String token = innerData.path("token").asText();
            String cookie = dataNode.path("cookie").asText();

            if (StrUtil.isBlank(qrcode) || StrUtil.isBlank(token)) return R.fail("数据缺失");

            Map<String, Object> res = new HashMap<>();
            res.put("imageData", qrcode);
            res.put("token", token);
            res.put("cookie", cookie);
            res.put("accountId", accountId);

            redisUtil.set(QR_PROXY_KEY_PREFIX + token, proxyIp, QR_SESSION_TTL_MINUTES, TimeUnit.MINUTES);
            rememberLatestQrSession(currentUserId, accountId, token);
            return R.ok(res);
        } catch (IOException e) {
            log.error("JSON解析失败", e);
            return R.fail("格式错误");
        }
    }

    // ================= checkScan 优化 =================
    public R<Object> checkScan(String accountId, String cookie, String token, String pwd) {
        log.info("check_scan 开始, token: {}", token);
        if (StrUtil.isBlank(cookie) || StrUtil.isBlank(token)) {
            return R.fail("cookie 和 token 是必填参数");
        }
        Long currentUserId = SecurityUtil.getCurrentUserId();
        if (currentUserId == null) {
            return R.fail("登录用户信息失效，请重新登录");
        }
        R<Object> sessionValidation = validateLatestQrSession(currentUserId, accountId, token);
        if (sessionValidation != null) {
            return sessionValidation;
        }

        String baseUrl = PublicMoreApiConfig.getDouYinCheckScanStatusUrl();
        String url = StrUtil.isNotBlank(pwd) ? baseUrl + "?pwd=" + pwd : baseUrl;
        String finalUrl = url; // for lambda

        try {
            return virtualExecutor.submit(() ->
                    executeCheckScanSync(accountId, cookie, token, finalUrl, pwd, currentUserId)
            ).get(180, TimeUnit.SECONDS);
        } catch (TimeoutException e) {
            return R.fail("检查扫码状态超时");
        } catch (Exception e) {
            log.error("check_scan 异常", e);
            return R.fail("服务繁忙");
        }
    }

    private R<Object> executeCheckScanSync(String accountId, String cookie, String token, String url, String pwd, Long currentUserId) {
        return executeWithRetryLogic("check_scan", (attempt) -> {
            if (attempt > 0) Thread.sleep(2000);

            String proxyIp = brandUtils.getProxyIp(token, false);
            log.debug("check_scan 使用代理: {}", proxyIp);

            try (HttpResponse response = HttpRequest.post(url)
                    .timeout(100_000) // 缩短单次超时
                    .header("cookie", cookie)
                    .header("Connection", "close")
                    .form("token", token)
                    .form("proxy", proxyIp)
                    .execute()) {

                String body = response.body();
                if (response.isOk()) {
                    return parseCheckScanResponse(body, accountId, cookie, token, pwd, currentUserId);
                }

                int status = response.getStatus();
                boolean retryable = status == 504 ||
                        (StrUtil.isNotBlank(body) && (body.contains("代理异常") || body.contains("网络连接错误")));

                if (retryable) {
                    log.warn("check_scan 需重试: {}", status);
                    return null;
                }

                log.error("check_scan 业务失败: {}", body);
                return R.fail("三方接口调用失败: " + body);
            }
        });
    }

    private R<Object> parseCheckScanResponse(String body, String accountId, String cookie, String token, String pwd, Long currentUserId) {
        log.info("check_scan 收到三方响应");
        try {
            JsonNode root = objectMapper.readTree(body);
            int code = root.path("code").asInt(-1);
            String msg = root.path("msg").asText("未知错误");
            if (code != 200) return R.fail("接口错误: " + msg + " (code=" + code + ")");

            JsonNode dataNode = root.path("data").path("data");
            if (dataNode.isMissingNode() || dataNode.isNull()) return R.fail("登录状态数据缺失");

            if ("2046".equals(dataNode.path("error_code").asText())) {
                return handleSmsVerificationRequired(accountId, cookie, token, dataNode, root);
            }

            String status = dataNode.path("status").asText("").trim();
            if (status.isEmpty()) return handleEmptyStatus(body, dataNode);
            if ("expired".equals(status)) return R.fail("登录二维码已过期");
            if ("new".equals(status) || "scanned".equals(status)) return R.ok(Map.of("verify", "lx"));

            if ("confirmed".equals(status)) {
                return handleLoginConfirmed(accountId, cookie, token, root.path("data"), currentUserId);
            }

            return R.fail("登录失败，请重试");
        } catch (IOException e) {
            log.error("JSON解析失败", e);
            return R.fail("格式错误");
        }
    }

    // ================= sendVerifyCode 优化 =================
    public R<Object> sendVerifyCode(HashMap<String, String> reqData) {
        log.info("send_verify_code 开始");
        String token = reqData.getOrDefault("token", "");
        String cookie = reqData.getOrDefault("cookie", "");
        if (StrUtil.isBlank(token) || StrUtil.isBlank(cookie)) return R.fail("token和cookie是必填");

        String baseUrl = PublicMoreApiConfig.getDouYinSendVerifyCodeUrl();
        String pwd = reqData.getOrDefault("pwd", "");
        String url = StrUtil.isNotBlank(pwd) ? baseUrl + "?pwd=" + pwd : baseUrl;

        // 提取固定参数
        Map<String, Object> staticParams = new HashMap<>();
        BrandUtils.putIfNotNull(staticParams, "encrypt_uid", reqData.get("encrypt_uid"));
        BrandUtils.putIfNotNull(staticParams, "new_verify_flow", reqData.get("new_verify_flow"));
        BrandUtils.putIfNotNull(staticParams, "encrypt_oper_staff_uid", reqData.get("encrypt_oper_staff_uid"));
        BrandUtils.putIfNotNull(staticParams, "verify_ticket", reqData.get("verify_ticket"));

        try {
            return virtualExecutor.submit(() ->
                    executeSendCodeSync(token, cookie, url, staticParams)
            ).get(180, TimeUnit.SECONDS);
        } catch (TimeoutException e) {
            return R.fail("发送验证码超时");
        } catch (Exception e) {
            log.error("send_verify_code 异常", e);
            return R.fail("服务繁忙");
        }
    }

    private R<Object> executeSendCodeSync(String token, String cookie, String url, Map<String, Object> staticParams) {
        return executeWithRetryLogic("send_verify_code", (attempt) -> {
            if (attempt > 0) Thread.sleep(2000);

            String proxyIp = brandUtils.getProxyIp(token, false);
            Map<String, Object> formData = new HashMap<>(staticParams);
            if (StrUtil.isNotBlank(proxyIp)) {
                formData.put("proxy", proxyIp);
            }

            try (HttpResponse response = HttpRequest.post(url)
                    .timeout(100_000)
                    .header("Connection", "close")
                    .header("Cookie", cookie)
                    .form(formData)
                    .execute()) {

                String body = response.body();
                if (response.isOk()) {
                    return parseSendCodeResponse(body);
                }

                int status = response.getStatus();
                boolean retryable = status == 504 ||
                        (StrUtil.isNotBlank(body) && (body.contains("代理异常") || body.contains("网络连接错误")));

                if (retryable) return null;

                log.error("send_verify_code 业务失败: {}", body);
                return R.fail("发送失败: " + body);
            }
        });
    }

    private R<Object> parseSendCodeResponse(String body) {
        try {
            JsonNode jsonNode = objectMapper.readTree(body);
            JsonNode dataNode = jsonNode.path("data");
            String message = dataNode.path("message").asText("");
            if ("success".equals(message)) return R.ok();

            String description = dataNode.path("data").path("description").asText("");
            return R.fail(StrUtil.isNotBlank(description) ? description : "发送验证码失败");
        } catch (IOException e) {
            log.error("JSON解析失败", e);
            return R.fail("格式错误");
        }
    }

    // ================= verifyCode 优化 =================
    public R<Object> verifyCode(HashMap<String, String> reqData) {
        log.info("verify_code 开始");
        String token = reqData.getOrDefault("token", "");
        String cookie = reqData.getOrDefault("cookie", "");
        if (StrUtil.isBlank(token) || StrUtil.isBlank(cookie)) return R.fail("token和cookie是必填");

        String accountId = reqData.getOrDefault("accountId", "");
        String pwd = reqData.getOrDefault("pwd", "");
        Long currentUserId = SecurityUtil.getCurrentUserId();
        if (currentUserId == null) {
            return R.fail("登录用户信息失效，请重新登录");
        }
        String baseUrl = PublicMoreApiConfig.getDouYinVerifyCodeUrl();
        String url = StrUtil.isNotBlank(pwd) ? baseUrl + "?pwd=" + pwd : baseUrl;

        Map<String, Object> staticParams = new HashMap<>();
        BrandUtils.putIfNotNull(staticParams, "encrypt_uid", reqData.get("encrypt_uid"));
        BrandUtils.putIfNotNull(staticParams, "new_verify_flow", reqData.get("new_verify_flow"));
        BrandUtils.putIfNotNull(staticParams, "encrypt_oper_staff_uid", reqData.get("encrypt_oper_staff_uid"));
        BrandUtils.putIfNotNull(staticParams, "verify_ticket", reqData.get("verify_ticket"));
        BrandUtils.putIfNotNull(staticParams, "code", reqData.get("code"));

        try {
            return virtualExecutor.submit(() ->
                    executeVerifyCodeSync(accountId, cookie, token, url, staticParams, pwd, currentUserId)
            ).get(180, TimeUnit.SECONDS);
        } catch (TimeoutException e) {
            return R.fail("验证超时");
        } catch (Exception e) {
            log.error("verify_code 异常", e);
            return R.fail("服务繁忙");
        }
    }

    private R<Object> executeVerifyCodeSync(String accountId, String cookie, String token, String url, Map<String, Object> staticParams, String pwd, Long currentUserId) {
        return executeWithRetryLogic("verifyCode", (attempt) -> {
            if (attempt > 0) Thread.sleep(2000);

            String proxyIp = brandUtils.getProxyIp(token, false);
            Map<String, Object> formData = new HashMap<>(staticParams);
            if (StrUtil.isNotBlank(proxyIp)) {
                formData.put("proxy", proxyIp);
            }

            try (HttpResponse response = HttpRequest.post(url)
                    .timeout(100_000)
                    .header("Connection", "close")
                    .header("cookie", cookie)
                    .form(formData)
                    .execute()) {

                String body = response.body();
                if (response.isOk()) {
                    return parseVerifyCodeResponse(body, accountId, cookie, token, pwd, currentUserId);
                }

                int status = response.getStatus();
                boolean retryable = status == 504 ||
                        (StrUtil.isNotBlank(body) && (body.contains("代理异常") || body.contains("网络连接错误")));

                if (retryable) return null;

                log.error("verifyCode 业务失败: {}", body);
                return R.fail("验证失败: " + body);
            }
        });
    }

    private R<Object> parseVerifyCodeResponse(String body, String accountId, String cookie, String token, String pwd, Long currentUserId) {
        try {
            JsonNode jsonNode = objectMapper.readTree(body);
            JsonNode dataNode = jsonNode.path("data");
            String message = dataNode.path("message").asText("");

            if ("success".equals(message)) {
                log.info("verifyCode 成功，重新检查状态");
                // 注意：这里递归调用 checkScan，由于 checkScan 内部也会提交到虚拟线程，
                // 而当前已经在虚拟线程中，直接调用同步版本 executeCheckScanSync 效率更高，避免嵌套 submit
                return executeCheckScanSync(accountId, cookie, token,
                        (StrUtil.isNotBlank(pwd) ? PublicMoreApiConfig.getDouYinCheckScanStatusUrl() + "?pwd=" + pwd : PublicMoreApiConfig.getDouYinCheckScanStatusUrl()),
                        pwd,
                        currentUserId);
            } else {
                String dataStr = dataNode.isMissingNode() ? "" : dataNode.toString();
                return R.fail("验证失败", dataStr);
            }
        } catch (IOException e) {
            log.error("JSON解析失败", e);
            return R.fail("格式错误");
        }
    }

    public R<Object> checkScanOld(String accountId, String cookie, String token, String pwd) {
        log.info("check_scan 开始检查抖音扫码状态, accountId: {}, token: {}", accountId, token);

        if (StrUtil.isBlank(cookie) || StrUtil.isBlank(token)) {
            return R.fail("cookie 和 token 是必填参数");
        }

        // 构建 URL
        String baseUrl = PublicMoreApiConfig.getDouYinCheckScanStatusUrl();
        String url = StrUtil.isNotBlank(pwd) ? baseUrl + "?pwd=" + pwd : baseUrl;

        String body = "";
        boolean success = false;

        // 重试机制
        for (int attempt = 0; attempt < 3; attempt++) {
            // 核心1：代理IP获取单独抽离，与HTTP请求解耦，代码逻辑更清晰
            String proxyIp = brandUtils.getProxyIp(token, false);
            log.info("check_scan token:{},请求代理IP: {}", token,proxyIp);
            try (
                    // 核心2：try-with-resources 声明请求，JVM自动关闭HttpResponse，无需手动管理
                    HttpResponse response = HttpRequest.post(url)
                            .timeout(200_000)
                            .header("cookie", cookie)
                            .header("Connection", "close")
                            .form("token", token)
                            .form("proxy", proxyIp)
                            .execute()
            ) {

                Map<String, List<String>> responseHeaders = response.headers();
                body = response.body();
                log.info("check_scan--参数 proxyIp:{}, token:{},cookie：{},响应体：{},响应头：{}", proxyIp,token,cookie,body, JSONUtil.toJsonStr(responseHeaders));

                if (response.isOk()) {
                    success = true;
                    break;
                }
                // 判断是否可重试
                int status = response.getStatus();
                if (status == 504 || (StrUtil.isNotBlank(body) &&
                        (body.contains("代理异常") || body.contains("网络连接错误")))) {
                    log.warn("check_scan 第 {} 次请求失败，准备重试。状态码: {}, body 片段: {}",
                            attempt + 1, status,body);
                    Thread.sleep(2000);
                } else {
                    break; // 不可重试的业务错误
                }

            } catch (Exception e) {
                log.error("check_scan 第 {} 次请求异常", attempt + 1, e);
                if (attempt < 2) {
                    try {
                        Thread.sleep(1000);
                    } catch (InterruptedException ignored) {
                        Thread.currentThread().interrupt();
                    }
                }
            }
        }

        if (!success) {
            log.error("check_scan 最终请求失败, token: {}", token);
            return R.fail("三方接口调用失败");
        }

        // 解析响应（原有逻辑完全保留，无任何修改）
        JsonNode root;
        try {
            log.info("check_scan 响应: {}", body);
            root = objectMapper.readTree(body);
        } catch (JsonProcessingException e) {
            log.error("check_scan JSON解析失败: {}", ExceptionUtil.getMessage(e), e);
            return R.fail("接口返回格式错误");
        }

        int code = root.path("code").asInt(-1);
        String msg = root.path("msg").asText("未知错误");

        if (code != 200) {
            log.warn("check_scan 业务失败, code: {}, msg: {}", code, msg);
            return R.fail("接口返回错误: " + msg + " (code=" + code + ")");
        }

        JsonNode dataNode = root.path("data").path("data");

        if (dataNode.isMissingNode() || dataNode.isNull()) {
            log.warn("check_scan 返回 data.data 为空");
            return R.fail("登录状态数据缺失");
        }

        // 检查是否需要短信验证（error_code == 2046）
        if ("2046".equals(dataNode.path("error_code").asText())) {
            return handleSmsVerificationRequired(accountId, cookie, token, dataNode, root);
        }

        // 提取 status
        String status = dataNode.path("status").asText("").trim();

        if (status.isEmpty()) {
            return handleEmptyStatus(body, dataNode);
        } else if ("expired".equals(status)) {
            return R.fail("登录二维码已过期");
        } else if ("new".equals(status) || "scanned".equals(status)) {
            return R.ok(Map.of("verify", "lx"));
        } else if ("confirmed".equals(status)) {
            JsonNode rootDataNode = root.path("data");
            return handleLoginConfirmed(accountId, cookie, token, rootDataNode, SecurityUtil.getCurrentUserId());
        } else {
            log.warn("check_scan 未知状态: {}, body: {}", status, body);
            return R.fail("登录失败，请重试");
        }
    }

    private R<Object> handleSmsVerificationRequired(String accountId, String cookie, String token,
                                                    JsonNode dataNode, JsonNode root) {
        String encryptUid = BrandUtils.safeGetText(dataNode, "encrypt_uid");
        String newVerifyFlow = BrandUtils.safeGetText(dataNode.path("common_params"), "new_verify_flow");
        String verifyTicket = BrandUtils.findFieldInJson(root, "verify_ticket");
        String encryptOperStaffUid = BrandUtils.findFieldInJson(root, "encrypt_oper_staff_uid");

        // 提取手机号
        JsonNode verifyWays = dataNode.path("verify_ways");
        String mobile = null;
        if (verifyWays.isArray()) {
            for (JsonNode way : verifyWays) {
                if ("mobile_sms_verify".equals(way.path("verify_way").asText())) {
                    mobile = way.path("mobile").asText();
                    break;
                }
            }
        }

        if (mobile != null) {
            redisUtil.set("rich:login:dy:mobile:" + token, mobile, 8, TimeUnit.MINUTES);
        }

        Map<String, Object> res = new HashMap<>();
        BrandUtils.putIfNotNull(res, "encrypt_uid", encryptUid);
        BrandUtils.putIfNotNull(res, "verify_ticket", verifyTicket);
        BrandUtils.putIfNotNull(res, "new_verify_flow", newVerifyFlow);
        BrandUtils.putIfNotNull(res, "encrypt_oper_staff_uid", encryptOperStaffUid);
        res.put("verify_ways", verifyWays);
        res.put("accountId", accountId);
        res.put("verify", "yes");
        res.put("cookie", cookie);
        res.put("token", token);

        return R.ok(res);
    }

    private R<Object> handleEmptyStatus(String body, JsonNode dataNode) {
        String errorCode = dataNode.path("error_code").asText("");
        if ("2156".equals(errorCode)) {
            log.warn("check_scan 二维码会话异常或访问频繁: {}", body);
            return R.fail("抖音二维码会话异常或访问频繁，请稍后重新生成二维码，并使用新二维码返回的cookie和token重试");
        }
        if (body.contains("系统繁忙") || body.contains("访问太频繁")) {
            log.warn("check_scan 系统繁忙: {}", body);
            return R.fail("抖音登录，系统繁忙，请稍后再试");
        } else {
            log.warn("check_scan 登录失败（无状态）: {}", body);
            return R.fail("登录失败");
        }
    }

    private R<Object> handleLoginConfirmed(String accountId, String cookie, String token, JsonNode dataNode, Long currentUserId) {
        log.info("check_scan login confirmed");
        if (currentUserId == null) {
            return R.fail("登录用户信息失效，请重新登录");
        }

        JsonNode userData = dataNode.path("data").path("user_data");
        if (userData.isMissingNode()) {
            return R.fail("登录成功，但用户数据缺失");
        }

        String secUserId = userData.path("sec_user_id").asText();
        String userId = userData.path("user_id").asText();
        if (StrUtil.isBlank(userId)) {
            return R.fail("登录成功，但 user_id 为空");
        }

        String sessionProxy = getLoginSessionProxy(token);
        if (StrUtil.isBlank(sessionProxy)) {
            log.warn("check_scan 登录确认后代理会话已过期, tokenPresent: {}", StrUtil.isNotBlank(token));
            return R.fail("登录成功，但代理会话已过期，请重新生成二维码登录");
        }

        RichBrandAccount richBrandAccount = getUserDataBySecUserId(secUserId, sessionProxy);
        if (richBrandAccount == null) {
            return R.fail("登录成功，但获取用户信息失败");
        }

        Map<String, String> specialData = new HashMap<>();
        specialData.put("sec_user_id", secUserId);
        specialData.put("user_id", userId);
        JsonNode securitySdk = dataNode.path("security_sdk");
        for (String field : List.of("ec_privateKey", "ticket", "ts_sign")) {
            String value = securitySdk.path(field).asText("");
            if (StrUtil.isNotBlank(value)) {
                specialData.put(field, value);
            }
        }
        richBrandAccount.setSpecialData(JSONUtil.toJsonStr(specialData));

        String newCookie = dataNode.path("cookie").asText();
        richBrandAccount.setCookie(StrUtil.isNotBlank(newCookie) ? newCookie : cookie);
        richBrandAccount.setPlatformType(PublicEnums.PlatformType.DY.getCode());
        richBrandAccount.setPublishStatus(1);
        richBrandAccount.setTaskStatus(1);
        richBrandAccount.setCreatedId(currentUserId);

        if (StrUtil.isNotBlank(accountId)) {
            richBrandAccount.setId(Long.parseLong(accountId));
        }

        Object mobile = redisUtil.get("rich:login:dy:mobile:" + token);
        if (mobile != null) {
            richBrandAccount.setMobile(mobile.toString());
            redisUtil.delete("rich:login:dy:mobile:" + token);
        }

        List<RichBrandAccount> existingList = findExistingDouyinAccounts(
                richBrandAccount.getUserId(), userId, secUserId);
        long otherUserCount = existingList.stream()
                .filter(item -> item.getCreatedId() != null && !Objects.equals(item.getCreatedId(), currentUserId))
                .count();
        if (otherUserCount > 0) {
            return R.fail("该账号已存在");
        }

        if (existingList.isEmpty() && StrUtil.isBlank(accountId)) {
            if (!richBrandAccountService.save(richBrandAccount)) {
                return R.fail("账号保存失败");
            }
        } else {
            if (StrUtil.isNotBlank(accountId)) {
                long sameUserOtherAccountCount = existingList.stream()
                        .filter(item -> !Objects.equals(item.getId(), Long.parseLong(accountId)))
                        .count();
                if (sameUserOtherAccountCount > 0) {
                    return R.fail("账号已存在，但账号id与扫码账号id不一致，请检查或使用正确的账号扫码登录");
                }
            }

            Long id = StrUtil.isNotBlank(accountId)
                    ? Long.parseLong(accountId)
                    : resolveCurrentOrUnownedAccountId(existingList, currentUserId);
            richBrandAccount.setId(id);
            if (!updateDouyinLoginAccount(richBrandAccount, currentUserId)) {
                return R.fail("账号保存失败");
            }
        }

        userProfileAnalyzeUtil.submitAnalyzeForCurrentUser(currentUserId);

        HashMap<String, Object> res = new HashMap<>();
        res.put("cookie", richBrandAccount.getCookie());
        res.put("accountId", richBrandAccount.getId());
        res.put("verify", "no");
        return R.ok(res);
    }

    private List<RichBrandAccount> findExistingDouyinAccounts(String profileUserId, String loginUserId, String secUserId) {
        Set<String> userIds = new LinkedHashSet<>();
        if (StrUtil.isNotBlank(profileUserId)) {
            userIds.add(profileUserId.trim());
        }
        if (StrUtil.isNotBlank(loginUserId)) {
            userIds.add(loginUserId.trim());
        }

        LambdaQueryWrapper<RichBrandAccount> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(RichBrandAccount::getPlatformType, PublicEnums.PlatformType.DY.getCode());
        queryWrapper.and(wrapper -> {
            boolean hasCondition = false;
            for (String candidate : userIds) {
                if (hasCondition) {
                    wrapper.or();
                }
                wrapper.eq(RichBrandAccount::getUserId, candidate);
                hasCondition = true;
            }
            if (StrUtil.isNotBlank(loginUserId)) {
                if (hasCondition) {
                    wrapper.or();
                }
                wrapper.like(RichBrandAccount::getSpecialData, loginUserId.trim());
                hasCondition = true;
            }
            if (StrUtil.isNotBlank(secUserId)) {
                if (hasCondition) {
                    wrapper.or();
                }
                wrapper.like(RichBrandAccount::getSpecialData, secUserId.trim());
            }
        });
        return richBrandAccountService.list(queryWrapper);
    }

    private boolean updateDouyinLoginAccount(RichBrandAccount account, Long currentUserId) {
        LambdaUpdateWrapper<RichBrandAccount> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(RichBrandAccount::getId, account.getId())
                .set(RichBrandAccount::getPlatformType, PublicEnums.PlatformType.DY.getCode())
                .set(RichBrandAccount::getCreatedId, currentUserId)
                .set(RichBrandAccount::getPublishStatus, 1)
                .set(RichBrandAccount::getTaskStatus, 1)
                .set(StrUtil.isNotBlank(account.getUserId()), RichBrandAccount::getUserId, account.getUserId())
                .set(StrUtil.isNotBlank(account.getUserName()), RichBrandAccount::getUserName, account.getUserName())
                .set(StrUtil.isNotBlank(account.getAvatarUrl()), RichBrandAccount::getAvatarUrl, account.getAvatarUrl())
                .set(StrUtil.isNotBlank(account.getAvatarImage()), RichBrandAccount::getAvatarImage, account.getAvatarImage())
                .set(account.getFans() != null, RichBrandAccount::getFans, account.getFans())
                .set(StrUtil.isNotBlank(account.getAccountType()), RichBrandAccount::getAccountType, account.getAccountType())
                .set(StrUtil.isNotBlank(account.getCookie()), RichBrandAccount::getCookie, account.getCookie())
                .set(StrUtil.isNotBlank(account.getMobile()), RichBrandAccount::getMobile, account.getMobile())
                .set(StrUtil.isNotBlank(account.getSpecialData()), RichBrandAccount::getSpecialData, account.getSpecialData());
        return richBrandAccountService.update(updateWrapper);
    }

    private Long resolveCurrentOrUnownedAccountId(List<RichBrandAccount> existingList, Long currentUserId) {
        return existingList.stream()
                .filter(item -> Objects.equals(item.getCreatedId(), currentUserId))
                .findFirst()
                .or(() -> existingList.stream()
                        .filter(item -> item.getCreatedId() == null)
                        .findFirst())
                .orElse(existingList.getFirst())
                .getId();
    }
    public R<Object> sendVerifyCodeOld(HashMap<String, String> reqData) {
        log.info("send_verify_code 发送验证码开始, param: {}", JSONUtil.toJsonStr(reqData));

        // 必填参数校验
        String token = reqData.getOrDefault("token", "");
        String cookie = reqData.getOrDefault("cookie", "");
        if (StrUtil.isBlank(token) || StrUtil.isBlank(cookie)) {
            return R.fail("token和cookie是必填");
        }

        // 可选参数
        String pwd = reqData.getOrDefault("pwd", "");
        String encrypt_uid = reqData.getOrDefault("encrypt_uid", null);
        String new_verify_flow = reqData.getOrDefault("new_verify_flow", null);
        String encrypt_oper_staff_uid = reqData.getOrDefault("encrypt_oper_staff_uid", null);
        String verify_ticket = reqData.getOrDefault("verify_ticket", null);

        // 构建 URL
        String baseUrl = PublicMoreApiConfig.getDouYinSendVerifyCodeUrl();
        String url = StrUtil.isNotBlank(pwd) ? baseUrl + "?pwd=" + pwd : baseUrl;

        // 构建基础表单（固定参数，无需每次重试重建）
        Map<String, Object> formData = new HashMap<>();
        BrandUtils.putIfNotNull(formData, "encrypt_uid", encrypt_uid);
        BrandUtils.putIfNotNull(formData, "new_verify_flow", new_verify_flow);
        BrandUtils.putIfNotNull(formData, "encrypt_oper_staff_uid", encrypt_oper_staff_uid);
        BrandUtils.putIfNotNull(formData, "verify_ticket", verify_ticket);

        String body = "";
        boolean success = false;

        // 重试机制
        for (int attempt = 0; attempt < 3; attempt++) {
            // 核心1：代理IP获取+表单处理 单独抽离，与HTTP请求解耦，每次重试重新处理
            String proxyIp = brandUtils.getProxyIp(token, false);
            if (StrUtil.isNotBlank(proxyIp)) {
                formData.put("proxy", proxyIp);
            } else {
                formData.remove("proxy"); // 防止上一轮重试残留无效代理IP
            }
            log.info("sendVerifyCode token:{},请求代理IP: {}", token,proxyIp);
            try (
                    // 核心2：try-with-resources 声明请求，JVM自动关闭HttpResponse，无需手动管理
                    HttpResponse response = HttpRequest.post(url)
                            .timeout(100000)
                            .header("Connection", "close")
                            .header("Cookie", cookie)
                            .form(formData)
                            .execute()
            ) {
                Map<String, List<String>> responseHeaders = response.headers();
                body = response.body();
                log.info("sendVerifyCode--请求参数：{},  proxyIp:{}, token:{},cookie：{},响应体：{},响应头：{}",JSONUtil.toJsonStr(formData), proxyIp,token,cookie,body, JSONUtil.toJsonStr(responseHeaders));

                if (response.isOk()) {
                    success = true;
                    break;
                }

                // 判断是否可重试
                int status = response.getStatus();
                if (status == 504 || (StrUtil.isNotBlank(body) &&
                        (body.contains("代理异常") || body.contains("网络连接错误")))) {
                    log.warn("send_verify_code 第 {} 次尝试失败，准备重试。body: {}", attempt + 1, body);
                    Thread.sleep(2000);
                } else {
                    break; // 不可重试的业务错误
                }

            } catch (Exception e) {
                log.error("send_verify_code 请求异常，第 {} 次尝试失败", attempt + 1, e);
                if (attempt < 2) {
                    try {
                        Thread.sleep(2000);
                    } catch (InterruptedException ignored) {
                        Thread.currentThread().interrupt();
                    }
                }
            }
            // 移除原finally块：try-with-resources 自动完成资源关闭，杜绝连接/流泄漏
        }

        if (!success) {
            log.error("send_verify_code 最终发送失败, body: {}", body);
            return R.fail("发送登录验证短信失败");
        }

        // 解析响应（原有逻辑完全保留，无任何修改）
        try {
            JsonNode jsonNode = objectMapper.readTree(body);
            JsonNode dataNode = jsonNode.path("data");
            String message = dataNode.path("message").asText("");

            if ("success".equals(message)) {
                return R.ok();
            } else {
                // 尝试提取更友好的错误描述
                String description = dataNode.path("data").path("description").asText("");
                if (StrUtil.isBlank(description)) {
                    description = "发送验证码失败";
                }
                log.error("send_verify_code 业务失败, response: {}", body);
                return R.fail(description);
            }

        } catch (JsonProcessingException e) {
            log.error("send_verify_code JSON解析失败: {}", ExceptionUtil.getMessage(e), e);
            return R.fail("验证码发送响应格式错误");
        }
    }

    public R<Object> verifyCodeOld(HashMap<String, String> reqData) {
        log.info("verify_code 验证码登录开始, param:{}", JSONUtil.toJsonStr(reqData));

        // 必填参数校验
        String token = reqData.getOrDefault("token", "");
        String cookie = reqData.getOrDefault("cookie", "");
        if (StrUtil.isBlank(token) || StrUtil.isBlank(cookie)) {
            return R.fail("token和cookie是必填");
        }

        // 提取其他可选参数
        String accountId = reqData.getOrDefault("accountId", "");
        String pwd = reqData.getOrDefault("pwd", "");
        String encrypt_uid = reqData.getOrDefault("encrypt_uid", null);
        String new_verify_flow = reqData.getOrDefault("new_verify_flow", null);
        String encrypt_oper_staff_uid = reqData.getOrDefault("encrypt_oper_staff_uid", null);
        String verify_ticket = reqData.getOrDefault("verify_ticket", null);
        String code = reqData.getOrDefault("code", null);

        // 构建请求 URL
        String baseUrl = PublicMoreApiConfig.getDouYinVerifyCodeUrl();
        String url = StrUtil.isNotBlank(pwd) ? baseUrl + "?pwd=" + pwd : baseUrl;

        // 构建基础表单数据（固定参数仅初始化一次，提升效率）
        Map<String, Object> formData = new HashMap<>();
        BrandUtils.putIfNotNull(formData, "encrypt_uid", encrypt_uid);
        BrandUtils.putIfNotNull(formData, "new_verify_flow", new_verify_flow);
        BrandUtils.putIfNotNull(formData, "encrypt_oper_staff_uid", encrypt_oper_staff_uid);
        BrandUtils.putIfNotNull(formData, "verify_ticket", verify_ticket);
        BrandUtils.putIfNotNull(formData, "code", code);

        String body = "";
        boolean success = false;

        // 重试机制
        for (int attempt = 0; attempt < 3; attempt++) {
            // 核心1：代理IP获取+表单更新 单独抽离，与HTTP请求解耦，每次重试重新处理
            String proxyIp = brandUtils.getProxyIp(token, false);
            if (StrUtil.isNotBlank(proxyIp)) {
                formData.put("proxy", proxyIp);
            } else {
                formData.remove("proxy"); // 防止上一轮重试残留无效代理IP，保证请求参数干净
            }
            log.info("verifyCode token:{},请求代理IP: {}", token,proxyIp);
            try (
                    // 核心2：try-with-resources 声明请求，JVM自动关闭HttpResponse，无需手动管理
                    HttpResponse response = HttpRequest.post(url)
                            .timeout(200_000)
                            .header("Connection", "close")
                            .header("cookie", cookie)
                            .form(formData)
                            .execute()
            ) {
                Map<String, List<String>> responseHeaders = response.headers();
                body = response.body();
                log.info("verifyCode--请求参数{}, proxyIp:{}, token:{},cookie：{},响应体：{},响应头：{}", JSONUtil.toJsonStr(formData),proxyIp,token,cookie,body, JSONUtil.toJsonStr(responseHeaders));
                if (response.isOk()) {
                    success = true;
                    break;
                }

                // 判断是否值得重试
                int status = response.getStatus();
                if (status == 504 || (StrUtil.isNotBlank(body) &&
                        (body.contains("代理异常") || body.contains("网络连接错误")))) {
                    log.warn("verifyCode 第 {} 次尝试失败，准备重试。body: {}", attempt + 1, body);
                    Thread.sleep(2000);
                } else {
                    break; // 不可重试的错误
                }

            } catch (Exception e) {
                log.error("verifyCode 请求异常，第 {} 次尝试失败", attempt + 1, e);
                if (attempt < 2) {
                    try {
                        Thread.sleep(2000);
                    } catch (InterruptedException ignored) {
                        Thread.currentThread().interrupt();
                    }
                }
            }
            // 移除原finally块：try-with-resources 自动完成资源关闭，杜绝网络连接/流泄漏
        }

        if (!success) {
            log.error("verifyCode 抖音短信验证最终失败, body: {}", body);
            return R.fail("抖音短信验证失败");
        }

        // 解析响应（原有逻辑完全保留，无任何修改）
        try {
            log.info("verifyCode 抖音短信验证响应: {}", body);
            JsonNode jsonNode = objectMapper.readTree(body);
            JsonNode dataNode = jsonNode.path("data");
            String message = dataNode.path("message").asText("");

            if ("success".equals(message)) {
                log.info("verifyCode 抖音短信验证成功，重新进行二维码校验");
                R<Object> objectR = checkScan(accountId, cookie, token, pwd);
                return objectR.getStatus() == 200 ? R.ok() : objectR;
            } else {
                String dataStr = dataNode.isMissingNode() ? "" : dataNode.toString();
                log.error("verifyCode 抖音短信验证业务失败, message: {}, data: {}", message, dataStr);
                return R.fail("抖音短信验证失败", dataStr);
            }

        } catch (JsonProcessingException e) {
            log.error("verifyCode JSON解析失败: {}", ExceptionUtil.getMessage(e), e);
            return R.fail("抖音短信验证响应格式错误");
        }
    }

    public RichBrandAccount getUserDataByUid(String userId, String token) {
        log.info("getUserDataByUid 开始获取抖音用户数据, userId: {}", userId);

        if (StrUtil.isBlank(userId)) {
            log.warn("getUserDataByUid userId 为空");
            return null;
        }

        HttpResponse response = null;
        String body = "";
        boolean success = false;

        for (int attempt = 0; attempt < 3; attempt++) {
            try {
                response = null;
                Map<String, Object> bodyData = new HashMap<>();
                bodyData.put("user_id", userId);
                String sessionProxy = attempt == 0 ? getLoginSessionProxy(token) : null;
                putProxy(bodyData, selectUserDataProxy(sessionProxy, attempt));
                response = HttpRequest.post(PublicMoreApiConfig.getDouYinUserDataByUidUrl())
                        .timeout(10_000)
                        .header("Connection", "close")
                        .body(JSONUtil.toJsonStr(bodyData))
                        .execute();

                body = response.body();
                if (response.isOk()) {
                    success = true;
                    break;
                }

                // 判断是否值得重试
                int status = response.getStatus();
                if (isRetryableUserDataFailure(status, body)) {
                    log.warn("getUserDataByUid 第 {} 次尝试失败，准备更换动态代理。状态码: {}",
                            attempt + 1, status);
                    Thread.sleep(2000);
                } else {
                    break; // 不可重试的业务错误
                }

            } catch (Exception e) {
                log.error("getUserDataByUid 第 {} 次请求异常", attempt + 1, e);
                if (attempt < 2) {
                    try {
                        Thread.sleep(2000);
                    } catch (InterruptedException ignored) {
                        Thread.currentThread().interrupt();
                    }
                }
            } finally {
                if (response != null) {
                    try {
                        response.close();
                    } catch (Exception ignored) {
                        // 忽略关闭异常
                    }
                }
            }
        }

        if (!success) {
            log.error("getUserDataByUid 最终调用失败, userId: {}", userId);
            return null;
        }

        try {
            log.info("getUserDataByUid 响应: {}", body);

            JsonNode root = objectMapper.readTree(body);
            String code = root.path("code").asText("");

            if (!"200".equals(code)) {
                String message = root.path("message").asText("未知错误");
                log.warn("getUserDataByUid 业务失败, code: {}, message: {}", code, message);
                return null;
            }

            JsonNode userNode = root.path("data").path("user");
            if (userNode.isMissingNode() || userNode.isNull()) {
                log.warn("getUserDataByUid 返回 data.user 为空");
                return null;
            }

            // 安全提取字段
            String shortId = userNode.path("short_id").asText();
            String nickname = userNode.path("nickname").asText();
            String uniqueId = userNode.path("unique_id").asText();
            long followerCount = userNode.path("follower_count").asLong();
            if (StrUtil.isBlank(nickname) && StrUtil.isBlank(uniqueId) && StrUtil.isBlank(shortId)) {
                log.warn("getUserDataByUid 返回 user 为空对象, userId: {}", userId);
                return null;
            }

            // 提取头像：优先找 .jpeg 或 .jpg 的 URL（更通用）
            String avatarUrl = extractAvatarUrl(userNode);

            RichBrandAccount richBrandAccount = new RichBrandAccount();
            richBrandAccount.setUserName(nickname);
            richBrandAccount.setUserId(StrUtil.isNotBlank(uniqueId) ? uniqueId : shortId);
            richBrandAccount.setAvatarUrl(avatarUrl);
            richBrandAccount.setFans(followerCount);

            // 异步 or 带超时下载头像？此处保留同步，但建议后续异步化
            if (StrUtil.isNotBlank(avatarUrl)) {
                try {
                    String base64Image = BrandUtils.downloadAvatarToBase64(avatarUrl);
                    richBrandAccount.setAvatarImage(base64Image);
                } catch (Exception e) {
                    log.warn("getUserDataByUid 下载头像失败, url: {}", avatarUrl, e);
                    // 头像非核心字段，失败不影响主体数据返回
                }
            }

            return richBrandAccount;

        } catch (JsonProcessingException e) {
            log.error("getUserDataByUid JSON解析失败, body: {}", body, e);
            return null;
        } catch (Exception e) {
            log.error("getUserDataByUid 处理响应异常", e);
            return null;
        }
    }

    @Override
    public RichBrandAccount getUserDataByShortId(String shortId) {
        log.info("getUserDataByShortId 开始获取抖音用户数据, shortId: {}", shortId);
        if (StrUtil.isBlank(shortId)) {
            log.warn("getUserDataByShortId shortId 为空");
            return null;
        }

        for (int attempt = 0; attempt < 3; attempt++) {
            try (HttpResponse response = HttpRequest.post(PublicMoreApiConfig.getDouYinUserDataByShortUrl())
                    .timeout(10_000)
                    .header("Connection", "close")
                    .body(JSONUtil.toJsonStr(buildUserDataRequest("user_id", shortId,
                            selectUserDataProxy(null, attempt))))
                    .execute()) {
                String body = response.body();
                if (response.isOk()) {
                    return parseDouyinUserData(body, "getUserDataByShortId", shortId);
                }
                if (!isRetryableUserDataFailure(response.getStatus(), body)) {
                    log.warn("getUserDataByShortId 请求失败, status={}, body={}", response.getStatus(), body);
                    return null;
                }
                log.warn("getUserDataByShortId 第 {} 次代理请求失败，准备更换动态代理", attempt + 1);
            } catch (Exception e) {
                log.error("getUserDataByShortId 第 {} 次请求异常", attempt + 1, e);
            }
        }
        log.error("getUserDataByShortId 最终调用失败, shortId: {}", shortId);
        return null;
    }

    public RichBrandAccount getUserDataBySecUserId(String secUserId) {
        return getUserDataBySecUserId(secUserId, null, true);
    }

    @Override
    public RichBrandAccount getUserDataBySecUserIdDirect(String secUserId) {
        return getUserDataBySecUserId(secUserId, null, false);
    }

    RichBrandAccount getUserDataBySecUserId(String secUserId, String requestProxy) {
        return getUserDataBySecUserId(secUserId, requestProxy, true);
    }

    private RichBrandAccount getUserDataBySecUserId(String secUserId, String requestProxy, boolean useProxy) {
        log.info("getUserDataBySecUserId 开始获取抖音用户数据, secUserId: {}", secUserId);

        if (StrUtil.isBlank(secUserId)) {
            log.warn("getUserDataBySecUserId secUserId 为空");
            return null;
        }

        HttpResponse response = null;
        String body = "";
        boolean success = false;

        for (int attempt = 0; attempt < 3; attempt++) {
            try {
                response = null;
                Map<String, Object> bodyData = new HashMap<>();
                bodyData.put("sec_user_id", secUserId);
                putProxy(bodyData, selectUserDataProxy(requestProxy, attempt, useProxy));
                response = HttpRequest.post(PublicMoreApiConfig.getDouYinUserDataV4Url())
                        .timeout(10_000)
                        .header("Connection", "close")
                        .body(JSONUtil.toJsonStr(bodyData))
                        .execute();

                body = response.body();
                if (response.isOk()) {
                    success = true;
                    break;
                }

                // 判断是否值得重试
                int status = response.getStatus();
                if (isRetryableUserDataFailure(status, body)) {
                    log.warn("getUserDataBySecUserId 第 {} 次尝试失败，准备更换动态代理。状态码: {}",
                            attempt + 1, status);
                    Thread.sleep(2000);
                } else {
                    break; // 不可重试的业务错误
                }

            } catch (Exception e) {
                log.error("getUserDataBySecUserId 第 {} 次请求异常", attempt + 1, e);
                if (attempt < 2) {
                    try {
                        Thread.sleep(2000);
                    } catch (InterruptedException ignored) {
                        Thread.currentThread().interrupt();
                    }
                }
            } finally {
                if (response != null) {
                    try {
                        response.close();
                    } catch (Exception ignored) {
                        // 忽略关闭异常
                    }
                }
            }
        }

        if (!success) {
            log.error("getUserDataBySecUserId 最终调用失败, secUserId: {}", secUserId);
            return null;
        }

        try {
            log.info("getUserDataBySecUserId 响应: {}", body);

            JsonNode root = objectMapper.readTree(body);
            String code = root.path("code").asText("");

            if (!"200".equals(code)) {
                String message = root.path("message").asText("未知错误");
                log.warn("getUserDataBySecUserId 业务失败, code: {}, message: {}", code, message);
                return null;
            }

            JsonNode userNode = root.path("data").path("user");
            if (userNode.isMissingNode() || userNode.isNull()) {
                log.warn("getUserDataBySecUserId 返回 data.user 为空");
                return null;
            }

            // 安全提取字段
            String shortId = userNode.path("short_id").asText();
            String nickname = userNode.path("nickname").asText();
            String uniqueId = userNode.path("unique_id").asText();
            long followerCount = userNode.path("follower_count").asLong();
            if (StrUtil.isBlank(nickname) && StrUtil.isBlank(uniqueId) && StrUtil.isBlank(shortId)) {
                log.warn("getUserDataBySecUserId 返回 user 为空对象, secUserId: {}", secUserId);
                return null;
            }

            // 提取头像：优先找 .jpeg 或 .jpg 的 URL（更通用）
            String avatarUrl = extractAvatarUrl(userNode);

            RichBrandAccount richBrandAccount = new RichBrandAccount();
            richBrandAccount.setUserName(nickname);
            richBrandAccount.setUserId(StrUtil.isNotBlank(uniqueId) ? uniqueId : shortId);
            richBrandAccount.setAvatarUrl(avatarUrl);
            richBrandAccount.setFans(followerCount);

            // 异步 or 带超时下载头像？此处保留同步，但建议后续异步化
            if (StrUtil.isNotBlank(avatarUrl)) {
                try {
                    String base64Image = BrandUtils.downloadAvatarToBase64(avatarUrl);
                    richBrandAccount.setAvatarImage(base64Image);
                } catch (Exception e) {
                    log.warn("getUserDataBySecUserId 下载头像失败, url: {}", avatarUrl, e);
                    // 头像非核心字段，失败不影响主体数据返回
                }
            }

            return richBrandAccount;

        } catch (JsonProcessingException e) {
            log.error("getUserDataBySecUserId JSON解析失败, body: {}", body, e);
            return null;
        } catch (Exception e) {
            log.error("getUserDataBySecUserId 处理响应异常", e);
            return null;
        }
    }


    // 提取头像 URL 的独立方法（增强可读性和扩展性）
    private void putProxy(Map<String, Object> bodyData, String proxy) {
        if (StrUtil.isNotBlank(proxy)) {
            bodyData.put("proxy", proxy.trim());
        }
    }

    private Map<String, Object> buildUserDataRequest(String field, String value, String proxy) {
        Map<String, Object> bodyData = new HashMap<>();
        bodyData.put(field, value);
        putProxy(bodyData, proxy);
        return bodyData;
    }

    private String selectUserDataProxy(String preferredProxy, int attempt) {
        return selectUserDataProxy(preferredProxy, attempt, true);
    }

    private String selectUserDataProxy(String preferredProxy, int attempt, boolean useProxy) {
        if (!useProxy) {
            return null;
        }
        if (attempt == 0 && StrUtil.isNotBlank(preferredProxy)) {
            return preferredProxy.trim();
        }
        return brandUtils.getProxyIp("", true);
    }

    private boolean isRetryableUserDataFailure(int status, String body) {
        return status == 407 || status == 417 || status == 429 || status == 504
                || (StrUtil.isNotBlank(body)
                && (body.contains("代理异常") || body.contains("网络连接错误")));
    }

    private RichBrandAccount parseDouyinUserData(String body, String logPrefix, String inputId) {
        try {
            JsonNode root = objectMapper.readTree(body);
            String code = root.path("code").asText("");
            if (!"200".equals(code)) {
                log.warn("{} 业务失败, code={}, message={}", logPrefix, code, root.path("message").asText(""));
                return null;
            }

            JsonNode userNode = root.path("data").path("user_info");
            if (userNode.isMissingNode() || userNode.isNull()) {
                log.warn("{} 返回 data.user_info 为空, inputId={}", logPrefix, inputId);
                return null;
            }

            String shortId = userNode.path("short_id").asText();
            String nickname = userNode.path("nickname").asText();
            String uniqueId = userNode.path("unique_id").asText();
            String uid = userNode.path("uid").asText();
            long followerCount = userNode.path("follower_count").asLong();
            if (StrUtil.isBlank(nickname) && StrUtil.isBlank(uniqueId) && StrUtil.isBlank(shortId) && StrUtil.isBlank(uid)) {
                log.warn("{} 返回 user 为空对象, inputId={}", logPrefix, inputId);
                return null;
            }

            String avatarUrl = extractAvatarUrl(userNode);
            RichBrandAccount richBrandAccount = new RichBrandAccount();
            richBrandAccount.setUserName(nickname);
            richBrandAccount.setUserId(StrUtil.isNotBlank(uniqueId) ? uniqueId : StrUtil.isNotBlank(uid) ? uid : shortId);
            richBrandAccount.setAvatarUrl(avatarUrl);
            richBrandAccount.setFans(followerCount);

            if (StrUtil.isNotBlank(avatarUrl)) {
                try {
                    richBrandAccount.setAvatarImage(BrandUtils.downloadAvatarToBase64(avatarUrl));
                } catch (Exception e) {
                    log.warn("{} 下载头像失败, url={}", logPrefix, avatarUrl, e);
                }
            }
            return richBrandAccount;
        } catch (Exception e) {
            log.error("{} 解析响应失败, body={}", logPrefix, body, e);
            return null;
        }
    }

    private String extractAvatarUrl(JsonNode userNode) {
        String avatarUrl = extractAvatarUrlFromList(userNode.path("avatar_300x300").path("url_list"));
        if (StrUtil.isNotBlank(avatarUrl)) {
            return avatarUrl;
        }
        avatarUrl = extractAvatarUrlFromList(userNode.path("avatar_168x168").path("url_list"));
        if (StrUtil.isNotBlank(avatarUrl)) {
            return avatarUrl;
        }
        avatarUrl = extractAvatarUrlFromList(userNode.path("avatar_medium").path("url_list"));
        if (StrUtil.isNotBlank(avatarUrl)) {
            return avatarUrl;
        }
        avatarUrl = extractAvatarUrlFromList(userNode.path("avatar_thumb").path("url_list"));
        if (StrUtil.isNotBlank(avatarUrl)) {
            return avatarUrl;
        }
        return extractAvatarUrlFromList(userNode.path("avatar_larger").path("url_list"));
    }

    private String extractAvatarUrlFromList(JsonNode urlListNode) {
        if (!urlListNode.isArray()) {
            return "";
        }
        // 优先匹配常见图片格式（更健壮）
        for (JsonNode node : urlListNode) {
            String url = node.asText();
            if (StrUtil.isNotBlank(url) && (url.contains(".jpeg") || url.contains(".jpg") || url.contains(".png"))) {
                return url;
            }
        }
        // 若无匹配，返回第一个（兜底）
        if (urlListNode.size() > 0) {
            return urlListNode.get(0).asText();
        }
        return "";
    }


    public boolean isGetCommentsAwemeList(String cookie, String cursor) {
        // 修复：cursor 为空时默认为 "0"
        String safeCursor = StrUtil.isBlank(cursor) ? "0" : cursor;

        try (
                // 核心改造：try-with-resources 声明请求，JVM自动关闭HttpResponse，无需手动管理
                HttpResponse response = HttpRequest.post(PublicMoreApiConfig.getDouYinCommentsAwemeListUrl())
                        .timeout(100_000)
                        .header("Cookie", cookie)
                        .header("Connection", "close")
                        .form("cursor", safeCursor)
                        .execute()
        ) {
            if (!response.isOk()) {
                log.error("isGetCommentsAwemeList 接口调用失败, 状态码: {}, 响应体片段: {}",
                        response.getStatus(), response.body());
                return false;
            }

            String body = response.body();
            JsonNode root = objectMapper.readTree(body);

            int code = root.path("code").asInt(-1);
            if (code != 200) {
                String msg = root.path("msg").asText("未知错误");
                log.warn("isGetCommentsAwemeList 业务失败, code: {}, msg: {}", code, msg);
                return false;
            }

            String statusCode = root.path("data").path("status_code").asText("");
            return "0".equals(statusCode); // status_code == "0" 表示成功

        } catch (Exception e) {
            log.error("isGetCommentsAwemeList 异常, cursor: {}, error: {}", safeCursor, ExceptionUtil.getMessage(e), e);
            return false;
        }
        // 移除原finally块：try-with-resources 自动完成资源关闭，杜绝连接/流泄漏
    }

    @Override
    public Boolean checkLoginState(Map<String,Object> params) {
        log.info("checkLoginState 抖音登录状态");
        String cookie = params.getOrDefault("cookie","").toString();
        if (StrUtil.isBlank(cookie))
            return false;
        boolean result = isGetCommentsAwemeList(cookie, "");
        log.info("checkLoginState 抖音登录状态: {}", result);
        return result;
    }

    public R<Object> publicSendVerifyCode(HashMap<String,String> reqData) {
        log.info("publicSendVerifyCode ,param:{}", JSONUtil.toJsonStr(reqData));
        String publicDetailId = reqData.getOrDefault("detailId", "");
        RichBrandContentPublicDetailsVo byId = richBrandContentPublicDetailsService.getInfoById(publicDetailId);
        String SubmitRes = byId.getSubmitRes();
        String cookie = byId.getUserCookie();
        JsonNode submitResJsonNode = null;
        try {
            submitResJsonNode = objectMapper.readTree(SubmitRes);
        } catch (JsonProcessingException e) {
            throw new RuntimeException(e);
        }

        // 7天有效期判断：创建时间 + 7天 是否 早于 当前时间
        Date expireTime = DateUtil.offsetDay(byId.getCreatedTime(), 3);
        if (expireTime.before(new Date())) {
            // 提示语优化：明确告知用户原因，提升交互体验
            return R.fail("超过处理时限，无法重新发送");
        }

        String encrypt_uid = BrandUtils.findFieldInJson(submitResJsonNode, "encrypt_uid");
        String verify_ticket = BrandUtils.findFieldInJson(submitResJsonNode, "verify_ticket");
        String new_verify_flow = BrandUtils.findFieldInJson(submitResJsonNode, "new_verify_flow");

        if (StrUtil.isBlank(cookie) || StrUtil.isBlank(encrypt_uid)) {
            log.error("publicSendVerifyCode 参数缺失 encrypt_uid:{},cookie：{}", encrypt_uid, cookie);
            return R.fail("参数缺失");
        }
        Map<String, Object> formData = new HashMap<>();
        if (StrUtil.isNotBlank(encrypt_uid)) formData.put("encrypt_uid", encrypt_uid);
        if (StrUtil.isNotBlank(new_verify_flow)) formData.put("new_verify_flow", new_verify_flow);
        if (StrUtil.isNotBlank(verify_ticket)) formData.put("verify_ticket", verify_ticket);
        String url = PublicMoreApiConfig.getDouYinCommitSendSmsUrl();

        formData.put("cookie", cookie);
         HttpRequest  request = HttpRequest.post(url)
                .timeout(100000)
                 .header("Connection", "close")
                 .form(formData);  // Hutool 支持传 Map
        // 最大重试3次（默认规则：502/503/504重试，指数退避1s/2s/4s）
        try (HttpResponse response = RetryHttpUtil.doRetry(request, 3)) {
            // 使用try-with-resources自动关闭响应，避免资源泄漏
            String body = response.body();
            log.info("publicSendVerifyCode 发送发布验证短信,body:{}", body);
            if (!response.isOk()) {
                log.error("publicSendVerifyCode 发送发布验证短信失败,body: " + body);
                return R.fail("发送发布验证短信失败");
            }
            try {
                JsonNode jsonNode = objectMapper.readTree(body);
                String message = jsonNode.path("data").path("message").asText("");
                if (!message.isEmpty() && !message.equals("success")) {
                    log.error("publicSendVerifyCode 发送发布验证短信失败," + JSONUtil.toJsonStr(jsonNode));
                    String description = jsonNode.path("data").path("data").path("description").asText("");
                    return R.fail(description);
                }
            } catch (JsonProcessingException e) {
                log.error("publicSendVerifyCode 错误: {}", ExceptionUtil.getMessage(e), e);
                return R.fail("发送发布验证短信错误");
            }
            HashMap<String, Object> result = new HashMap<>();
            result.put("cookie", cookie);
            result.put("encrypt_uid", encrypt_uid);
            result.put("new_verify_flow", StrUtil.isNotBlank(new_verify_flow)?new_verify_flow:"");
            result.put("verify_ticket", StrUtil.isNotBlank(verify_ticket)?verify_ticket:"");
            return R.ok(result);
        } catch (Exception e) {
            log.error("publicSendVerifyCode 错误: {}", ExceptionUtil.getMessage(e), e);
        }
       return R.fail("发送发布验证短信错误");
    }

    /**
     * 发布内容 校验验证码
     * @param reqData
     * @return
     */
    public R<Object> publicVerifyCode(HashMap<String,String> reqData) {
        log.info("publicVerifyCode 验证码校验开始,param:{}", JSONUtil.toJsonStr(reqData));

        String cookie = reqData.getOrDefault("cookie", "");
        String code = reqData.getOrDefault("code", null);

        if ( StrUtil.isBlank(code)|| StrUtil.isBlank(cookie)){
            return R.fail("code 和cookie是必填");
        }
        String encrypt_uid = reqData.getOrDefault("encrypt_uid", null);
        String new_verify_flow = reqData.getOrDefault("new_verify_flow", null);
        String verify_ticket = reqData.getOrDefault("verify_ticket", null);
        String detailId = reqData.getOrDefault("detailId", "0");

        String url = PublicMoreApiConfig.getDouYinCommitCheckSmsUrl();

        Map<String, Object> formData = new HashMap<>();
        if (StrUtil.isNotBlank(encrypt_uid)) formData.put("encrypt_uid", encrypt_uid);
        if (StrUtil.isNotBlank(new_verify_flow) ) formData.put("new_verify_flow", new_verify_flow);
        if (StrUtil.isNotBlank(verify_ticket)) formData.put("verify_ticket", verify_ticket);
        formData.put("code", code);
        HttpRequest request= HttpRequest.post(url)
                    .timeout(100_000)
                .header("Connection", "close")
                .header("cookie", cookie)
                    .form(formData) ; // Hutool 支持传 Map

        // 最大重试3次（默认规则：502/503/504重试，指数退避1s/2s/4s）
        try (HttpResponse response = RetryHttpUtil.doRetry(request, 1)) {
            // 使用try-with-resources自动关闭响应，避免资源泄漏
            String body = response.body();
            if (!response.isOk()) {
                log.error("publicVerifyCode 抖音发布 短信验证失败,body:" + body);
                return R.fail("抖音发布 短信验证失败");
            }
            try {
                log.info("publicVerifyCode 抖音发布 短信验证,body:{}", body);
                JsonNode jsonNode = objectMapper.readTree(body);
                String message = jsonNode.path("data").path("message").asText("");
                if (!message.isEmpty() && !message.equals("success")){
                    log.error("publicVerifyCode 抖音发布 短信验证失败");
                    String error_data = jsonNode.path("data").path("data").asText("");
                    return R.fail("抖音发布 短信验证失败",error_data);
                }
                if (message.equals("success")){
                    log.info("publicVerifyCode 抖音发布 短信验证成功");
                    LambdaUpdateWrapper<RichBrandContentPublicDetails> updateWrapper = new LambdaUpdateWrapper<>();
                    updateWrapper.eq(RichBrandContentPublicDetails::getId, Long.parseLong(detailId));
                    updateWrapper.set(RichBrandContentPublicDetails::getStatus,Integer.parseInt(PublicEnums.PublishRunStatus.RUNING.getCode()));
                    richBrandContentPublicDetailsService.update(updateWrapper);
                    HashMap<String, Object> param = new HashMap<>();
                    param.put("detailId", detailId);

                    boolean isPublicContent = isPublicContent(param);
                    if (isPublicContent){
                        updateWrapper.clear();
                        updateWrapper.eq(RichBrandContentPublicDetails::getId, Long.parseLong(detailId));
                        updateWrapper.set(RichBrandContentPublicDetails::getStatus,Integer.parseInt(PublicEnums.PublishRunStatus.RUNED.getCode()));
                        updateWrapper.set(RichBrandContentPublicDetails::getRemark, "验证成功后发布完成");
                        richBrandContentPublicDetailsService.update(updateWrapper);
                    }else {
                        log.info("publicVerifyCode 抖音发布 短信验证成功,内容检查发现未发布，开始加入任务中检查");
                        taskQueueManager.submitTask(detailId, "校验抖音发送内容是否成功", TaskType.TaskTypeEnum.CheckinSendContentTask.getCode(), param);
                    }
                    return R.ok();
                }
            } catch (JsonProcessingException e) {
                log.error("publicVerifyCode 错误: {}", ExceptionUtil.getMessage(e), e);
                return R.fail("抖音发布 短信验证错误");
            }
            return R.ok();
        } catch (Exception e) {
            log.error("publicVerifyCode 错误: {}", ExceptionUtil.getMessage(e), e);
        }
        return R.fail("抖音发布 短信验证错误");

    }

    @Override
    public PublicEnums.PlatformType getPlatformType() {
        return PublicEnums.PlatformType.DY;
    }

    private void applyDouyinPublishSecurity(HttpRequest request, RichBrandAccount account) {
        if (account == null || StrUtil.isBlank(account.getSpecialData())) {
            return;
        }
        try {
            JsonNode specialData = objectMapper.readTree(account.getSpecialData());
            JsonNode securitySdk = specialData.path("security_sdk");
            if (securitySdk.isMissingNode() || securitySdk.isNull()) {
                securitySdk = specialData;
            }
            for (String field : List.of("ec_privateKey", "ticket", "ts_sign")) {
                String value = securitySdk.path(field).asText("");
                if (StrUtil.isNotBlank(value)) {
                    request.form(field, value);
                }
            }
        } catch (JsonProcessingException e) {
            log.warn("抖音账号 {} 的发布安全参数格式无效", account.getId());
        }
    }

    private void rememberLatestQrSession(Long currentUserId, String accountId, String token) {
        if (currentUserId == null || StrUtil.isBlank(token)) {
            return;
        }
        redisUtil.set(buildActiveQrTokenKey(currentUserId, accountId), token,
                QR_SESSION_TTL_MINUTES, TimeUnit.MINUTES);
    }

    private R<Object> validateLatestQrSession(Long currentUserId, String accountId, String token) {
        try {
            Object latestToken = redisUtil.get(buildActiveQrTokenKey(currentUserId, accountId));
            if (latestToken != null && !token.equals(latestToken.toString())) {
                log.warn("check_scan 拒绝旧二维码会话, userId: {}, accountId: {}", currentUserId, accountId);
                return R.fail("二维码会话已更新，请使用最新二维码返回的cookie和token重新扫码");
            }
        } catch (Exception e) {
            log.warn("check_scan 校验最新二维码会话失败，继续调用三方接口: {}", e.getMessage());
        }
        return null;
    }

    private String getLoginSessionProxy(String token) {
        if (StrUtil.isBlank(token)) {
            return null;
        }
        Object proxy = redisUtil.get(QR_PROXY_KEY_PREFIX + token);
        return proxy == null ? null : StrUtil.trim(proxy.toString());
    }

    private String buildActiveQrTokenKey(Long currentUserId, String accountId) {
        String accountKey = StrUtil.isBlank(accountId) ? "new" : accountId.trim();
        return ACTIVE_QR_TOKEN_KEY_PREFIX + currentUserId + ":" + accountKey;
    }

    private void enqueueDouyinDetails(String itemId) {
        if (StrUtil.isBlank(itemId)) {
            return;
        }
        try {
            redisTemplate.opsForHash().put("rick:dyPublicDetailsAdd", itemId, 0);
        } catch (Exception e) {
            log.warn("抖音作品已发布，但加入详情补全队列失败，作品id:{}", itemId, e);
        }
    }

    private String buildDouyinShareUrl(String itemId, boolean imageNote) {
        if (StrUtil.isBlank(itemId)) {
            return "";
        }
        String contentType = imageNote ? "note" : "video";
        return "https://www.iesdouyin.com/share/" + contentType + "/" + itemId + "/";
    }

    public List<HashMap<String, Object>> publicImagesOld(Map<String,Object> params) throws RuntimeException {
        log.info("抖音单账号图片发布开始, bussId:{}", params.getOrDefault("bussId", ""));
        Long bussId = (Long)params.getOrDefault("bussId", "0");
        String publishTime= params.getOrDefault("publishTime","").toString();
        Long createdId =(Long) params.getOrDefault("createdId",0);
        if (!StrUtil.isBlank(publishTime)){
            if (!publishTime.equals("0")) {
                publishTime= BrandUtils.toTimestamp(publishTime);
//                DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
//                LocalDateTime localDateTime = LocalDateTime.parse(publishTime, formatter);
//                LocalDateTime now = LocalDateTime.now(); // 使用系统默认时区
//                if (localDateTime.isBefore(now)) {
//                    throw new RuntimeException("发布时间小于当前时间");
//                }
//                Long epochSecond = localDateTime.atZone(ZoneId.systemDefault()).toInstant().getEpochSecond();
//                publishTime = epochSecond.toString();
            }
        }else {
            publishTime="0";
        }

        List<String> images= new ArrayList<>();
        images= (List<String>) params.getOrDefault("images",new ArrayList<>());
        List<File>  imageFiles= (List<File>) params.getOrDefault("imageFiles",new ArrayList<>());
        String title= params.getOrDefault("title","").toString();
        String content= params.getOrDefault("content","").toString();
        //获取前端上传上来的所以话题
        List<HashMap<String,String>> topicList= (List<HashMap<String,String>>) params.getOrDefault("topics",new ArrayList<>());
        //过滤掉非抖音话题
        List<HashMap<String, String>> topics = topicList.stream().filter(
                topic -> topic.getOrDefault("platformType", "").toString()
                        .equals(PublicEnums.PlatformType.DY.getCode())).toList();

        List<String> names = topics.stream().map(topic -> topic.get("name")).toList();
        List<String> ids = topics.stream().map(topic -> topic.get("id")).toList();
        LambdaQueryWrapper<RichBrandAccount> queryWrapper =new LambdaQueryWrapper<RichBrandAccount>();
        queryWrapper.eq(RichBrandAccount::getPublishStatus, Integer.parseInt(PublicEnums.PublishStatus.Yes.getCode()));
        queryWrapper.eq(RichBrandAccount::getPlatformType, PublicEnums.PlatformType.DY.getCode());
        queryWrapper.last("LIMIT 500");
        if (createdId!=null) {
            queryWrapper.eq(RichBrandAccount::getCreatedId, createdId);
        }
        List<RichBrandAccount> richBrandAccounts = richBrandAccountService.list(queryWrapper);
        log.info("抖音 图片发布，此次账号个数：{}",richBrandAccounts.size());
        List<HashMap<String, Object>> resList=new ArrayList<>();
        if (!names.isEmpty()) {
            content += " #" + String.join(" #", names);
        }
        List<RichBrandContentPublicDetails> publicDetailsList=new ArrayList<>();
        for (RichBrandAccount richBrandAccount : richBrandAccounts) {
            String cookie =richBrandAccount.getCookie();
            RichBrandContentPublicDetails publicDetails = new RichBrandContentPublicDetails();
            publicDetails.setAccountId(richBrandAccount.getId());
            publicDetails.setPlatformType(richBrandAccount.getPlatformType());
            publicDetails.setTopic(JSONUtil.toJsonStr(topics));
            publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNED.getCode()));
            publicDetails.setBussId(bussId);
            publicDetails.setContent( content);
            publicDetails.setTitle(title);
            publicDetails.setCreatedId(createdId);

            HttpRequest request = HttpUtil.createPost(PublicMoreApiConfig.getDouYinCreateNoteUrl())
                    .header("cookie", cookie)
                    .form("title", title)
                    .form("description", content)
                    .form("challenges", JSONUtil.toJsonStr(ids))
                    .form("timing", publishTime)
                    .form("visibility_type", "0");
//
//        // 逐个添加图片
            boolean imageupload = true;
//            for (String img : images) {
//                try (FileOrUrlResource resource = FileOrUrlResource.of(img)) {
//                    request.form("images",
//                            new cn.hutool.core.io.resource.InputStreamResource(
//                                    resource.getInputStream(),
//                                    resource.getFilename()
//                            )
//                    );
//                } catch (IOException | URISyntaxException e) {
//                    imageupload=false;
//                    log.error("publicImages dy图片上传异常IOException :accountId:{}, {}",richBrandAccount.getUserId() , ExceptionUtil.getMessage(e), e);
//                   // throw new RuntimeException(e);
//                    break;
//                } catch (Exception e) {
//                    imageupload=false;
//                    log.error("publicImages dy图片上传异常:accountId:{}, {}",richBrandAccount.getUserId() , ExceptionUtil.getMessage(e), e);
//                   // throw new RuntimeException(e);
//                    break;
//                }
//            }
            if (!imageupload){
                HashMap<String, Object> result = new HashMap<>();
                result.put("state", "1");
                result.put("code", "");
                result.put("msg", "图片上传失败");
                result.put("account", richBrandAccount.getUserId());
                resList.add( result);
                publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNERR.getCode()));
                publicDetails.setRemark("图片上传失败");
                publicDetailsList.add(publicDetails);
                continue;
            }


// 创建一个项目内的临时目录（避免系统 tmp 权限问题）
//        File tempDir = new File("temp_uploads");
//        if (!tempDir.exists()) {
//            tempDir.mkdirs();
//        }
//        List<File> downloadedFiles = new ArrayList<>();
//        // 1. 逐个下载 OBS 图片到本地
//        for (String obsUrl : images) {
//            File localFile = downloadFromObs(obsUrl, tempDir);
//            downloadedFiles.add(localFile);
//        }
//        // 3. 添加多个 images 文件（字段名必须是 "images"）
//        for (File file : downloadedFiles) {
//            request.form("images", file);
//        }
            for (File file : imageFiles  ){
                request.form("images", file);
            }
//            request.form("images", new File("C:\\Users\\12515\\Desktop\\dddd.png"));
//            request.form("images", new File("C:\\Users\\12515\\Desktop\\dddd1.png"));

//            for (String img : images) {
//                request.form("images", new File(img));
//            }

//            JSONArray imagesJsonArray = new JSONArray();
//            // 解析单个话题字符串为JSON对象，添加到数组
//            imagesJsonArray.addAll(images);
//            // 转为无转义的JSON数组字符串（关键：接口需要的格式）
//            String imagesListStr = JSONUtil.toJsonStr(imagesJsonArray);
//            request.form("images",  imagesListStr);
            HttpResponse response=null;
            try {
                response = request.execute();
            }catch (Exception e){
                log.error("publicImages dy三方接口调用失败,accountId:{}, {}",richBrandAccount.getUserId() , ExceptionUtil.getMessage(e), e);
                publicDetails.setRemark("三方接口调用异常");
                publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNERR.getCode()));
                publicDetailsList.add(publicDetails);
                response.close();
                continue;
            }



            if (!response.isOk()) {
                String body = response.body();
                log.error("publicImages dy三方接口调用失败,HTTP 请求失败，accountId:{},状态码:{},body:{} "
                        ,richBrandAccount.getUserId(),response.getStatus(),body);

                if(body.contains("获取上传access失败，请检查cookie是否有效")|| body.contains("发布失败403")){
                    taskQueueManager.submitTask(richBrandAccount.getId().toString(), "", TaskType.TaskTypeEnum.LoginStateTask.getCode(), richBrandAccount.getId());
                    publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNERR_Login_Invalid.getCode()));
                    publicDetails.setRemark("登录失效");
                }else {
                    publicDetails.setRemark("三方接口调用失败");
                    publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNERR.getCode()));
                }
                publicDetails.setSubmitRes(body);
                publicDetailsList.add(publicDetails);
                response.close();
                continue;
            }
            String body = response.body();
            JsonNode root = null;
            try {
                log.info("抖音 publicImages accountId:{},三方接口返回:{}: " ,richBrandAccount.getUserId(),body);
                root = objectMapper.readTree(body);
            } catch (JsonProcessingException e) {
                log.error("抖音 publicImages accountId:{},三方接口调数据解析失败",richBrandAccount.getUserId());
                HashMap<String, Object> result = new HashMap<>();
                result.put("state", "1");
                result.put("code",  response.getStatus());
                result.put("msg", "publicImage 三方接口调数据解析失败");
                result.put("account", richBrandAccount.getUserId());
                resList.add( result);
                publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNERR.getCode()));
                publicDetails.setRemark("三方接口调数据解析失败");
                publicDetails.setSubmitRes(body);
                publicDetailsList.add(publicDetails);
                response.close();
                continue;
            }
//        for (File file : downloadedFiles) {
//            file.delete() ;
//        }
            int code = root.path("code").asInt();
            String msg = root.path("msg").asText();
            if (code != 200) {
                log.error("publicImages acountId:{} 抖音接口返回错误:{}",richBrandAccount.getUserId(), msg + " (code=" + code + ")");
                HashMap<String, Object> result = new HashMap<>();
                result.put("state", "1");
                result.put("code", response.getStatus());
                result.put("msg", msg);
                result.put("account", richBrandAccount.getUserId());
                resList.add( result);
                publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNERR.getCode()));
                publicDetails.setRemark("抖音接口返回错误");
                publicDetails.setSubmitRes(body);
                publicDetailsList.add(publicDetails);
                response.close();
               continue;
            }



            //需要验证
            String account_flow = root.path("data").path("account_flow").asText();
            if (StrUtil.isNotBlank(account_flow)&& account_flow.equals("verify")){
                publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNERR_Verify.getCode()));
                publicDetails.setRemark("需验证");
                publicDetails.setSubmitRes(body);
                publicDetailsList.add(publicDetails);
                response.close();
                continue;
            }

            String resultCode = root.path("data").path("status_code").asText();
            String status_msg = root.path("data").path("status_msg").asText();
            HashMap<String, Object> result = new HashMap<>();
            result.put("state", resultCode.equals("0")?"0":"1");
            result.put("code", resultCode);
            result.put("msg", StrUtil.isNotBlank(status_msg)?status_msg:msg);
            result.put("account", richBrandAccount.getUserId());
            resList.add( result);
            publicDetails.setStatus(resultCode.equals("0")?Integer.parseInt(PublicEnums.PublishRunStatus.RUNED.getCode()):Integer.parseInt(PublicEnums.PublishRunStatus.RUNERR.getCode()));
            publicDetails.setRemark(result.get("msg").toString());
            publicDetails.setSubmitRes(body);
            publicDetailsList.add(publicDetails);
            response.close();
        }
        if (!publicDetailsList.isEmpty()) {
            richBrandContentPublicDetailsService.saveBatch(publicDetailsList);
        }
        return resList;
    }

    public List<HashMap<String, Object>> publicImages(Map<String,Object> params) throws RuntimeException {
        log.info("抖音 图片发布:{}", JSONUtil.toJsonStr(params));
        Long bussId = (Long)params.getOrDefault("bussId", "0");
        String publishTime= params.getOrDefault("publishTime","").toString();
        Long createdId =(Long) params.getOrDefault("createdId",0L);
        List<String> images = (List<String>) params.getOrDefault("images", new ArrayList<>());
        List<File>  imageFiles= (List<File>) params.getOrDefault("imageFiles",new ArrayList<>());
        String title= params.getOrDefault("title","").toString();
        String content= params.getOrDefault("content","").toString();
        //获取前端上传上来的所以话题
        List<HashMap<String,String>> topicList= (List<HashMap<String,String>>) params.getOrDefault("topics",new ArrayList<>());
        //过滤掉非抖音话题
        List<HashMap<String, String>> topics = topicList.stream().filter(
                topic -> topic.getOrDefault("platformType", "").toString()
                        .equals(PublicEnums.PlatformType.DY.getCode())).toList();


//        LambdaQueryWrapper<RichBrandAccount> queryWrapper =new LambdaQueryWrapper<RichBrandAccount>();
//        queryWrapper.eq(RichBrandAccount::getPublishStatus, Integer.parseInt(PublicEnums.PublishStatus.Yes.getCode()));
//        queryWrapper.eq(RichBrandAccount::getPlatformType, PublicEnums.PlatformType.DY.getCode());
//        queryWrapper.last("LIMIT 500");
//        if (createdId!=null) {
//            queryWrapper.eq(RichBrandAccount::getCreatedId, createdId);
//        }
        List<RichBrandAccount> richBrandAccounts = richBrandAccountService.getAccountByPublicDescBussId(bussId,PublicEnums.PlatformType.DY.getCode());
        log.info("抖音 图片发布，此次账号个数：{}",richBrandAccounts.size());

        List<RichBrandContentPublicDetails> publicDetailsList=new ArrayList<>();
        for (RichBrandAccount richBrandAccount : richBrandAccounts) {
            HashMap<String, Object> publicParam = new HashMap<>();
            publicParam.put("title", title);
            publicParam.put("content", content);
            publicParam.put("imageFiles", imageFiles);
            publicParam.put("images", images);
            publicParam.put("publishTime", publishTime);
            publicParam.put("richBrandAccount", richBrandAccount);
            publicParam.put("publishSource", params.getOrDefault("publishSource",""));
            publicParam.put("topics", topics);
            publicParam.put("bussId", bussId);
            publicParam.put("publishType", params.getOrDefault("publishType",""));
            publicParam.put("createdId", createdId);

            LambdaUpdateWrapper<RichBrandContentPublicDetails> updateWrapper = new LambdaUpdateWrapper<>();
            updateWrapper.eq(RichBrandContentPublicDetails::getBussId, bussId);
            updateWrapper.eq(RichBrandContentPublicDetails::getAccountId, richBrandAccount.getId());
            updateWrapper.eq(RichBrandContentPublicDetails::getPlatformType, PublicEnums.PlatformType.DY.getCode());
            updateWrapper.set(RichBrandContentPublicDetails::getStatus, Integer.parseInt(PublicEnums.PublishRunStatus.RUNING.getCode()));
            richBrandContentPublicDetailsService.update(updateWrapper);

            RichBrandContentPublicDetails richBrandContentPublicDetails = publicImagesOneAccount(publicParam);
            updateWrapper.clear();
            updateWrapper.eq(RichBrandContentPublicDetails::getBussId, bussId);
            updateWrapper.eq(RichBrandContentPublicDetails::getAccountId, richBrandContentPublicDetails.getAccountId());
            updateWrapper.eq(RichBrandContentPublicDetails::getPlatformType, PublicEnums.PlatformType.DY.getCode());
            richBrandContentPublicDetailsService.update(richBrandContentPublicDetails, updateWrapper);

            publicDetailsList.add(richBrandContentPublicDetails);
        }
//        if (!publicDetailsList.isEmpty()) {
//            richBrandContentPublicDetailsService.saveBatch(publicDetailsList);
//        }
        return null;
    }

    public RichBrandContentPublicDetails publicImagesOneAccount(Map<String,Object> params) throws RuntimeException {
        log.info("抖音单账号图片发布开始, bussId:{}", params.getOrDefault("bussId", ""));
        Long bussId = (Long) params.getOrDefault("bussId", "0");
        String publishTime = params.getOrDefault("publishTime", "").toString();
        Long createdId = (Long) params.getOrDefault("createdId", 0L);
        if (!StrUtil.isBlank(publishTime)) {
            if (!publishTime.equals("0")) {
                publishTime = BrandUtils.toTimestamp(publishTime);
            }
        } else {
            publishTime = "0";
        }

        RichBrandAccount richBrandAccount = (RichBrandAccount) params.get("richBrandAccount");
        List<String> images = (List<String>) params.getOrDefault("images", new ArrayList<>());
        List<File> imageFiles = (List<File>) params.getOrDefault("imageFiles", new ArrayList<>());
        String title = params.getOrDefault("title", "").toString();
        String content = params.getOrDefault("content", "").toString();
        //获取前端上传上来的所以话题
        List<HashMap<String, String>> topicList = (List<HashMap<String, String>>) params.getOrDefault("topics", new ArrayList<>());
        //过滤掉非抖音话题
        List<HashMap<String, String>> topics = topicList.stream().filter(
                topic -> topic.getOrDefault("platformType", "").toString()
                        .equals(PublicEnums.PlatformType.DY.getCode())).toList();

        List<String> names = topics.stream().map(topic -> topic.get("name")).toList();
        List<String> ids = topics.stream().map(topic -> topic.get("id")).toList();

        log.info("抖音 图片发布,开始对UserId:{} 发布", richBrandAccount.getUserId());

        if (!names.isEmpty()) {
            content += " #" + String.join(" #", names);
        }

        String cookie = richBrandAccount.getCookie();
        RichBrandContentPublicDetails publicDetails = new RichBrandContentPublicDetails();
        publicDetails.setAccountId(richBrandAccount.getId());
        publicDetails.setPlatformType(richBrandAccount.getPlatformType());
        publicDetails.setTopic(JSONUtil.toJsonStr(topics));
        publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNED.getCode()));
        publicDetails.setBussId(bussId);
        publicDetails.setContent(content);
        publicDetails.setTitle(title);
        publicDetails.setCreatedId(createdId);
        publicDetails.setCreatedTime(new Date());
        publicDetails.setSendPath(JSONUtil.toJsonStr(images));
        HttpRequest request = HttpUtil.createPost(PublicMoreApiConfig.getDouYinCreateNoteUrl())
                .timeout(1000_000)
                .header("cookie", cookie)
                .header("Connection", "close")
                .form("title", title)
                .form("description", content)
                .form("challenges", JSONUtil.toJsonStr(ids))
                .form("timing", publishTime)
                .form("visibility_type", "0");
        applyDouyinPublishSecurity(request, richBrandAccount);
        for (File file : imageFiles) {
            request.form("images", file);
        }

        try (HttpResponse response = RetryHttpUtil.doRetry(request, 0)) {
            if (!response.isOk()) {
                String body = response.body();
                log.error("publicImages dy三方接口调用失败,HTTP 请求失败，accountId:{},状态码:{},body:{} "
                        , richBrandAccount.getUserId(), response.getStatus(), body);

                if (body.contains("获取上传access失败，请检查cookie是否有效") || body.contains("发布失败403")) {
                    taskQueueManager.submitTask(richBrandAccount.getId().toString(), "", TaskType.TaskTypeEnum.LoginStateTask.getCode(), richBrandAccount.getId());
                    publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNERR_Login_Invalid.getCode()));
                    publicDetails.setRemark("登录失效");
                } else {
                    publicDetails.setRemark("三方接口调用失败");
                    publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNERR.getCode()));
                }
                publicDetails.setSubmitRes(body);
                return publicDetails;
            }
            String body = response.body();
            JsonNode root = null;
            try {
                log.info("抖音 publicImages accountId:{},三方接口返回:{}: ", richBrandAccount.getUserId(), body);
                root = objectMapper.readTree(body);
            } catch (JsonProcessingException e) {
                log.error("抖音 publicImages accountId:{},三方接口调数据解析失败", richBrandAccount.getUserId());

                publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNERR.getCode()));
                publicDetails.setRemark("三方接口调数据解析失败");
                publicDetails.setSubmitRes(body);
                return publicDetails;
            }
            int code = root.path("code").asInt();
            String msg = root.path("msg").asText();
            if (code != 200) {
                log.error("publicImages acountId:{} 抖音接口返回错误:{}", richBrandAccount.getUserId(), msg + " (code=" + code + ")");
                publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNERR.getCode()));
                publicDetails.setRemark("抖音接口返回错误");
                publicDetails.setSubmitRes(body);
                return publicDetails;
            }

            //需要验证
            String account_flow = root.path("data").path("account_flow").asText();
            if (StrUtil.isNotBlank(account_flow) && account_flow.equals("verify")) {
                publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNERR_Verify.getCode()));
                publicDetails.setRemark("需验证");
                publicDetails.setSubmitRes(body);
                return publicDetails;
            }
            String resultCode = root.path("data").path("status_code").asText();
            String status_msg = root.path("data").path("status_msg").asText();
            String item_id = root.path("data").path("item_id").asText();
            if (StrUtil.isNotBlank(item_id)) {
                publicDetails.setPlatformContentId(item_id);
                publicDetails.setContentUrl(buildDouyinShareUrl(item_id, true));
            }
            publicDetails.setStatus(resultCode.equals("0") ? Integer.parseInt(PublicEnums.PublishRunStatus.RUNED.getCode()) : Integer.parseInt(PublicEnums.PublishRunStatus.RUNERR.getCode()));
            publicDetails.setRemark(StrUtil.isNotBlank(status_msg) ? status_msg : msg);
            publicDetails.setSubmitRes(body);
            if (resultCode.equals("0")) {
                enqueueDouyinDetails(item_id);
            }
            return publicDetails;
        } catch (Exception e) {
            log.error("publicImages dy三方接口调用失败,accountId:{}, {}", richBrandAccount.getUserId(), ExceptionUtil.getMessage(e), e);
            publicDetails.setRemark("三方接口调用异常");
            publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNERR.getCode()));
            return publicDetails;
        }
    }

    public List<HashMap<String, Object>> publicVideoOld(Map<String,Object> params) throws RuntimeException {
        log.info("抖音 Video发布:{}", JSONUtil.toJsonStr(params));
        String publishTime= params.getOrDefault("publishTime","").toString();
        Long createdId =(Long) params.getOrDefault("createdId",0);
        if (!StrUtil.isBlank(publishTime)){
            if (!publishTime.equals("0")) {
                publishTime= BrandUtils.toTimestamp(publishTime);
            }
        }else {
            publishTime="0";
        }

        Long bussId = (Long)params.getOrDefault("bussId", "0");
        String title= params.getOrDefault("title","").toString();
        String content= params.getOrDefault("content","").toString();
        //File video= (File) params.getOrDefault("video",null  ) ;
        File cover= (File) params.getOrDefault("cover",null  ) ;
        String videoUrl=  params.getOrDefault("videoUrl","").toString() ;
        //获取前端上传上来的所以话题
        List<HashMap<String,String>> topicList= (List<HashMap<String,String>>) params.getOrDefault("topics",new ArrayList<>());
        //过滤掉非抖音话题
        List<HashMap<String, String>> topics = topicList.stream().filter(
                topic -> topic.getOrDefault("platformType", "").toString()
                        .equals(PublicEnums.PlatformType.DY.getCode())).toList();

        List<String> names = topics.stream().map(topic -> topic.get("name")).toList();
        List<String> ids = topics.stream().map(topic -> topic.get("id")).toList();

        LambdaQueryWrapper<RichBrandAccount> queryWrapper =new LambdaQueryWrapper<RichBrandAccount>();
        queryWrapper.eq(RichBrandAccount::getPublishStatus, Integer.parseInt(PublicEnums.PublishStatus.Yes.getCode()));
        queryWrapper.eq(RichBrandAccount::getPlatformType, PublicEnums.PlatformType.DY.getCode());
        queryWrapper.last("LIMIT 500");
        queryWrapper.eq(RichBrandAccount::getCreatedId, createdId);

        List<RichBrandAccount> richBrandAccounts = richBrandAccountService.list(queryWrapper);
        log.info("抖音 视频发布，此次账号个数：{}",richBrandAccounts.size());
        List<HashMap<String, Object>> resList=new ArrayList<>();
        if (!names.isEmpty()) {
            content += " #" + String.join(" #", names);
        }
        List<RichBrandContentPublicDetails> publicDetailsList=new ArrayList<>();
        for (RichBrandAccount richBrandAccount : richBrandAccounts) {
            log.info("抖音 Video,开始对UserId:{} 发布", richBrandAccount.getUserId());

            RichBrandContentPublicDetails publicDetails = new RichBrandContentPublicDetails();
            publicDetails.setAccountId(richBrandAccount.getId());
            publicDetails.setPlatformType(richBrandAccount.getPlatformType());
            publicDetails.setTopic(JSONUtil.toJsonStr(topics));
            publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNED.getCode()));
            publicDetails.setBussId(bussId);
            publicDetails.setContent( content);
            publicDetails.setTitle(title);
            publicDetails.setCreatedId(createdId);
            String cookie =richBrandAccount.getCookie();
            HttpRequest request = HttpUtil.createPost(PublicMoreApiConfig.getDouYinCreateVodUrl())
                    .header("cookie", cookie)
                    .form("title", title)
                    .form("description", content)
                    .form("challenges", JSONUtil.toJsonStr(ids))
                    .form("timing", publishTime)
                    .form("visibility_type", "0")
                    .form("video", videoUrl)
                    .form("upload_poster", cover);//封面



// 创建一个项目内的临时目录（避免系统 tmp 权限问题）
//        File tempDir = new File("temp_uploads");
//        if (!tempDir.exists()) {
//            tempDir.mkdirs();
//        }
//        List<File> downloadedFiles = new ArrayList<>();
//        // 1. 逐个下载 OBS 图片到本地
//        for (String obsUrl : images) {
//            File localFile = downloadFromObs(obsUrl, tempDir);
//            downloadedFiles.add(localFile);
//        }
//        // 3. 添加多个 images 文件（字段名必须是 "images"）
//        for (File file : downloadedFiles) {
//            request.form("images", file);
//        }

            HttpResponse response=null;
            try {
                response = request.execute();
            }catch (Exception e){
                log.error("publicVideo dy三方接口调用失败,accountId:{}, {}",richBrandAccount.getUserId() , ExceptionUtil.getMessage(e), e);
                publicDetails.setRemark("三方接口调用异常");
                publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNERR.getCode()));
                publicDetailsList.add(publicDetails);
                response.close();
                continue;
            }
            if (!response.isOk()) {
                String body = response.body();
                log.error("publicVideo dy三方接口调用失败,HTTP 请求失败，accountId:{},状态码:{},body:{} "
                        ,richBrandAccount.getUserId(),response.getStatus(),body);
                if(body.contains("获取上传access失败，请检查cookie是否有效") || body.contains("发布失败403")){
                    taskQueueManager.submitTask(richBrandAccount.getId().toString(), "", TaskType.TaskTypeEnum.LoginStateTask.getCode(), richBrandAccount.getId());
                }
                HashMap<String, Object> result = new HashMap<>();
                result.put("state", "1");
                result.put("code",  response.getStatus());
                result.put("msg", "`publicVideo` 三方接口调用失败");
                result.put("account", richBrandAccount.getUserId());
                resList.add( result);
                publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNERR.getCode()));
                publicDetails.setRemark("三方接口调用失败");
                publicDetails.setSubmitRes(body);
                publicDetailsList.add(publicDetails);
                response.close();
                continue;
            }
            String body = response.body();
            JsonNode root = null;
            try {
                log.info("抖音 publicVideo accountId:{},三方接口返回:{}: " ,richBrandAccount.getUserId(),body);
                root = objectMapper.readTree(body);
            } catch (JsonProcessingException e) {
                log.error("抖音 publicVideo accountId:{},三方接口调数据解析失败",richBrandAccount.getUserId());
                HashMap<String, Object> result = new HashMap<>();
                result.put("state", "1");
                result.put("code",  response.getStatus());
                result.put("msg", "publicVideo 三方接口调数据解析失败");
                result.put("account", richBrandAccount.getUserId());
                resList.add( result);

                publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNERR.getCode()));
                publicDetails.setRemark("三方接口调数据解析失败");
                publicDetails.setSubmitRes(body);
                publicDetailsList.add(publicDetails);
                response.close();
                continue;
            }
//        for (File file : downloadedFiles) {
//            file.delete() ;
//        }
            int code = root.path("code").asInt();
            String msg = root.path("msg").asText();
            if (code != 200) {
                log.error("publicVideo acountId:{} 抖音接口返回错误:{}",richBrandAccount.getUserId(), msg + " (code=" + code + ")");
                HashMap<String, Object> result = new HashMap<>();
                result.put("state", "1");
                result.put("code", response.getStatus());
                result.put("msg", msg);
                result.put("account", richBrandAccount.getUserId());
                resList.add( result);

                publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNERR.getCode()));
                publicDetails.setRemark("三方接口返回错误");
                publicDetails.setSubmitRes(body);
                publicDetailsList.add(publicDetails);
                response.close();
                continue;
            }

            String account_flow = root.path("data").path("account_flow").asText();
            if (StrUtil.isNotBlank(account_flow)){

            }

            String resultCode = root.path("data").path("status_code").asText();
            String status_msg = root.path("data").path("status_msg").asText();
            HashMap<String, Object> result = new HashMap<>();
            result.put("state", resultCode.equals("0")?"0":"1");
            result.put("code", resultCode);
            result.put("msg", StrUtil.isNotBlank(status_msg)?status_msg:msg);
            result.put("account", richBrandAccount.getUserId());
            resList.add( result);

            publicDetails.setStatus(resultCode.equals("0")?Integer.parseInt(PublicEnums.PublishRunStatus.RUNED.getCode()):Integer.parseInt(PublicEnums.PublishRunStatus.RUNERR.getCode()));
            publicDetails.setRemark(result.get("msg").toString());
            publicDetails.setSubmitRes(body);
            publicDetailsList.add(publicDetails);
            response.close();
        }
        if (!publicDetailsList.isEmpty()) {
            richBrandContentPublicDetailsService.saveBatch(publicDetailsList);
        }
        return resList;
    }

    public List<HashMap<String, Object>> publicVideo(Map<String,Object> params) throws RuntimeException {
        log.info("抖音 Video发布:{}", JSONUtil.toJsonStr(params));

        String publishSource = params.getOrDefault("publishSource", "").toString();
        if (!StrUtil.isBlank(publishSource) && publishSource.equals(PublicEnums.PublishSource.GEO.getCode())) {
            publicVideoGEO(params);
        }else {
            publicVideoNormal(params);
        }
        return null;
    }

    public List<RichBrandContentPublicDetails> publicVideoNormal(Map<String,Object> params) throws RuntimeException {
        log.info("抖音 publicVideoNormal发布:{}", JSONUtil.toJsonStr(params));
        String publishTime= params.getOrDefault("publishTime","").toString();
        Long createdId =(Long) params.getOrDefault("createdId",0l);
        Long bussId = (Long)params.getOrDefault("bussId", "0");
        String title= params.getOrDefault("title","").toString();
        String content= params.getOrDefault("content","").toString();
        //File video= (File) params.getOrDefault("video",null  ) ;
        File cover= (File) params.getOrDefault("cover",null  ) ;
        String videoUrl=  params.getOrDefault("videoUrl","").toString() ;
        //获取前端上传上来的所以话题
        List<HashMap<String,String>> topicList= (List<HashMap<String,String>>) params.getOrDefault("topics",new ArrayList<>());
        //过滤掉非抖音话题
        List<HashMap<String, String>> topics = topicList.stream().filter(
                topic -> topic.getOrDefault("platformType", "").toString()
                        .equals(PublicEnums.PlatformType.DY.getCode())).toList();


//        LambdaQueryWrapper<RichBrandAccount> queryWrapper =new LambdaQueryWrapper<RichBrandAccount>();
//        queryWrapper.eq(RichBrandAccount::getPublishStatus, Integer.parseInt(PublicEnums.PublishStatus.Yes.getCode()));
//        queryWrapper.eq(RichBrandAccount::getPlatformType, PublicEnums.PlatformType.DY.getCode());
//        queryWrapper.last("LIMIT 500");
//        queryWrapper.eq(RichBrandAccount::getCreatedId, createdId);
//        List<RichBrandAccount> richBrandAccounts = richBrandAccountService.list(queryWrapper);

        List<RichBrandAccount> richBrandAccounts = richBrandAccountService.getAccountByPublicDescBussId(bussId,PublicEnums.PlatformType.DY.getCode());
        log.info("抖音 视频发布，此次账号个数：{}",richBrandAccounts.size());

        List<RichBrandContentPublicDetails> publicDetailsList=new ArrayList<>();
        for (RichBrandAccount richBrandAccount : richBrandAccounts) {
            log.info("抖音 Video,开始对UserId:{} 发布", richBrandAccount.getUserId());

            HashMap<String, Object> publicParam = new HashMap<>();
            publicParam.put("title", title);
            publicParam.put("content", content);
            publicParam.put("cover", cover);
            publicParam.put("videoUrl", videoUrl);
            publicParam.put("publishTime", publishTime);
            publicParam.put("richBrandAccount", richBrandAccount);
            publicParam.put("publishSource", params.getOrDefault("publishSource",""));
            publicParam.put("geoTaskId", params.getOrDefault("geoTaskId",""));
            publicParam.put("topics", topics);
            publicParam.put("bussId", bussId);
            publicParam.put("publishType", params.getOrDefault("publishType",""));
            publicParam.put("createdId", createdId);

            LambdaUpdateWrapper<RichBrandContentPublicDetails> updateWrapper = new LambdaUpdateWrapper<>();
            updateWrapper.eq(RichBrandContentPublicDetails::getBussId, bussId);
            updateWrapper.eq(RichBrandContentPublicDetails::getAccountId, richBrandAccount.getId());
            updateWrapper.eq(RichBrandContentPublicDetails::getPlatformType, PublicEnums.PlatformType.DY.getCode());
            updateWrapper.set(RichBrandContentPublicDetails::getStatus, Integer.parseInt(PublicEnums.PublishRunStatus.RUNING.getCode()));
            richBrandContentPublicDetailsService.update(updateWrapper);

            RichBrandContentPublicDetails richBrandContentPublicDetails = publicOneVideoOneAccount(publicParam);
            updateWrapper.clear();
            updateWrapper.eq(RichBrandContentPublicDetails::getBussId, bussId);
            updateWrapper.eq(RichBrandContentPublicDetails::getAccountId, richBrandContentPublicDetails.getAccountId());
            updateWrapper.eq(RichBrandContentPublicDetails::getPlatformType, PublicEnums.PlatformType.DY.getCode());
            richBrandContentPublicDetailsService.update(richBrandContentPublicDetails, updateWrapper);
            publicDetailsList.add(richBrandContentPublicDetails);

        }
//        if (!publicDetailsList.isEmpty()) {
//            richBrandContentPublicDetailsService.saveBatch(publicDetailsList);
//        }
        return publicDetailsList;
    }


    public List<RichBrandContentPublicDetails> publicVideoGEO(Map<String,Object> params) throws RuntimeException {
        log.info("抖音 publicVideoGEO 发布:{}", JSONUtil.toJsonStr(params));
        String publishTime= params.getOrDefault("publishTime","").toString();
        Long createdId =(Long) params.getOrDefault("createdId", 0L);
        List<HashMap<String, Object>> videoAndTitleList= (List<HashMap<String, Object>>)params.getOrDefault("videoAndTitleList",new ArrayList<>());
        Long bussId = (Long)params.getOrDefault("bussId", "0");

        //获取前端上传上来的所以话题
        List<HashMap<String,String>> topicList= (List<HashMap<String,String>>) params.getOrDefault("topics",new ArrayList<>());
        //过滤掉非抖音话题
        List<HashMap<String, String>> topics = topicList.stream().filter(
                topic -> topic.getOrDefault("platformType", "").toString()
                        .equals(PublicEnums.PlatformType.DY.getCode())).toList();

//        LambdaQueryWrapper<RichBrandAccount> queryWrapper =new LambdaQueryWrapper<RichBrandAccount>();
//        queryWrapper.eq(RichBrandAccount::getPublishStatus, Integer.parseInt(PublicEnums.PublishStatus.Yes.getCode()));
//        queryWrapper.eq(RichBrandAccount::getPlatformType, PublicEnums.PlatformType.DY.getCode());
//        queryWrapper.last("LIMIT 500");
//        queryWrapper.eq(RichBrandAccount::getCreatedId, createdId);
//
//        List<RichBrandAccount> richBrandAccounts = richBrandAccountService.list(queryWrapper);
        List<RichBrandAccount> richBrandAccounts = richBrandAccountService.getAccountByPublicDescBussId(bussId,PublicEnums.PlatformType.DY.getCode());
        int loopCount= Math.min(richBrandAccounts.size(),videoAndTitleList.size());
        log.info("抖音 视频发布，此次账号个数：{},需要发布视频数：{}，实际发布数：{}",richBrandAccounts.size(),videoAndTitleList.size(),loopCount);

        List<RichBrandContentPublicDetails> publicDetailsList=new ArrayList<>();
        for (int i = 0; i < loopCount; i++) {
            RichBrandAccount richBrandAccount =richBrandAccounts.get(i);
            HashMap<String, Object> videoAndTitle=videoAndTitleList.get(i);
            String title= videoAndTitle.getOrDefault("title","").toString();
            String content= videoAndTitle.getOrDefault("content","").toString();
            File cover= (File) videoAndTitle.getOrDefault("cover",null  ) ;
            String videoUrl=  videoAndTitle.getOrDefault("videoUrl","").toString() ;
            log.info("抖音 VideoGEO,开始对UserId:{} 发布,videoUrl:{} ", richBrandAccount.getUserId(),videoUrl);

            HashMap<String, Object> publicParam = new HashMap<>();
            publicParam.put("title", title);
            publicParam.put("content", content);
            publicParam.put("cover", cover);
            publicParam.put("videoUrl", videoUrl);
            publicParam.put("publishTime", publishTime);
            publicParam.put("richBrandAccount", richBrandAccount);
            publicParam.put("publishSource", params.getOrDefault("publishSource",""));
            publicParam.put("geoTaskId", params.getOrDefault("geoTaskId",""));
            publicParam.put("topics", topics);
            publicParam.put("bussId", bussId);
            publicParam.put("publishType", params.getOrDefault("publishType",""));
            publicParam.put("createdId", createdId);

            LambdaUpdateWrapper<RichBrandContentPublicDetails> updateWrapper = new LambdaUpdateWrapper<>();
            updateWrapper.eq(RichBrandContentPublicDetails::getBussId, bussId);
            updateWrapper.eq(RichBrandContentPublicDetails::getAccountId, richBrandAccount.getId());
            updateWrapper.eq(RichBrandContentPublicDetails::getPlatformType, PublicEnums.PlatformType.DY.getCode());
            updateWrapper.set(RichBrandContentPublicDetails::getStatus, Integer.parseInt(PublicEnums.PublishRunStatus.RUNING.getCode()));
            richBrandContentPublicDetailsService.update(updateWrapper);

            RichBrandContentPublicDetails richBrandContentPublicDetails = publicOneVideoOneAccount(publicParam);
            updateWrapper.clear();
            updateWrapper.eq(RichBrandContentPublicDetails::getBussId, bussId);
            updateWrapper.eq(RichBrandContentPublicDetails::getAccountId, richBrandContentPublicDetails.getAccountId());
            updateWrapper.eq(RichBrandContentPublicDetails::getPlatformType, PublicEnums.PlatformType.DY.getCode());
            richBrandContentPublicDetailsService.update(richBrandContentPublicDetails, updateWrapper);
           // RichBrandContentPublicDetails richBrandContentPublicDetails = publicOneVideoOneAccount(publicParam);
            publicDetailsList.add(richBrandContentPublicDetails);
        }
//        if (!publicDetailsList.isEmpty()) {
//            richBrandContentPublicDetailsService.saveBatch(publicDetailsList);
//        }
        return publicDetailsList;
    }


    /**
     * 发布单视频单账号
     * @param params
     * @return
     */
    public RichBrandContentPublicDetails publicOneVideoOneAccount(Map<String,Object> params)   {
        log.info("抖音单账号视频发布开始, bussId:{}", params.getOrDefault("bussId", ""));
        String title= params.getOrDefault("title","").toString();
        String content= params.getOrDefault("content","").toString();
        File cover= (File) params.getOrDefault("cover",null  ) ;
        String videoUrl=  params.getOrDefault("videoUrl","").toString() ;
        Long bussId = (Long)params.getOrDefault("bussId", "0");
        RichBrandAccount richBrandAccount = (RichBrandAccount) params.get("richBrandAccount");
        //获取前端上传上来的所以话题
        List<HashMap<String,String>> topicList= (List<HashMap<String,String>>) params.getOrDefault("topics",new ArrayList<>());
        //过滤掉非抖音话题
        List<HashMap<String, String>> topics = topicList.stream().filter(
                topic -> topic.getOrDefault("platformType", "").toString()
                        .equals(PublicEnums.PlatformType.DY.getCode())).toList();
        List<String> names = topics.stream().map(topic -> topic.get("name")).toList();
        List<String> ids = topics.stream().map(topic -> topic.get("id")).toList();
        String publishTime= params.getOrDefault("publishTime","").toString();
        Long createdId =Long.parseLong(params.getOrDefault("createdId","0").toString());
        if (!StrUtil.isBlank(publishTime)){
            if (!publishTime.equals("0")) {
                publishTime= BrandUtils.toTimestamp(publishTime);
            }
        }else {
            publishTime="0";
        }

        if (!names.isEmpty()) {
            content += " #" + String.join(" #", names);
        }

        log.info("抖音 Video,开始对UserId:{} 发布", richBrandAccount.getUserId());

        RichBrandContentPublicDetails publicDetails = new RichBrandContentPublicDetails();
        publicDetails.setAccountId(richBrandAccount.getId());
        publicDetails.setPlatformType(richBrandAccount.getPlatformType());
        publicDetails.setTopic(JSONUtil.toJsonStr(topics));
        publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNED.getCode()));
        publicDetails.setBussId(bussId);
        publicDetails.setContent( content);
        publicDetails.setTitle(title);
        publicDetails.setCreatedId(createdId);
        publicDetails.setSendPath(videoUrl);
        publicDetails.setCreatedTime(new Date());
        String cookie =richBrandAccount.getCookie();
        HttpRequest request = HttpUtil.createPost(PublicMoreApiConfig.getDouYinCreateVodUrl())
                .timeout(1000_000)
                .header("cookie", cookie)
                .header("Connection", "close")
                .form("title", title)
                .form("description", content)
                .form("challenges", JSONUtil.toJsonStr(ids))
                .form("timing", publishTime)
                .form("visibility_type", "0")
                .form("video", videoUrl)
                .form("upload_poster", cover);//封面
        applyDouyinPublishSecurity(request, richBrandAccount);

        // 最大重试3次（默认规则：502/503/504重试，指数退避1s/2s/4s）
        try (HttpResponse response = RetryHttpUtil.doRetry(request, 0)) {
            // 使用try-with-resources自动关闭响应，避免资源泄漏
            String body = response.body();
            if (!response.isOk()) {
                log.error("publicVideo dy三方接口调用失败,HTTP 请求失败，accountId:{},状态码:{},body:{} "
                        ,richBrandAccount.getUserId(),response.getStatus(),body);

                if(body.contains("获取上传access失败，请检查cookie是否有效")
                        || body.contains("发布失败403")){
                    taskQueueManager.submitTask(richBrandAccount.getId().toString(), "", TaskType.TaskTypeEnum.LoginStateTask.getCode(), richBrandAccount.getId());
                    publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNERR_Login_Invalid.getCode()));
                    publicDetails.setRemark("登录失效");
                }else {
                    publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNERR.getCode()));
                    publicDetails.setRemark("三方接口调用失败");
                }
                publicDetails.setSubmitRes(body);
                return publicDetails;
            }
            JsonNode root = null;
            try {
                log.info("抖音 publicVideo accountId:{},三方接口返回:{}: " ,richBrandAccount.getUserId(),body);
                root = objectMapper.readTree(body);
            } catch (JsonProcessingException e) {
                log.error("抖音 publicVideo accountId:{},三方接口调数据解析失败",richBrandAccount.getUserId());
                publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNERR.getCode()));
                publicDetails.setRemark("三方接口调数据解析失败");
                publicDetails.setSubmitRes(body);
                return publicDetails;
            }
            int code = root.path("code").asInt();
            String msg = root.path("msg").asText();
            if (code != 200) {
                log.error("publicVideo acountId:{} 抖音接口返回错误:{}",richBrandAccount.getUserId(), msg + " (code=" + code + ")");
                publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNERR.getCode()));
                publicDetails.setRemark("三方接口返回错误");
                publicDetails.setSubmitRes(body);
                return publicDetails;
            }

            //需要验证
            String account_flow = root.path("data").path("account_flow").asText();
            if (StrUtil.isNotBlank(account_flow)&& account_flow.equals("verify")){
                publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNERR_Verify.getCode()));
                publicDetails.setRemark("需验证");
                publicDetails.setSubmitRes(body);
                return publicDetails;
            }

            String resultCode = root.path("data").path("status_code").asText();
            String status_msg = root.path("data").path("status_msg").asText();
            String item_id = root.path("data").path("item_id").asText();
            if (StrUtil.isNotBlank(item_id)) {
                publicDetails.setPlatformContentId(item_id);
                publicDetails.setContentUrl(buildDouyinShareUrl(item_id, false));
            }
            publicDetails.setStatus(resultCode.equals("0")?Integer.parseInt(PublicEnums.PublishRunStatus.RUNED.getCode()):Integer.parseInt(PublicEnums.PublishRunStatus.RUNERR.getCode()));
            publicDetails.setRemark( StrUtil.isNotBlank(status_msg)?status_msg:msg);
            publicDetails.setSubmitRes(body);
            if (resultCode.equals("0")) {
                enqueueDouyinDetails(item_id);
            }
            return publicDetails;

        } catch (Exception e) {
            log.error("publicVideo dy三方接口调用失败,accountId:{}, {}",richBrandAccount.getUserId() , ExceptionUtil.getMessage(e), e);
            publicDetails.setRemark("三方接口调用异常");
            publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNERR.getCode()));
            return publicDetails;
        }
    }

    public HashMap<String, Object> getTopic(HashMap<String, Object>  params) {
        log.info("抖音 获取话题列表,参数：" + JSONUtil.toJsonStr(params));
        String cookie = params.getOrDefault("cookie", "").toString();
        String keyword = params.getOrDefault("keyword", "").toString();
        HashMap<String, Object> result = new HashMap<>();
        result.put("isSupport", true);
        if (cookie == null || cookie.isEmpty()) {
            result.put("data", null);
            return result;
        }
        if (keyword == null || keyword.isEmpty()) {
            result.put("data", null);
            return result;
        }
        HttpRequest request= HttpRequest.post(PublicMoreApiConfig.getDouYinSearchHashtagUrl())
                .timeout(100_000)       // 100秒超时
                .header("cookie", cookie)
                .header("Connection", "close")
                .form("keyword", keyword);
        try (HttpResponse response = RetryHttpUtil.doRetry(request, 0)) {
            // 使用try-with-resources自动关闭响应，避免资源泄漏
            if (!response.isOk()) {
                log.error("getTopic 三方接口调用失败, 状态码: {}, 响应体: {}",
                        response.getStatus(), response.body());
                return null;
            }

            String body = response.body();
            JsonNode root = objectMapper.readTree(body);

            int code = root.path("code").asInt();
            String msg = root.path("msg").asText();

            if (code != 200) {
                log.error("getTopic 接口返回错误: {} (code={}), 响应: {}", msg, code, body);
                result.put("data", null);
                return result;
            }
            JsonNode dataNode = root.path("data");

            String status_code = dataNode.path("status_code").asText();
            if (!"0".equals(status_code)) {
                result.put("data", null);
                return result;
            }
            JsonNode topicInfoDtos = dataNode.path("sug_list");
            if (topicInfoDtos.isArray() && !topicInfoDtos.isMissingNode()) {
                List<HashMap<String, Object>> topicList = new ArrayList<>();
                for (Object item : topicInfoDtos) {
                    HashMap<String, Object> topicMap = new HashMap<>();
                    JsonNode topic = (JsonNode) item;
                    topicMap.put("name", topic.path("cha_name").asText());
                    topicMap.put("id", topic.path("cid").asText());
                    topicMap.put("platformType", PublicEnums.PlatformType.DY.getCode());
                    topicList.add(topicMap);
                }
                result.put("data", topicList);
                return result;
            }
        } catch (Exception e) {
            log.error("抖音 获取话题列表异常: {}", ExceptionUtil.getMessage(e), e);
            result.put("data", null);
            return result;
        }
        result.put("data", null);
        return result;
    }

    public boolean isPublicContent(HashMap<String, Object> params) {

        String detailId = params.getOrDefault("detailId", "0").toString();
        HashMap<String, Object> reqbody = new HashMap<>();
        // reqbody.put("sec_user_id", params.getOrDefault("sec_user_id", "").toString());
        reqbody.put("count", 12);
        RichBrandContentPublicDetails richBrandContentPublicDetails = richBrandContentPublicDetailsService.getById(detailId);
        LambdaQueryWrapper<RichBrandContentPublic> queryWrapper = new LambdaQueryWrapper();
        queryWrapper.eq(RichBrandContentPublic::getBussId, richBrandContentPublicDetails.getBussId());
        RichBrandContentPublic richBrandContentPublic = publicContentMapper.selectOne(queryWrapper);
        RichBrandAccount richBrandAccount = richBrandAccountService.getById(richBrandContentPublicDetails.getAccountId());
        if (richBrandAccount==null || StrUtil.isBlank(richBrandAccount.getSpecialData())) {
            log.error("抖音 isPublicContent 缺少SpecialData数据,发布详情id:{}", detailId);
            return false;
        }
        HashMap specialData = JSONUtil.toBean(richBrandAccount.getSpecialData(), HashMap.class);
        String sec_user_id = specialData.get("sec_user_id").toString();
        if (StrUtil.isBlank(richBrandAccount.getSpecialData())) {
            log.error("抖音 isPublicContent 缺少sec_user_id数据,发布详情id:{}", detailId);
            return false;
        }
        reqbody.put("sec_user_id", sec_user_id);
        HttpRequest request = HttpUtil.createPost(PublicMoreApiConfig.getDouYinUserPostV3Url())
                .timeout(100_000)
                .header("Connection", "close")
                .body(JSONUtil.toJsonStr(reqbody));

        try (HttpResponse response = RetryHttpUtil.doRetry(request, 0)) {
            // 使用try-with-resources自动关闭响应，避免资源泄漏
            String body = response.body();
            if (!response.isOk()) {
                log.error("isPublicContent dy三方接口调用失败,HTTP 请求失败，发布详情id:{},状态码:{},body:{} "
                        , detailId, response.getStatus(), body);
                return false;
            }
            JsonNode root = null;
            try {
                log.info("抖音 isPublicContent 发布详情id:{},三方接口返回:{}: ", detailId, body);
                root = objectMapper.readTree(body);
            } catch (JsonProcessingException e) {
                log.error("抖音 isPublicContent 发布详情id:{},三方接口调数据解析失败", detailId);

                return false;
            }
            int code = root.path("code").asInt();
            String msg = root.path("msg").asText();
            if (code != 200) {
                log.error("isPublicContent 发布详情id:{} 抖音接口返回错误:{}", detailId, msg + " (code=" + code + ")");
                return false;
            }
            List<HashMap<String, Object>> awemeMapList = new ArrayList<>();
            JsonNode aweme_list = root.path("data").path("aweme_list");
            if (aweme_list.isArray() && !aweme_list.isMissingNode()) {
                for (Object item : aweme_list) {
                    JsonNode node = (JsonNode) item;
                    String createTime = node.path("create_time").asText();
                    HashMap<String, Object> awemeMap = new HashMap<>();
                    awemeMap.put("desc", node.path("desc").asText());
                    awemeMap.put("aweme_id", node.path("aweme_id").asText());
                    awemeMap.put("createTime", createTime);
                    awemeMapList.add(awemeMap);
                }
            }
            JsonNode extra = root.path("data").path("not_login_module").path("extra");
            if (extra != null && extra.isObject() && !extra.isMissingNode()) {
                String guide_login_tip_create_time = extra.path("guide_login_tip_create_time").asText();
                String guide_login_tip_desc = extra.path("guide_login_tip_desc").asText();
                HashMap<String, Object> awemeMap = new HashMap<>();
                awemeMap.put("desc", guide_login_tip_desc);
                awemeMap.put("createTime", guide_login_tip_create_time);
                awemeMapList.add(awemeMap);
            }

            log.info("抖音 isPublicContent 获取抖音发布详情id:{},手机的发布数据:{}: ", detailId, JSONUtil.toJsonStr(awemeMapList));
            for (HashMap<String, Object> item : awemeMapList) {
                //不能完全通过时间来筛选，有可能是定时发送的。
                String createTime = item.get("createTime").toString();
                String desc = item.get("desc").toString();
                if (StrUtil.isNotBlank(createTime)) {
                    long time = Long.parseLong(createTime);
                    Date dateFromSeconds = NewDateUtils.toDateFromSeconds(time);
                    if (dateFromSeconds.after(richBrandContentPublic.getCreatedTime())) {
                        if (desc.equals(richBrandContentPublicDetails.getTitle() + " " + richBrandContentPublicDetails.getContent())) {
                            return true;
                        }
                    }

                }
            }

        } catch (Exception e) {
            log.error("isPublicContent dy三方接口调用失败,发布详情id:{}, {}", detailId, ExceptionUtil.getMessage(e), e);

        }
        return false;
    }


    public List<HashMap<String, Object>> getAwemeDetails(HashMap<String,Object> params){
        log.info("抖音 getAwemeDetail 获取抖音详情:{}: ", JSONUtil.toJsonStr(params));
        List<String> aweme_ids = (List<String>) params.get("ids");
        String itemIdsStr = "[" + String.join(",", aweme_ids) + "]";
        Map<String, Object> reqbody = new HashMap<>();
        reqbody.put("item_ids", itemIdsStr);
        HttpRequest request = HttpUtil.createPost(PublicMoreApiConfig.getDouYinMultipleAwemeDetailUrl())
                .timeout(100_000)
                .header("Connection", "close")
                .body(JSONUtil.toJsonStr(reqbody));
        try (HttpResponse response = RetryHttpUtil.doRetry(request, 0)) {
            // 使用try-with-resources自动关闭响应，避免资源泄漏
            String body = response.body();
            if (!response.isOk()) {
                log.error("getAwemeDetail dy三方接口调用失败,HTTP 请求失败，发布详情ids:{},状态码:{},body:{} "
                        , itemIdsStr, response.getStatus(), body);
                return null;
            }
            JsonNode root = null;
            try {
                log.info("抖音 getAwemeDetail 发布详情id:{},三方接口返回:{}: ", itemIdsStr, body);
                root = objectMapper.readTree(body);
            } catch (JsonProcessingException e) {
                log.error("抖音 getAwemeDetail 发布详情id:{},三方接口调数据解析失败", itemIdsStr);

                return null;
            }
            int code = root.path("code").asInt();
            String msg = root.path("msg").asText();
            if (code != 200) {
                log.error("getAwemeDetail 发布详情id:{} 抖音接口返回错误:{}", itemIdsStr, msg + " (code=" + code + ")");
                return null;
            }
            List<HashMap<String, Object>> awemeMapList = new ArrayList<>();
            JsonNode aweme_list = root.path("data").path("aweme_details");
            if (aweme_list.isArray() && !aweme_list.isMissingNode()) {
                for (Object item : aweme_list) {
                    JsonNode node = (JsonNode) item;
                    JsonNode statisticsNode =node.path("statistics");
                    //statistics中有以下字段
//                    "aweme_id": "7493493472100355362",//作品id
//                    "digg_count": 28272, 点赞数
//                    "comment_count": 3858,评论数
//                    "download_count": 0, 下载数？
//                    "exposure_count": 0,
//                    "share_count": 1608,  转发数
//                    "collect_count": 4046, 收藏数
//                    "admire_count": 1,
//                    "live_watch_count": 0,
//                    "play_count": 0, 播放数？ 始终为0 ，不确定
//                    "forward_count": 0,
//                    "digest": "",
//                    "lose_comment_count": 0,
//                    "whatsapp_share_count": 0,
//                    "lose_count": 0
                    HashMap<String, Object> awemeMap = new HashMap<>();
                    statisticsNode.properties().forEach(entry -> {
                        String key = entry.getKey();
                        JsonNode value = entry.getValue();
                        awemeMap.put(key, value.asText());
                    });
                    awemeMap.put("share_url", node.path("share_url").asText());
                    awemeMapList.add(awemeMap);
                }
                return awemeMapList;
            }


        } catch (Exception e) {
            log.error("getAwemeDetail dy三方接口调用失败,发布详情id:{}, {}", itemIdsStr, ExceptionUtil.getMessage(e), e);

        }
        return null;
    }

}
