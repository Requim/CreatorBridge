package cn.cqxy.newec.brand.service.impl;

import cn.cqxy.newec.brand.entity.RichBrandContentPublicDetails;
import cn.cqxy.newec.brand.entity.RichBrandPlatformTopic;
import cn.cqxy.newec.brand.entity.account.RichBrandAccount;
import cn.cqxy.newec.brand.service.RichBrandContentPublicDetailsService;
import cn.cqxy.newec.brand.service.PlatformTypeBaseService;
import cn.cqxy.newec.brand.service.RichBrandAccountService;
import cn.cqxy.newec.brand.service.XiaoHongShuService;
import cn.cqxy.newec.task.QueueTask.TaskQueueManager;
import cn.cqxy.newec.task.QueueTask.TaskType;
import cn.cqxy.newec.common.PublicEnums;
import cn.cqxy.newec.common.base.response.R;
import cn.cqxy.newec.config.PublicMoreApiConfig;
import cn.cqxy.newec.utils.*;
import cn.hutool.core.exceptions.ExceptionUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.http.HttpRequest;
import cn.hutool.http.HttpResponse;
import cn.hutool.http.HttpUtil;
import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.IOException;
import java.net.URISyntaxException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * @author 12515
 * @version 1.0
 * @date 2025/12/22 15:13
 * @description: TODO
 */
@Slf4j
@Service
public class XiaoHongShuServiceImpl implements XiaoHongShuService, PlatformTypeBaseService {
    private final ObjectMapper objectMapper = new ObjectMapper();
    @Resource
    private RichBrandAccountService richBrandAccountService;

    @Resource
    private RichBrandPlatformTopicServiceImpl richBrandPlatformTopicService;
    @Resource
    private RichBrandContentPublicDetailsService richBrandContentPublicDetailsService;
    @Resource
    private TaskQueueManager taskQueueManager  ;

    @Resource
    private BrandUtils brandUtils;

    @Resource
    private RedisTemplate<String, Object> redisTemplate;
    /**
     * 获取二维码
     *
     * @return
     */
    public R<Object> getLoginQrCode1(String accountId) {
        HttpResponse response =null;
        try {
             HttpRequest.post(PublicMoreApiConfig.getXiaoHongShuLoginQrCodeUrl())
                    .timeout(100_000)       // 100秒超时
                    .form(null)            // 发送空 multipart 请求
                    .execute();

            if (!response.isOk()) {
                log.error("三方接口调用失败, 状态码: {}, 响应体: {}",
                        response.getStatus(), response.body());
                return R.fail("三方接口调用失败");
            }
            String body = response.body();
            JsonNode root = objectMapper.readTree(body);

            int responsecode = root.path("code").asInt();
            String msg = root.path("msg").asText();

            if (responsecode != 200) {
                log.error("接口返回错误: {} (code={}), 响应: {}", msg, responsecode, body);
                return R.fail("接口返回错误: " + msg + " (code=" + responsecode + ")");
            }
            JsonNode dataNode = root.path("data");

            String qr_id = dataNode.path("response_body").path("data").path("qr_id").asText();
            String qrcode = dataNode.path("response_body").path("data").path("base64_qr_code").asText();
            String cookie = dataNode.path("response_body").path("data").path("cookie").asText();
            String code = dataNode.path("response_body").path("data").path("code").asText();
            HashMap<String, Object> res = new HashMap<>();
            res.put("imageData", qrcode);
            res.put("qrId", qr_id);
            res.put("cookie", cookie);
            res.put("code", code);
            res.put("accountId", accountId);

            return R.ok(res);
        } catch (Exception e) {
            log.error("获取小红书登录二维码异常: {}", ExceptionUtil.getMessage(e), e);
            return R.fail("获取小红书登录二维码失败，请稍后重试");
        }finally {
            if (response != null)
                response.close();
        }

    }

    public R<Object> getLoginQrCode(String accountId) {

        String body = ""; // 新增：提前声明body变量，供后续逻辑使用

        // 仅改造这部分：try-with-resources执行请求，自动管理response，修复返回值接收bug
        try (HttpResponse response = HttpRequest.post(PublicMoreApiConfig.getXiaoHongShuLoginQrCodeUrl())
                .timeout(100_000)       // 100秒超时
                .form(null)            // 发送空 multipart 请求
                .header("Cookie", "")
                .execute()) {
            if (!response.isOk()) {
                log.error("三方接口调用失败, 状态码: {}, 响应体: {}",
                        response.getStatus(), response.body());
                return R.fail("三方接口调用失败");
            }
            body = response.body(); // 提前获取响应体，供外部解析使用
        }
        try {
            // 以下所有原代码逻辑完全保留，未做任何修改
            JsonNode root = objectMapper.readTree(body);

            int responsecode = root.path("code").asInt();
            String msg = root.path("msg").asText();

            if (responsecode != 200) {
                log.error("接口返回错误: {} (code={}), 响应: {}", msg, responsecode, body);
                return R.fail("接口返回错误: " + msg + " (code=" + responsecode + ")");
            }
            JsonNode dataNode = root.path("data");

            String qr_id = dataNode.path("response_body").path("data").path("qr_id").asText();
            String qrcode = dataNode.path("response_body").path("data").path("base64_qr_code").asText();
            String cookie = dataNode.path("response_body").path("data").path("cookie").asText();
            String code = dataNode.path("response_body").path("data").path("code").asText();
            HashMap<String, Object> res = new HashMap<>();
            res.put("imageData", qrcode);
            res.put("qrId", qr_id);
            res.put("cookie", cookie);
            res.put("code", code);
            res.put("accountId", accountId);

            return R.ok(res);
        } catch (Exception e) {
            log.error("获取小红书登录二维码异常: {}", ExceptionUtil.getMessage(e), e);
            return R.fail("获取小红书登录二维码失败，请稍后重试");
        }

    }


    /**
     * 检测扫码状态
     * @param accountId
     * @param cookie
     * @param qrId
     * @param code
     * @return
     */
    public R<Object> checkScan(String accountId,String cookie, String qrId,String code) {
        // 可移除外部无意义的 response 声明，进一步精简
        // HttpResponse response=null;

        String url = PublicMoreApiConfig.getXiaoHongShucheckLoginUrl();
        // 构造 JSON 请求体
        JSONObject json = new JSONObject();
        json.set("qr_id", qrId);
        json.set("code", code);

        JsonNode dataNode = null;
        String body = null;
        // 【最小范围改造】try-with-resources自动管理资源，无需手动关闭
        try (HttpResponse res = HttpRequest.post(url)
                .timeout(100000)
                .header("cookie", cookie)
                .header("Content-Type", "application/json")
                .body(json.toString())
                .execute()) {
            // 无需赋值给外部response，直接使用内部res即可（进一步精简）
            if (!res.isOk()) {
                log.error("check_scan小红书接口调用失败,HTTP 请求失败，状态码: " + res.getStatus());
                return R.fail("三方接口调用失败");
            }
            body = res.body();
        }
        try {
            // 以下所有业务逻辑完全保留，无任何修改
            log.info("check_scan 小红书接口返回: {}", body);
            JsonNode root = objectMapper.readTree(body);

            int rescode = root.path("code").asInt();
            String msg = root.path("msg").asText();

            if (rescode != 200) {
                log.error("check_scan小红书接口返回错误: " + msg + " (code=" + rescode + ")");
                return R.fail("小红书接口返回错误: " + msg + " (code=" + rescode + ")");
            }

            dataNode = root.path("data");
            String status = "";
            if (!dataNode.path("response_status").isMissingNode()) {
                status = dataNode.path("response_status").asText();
            }
            if (status.equals("200")) {
                String code_status = dataNode.path("response_body").path("data").path("code_status").asText("");
                if (code_status.equals("0") || code_status.equals("1")) {
                    HashMap<String, Object> res = new HashMap<>();
                    res.put("cookie", cookie);
                    res.put("accountId", accountId);
                    res.put("verify", "lx");
                    return R.ok(res);
                } else if (code_status.equals("3")) {
                    return R.fail("已校验");
                } else if (code_status.equals("2")) {
                    if (dataNode.path("response_body").path("data").path("login_info").isMissingNode()) {
                        log.error("验证失败，没有获取到登录信息");
                        return R.fail("登录失败");
                    }
                    String session = dataNode.path("response_body").path("data").path("login_info").path("session").asText("");
                    String web_session = "web_session=" + session;
                    cookie = cookie.replace("web_session=", web_session);
                    RichBrandAccount richBrandAccount = getUserInfo(cookie);

                    if (richBrandAccount != null) {
                        if (StrUtil.isNotBlank(accountId)) {
                            richBrandAccount.setId(Long.parseLong(accountId));
                        }
                        LambdaQueryWrapper<RichBrandAccount> queryWrapper = new LambdaQueryWrapper<>();
                        queryWrapper.eq(RichBrandAccount::getUserId, richBrandAccount.getUserId());
                        queryWrapper.eq(RichBrandAccount::getPlatformType, PublicEnums.PlatformType.XHS.getCode());
                        List<RichBrandAccount> richBrandAccounts = richBrandAccountService.list(queryWrapper);
                        long count = richBrandAccounts.stream().filter(item -> !Objects.equals(item.getCreatedId(), SecurityUtil.getCurrentUserId())).count();
                        if (count > 0) {
                            return R.fail("该账号已存在");
                        }
                        richBrandAccount.setTaskStatus(1);
                        richBrandAccount.setPublishStatus(1);
                        if (richBrandAccounts.isEmpty() && StrUtil.isBlank(accountId)) {
                            richBrandAccountService.save(richBrandAccount);
                        } else {
                            if (StrUtil.isNotBlank(accountId)){
                                count = richBrandAccounts.stream()
                                        .filter(item -> !Objects.equals(item.getId(), Long.parseLong(accountId)))
                                        .count();
                                if (count > 0) {
                                    log.warn("check_scan 账号已存在，但账号id与对应的扫码账号id不一致,请检查，或用正确的账号扫二维码进行登录");
                                    return R.fail("账号已存在，但账号id与对应的扫码账号id不一致,请检查，或用正确的账号扫二维码进行登录");
                                }
                            }
                            richBrandAccount.setId(StrUtil.isNotBlank(accountId) ? Long.parseLong(accountId) : richBrandAccounts.getFirst().getId());
                            richBrandAccountService.updateById(richBrandAccount);
                        }
                    } else {
                        log.error("小红书获取用户信息失败");
                        return R.fail("获取用户信息失败");
                    }
                    HashMap<String, Object> res = new HashMap<>();
                    res.put("cookie", cookie);
                    res.put("accountId", accountId);
                    res.put("verify", "no");
                    return R.ok(res);
                }
            } else if (status.equals("471")) {
                String verifytype = BrandUtils.findFieldInJson(root, "verifytype");
                String verifyuuid = BrandUtils.findFieldInJson(root, "verifyuuid");
                HashMap<String, Object> res = new HashMap<>();
                res.put("cookie", cookie);
                res.put("accountId", accountId);
                res.put("verifyBiz", 471);
                res.put("verifyType", verifytype);
                res.put("verifyUuid", verifyuuid);
                res.put("verify", "yes");
                return R.ok(res);
            } else {
                log.error("check_scan 小红书接口未知数据: " + msg + " (code=" + code + ")");
                return R.fail("小红书接口未知数据: " + msg + " (code=" + code + ")");
            }

            return R.fail("登录失败，请重试");

        } catch (Exception e) {
            log.error("check_scan检查小红书扫码状态异常: {}", ExceptionUtil.getMessage(e), e);
            return R.fail("检查小红书扫码状态错误");
        }
    }

    /**
     * 二维码登录 - 二次验证初始化
     * @param reqData
     * @return
     */
    public R<Object> captchaInit(HashMap<String,String> reqData) {
        String accountId = reqData.getOrDefault("accountId", "");
        String cookie = reqData.getOrDefault("cookie", "");
        String verifyBiz = reqData.getOrDefault("verifyBiz", "");
        String verifyType = reqData.getOrDefault("verifyType", "");
        String verifyUuid = reqData.getOrDefault("verifyUuid", "");

        if (StrUtil.isBlank(cookie) || StrUtil.isBlank(verifyBiz)
                || StrUtil.isBlank(verifyType) || StrUtil.isBlank(verifyUuid)) {
            return R.fail("cookie、verifyBiz、verifyType、verifyUuid 必填");
        }

        String url = PublicMoreApiConfig.getXiaoHongShuCaptchaInitUrl();
        Map<String, Object> bodyData = new HashMap<>();
        bodyData.put("verify_biz", verifyBiz);
        bodyData.put("verify_type", verifyType);
        bodyData.put("verify_uuid", verifyUuid);
        String proxy = brandUtils.getProxyIp(verifyUuid, false);
        if (StrUtil.isNotBlank(proxy)) {
            bodyData.put("proxy", proxy);
        }

        String body="";
        // 核心改造：try-with-resources自动管理HttpResponse，JVM自动关闭资源，无泄漏风险
        try (HttpResponse response = HttpRequest.post(url)
                .timeout(100_000)
                .header("cookie", cookie)
                .header("Content-Type", "application/json")
                .body(JSONUtil.toJsonStr(bodyData))
                .execute()) {
            body = response.body();
            // 关键修复：将响应状态判断移至try块内，彻底解决原代码空指针风险
            if (!response.isOk()) {
                log.error("captchaInit 二次验证初始化失败," + body);
                return R.fail("二次验证初始化失败");
            }
        } catch (Exception e) {
            log.error("captchaInit 二次验证初始化异常: {}", ExceptionUtil.getMessage(e), e);
            return R.fail("二次验证初始化错误");
        }

        // 以下所有业务逻辑完全保留，无任何修改
        try {
            JsonNode jsonNode = objectMapper.readTree(body);
            JsonNode responseBody = extractXhsResponseBody(jsonNode);
            String rid = responseBody.path("data").path("rid").asText("");
            if (StrUtil.isBlank(rid)) {
                rid = responseBody.path("rid").asText("");
            }
            if (StrUtil.isNotBlank(rid)) {
                String qcodeUrl="https://www.xiaohongshu.com/web-login/qrcode-transfer?rid={}&verifyUuid={}&verifyBiz={}&verifyType={}&webid={}";
                String webid = extractWebId(cookie);
                if (StrUtil.isBlank(webid)) {
                    return R.fail("二次验证会话缺少 webId，请重新获取二维码");
                }
                String fullUrl = StrUtil.format(qcodeUrl, rid, verifyUuid, verifyBiz, verifyType, webid);
                String qrCodeBase64 =  "";
                try {
                    qrCodeBase64= QrCodeUtil.createQrCodeBase64(fullUrl, 300, 300);
                } catch (Exception e) {
                    log.error("captchaInit 二次验证初始化失败,生成二维码错误" + body);
                    return R.fail("二维码生成错误");
                }
                HashMap<String,String> res = new HashMap<>();
                res.put("qrCode", qrCodeBase64);
                res.put("rid", rid);
                res.put("accountId", accountId);
                res.put("cookie", cookie);
                res.put("verifyBiz", verifyBiz);
                res.put("verifyType", verifyType);
                res.put("verifyUuid", verifyUuid);
                return R.ok(res);
            }else {
                log.error("captchaInit 二次验证初始化失败,未知问题" + body);
                return R.fail("二次验证初始化失败，未知");
            }
        } catch (JsonProcessingException e) {
            log.error("captchaInit 错误: {}", ExceptionUtil.getMessage(e), e);
            return R.fail("发送登录验证短信错误");
        }
    }

    /**
     * 二维码登录 - 二次验证检查
     * @param reqData
     * @return
     */
    public R<Object> queryCaptcha(HashMap<String,String> reqData) {
        String accountId = reqData.getOrDefault("accountId", "");
        String cookie = reqData.getOrDefault("cookie", "");
        String verifyBiz = reqData.getOrDefault("verifyBiz", "");
        String verifyType = reqData.getOrDefault("verifyType", "");
        String verifyUuid = reqData.getOrDefault("verifyUuid", "");
        String rid = reqData.getOrDefault("rid", "");
        String qrId = reqData.getOrDefault("qrId", "");
        String code = reqData.getOrDefault("code", "");
        log.info("queryCaptcha 二次验证检查开始, accountId:{}, verifyBiz:{}, hasCookie:{}, hasRid:{}",
                accountId, verifyBiz, StrUtil.isNotBlank(cookie), StrUtil.isNotBlank(rid));
        if (StrUtil.isBlank(cookie) || StrUtil.isBlank(qrId) || StrUtil.isBlank(code)
                || StrUtil.isBlank(rid) || StrUtil.isBlank(verifyBiz)
                || StrUtil.isBlank(verifyType) || StrUtil.isBlank(verifyUuid)) {
            return R.fail("二次验证参数不完整，请重新生成二维码");
        }
        String url = PublicMoreApiConfig.getXiaoHongShuQueryCaptchaUrl();

        Map<String, Object> bodyData = new HashMap<>();
        bodyData.put("rid", rid);
        bodyData.put("verify_biz", verifyBiz);
        bodyData.put("verify_type", verifyType);
        bodyData.put("verify_uuid", verifyUuid);
        String proxy = brandUtils.getProxyIp(verifyUuid, false);
        if (StrUtil.isNotBlank(proxy)) {
            bodyData.put("proxy", proxy);
        }
        String body = "";
        // 【最小范围改造】try-with-resources包裹请求执行，JVM自动管理HttpResponse，移除外部response声明
        try (HttpResponse response = HttpRequest.post(url)
                .timeout(100000)
                .header("cookie", cookie)
                .header("Content-Type", "application/json")
                .body(JSONUtil.toJsonStr(bodyData))
                .execute()) {
            body = response.body();
            // 关键修复：响应状态判断移至块内，彻底解决原代码空指针风险
            if (!response.isOk()) {
                String upstreamMessage = extractUpstreamMessage(body, "三方接口调用失败");
                log.error("queryCaptcha 小红书接口调用失败, HTTP状态:{}, 原因:{}",
                        response.getStatus(), upstreamMessage);
                return R.fail(upstreamMessage);
            }
        } catch (Exception e) {
            log.error("queryCaptcha 错误: {}", ExceptionUtil.getMessage(e), e);
            return R.fail("发送登录验证短信错误");
        }
        // 移除原finally块：try-with-resources已自动关闭资源，无需手动处理

        log.info("queryCaptcha  , 小红书接口返回: {}"   , body);
        JsonNode root = null;
        try {
            root = objectMapper.readTree(body);
        } catch (JsonProcessingException e) {
            log.error("queryCaptcha 错误: {}", ExceptionUtil.getMessage(e), e);
            return R.fail("二次验证检查错误");
        }

        int rescode = root.path("code").asInt();
        String msg = root.path("msg").asText();

        if (rescode != 200) {
            log.error("queryCaptcha小红书接口返回错误: " + msg + " (code=" + rescode + ")");
            return R.fail("小红书接口返回错误: " + msg + " (code=" + rescode + ")");
        }

        JsonNode dataNode;
        try {
            JsonNode responseBody = extractXhsResponseBody(root);
            dataNode = responseBody.path("data");
            if (dataNode.isMissingNode() || dataNode.isNull()) {
                dataNode = responseBody;
            }
        } catch (JsonProcessingException e) {
            log.error("queryCaptcha 响应体解析错误: {}", ExceptionUtil.getMessage(e), e);
            return R.fail("二次验证检查错误");
        }
        String status = "";
        //获取状态，状态有可能没有
        if (!dataNode.path("status").isMissingNode()) {
            status = dataNode.path("status").asText();
        }
        //已经验证
        if (status.equals("4")) {
            R<Object> objectR = checkScan(accountId, cookie, qrId, code);
            if (objectR.getStatus() == 200) {
                return R.ok();
            } else {
                return objectR;
            }
        } else if (status.equals("1") || status.equals("2") || status.equals("3")) {
            HashMap<String, String> res = new HashMap<>();
            res.put("verify", "lx");
            return R.ok(res);
        } else {
            log.error("queryCaptcha 小红书接口返回未知状态数据: " + msg + " (code=" + rescode + ")");
            return R.fail("失败");
        }

    }

    /**
     * 三方接口会把小红书原始响应包装在 data.response_body 中，部分环境会再序列化为字符串。
     */
    JsonNode extractXhsResponseBody(JsonNode root) throws JsonProcessingException {
        JsonNode responseBody = root.path("data").path("response_body");
        if (responseBody.isMissingNode() || responseBody.isNull()) {
            return root.path("data");
        }
        if (responseBody.isTextual()) {
            String text = responseBody.asText("");
            return StrUtil.isBlank(text) ? responseBody : objectMapper.readTree(text);
        }
        return responseBody;
    }

    private String extractUpstreamMessage(String body, String fallback) {
        if (StrUtil.isBlank(body)) {
            return fallback;
        }
        try {
            String message = objectMapper.readTree(body).path("msg").asText("");
            return StrUtil.isBlank(message) ? fallback : message;
        } catch (JsonProcessingException ignored) {
            return fallback;
        }
    }

    public RichBrandAccount getUserInfo(String cookie) {
        String body = "";
        // 【最小范围改造】try-with-resources包裹请求执行，JVM自动管理HttpResponse，移除外部response声明
        try (HttpResponse response = HttpRequest.post(PublicMoreApiConfig.getXiaoHongShuMevUrl())
                .timeout(100_000)       // 100秒超时，保留原配置
                .header("Cookie", cookie)
                .execute()) {
            body = response.body();
            // 关键修复：响应状态判断移至块内，彻底解决原代码空指针风险
            if (!response.isOk()) {
                log.error("get_user_info 获取用户信息失败," + body);
            }
        } catch (Exception e) {
            log.error("get_user_info 错误: {}", ExceptionUtil.getMessage(e), e);
            return null;
        }

        // 以下所有用户信息解析、实体构建业务逻辑100%保留，无任何修改
        try {
            JsonNode jsonNode = objectMapper.readTree(body);
            JsonNode data = jsonNode.path("data").path("response_body").path("data").path("basic_info");
            RichBrandAccount richBrandAccount = new RichBrandAccount();
            richBrandAccount.setUserId(data.path("red_id").asText(""));
            richBrandAccount.setUserName(data.path("nickname").asText(""));
            richBrandAccount.setAvatarUrl(data.path("imageb").asText(""));
            richBrandAccount.setCookie(cookie);
            richBrandAccount.setPlatformType(PublicEnums.PlatformType.XHS.getCode());
            String user_id= data.path("user_id").asText("");
            HashMap<String, String> userDataMap = new HashMap<>();
            if (StrUtil.isNotBlank(user_id)) {
                userDataMap.put("user_id", user_id);
                richBrandAccount.setSpecialData(JSONUtil.toJsonStr(userDataMap));
            }
            if (StrUtil.isNotBlank(richBrandAccount.getAvatarUrl())) {
                try {
                    richBrandAccount.setAvatarImage(BrandUtils.downloadAvatarToBase64(richBrandAccount.getAvatarUrl()));
                } catch (IOException e) {
                    log.error("get_user_info.downloadAvatarToBase64 错误: {}", ExceptionUtil.getMessage(e), e);
                }
            }
            JsonNode interactions = jsonNode.path("data").path("response_body").path("data").path("interactions");
            if (interactions.isArray() && !interactions.isMissingNode()) {
                for (Object item : interactions) {
                    JsonNode interaction = (JsonNode) item;
                    if ("fans".equals(interaction.path("type").asText())) {
                        String count = interaction.path("count").asText();
                        richBrandAccount.setFans(Long.parseLong(count));
                        break;
                    }
                }
            }
            return richBrandAccount;
        } catch (JsonProcessingException e) {
            log.error("get_user_info 错误: {}", ExceptionUtil.getMessage(e), e);
        }
        return null;
    }

    /**
     * 获取用户详情 无cookie
     * @param userId 小红书平台的user_id
     * @return
     */
    public RichBrandAccount getUserDetail(String userId) {
        String body = "";
        HashMap<String, String> reqData = new HashMap<>();
        reqData.put("user_id", userId);
        try (HttpResponse response = HttpRequest.post(PublicMoreApiConfig.getXiaoHongShuUserDetailUrl())
                .timeout(100_000)       // 100秒超时，保留原配置
                .body(JSONUtil.toJsonStr(reqData))
                .execute()) {
            body = response.body();
            // 关键修复：响应状态判断移至块内，彻底解决原代码空指针风险
            if (!response.isOk()) {
                log.error("getUserDetail  ," + body);
            }
        } catch (Exception e) {
            log.error("getUserDetail 错误: {}", ExceptionUtil.getMessage(e), e);
            return null;
        }

        // 以下所有用户信息解析、实体构建业务逻辑100%保留，无任何修改
        try {
            JsonNode jsonNode = objectMapper.readTree(body);
            JsonNode data = jsonNode.path("data").path("response_body").path("data").path("basic_info");
            RichBrandAccount richBrandAccount = new RichBrandAccount();
            richBrandAccount.setUserId(data.path("red_id").asText(""));
            richBrandAccount.setUserName(data.path("nickname").asText(""));
            richBrandAccount.setAvatarUrl(data.path("imageb").asText(""));

            richBrandAccount.setPlatformType(PublicEnums.PlatformType.XHS.getCode());
            if (StrUtil.isNotBlank(richBrandAccount.getAvatarUrl())) {
                try {
                    richBrandAccount.setAvatarImage(BrandUtils.downloadAvatarToBase64(richBrandAccount.getAvatarUrl()));
                } catch (IOException e) {
                    log.error("getUserDetail.downloadAvatarToBase64 错误: {}", ExceptionUtil.getMessage(e), e);
                }
            }
            JsonNode interactions = jsonNode.path("data").path("response_body").path("data").path("interactions");
            if (interactions.isArray() && !interactions.isMissingNode()) {
                for (Object item : interactions) {
                    JsonNode interaction = (JsonNode) item;
                    if ("fans".equals(interaction.path("type").asText())) {
                        String count = interaction.path("count").asText();
                        richBrandAccount.setFans(Long.parseLong(count));
                        break;
                    }
                }
            }
            return richBrandAccount;
        } catch (JsonProcessingException e) {
            log.error("getUserDetail 错误: {}", ExceptionUtil.getMessage(e), e);
        }
        return null;
    }

    /**
     * 是否可以获取笔记列表
     * @param cookie
     * @return
     */
    public boolean isGetShuNotList(String cookie) {
        // 【最小范围改造】try-with-resources包裹请求执行，JVM自动管理HttpResponse，自动释放资源
        try (HttpResponse response = HttpRequest.post(PublicMoreApiConfig.getXiaoHongShuNoteListUrl())
                .timeout(100_000)       // 100秒超时，保留原配置
                .header("Cookie", cookie)
                .execute()) {

            // 以下所有业务逻辑（状态判断、解析、返回）100%保留原代码
            if (!response.isOk()) {
                log.error("三方接口调用失败, 状态码: {}, 响应体: {}",
                        response.getStatus(), response.body());
                return false;
            }
            String body = response.body();
            JsonNode root = objectMapper.readTree(body);

            int code = root.path("code").asInt();
            String msg = root.path("msg").asText();

            if (code != 200) {
                log.error("接口返回错误: {} (code={}), 响应: {}", msg, code, body);
                return false;
            }
            JsonNode dataNode = root.path("data");

            String status_code = dataNode.path("code").asText();
            if ("0".equals(status_code)) {
                return true;
            }
            return false;
        } catch (Exception e) {
            log.error("小红书 获取笔记列表异常: {}", ExceptionUtil.getMessage(e), e);
            return false;
        }
        // 移除原finally块：try-with-resources已实现自动关闭，手动关闭冗余
    }

    public PublicEnums.PlatformType getPlatformType() {
        return PublicEnums.PlatformType.XHS;
    }

    @Override
    public Boolean checkLoginState(Map<String,Object> params) {

        log.info("小红书 登录状态检查");
//        String platformType = params.get("platformType").toString();
//        if (!platformType.equals(PublicEnums.PlatformType.KS.getCode())){
//            return null;
//        }
        String cookie = params.getOrDefault("cookie","").toString();
        if (cookie == null || cookie.isEmpty())
            return false;
        boolean isGetShuNotList = isGetShuNotList(cookie);
        log.info("小红书 笔记列表状态: {}", isGetShuNotList);
        return isGetShuNotList;
    }

    public static String extractWebId(String cookie) {
        if (cookie == null || cookie.isEmpty()) {
            return null;
        }

        return Arrays.stream(cookie.split(";\\s*"))
                .map(part -> part.split("=", 2)) // 限制分割为2部分，防止值中含=
                .filter(pair -> pair.length == 2 && "webId".equalsIgnoreCase(pair[0].trim()))
                .findFirst()
                .map(pair -> pair[1].trim())
                .orElse(null);
    }

    public List<HashMap<String, Object>> publicImagesOld(Map<String,Object> params) throws RuntimeException {
        log.info("小红书 笔记发布:{}", JSONUtil.toJsonStr(params));
        String publishTime = params.getOrDefault("publishTime", "").toString();
        Long createdId =(Long) params.getOrDefault("createdId",0);
        if (!StrUtil.isBlank(publishTime)) {
            if (!publishTime.equals("0")) {
                //String isoTime = "2026-01-05T07:32:14.000Z";
                // 解析 ISO 时间
                Instant instant = Instant.parse(publishTime);
                // 转成北京时间
                DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
                        .withZone(ZoneId.of("Asia/Shanghai"));
                String formattedTime = formatter.format(instant);
                System.out.println("北京时间: " + formattedTime);
                publishTime=formattedTime;
            }else {
                publishTime = null;
            }
        } else {
            publishTime = null;
        }

        List<String> images = new ArrayList<>();
        images = (List<String>) params.getOrDefault("images", new ArrayList<>());
        String title = params.getOrDefault("title", "").toString();
        String content = params.getOrDefault("content", "").toString();
        Long bussId = (Long)params.getOrDefault("bussId", "0");
        //获取前端上传上来的所以话题
        List<HashMap<String, String>> topicList = (List<HashMap<String, String>>) params.getOrDefault("topics", new ArrayList<>());
        //过滤掉非小红书的话题
        List<HashMap<String, String>> topics = topicList.stream().filter(topic -> topic.getOrDefault("platformType", "").toString()
                .equals(PublicEnums.PlatformType.XHS.getCode())).toList();
        List<String> names = topics.stream().map(topic -> topic.get("name")).toList();
        List<String> ids = topics.stream().map(topic -> topic.get("id")).toList();
        List<String> topicListContent= new ArrayList<>();
        if (!ids.isEmpty()){
            List<RichBrandPlatformTopic> richBrandPlatformTopics = richBrandPlatformTopicService.listByIds(ids);
            topicListContent = richBrandPlatformTopics.stream().map(richBrandPlatformTopic -> richBrandPlatformTopic.getContent()).toList();
        }
        JSONArray topicJsonArray = new JSONArray();
        for (String topicStr : topicListContent) {
            // 解析单个话题字符串为JSON对象，添加到数组
            topicJsonArray.add(JSONUtil.parseObj(topicStr));
        }
        // 转为无转义的JSON数组字符串（关键：接口需要的格式）
        String topicListStr = JSONUtil.toJsonStr(topicJsonArray);
        // String cookie = params.getOrDefault("cookie", "").toString();
        for (String name : names){
            content += " #" + name+"[话题]#";
        }
        List<HashMap<String, Object>> resList=new ArrayList<>();
        // 查询所有可用的账号
        LambdaQueryWrapper<RichBrandAccount> queryWrapper =new LambdaQueryWrapper<RichBrandAccount>();
        queryWrapper.eq(RichBrandAccount::getPublishStatus, Integer.parseInt(PublicEnums.PublishStatus.Yes.getCode()));
        queryWrapper.eq(RichBrandAccount::getPlatformType, PublicEnums.PlatformType.XHS.getCode());
        queryWrapper.last("LIMIT 500");
        if (createdId!=null) {
            queryWrapper.eq(RichBrandAccount::getCreatedId, createdId);
        }
        List<RichBrandAccount> richBrandAccounts = richBrandAccountService.list(queryWrapper);
        log.info("小红书 图片发布，此次账号个数：{}",richBrandAccounts.size());

        List<RichBrandContentPublicDetails> publicDetailsList=new ArrayList<>();
        for (RichBrandAccount richBrandAccount : richBrandAccounts) {

            RichBrandContentPublicDetails publicDetails = new RichBrandContentPublicDetails();
            publicDetails.setAccountId(richBrandAccount.getId());
            publicDetails.setPlatformType(richBrandAccount.getPlatformType());
            publicDetails.setTopic(JSONUtil.toJsonStr(topics));
            publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNED.getCode()));
            publicDetails.setBussId(bussId);
            publicDetails.setContent( content);
            publicDetails.setTitle(title);
            publicDetails.setCreatedId(createdId);

            String cookie = richBrandAccount.getCookie();
            HttpRequest request = HttpUtil.createPost(PublicMoreApiConfig.getXiaoHongShuCreateImagesNoteUrl())
                    .header("cookie", cookie)
                    .form("title", title)
                    .form("desc", content)
                    .form("topic_list", topicListStr)
                    .form("post_time", publishTime)
                    ;
//        // 逐个添加图片
            boolean imageupload = true;
            for (String img : images) {
                try (FileOrUrlResource resource = FileOrUrlResource.of(img)) {
                    request.form("images",
                            new cn.hutool.core.io.resource.InputStreamResource(
                                    resource.getInputStream(),
                                    resource.getFilename()
                            )
                    );
                } catch (IOException | URISyntaxException e) {
                    imageupload=false;
                    log.error("publicImages xhs图片上传异常IOException :accountId:{}, {}",richBrandAccount.getUserId() , ExceptionUtil.getMessage(e), e);
                    break;
                } catch (Exception e) {
                    imageupload=false;
                    log.error("publicImages xhs图片上传异常:accountId:{}, {}",richBrandAccount.getUserId() , ExceptionUtil.getMessage(e), e);
                    break;
                }
            }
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



            HttpResponse response=null;
            try {
                response = request.execute();
            }catch (Exception e){
                log.error("publicImages xhs三方接口调用失败,accountId:{}, {}",richBrandAccount.getUserId() , ExceptionUtil.getMessage(e), e);
                publicDetails.setRemark("三方接口调用异常");
                publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNERR.getCode()));
                publicDetailsList.add(publicDetails);
                response.close();
                continue;
            }
            if (!response.isOk()) {
                String body = response.body();
                response.close();
                log.error("publicImages xhs 三方接口调用失败,HTTP 请求失败，accountId:{},状态码:{},body:{} "
                        ,richBrandAccount.getUserId(),response.getStatus(),body);
                if (body.contains("签名失败") || body.contains("请检查cookie是否有效")){
                    taskQueueManager.submitTask(richBrandAccount.getId().toString(), "", TaskType.TaskTypeEnum.LoginStateTask.getCode(), richBrandAccount.getId());
                    publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNERR_Login_Invalid.getCode()));
                    publicDetails.setRemark("登录失效");
                }else {
                    publicDetails.setRemark("三方接口调用失败");
                    publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNERR.getCode()));
                }
                publicDetails.setSubmitRes(body);
                publicDetailsList.add(publicDetails);
                continue;
            }
            String body = response.body();
            response.close();
            JsonNode root = null;
            try {
                log.info("xhs publicImages accountId:{},三方接口返回:{}: " ,richBrandAccount.getUserId(),body);
                root = objectMapper.readTree(body);
            } catch (JsonProcessingException e) {
                log.error("xhs publicImages accountId:{},三方接口调数据解析失败",richBrandAccount.getUserId());
                HashMap<String, Object> result = new HashMap<>();
                result.put("state", "1");
                result.put("code",  response.getStatus());
                result.put("msg", "publicImage 三方接口调数据解析失败");
                result.put("account", richBrandAccount.getUserId());
                resList.add( result);

                publicDetails.setRemark("三方接口调数据解析失败");;
                publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNERR.getCode()));
                publicDetails.setSubmitRes(body);
                publicDetailsList.add(publicDetails);
                continue;
            }

            int code = root.path("code").asInt();
            String msg = root.path("msg").asText();
            if (code != 200) {
                log.error("xhs publicImages countId:{} 接口返回错误:{}",richBrandAccount.getUserId(), msg + " (code=" + code + ")");
                HashMap<String, Object> result = new HashMap<>();
                result.put("state", "1");
                result.put("code", response.getStatus());
                result.put("msg", msg);
                result.put("account", richBrandAccount.getUserId());
                resList.add( result);

                publicDetails.setRemark("三方接口返回错误");;
                publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNERR.getCode()));
                publicDetails.setSubmitRes(body);
                publicDetailsList.add(publicDetails);
                continue;
            }

            String message = root.path("data").path("msg").asText();
            String resultCode = root.path("data").path("result").asText();
            HashMap<String, Object> result = new HashMap<>();
            result.put("state", "0");
            result.put("code", resultCode);
            result.put("msg", message);
            result.put("account", richBrandAccount.getUserId());
            resList.add( result);

            publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNED.getCode()));
            //publicDetails.setStatus(resultCode.equals("0")?2:3);
            publicDetails.setRemark(result.get("msg").toString());
            publicDetails.setSubmitRes(body);
            publicDetailsList.add(publicDetails);
        }
        if (!publicDetailsList.isEmpty()) {
            richBrandContentPublicDetailsService.saveBatch(publicDetailsList);
        }
        return resList;
    }

    public List<HashMap<String, Object>> publicImages(Map<String,Object> params) throws RuntimeException {
        log.info("小红书 笔记发布:{}", JSONUtil.toJsonStr(params));
        String publishTime = params.getOrDefault("publishTime", "").toString();
        Long createdId =(Long) params.getOrDefault("createdId",0L);
        List<String> images = new ArrayList<>();
        images = (List<String>) params.getOrDefault("images", new ArrayList<>());
        String title = params.getOrDefault("title", "").toString();
        String content = params.getOrDefault("content", "").toString();
        Long bussId = (Long)params.getOrDefault("bussId", "0");
        //获取前端上传上来的所以话题
        List<HashMap<String, String>> topicList = (List<HashMap<String, String>>) params.getOrDefault("topics", new ArrayList<>());
        //过滤掉非小红书的话题
        List<HashMap<String, String>> topics = topicList.stream().filter(topic -> topic.getOrDefault("platformType", "").toString()
                .equals(PublicEnums.PlatformType.XHS.getCode())).toList();

        List<HashMap<String, Object>> resList=new ArrayList<>();
        // 查询所有可用的账号
//        LambdaQueryWrapper<RichBrandAccount> queryWrapper =new LambdaQueryWrapper<RichBrandAccount>();
//        queryWrapper.eq(RichBrandAccount::getPublishStatus, Integer.parseInt(PublicEnums.PublishStatus.Yes.getCode()));
//        queryWrapper.eq(RichBrandAccount::getPlatformType, PublicEnums.PlatformType.XHS.getCode());
//        queryWrapper.last("LIMIT 500");
//        if (createdId!=null) {
//            queryWrapper.eq(RichBrandAccount::getCreatedId, createdId);
//        }
//        List<RichBrandAccount> richBrandAccounts = richBrandAccountService.list(queryWrapper);

        List<RichBrandAccount> richBrandAccounts = richBrandAccountService.getAccountByPublicDescBussId(bussId,PublicEnums.PlatformType.XHS.getCode());
        log.info("小红书 图片发布，此次账号个数：{}",richBrandAccounts.size());

        List<RichBrandContentPublicDetails> publicDetailsList=new ArrayList<>();
        for (RichBrandAccount richBrandAccount : richBrandAccounts) {
            log.info("小红书 图片,开始对UserId:{} 发布", richBrandAccount.getUserId());
            HashMap<String, Object> publicParam = new HashMap<>();
            publicParam.put("title", title);
            publicParam.put("content", content);
            publicParam.put("topics", topics);
            publicParam.put("images", images);
            publicParam.put("publishTime", publishTime);
            publicParam.put("richBrandAccount", richBrandAccount);
            publicParam.put("publishSource", params.getOrDefault("publishSource",""));
            publicParam.put("bussId", bussId);
            publicParam.put("publishType", params.getOrDefault("publishType",""));
            publicParam.put("createdId", createdId);
            LambdaUpdateWrapper<RichBrandContentPublicDetails> updateWrapper = new LambdaUpdateWrapper<>();
            updateWrapper.eq(RichBrandContentPublicDetails::getBussId, bussId);
            updateWrapper.eq(RichBrandContentPublicDetails::getAccountId, richBrandAccount.getId());
            updateWrapper.eq(RichBrandContentPublicDetails::getPlatformType, PublicEnums.PlatformType.XHS.getCode());
            updateWrapper.set(RichBrandContentPublicDetails::getStatus, Integer.parseInt(PublicEnums.PublishRunStatus.RUNING.getCode()));
            richBrandContentPublicDetailsService.update(updateWrapper);

            RichBrandContentPublicDetails publicDetails = publicImagesOneAccount(publicParam);
            updateWrapper.clear();
            updateWrapper.eq(RichBrandContentPublicDetails::getBussId, bussId);
            updateWrapper.eq(RichBrandContentPublicDetails::getAccountId, publicDetails.getAccountId());
            updateWrapper.eq(RichBrandContentPublicDetails::getPlatformType, PublicEnums.PlatformType.XHS.getCode());
            richBrandContentPublicDetailsService.update(publicDetails, updateWrapper);

            publicDetailsList.add(publicDetails);
        }
//        if (!publicDetailsList.isEmpty()) {
//            richBrandContentPublicDetailsService.saveBatch(publicDetailsList);
//        }
        return resList;
    }

    public RichBrandContentPublicDetails publicImagesOneAccount(Map<String,Object> params) throws RuntimeException {
        log.info("小红书 笔记发布:{}", JSONUtil.toJsonStr(params));
        String publishTime = params.getOrDefault("publishTime", "").toString();
        Long createdId = (Long) params.getOrDefault("createdId", 0);
        if (!StrUtil.isBlank(publishTime)) {
            if (!publishTime.equals("0")) {
                //String isoTime = "2026-01-05T07:32:14.000Z";
                // 解析 ISO 时间
                Instant instant = Instant.parse(publishTime);
                // 转成北京时间
                DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
                        .withZone(ZoneId.of("Asia/Shanghai"));
                String formattedTime = formatter.format(instant);
                System.out.println("北京时间: " + formattedTime);
                publishTime = formattedTime;
            } else {
                publishTime = null;
            }
        } else {
            publishTime = null;
        }

        List<String> images = new ArrayList<>();
        images = (List<String>) params.getOrDefault("images", new ArrayList<>());
        String title = params.getOrDefault("title", "").toString();
        String content = params.getOrDefault("content", "").toString();
        Long bussId = (Long) params.getOrDefault("bussId", "0");
        RichBrandAccount richBrandAccount = (RichBrandAccount) params.get("richBrandAccount");
        //获取前端上传上来的所以话题
        List<HashMap<String, String>> topicList = (List<HashMap<String, String>>) params.getOrDefault("topics", new ArrayList<>());
        //过滤掉非小红书的话题
        List<HashMap<String, String>> topics = topicList.stream().filter(topic -> topic.getOrDefault("platformType", "").toString()
                .equals(PublicEnums.PlatformType.XHS.getCode())).toList();
        List<String> names = topics.stream().map(topic -> topic.get("name")).toList();
        List<String> ids = topics.stream().map(topic -> topic.get("id")).toList();
        List<String> topicListContent = new ArrayList<>();
        if (!ids.isEmpty()) {
            List<RichBrandPlatformTopic> richBrandPlatformTopics = richBrandPlatformTopicService.listByIds(ids);
            topicListContent = richBrandPlatformTopics.stream().map(richBrandPlatformTopic -> richBrandPlatformTopic.getContent()).toList();
        }
        JSONArray topicJsonArray = new JSONArray();
        for (String topicStr : topicListContent) {
            // 解析单个话题字符串为JSON对象，添加到数组
            topicJsonArray.add(JSONUtil.parseObj(topicStr));
        }
        // 转为无转义的JSON数组字符串（关键：接口需要的格式）
        String topicListStr = JSONUtil.toJsonStr(topicJsonArray);
        for (String name : names) {
            content += " #" + name + "[话题]#";
        }
        List<HashMap<String, Object>> resList = new ArrayList<>();
        log.info("小红书 图片发布,开始对UserId:{} 发布", richBrandAccount.getUserId());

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
        String cookie = richBrandAccount.getCookie();
        HttpRequest request = HttpUtil.createPost(PublicMoreApiConfig.getXiaoHongShuCreateImagesNoteUrl())
                .header("cookie", cookie)
                .form("title", title)
                .form("desc", content)
                .form("topic_list", topicListStr)
                .form("post_time", publishTime);
//        // 逐个添加图片
        boolean imageupload = true;
        for (String img : images) {
            try (FileOrUrlResource resource = FileOrUrlResource.of(img)) {
                request.form("images",
                        new cn.hutool.core.io.resource.InputStreamResource(
                                resource.getInputStream(),
                                resource.getFilename()
                        )
                );
            } catch (IOException | URISyntaxException e) {
                imageupload = false;
                log.error("publicImages xhs图片上传异常IOException :accountId:{}, {}", richBrandAccount.getUserId(), ExceptionUtil.getMessage(e), e);
                break;
            } catch (Exception e) {
                imageupload = false;
                log.error("publicImages xhs图片上传异常:accountId:{}, {}", richBrandAccount.getUserId(), ExceptionUtil.getMessage(e), e);
                break;
            }
        }
        if (!imageupload) {
            HashMap<String, Object> result = new HashMap<>();
            result.put("state", "1");
            result.put("code", "");
            result.put("msg", "图片上传失败");
            result.put("account", richBrandAccount.getUserId());
            resList.add(result);

            publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNERR.getCode()));
            publicDetails.setRemark("图片上传失败");

            return publicDetails;
        }

        String body = "";
        // 【最小范围改造】try-with-resources包裹请求执行，JVM自动管理HttpResponse，自动释放资源
        try (HttpResponse response = request.execute()) {
            body = response.body();
            // 关键修复：将响应状态判断移至块内，彻底避免空指针风险
            if (!response.isOk()) {
                log.error("publicImages xhs 三方接口调用失败,HTTP 请求失败，accountId:{},状态码:{},body:{} "
                        , richBrandAccount.getUserId(), response.getStatus(), body);
                // 新增body非空判空，避免空指针
                if (body.contains("签名失败") || body.contains("请检查cookie是否有效")) {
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
        } catch (Exception e) {
            // 保留原异常捕获逻辑，无任何修改
            log.error("publicImages xhs三方接口调用失败,accountId:{}, {}", richBrandAccount.getUserId(), ExceptionUtil.getMessage(e), e);
            publicDetails.setRemark("三方接口调用异常");
            publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNERR.getCode()));
            return publicDetails;
        }
        JsonNode root = null;
        try {
            log.info("xhs publicImages accountId:{},三方接口返回:{}: ", richBrandAccount.getUserId(), body);
            root = objectMapper.readTree(body);
        } catch (JsonProcessingException e) {
            log.error("xhs publicImages accountId:{},三方接口调数据解析失败", richBrandAccount.getUserId());
            publicDetails.setRemark("三方接口调数据解析失败");
            publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNERR.getCode()));
            publicDetails.setSubmitRes(body);
            return publicDetails;
        }

        int code = root.path("code").asInt();
        String msg = root.path("msg").asText();
        if (code != 200) {
            log.error("xhs publicImages countId:{} 接口返回错误:{}", richBrandAccount.getUserId(), msg + " (code=" + code + ")");
            publicDetails.setRemark("三方接口返回错误");
            ;
            publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNERR.getCode()));
            publicDetails.setSubmitRes(body);
            return publicDetails;
        }

        String message = root.path("data").path("msg").asText();
        String resultCode = root.path("data").path("result").asText();
        String share_link = root.path("data").path("share_link").asText();
        String id = root.path("data").path("data").path("id").asText();
        publicDetails.setPlatformContentId( id);
        publicDetails.setContentUrl(share_link);
        publicDetails.setStatus(resultCode.equals("0")?Integer.parseInt(PublicEnums.PublishRunStatus.RUNED.getCode()):Integer.parseInt(PublicEnums.PublishRunStatus.RUNERR.getCode()));
        //publicDetails.setStatus(resultCode.equals("0")?2:3);
        publicDetails.setRemark(message);
        publicDetails.setSubmitRes(body);
        if (resultCode.equals("0") && XiaoHongShuPublishSupport.canFetchXsecToken(id)) {
            try {
                redisTemplate.opsForHash().put("rick:xhsPublicDetailsAdd", id, 0);
            } catch (Exception e) {
                log.warn("小红书作品已发布，但加入详情补全队列失败，作品id:{}", id, e);
            }
        }
        return publicDetails;
    }

    public List<HashMap<String, Object>> publicVideoOld(Map<String,Object> params) throws RuntimeException {
        log.info("小红书 Video笔记发布:{}", JSONUtil.toJsonStr(params));
        String publishTime = params.getOrDefault("publishTime", "").toString();
        Long createdId =(Long) params.getOrDefault("createdId",0);
        if (!StrUtil.isBlank(publishTime)) {
            if (!publishTime.equals("0")) {
                Instant instant = Instant.parse(publishTime);
                // 转成北京时间
                DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
                        .withZone(ZoneId.of("Asia/Shanghai"));
                String formattedTime = formatter.format(instant);
                System.out.println("北京时间: " + formattedTime);
                publishTime=formattedTime;
            }else {
                publishTime = null;
            }
        } else {
            publishTime = null;
        }

        Long bussId = (Long)params.getOrDefault("bussId", "0");
        String videoUrl =  params.getOrDefault("videoUrl", "").toString();
        String title = params.getOrDefault("title", "").toString();
        String content = params.getOrDefault("content", "").toString();
        //File video= (File) params.getOrDefault("video",null  ) ;
        File cover= (File) params.getOrDefault("cover",null  ) ;
        //获取前端上传上来的所以话题
        List<HashMap<String, String>> topicList = (List<HashMap<String, String>>) params.getOrDefault("topics", new ArrayList<>());
        //过滤掉非小红书的话题
        List<HashMap<String, String>> topics = topicList.stream().filter(topic -> topic.getOrDefault("platformType", "").toString()
                .equals(PublicEnums.PlatformType.XHS.getCode())).toList();
        List<String> names = topics.stream().map(topic -> topic.get("name")).toList();
        List<String> ids = topics.stream().map(topic -> topic.get("id")).toList();
        List<String> topicListContent= new ArrayList<>();
        if (!ids.isEmpty()){
            List<RichBrandPlatformTopic> richBrandPlatformTopics = richBrandPlatformTopicService.listByIds(ids);
            topicListContent = richBrandPlatformTopics.stream().map(richBrandPlatformTopic -> richBrandPlatformTopic.getContent()).toList();
        }
        JSONArray topicJsonArray = new JSONArray();
        for (String topicStr : topicListContent) {
            // 解析单个话题字符串为JSON对象，添加到数组
            topicJsonArray.add(JSONUtil.parseObj(topicStr));
        }
        // 转为无转义的JSON数组字符串（关键：接口需要的格式）
        String topicListStr = JSONUtil.toJsonStr(topicJsonArray);
        // String cookie = params.getOrDefault("cookie", "").toString();
        for (String name : names){
            content += " #" + name+"[话题]#";
        }
        List<HashMap<String, Object>> resList=new ArrayList<>();
        // 查询所有可用的账号
        LambdaQueryWrapper<RichBrandAccount> queryWrapper =new LambdaQueryWrapper<RichBrandAccount>();
        queryWrapper.eq(RichBrandAccount::getPublishStatus, Integer.parseInt(PublicEnums.PublishStatus.Yes.getCode()));
        queryWrapper.eq(RichBrandAccount::getPlatformType, PublicEnums.PlatformType.XHS.getCode());
        queryWrapper.last("LIMIT 500");
        if (createdId!=null) {
            queryWrapper.eq(RichBrandAccount::getCreatedId, createdId);
        }
        List<RichBrandAccount> richBrandAccounts = richBrandAccountService.list(queryWrapper);
        log.info("小红书 视频发布，此次账号个数：{}",richBrandAccounts.size());

        if (StrUtil.isBlank(videoUrl)){
            log.error("小红书 笔记发布:视频地址为空");
            HashMap<String, Object> result = new HashMap<>();
            result.put("state", "1");
            result.put("code",  "");
            result.put("msg", "笔记发布:视频地址为空");
            result.put("account", "");
            resList.add( result);
            return resList;
        }
        List<RichBrandContentPublicDetails> publicDetailsList=new ArrayList<>();
        for (RichBrandAccount richBrandAccount : richBrandAccounts) {
            RichBrandContentPublicDetails publicDetails = new RichBrandContentPublicDetails();
            publicDetails.setAccountId(richBrandAccount.getId());
            publicDetails.setPlatformType(richBrandAccount.getPlatformType());
            publicDetails.setTopic(JSONUtil.toJsonStr(topics));
            publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNED.getCode()));
            publicDetails.setBussId(bussId);
            publicDetails.setContent( content);
            publicDetails.setTitle(title);
            publicDetails.setCreatedId(createdId);

            String cookie = richBrandAccount.getCookie();
            HttpRequest request = HttpUtil.createPost(PublicMoreApiConfig.getXiaoHongShucReateNoteUrl())
                    .header("cookie", cookie)
                    .form("title", title)
                    .form("desc", content)
                    .form("topic_list", topicListStr)
                    .form("post_time", publishTime)
                    .form("cover", cover) //视频第一帧截图
                    .form("video", videoUrl) //视频url
                    ;


            HttpResponse response=null;
            try {
                response = request.execute();
            }catch (Exception e){
                log.error("publicVideo xhs三方接口调用失败,accountId:{}, {}",richBrandAccount.getUserId() , ExceptionUtil.getMessage(e), e);
                publicDetails.setRemark("三方接口调用异常");
                publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNERR.getCode()));
                publicDetailsList.add(publicDetails);
                continue;
            }
            if (!response.isOk()) {
                String body = response.body();
                response.close();
                log.error("publicVideo xhs 三方接口调用失败,HTTP 请求失败，accountId:{},状态码:{},body:{} "
                        ,richBrandAccount.getUserId(),response.getStatus(),body);

                if (body.contains("签名失败")|| body.contains("请检查cookie是否有效")){
                    taskQueueManager.submitTask(richBrandAccount.getId().toString(), "", TaskType.TaskTypeEnum.LoginStateTask.getCode(), richBrandAccount.getId());
                }

                HashMap<String, Object> result = new HashMap<>();
                result.put("state", "1");
                result.put("code",  response.getStatus());
                result.put("msg", "publicVideo 三方接口调用失败");
                result.put("account", richBrandAccount.getUserId());
                resList.add( result);

                publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNERR.getCode()));
                publicDetails.setRemark("三方接口调用失败");
                publicDetails.setSubmitRes( body);
                publicDetailsList.add(publicDetails);
                continue;
            }
            String body = response.body();
            response.close();
            JsonNode root = null;
            try {
                log.info("xhs publicVideo accountId:{},三方接口返回:{}: " ,richBrandAccount.getUserId(),body);
                root = objectMapper.readTree(body);
            } catch (JsonProcessingException e) {
                log.error("xhs publicVideo accountId:{},三方接口调数据解析失败",richBrandAccount.getUserId());
                HashMap<String, Object> result = new HashMap<>();
                result.put("state", "1");
                result.put("code",  response.getStatus());
                result.put("msg", "publicVideo 三方接口调数据解析失败");
                result.put("account", richBrandAccount.getUserId());
                resList.add( result);

                publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNERR.getCode()));
                publicDetails.setRemark("三方接口调数据解析失败");
                publicDetails.setSubmitRes( body);
                publicDetailsList.add(publicDetails);
                continue;
            }

            int code = root.path("code").asInt();
            String msg = root.path("msg").asText();
            if (code != 200) {
                log.error("publicVideo acountId:{} xhs接口返回错误:{}",richBrandAccount.getUserId(), msg + " (code=" + code + ")");
                HashMap<String, Object> result = new HashMap<>();
                result.put("state", "1");
                result.put("code", response.getStatus());
                result.put("msg", msg);
                result.put("account", richBrandAccount.getUserId());
                resList.add( result);

                publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNERR.getCode()));
                publicDetails.setRemark("xhs接口返回错误");
                publicDetails.setSubmitRes( body);
                publicDetailsList.add(publicDetails);
                continue;
            }

            String message = root.path("data").path("msg").asText();
            String resultCode = root.path("data").path("result").asText();
            HashMap<String, Object> result = new HashMap<>();
            result.put("state", resultCode);//0成功，其他：失败
            result.put("code", resultCode);
            result.put("msg", message);
            result.put("account", richBrandAccount.getUserId());
            resList.add( result);

            publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNED.getCode()));
            //publicDetails.setStatus(resultCode.equals("0")?2:3);
            publicDetails.setRemark(result.get("msg").toString());
            publicDetails.setSubmitRes(body);
            publicDetailsList.add(publicDetails);
        }
        if (publicDetailsList.size()>0) {
            richBrandContentPublicDetailsService.saveBatch(publicDetailsList);
        }
        return resList;
    }

    public List<HashMap<String, Object>> publicVideo(Map<String,Object> params) throws RuntimeException {
        log.info("小红书 Video发布:{}", JSONUtil.toJsonStr(params));

        String publishSource = params.getOrDefault("publishSource", "").toString();
        if (!StrUtil.isBlank(publishSource) && publishSource.equals(PublicEnums.PublishSource.GEO.getCode())) {
            publicVideoGEO(params);
        }else {
            publicVideoNormal(params);
        }
        return null;
    }
    public List<RichBrandContentPublicDetails> publicVideoNormal(Map<String,Object> params) throws RuntimeException {
        log.info("小红书 Video笔记发布:{}", JSONUtil.toJsonStr(params));
        String publishTime = params.getOrDefault("publishTime", "").toString();
        Long createdId =(Long) params.getOrDefault("createdId",0L);

        Long bussId = (Long)params.getOrDefault("bussId", 0L);
        String videoUrl =  params.getOrDefault("videoUrl", "").toString();
        String title = params.getOrDefault("title", "").toString();
        String content = params.getOrDefault("content", "").toString();
        //File video= (File) params.getOrDefault("video",null  ) ;
        File cover= (File) params.getOrDefault("cover",null  ) ;

        //获取前端上传上来的所以话题
        List<HashMap<String, String>> topicList = (List<HashMap<String, String>>) params.getOrDefault("topics", new ArrayList<>());
        //过滤掉非小红书的话题
        List<HashMap<String, String>> topics = topicList.stream().filter(topic -> topic.getOrDefault("platformType", "").toString()
                .equals(PublicEnums.PlatformType.XHS.getCode())).toList();
        List<RichBrandPlatformTopic> richBrandPlatformTopics=new ArrayList<>();

        List<String> ids = topics.stream().map(topic -> topic.get("id")).toList();
        if (!ids.isEmpty()) {
            richBrandPlatformTopics = richBrandPlatformTopicService.listByIds(ids);
            log.info("小红书 笔记发布，此次实际话题个数：{}",richBrandPlatformTopics.size());
        }
        // 查询所有可用的账号
//        LambdaQueryWrapper<RichBrandAccount> queryWrapper =new LambdaQueryWrapper<RichBrandAccount>();
//        queryWrapper.eq(RichBrandAccount::getPublishStatus, Integer.parseInt(PublicEnums.PublishStatus.Yes.getCode()));
//        queryWrapper.eq(RichBrandAccount::getPlatformType, PublicEnums.PlatformType.XHS.getCode());
//        queryWrapper.last("LIMIT 500");
//        if (createdId!=null) {
//            queryWrapper.eq(RichBrandAccount::getCreatedId, createdId);
//        }
//        List<RichBrandAccount> richBrandAccounts = richBrandAccountService.list(queryWrapper);
        List<RichBrandAccount> richBrandAccounts = richBrandAccountService.getAccountByPublicDescBussId(bussId,PublicEnums.PlatformType.XHS.getCode());
        log.info("小红书 视频发布，此次账号个数：{}",richBrandAccounts.size());

        List<RichBrandContentPublicDetails> publicDetailsList=new ArrayList<>();
        for (RichBrandAccount richBrandAccount : richBrandAccounts) {
            log.info("小红书 Video,开始对UserId:{} 发布", richBrandAccount.getUserId());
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
            publicParam.put("richBrandPlatformTopics", richBrandPlatformTopics);

            LambdaUpdateWrapper<RichBrandContentPublicDetails> updateWrapper = new LambdaUpdateWrapper<>();
            updateWrapper.eq(RichBrandContentPublicDetails::getBussId, bussId);
            updateWrapper.eq(RichBrandContentPublicDetails::getAccountId, richBrandAccount.getId());
            updateWrapper.eq(RichBrandContentPublicDetails::getPlatformType, PublicEnums.PlatformType.XHS.getCode());
            updateWrapper.set(RichBrandContentPublicDetails::getStatus, Integer.parseInt(PublicEnums.PublishRunStatus.RUNING.getCode()));
            richBrandContentPublicDetailsService.update(updateWrapper);

            RichBrandContentPublicDetails richBrandContentPublicDetails = publicOneVideoOneAccount(publicParam);
            updateWrapper.clear();
            updateWrapper.eq(RichBrandContentPublicDetails::getBussId, bussId);
            updateWrapper.eq(RichBrandContentPublicDetails::getAccountId, richBrandContentPublicDetails.getAccountId());
            updateWrapper.eq(RichBrandContentPublicDetails::getPlatformType, PublicEnums.PlatformType.XHS.getCode());
            richBrandContentPublicDetailsService.update(richBrandContentPublicDetails, updateWrapper);
            publicDetailsList.add(richBrandContentPublicDetails);

        }
//        if (!publicDetailsList.isEmpty()) {
//            richBrandContentPublicDetailsService.saveBatch(publicDetailsList);
//        }
        return publicDetailsList;
    }


    public List<RichBrandContentPublicDetails> publicVideoGEO(Map<String,Object> params) throws RuntimeException {
        log.info("小红书 Video笔记发布:{}", JSONUtil.toJsonStr(params));
        String publishTime = params.getOrDefault("publishTime", "").toString();
        Long createdId =(Long) params.getOrDefault("createdId",0L);

        List<HashMap<String, Object>> videoAndTitleList= (List<HashMap<String, Object>>)params.getOrDefault("videoAndTitleList",new ArrayList<>());
        Long bussId = (Long)params.getOrDefault("bussId", "0");


        //获取前端上传上来的所以话题
        List<HashMap<String, String>> topicList = (List<HashMap<String, String>>) params.getOrDefault("topics", new ArrayList<>());
        //过滤掉非小红书的话题
        List<HashMap<String, String>> topics = topicList.stream().filter(topic -> topic.getOrDefault("platformType", "").toString()
                .equals(PublicEnums.PlatformType.XHS.getCode())).toList();
        List<String> ids = topics.stream().map(topic -> topic.get("id")).toList();
        List<RichBrandPlatformTopic> richBrandPlatformTopics=new ArrayList<>();
        if (!ids.isEmpty()) {
             richBrandPlatformTopics = richBrandPlatformTopicService.listByIds(ids);
        }

        // 查询所有可用的账号
//        LambdaQueryWrapper<RichBrandAccount> queryWrapper =new LambdaQueryWrapper<RichBrandAccount>();
//        queryWrapper.eq(RichBrandAccount::getPublishStatus, Integer.parseInt(PublicEnums.PublishStatus.Yes.getCode()));
//        queryWrapper.eq(RichBrandAccount::getPlatformType, PublicEnums.PlatformType.XHS.getCode());
//        queryWrapper.last("LIMIT 500");
//        if (createdId!=null) {
//            queryWrapper.eq(RichBrandAccount::getCreatedId, createdId);
//        }
//        List<RichBrandAccount> richBrandAccounts = richBrandAccountService.list(queryWrapper);

        List<RichBrandAccount> richBrandAccounts = richBrandAccountService.getAccountByPublicDescBussId(bussId,PublicEnums.PlatformType.XHS.getCode());

        int loopCount= Math.min(richBrandAccounts.size(),videoAndTitleList.size());
        log.info("小红书 VideoGEO 视频发布，此次账号个数：{},需要发布视频数：{}，实际发布数：{}",richBrandAccounts.size(),videoAndTitleList.size(),loopCount);

        List<RichBrandContentPublicDetails> publicDetailsList=new ArrayList<>();
        for (int i = 0; i < loopCount; i++) {
            RichBrandAccount richBrandAccount =richBrandAccounts.get(i);
            HashMap<String, Object> videoAndTitle=videoAndTitleList.get(i);
            String title= videoAndTitle.getOrDefault("title","").toString();
            String content= videoAndTitle.getOrDefault("content","").toString();
            File cover= (File) videoAndTitle.getOrDefault("cover",null  ) ;
            String videoUrl=  videoAndTitle.getOrDefault("videoUrl","").toString() ;
            log.info("小红书 VideoGEO,开始对UserId:{} 发布,videoUrl:{} ", richBrandAccount.getUserId(),videoUrl);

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
            publicParam.put("richBrandPlatformTopics", richBrandPlatformTopics);

            LambdaUpdateWrapper<RichBrandContentPublicDetails> updateWrapper = new LambdaUpdateWrapper<>();
            updateWrapper.eq(RichBrandContentPublicDetails::getBussId, bussId);
            updateWrapper.eq(RichBrandContentPublicDetails::getAccountId, richBrandAccount.getId());
            updateWrapper.eq(RichBrandContentPublicDetails::getPlatformType, PublicEnums.PlatformType.XHS.getCode());
            updateWrapper.set(RichBrandContentPublicDetails::getStatus, Integer.parseInt(PublicEnums.PublishRunStatus.RUNING.getCode()));
            richBrandContentPublicDetailsService.update(updateWrapper);

            RichBrandContentPublicDetails richBrandContentPublicDetails = publicOneVideoOneAccount(publicParam);
            updateWrapper.clear();
            updateWrapper.eq(RichBrandContentPublicDetails::getBussId, bussId);
            updateWrapper.eq(RichBrandContentPublicDetails::getAccountId, richBrandContentPublicDetails.getAccountId());
            updateWrapper.eq(RichBrandContentPublicDetails::getPlatformType, PublicEnums.PlatformType.XHS.getCode());
            richBrandContentPublicDetailsService.update(richBrandContentPublicDetails, updateWrapper);

            publicDetailsList.add(richBrandContentPublicDetails);
        }
//        if (!publicDetailsList.isEmpty()) {
//            richBrandContentPublicDetailsService.saveBatch(publicDetailsList);
//        }
        return publicDetailsList;
    }

    public RichBrandContentPublicDetails publicOneVideoOneAccount(Map<String,Object> params) throws RuntimeException {
        log.info("小红书 publicOneVideoOneAccount Video笔记发布:{}", JSONUtil.toJsonStr(params));
        String publishTime = params.getOrDefault("publishTime", "").toString();
        Long createdId = (Long) params.getOrDefault("createdId", 0);
        if (!StrUtil.isBlank(publishTime)) {
            if (!publishTime.equals("0")) {
                Instant instant = Instant.parse(publishTime);
                // 转成北京时间
                DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
                        .withZone(ZoneId.of("Asia/Shanghai"));
                String formattedTime = formatter.format(instant);
                System.out.println("北京时间: " + formattedTime);
                publishTime = formattedTime;
            } else {
                publishTime = null;
            }
        } else {
            publishTime = null;
        }

        Long bussId = (Long) params.getOrDefault("bussId", "0");
        String videoUrl = params.getOrDefault("videoUrl", "").toString();
        String title = params.getOrDefault("title", "").toString();
        String content = params.getOrDefault("content", "").toString();
        //File video= (File) params.getOrDefault("video",null  ) ;
        File cover = (File) params.getOrDefault("cover", null);
        RichBrandAccount richBrandAccount = (RichBrandAccount) params.get("richBrandAccount");
        //获取前端上传上来的所以话题
        List<HashMap<String, String>> topicList = (List<HashMap<String, String>>) params.getOrDefault("topics", new ArrayList<>());
        //过滤掉非小红书的话题
        List<HashMap<String, String>> topics = topicList.stream().filter(topic -> topic.getOrDefault("platformType", "").toString()
                .equals(PublicEnums.PlatformType.XHS.getCode())).toList();
        List<String> names = topics.stream().map(topic -> topic.get("name")).toList();


        List<RichBrandPlatformTopic> richBrandPlatformTopics=(List<RichBrandPlatformTopic>)params.getOrDefault("richBrandPlatformTopics",new ArrayList<>());
        List<String> topicListContent = new ArrayList<>();
        if (!richBrandPlatformTopics.isEmpty()) {
            topicListContent = richBrandPlatformTopics.stream().map(richBrandPlatformTopic -> richBrandPlatformTopic.getContent()).toList();
        }
        JSONArray topicJsonArray = new JSONArray();
        for (String topicStr : topicListContent) {
            // 解析单个话题字符串为JSON对象，添加到数组
            topicJsonArray.add(JSONUtil.parseObj(topicStr));
        }
        // 转为无转义的JSON数组字符串（关键：接口需要的格式）
        String topicListStr = JSONUtil.toJsonStr(topicJsonArray);
        // String cookie = params.getOrDefault("cookie", "").toString();
        for (String name : names) {
            content += " #" + name + "[话题]#";
        }

        RichBrandContentPublicDetails publicDetails = new RichBrandContentPublicDetails();
        publicDetails.setAccountId(richBrandAccount.getId());
        publicDetails.setPlatformType(richBrandAccount.getPlatformType());
        publicDetails.setTopic(JSONUtil.toJsonStr(topics));
        publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNED.getCode()));
        publicDetails.setBussId(bussId);
        publicDetails.setContent(content);
        publicDetails.setTitle(title);
        publicDetails.setCreatedId(createdId);
        publicDetails.setSendPath(videoUrl);
        publicDetails.setCreatedTime(new Date());
        String cookie = richBrandAccount.getCookie();
        HttpRequest request = HttpUtil.createPost(PublicMoreApiConfig.getXiaoHongShucReateNoteUrl())
                .header("cookie", cookie)
                .form("title", title)
                .form("desc", content)
                .form("topic_list", topicListStr)
                .form("post_time", publishTime)
                .form("cover", cover) //视频第一帧截图
                .form("video", videoUrl) //视频url
                ;
        String body=null;
        try (HttpResponse response = request.execute()) {
            body = response.body(); // 提前获取响应体，供后续判断使用
            // 关键修复：将响应状态判断移至块内，彻底避免空指针风险
            if (!response.isOk()) {
                log.error("publicVideo xhs 三方接口调用失败,HTTP 请求失败，accountId:{},状态码:{},body:{} "
                        , richBrandAccount.getUserId(), response.getStatus(), body);

                if (body != null && (body.contains("签名失败") || body.contains("请检查cookie是否有效"))) {
                    taskQueueManager.submitTask(richBrandAccount.getId().toString(), "", TaskType.TaskTypeEnum.LoginStateTask.getCode(), richBrandAccount.getId());
                    publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNERR_Login_Invalid.getCode()));
                    publicDetails.setRemark("登录失效");
                } else {
                    publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNERR.getCode()));
                    publicDetails.setRemark("三方接口调用失败");
                }
                publicDetails.setSubmitRes(body);
                return publicDetails;
            }
        } catch (Exception e) {
            // 保留原异常捕获逻辑，无任何修改
            log.error("publicVideo xhs三方接口调用失败,accountId:{}, {}", richBrandAccount.getUserId(), ExceptionUtil.getMessage(e), e);
            publicDetails.setRemark("三方接口调用异常");
            publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNERR.getCode()));
            return publicDetails;
        }
        JsonNode root = null;
        try {
            log.info("xhs publicVideo accountId:{},三方接口返回:{}: ", richBrandAccount.getUserId(), body);
            root = objectMapper.readTree(body);
        } catch (JsonProcessingException e) {
            log.error("xhs publicVideo accountId:{},三方接口调数据解析失败", richBrandAccount.getUserId());

            publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNERR.getCode()));
            publicDetails.setRemark("三方接口调数据解析失败");
            publicDetails.setSubmitRes(body);
            return publicDetails;
        }

        int code = root.path("code").asInt();
        String msg = root.path("msg").asText();
        if (code != 200) {
            log.error("publicVideo acountId:{} xhs接口返回错误:{}", richBrandAccount.getUserId(), msg + " (code=" + code + ")");

            publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNERR.getCode()));
            publicDetails.setRemark("xhs接口返回错误");
            publicDetails.setSubmitRes(body);
            return publicDetails;
        }

        String message = root.path("data").path("msg").asText();
        String resultCode = root.path("data").path("result").asText();
        String share_link = root.path("data").path("share_link").asText();
        String id = root.path("data").path("data").path("id").asText();
        publicDetails.setPlatformContentId( id);
        publicDetails.setContentUrl(share_link);
        try {
            Thread.sleep(30*1000); //等待30s后再去获取
        } catch (InterruptedException e) {
            throw new RuntimeException(e);
        }
        String xsecToken =getXsecToken(cookie,id,richBrandAccount.getId());
        publicDetails.setXsecToken(xsecToken);
        publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNED.getCode()));
        publicDetails.setRemark(message);
        publicDetails.setSubmitRes(body);
        return publicDetails;
    }

    /**
     * 获取XsecToken
     * @return
     */
    private String getXsecToken(String cookie,String id,Long brandAccountId ){
        log.info("getXsecToken -getNoteList xhs 三方接口调用开始,作品id:{}", id);
        if (!XiaoHongShuPublishSupport.canFetchXsecToken(id)) {
            return "";
        }
        HashMap<String, Object> paramsDetails = new HashMap<>();
        paramsDetails.put("cookie", cookie);
        paramsDetails.put("brandAccountId", brandAccountId);
        for (int count=0;count<3;count++) {
            List<HashMap<String, Object>> awemeDetails = getNoteList(paramsDetails);
            //如果返回的是空，就是cookie失效了
            if (awemeDetails == null){
                log.error("getXsecToken -getNoteList xhs 三方接口调用失败,作品id:{},cookie失效了", id);
                return  "";
            }
            if (awemeDetails.isEmpty()) {
                try {
                    Thread.sleep(1000*(count+1));
                } catch (InterruptedException e) {
                    throw new RuntimeException(e);
                }
            }else {
                List<HashMap<String, Object>> list = awemeDetails.stream().filter(item -> item.get("id").equals(id)).toList();
                log.info("getXsecToken -getNoteList xhs ,作品id:{},作品列表", JSONUtil.toJsonStr(awemeDetails));
                if (list.isEmpty()) {
                    log.warn("getXsecToken -getNoteList xhs ,作品id:{},作品列表为空", id);
                    try {
                        Thread.sleep(1000*(count+1));
                    } catch (InterruptedException e) {
                        throw new RuntimeException(e);
                    }
                    continue;
                }

                return list.get(0).get("xsec_token").toString();
            }
        }

        redisTemplate.opsForHash().put("rick:xhsPublicDetailsAdd", id,0);

        return "";
    }

    /**
     * 获取话题列表
     * @param params
     * @return
     */
   public HashMap<String, Object> getTopic(HashMap<String, Object>  params) {
       log.info("小红书 获取话题列表,参数：" + JSONUtil.toJsonStr(params));
       String cookie = params.getOrDefault("cookie", "").toString();
       String keyword = params.getOrDefault("keyword", "").toString();
       String batchId = params.getOrDefault("batchId", "0").toString();
       String accountId = params.getOrDefault("accountId", "").toString();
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
       String body = "";

       HashMap<String, Object> bodyData = new HashMap<>();
       bodyData.put("page", 1);
       bodyData.put("keyword", keyword);
       // 【最小范围改造】try-with-resources包裹请求执行，JVM自动管理HttpResponse，自动释放资源
       try (HttpResponse response = HttpRequest.post(PublicMoreApiConfig.getXiaoHongShuSuggestTopictUrl())
               .timeout(100_000)       // 100秒超时，保留原配置
               .header("Cookie", cookie)
               .body(JSONUtil.toJsonStr(bodyData))
               .execute()) {
           body = response.body();
           // 原有状态判断、日志、业务逻辑完全保留，无任何修改
           if (!response.isOk()) {
               log.error("小红书 getTopic 三方接口调用失败, 状态码: {}, 响应体: {}",
                       response.getStatus(), body);
               if (body.contains("签名失败")) {//小红书，有时候伪cookie（过期的） 也能用来获取话题列表
                   if (StrUtil.isNotBlank(accountId)) {
                       taskQueueManager.submitTask(accountId, "", TaskType.TaskTypeEnum.LoginStateTask.getCode(), accountId);
                   }
               }
               return null;
           }
       }
       try {
           log.info("小红书 getTopic 三方接口返回: {}", body);
           JsonNode root = objectMapper.readTree(body);

           int code = root.path("code").asInt();
           String msg = root.path("msg").asText();

           if (code != 200) {
               log.error("接口返回错误: {} (code={}), 响应: {}", msg, code, body);
               result.put("data", null);
               return result;
           }
           JsonNode dataNode = root.path("data");

           String status_code = dataNode.path("code").asText();
           if (!"0".equals(status_code)) {
               result.put("data", null);
               return result;
           }
           JsonNode topicInfoDtos = dataNode.path("data").path("topic_info_dtos");
           if (topicInfoDtos.isArray() && !topicInfoDtos.isMissingNode()) {
               List<HashMap<String, Object>> topicList = new ArrayList<>();
               List<RichBrandPlatformTopic> topics = new ArrayList<>();
               for (Object item : topicInfoDtos) {
                   HashMap<String, Object> topicMap = new HashMap<>();
                   HashMap<String, Object> topicMap1 = new HashMap<>();
                   JsonNode topic = (JsonNode) item;

                   Long id = SnowFlake.nextId();
                   topicMap.put("name", topic.path("name").asText());
                   topicMap.put("id", id.toString());
                   topicMap.put("platformType", PublicEnums.PlatformType.XHS.getCode());

                   topicMap1.put("name", topic.path("name").asText());
                   topicMap1.put("id", topic.path("id").asText());
                   topicMap1.put("link", topic.path("link").asText());
                   topicMap1.put("type", "topic");
                   //topicMap1.put("smart", topic.path("smart").asText());
                   //topicMap1.put("view_num", topic.path("view_num").asText());
                   //topicMap.put("link", topic.getStr("link"));
                   topicList.add(topicMap);
                   RichBrandPlatformTopic richBrandPlatformTopic = new RichBrandPlatformTopic();
                   richBrandPlatformTopic.setId(id);
                   richBrandPlatformTopic.setName(topic.path("name").asText());
                   richBrandPlatformTopic.setBussId(topic.path("id").asText());
                   richBrandPlatformTopic.setPlatformType(PublicEnums.PlatformType.XHS.getCode());
                   richBrandPlatformTopic.setBatchId(Long.parseLong(batchId));
                   richBrandPlatformTopic.setCreatedTime(new Date());
                   richBrandPlatformTopic.setContent(JSONUtil.toJsonStr(topicMap1));
                   topics.add(richBrandPlatformTopic);
               }
               result.put("data", topicList);
               richBrandPlatformTopicService.saveBatch(topics);
               return result;
           }
       } catch (Exception e) {
           log.error("小红书 获取话题列表异常: {}", ExceptionUtil.getMessage(e), e);
           result.put("data", null);
           return result;
       }
       result.put("data", null);
       return result;
   }

   /**
   * 获取笔记列表
   * @param params
   * @return
   */
   public  List<HashMap<String, Object>> getNoteList(HashMap<String, Object> params ) {
        // 【最小范围改造】try-with-resources包裹请求执行，JVM自动管理HttpResponse，自动释放资源
        String cookie = params.getOrDefault("cookie", "").toString();
       Long brandAccountId = (Long)params.getOrDefault("brandAccountId", 0l);
        try (HttpResponse response = HttpRequest.post(PublicMoreApiConfig.getXiaoHongShuNoteListUrl())
                .timeout(100_000)       // 100秒超时，保留原配置
                .header("Cookie", cookie)
                .execute()) {

            // 以下所有业务逻辑（状态判断、解析、返回）100%保留原代码
            if (!response.isOk()) {
                String body = response.body();
                log.error("getNoteList 三方接口调用失败, 状态码: {}, 响应体: {}",
                        response.getStatus(), body);
                if (body != null && (body.contains("签名失败") || body.contains("请检查cookie是否有效"))) {
                    taskQueueManager.submitTask(brandAccountId.toString(), "", TaskType.TaskTypeEnum.LoginStateTask.getCode(), brandAccountId);
                }
                return null;
            }

            String body = response.body();
            JsonNode root = objectMapper.readTree(body);

            int code = root.path("code").asInt();
            String msg = root.path("msg").asText();

            if (code != 200) {
                log.error("getNoteList 接口返回错误: {} (code={}), 响应: {}", msg, code, body);
                return new ArrayList<>();
            }
            JsonNode dataNode = root.path("data");

            String status_code = dataNode.path("code").asText();
            if (!"0".equals(status_code)) {
                log.error("getNoteList 接口返回错误: {} (code={}), 响应: {}", msg, code, body);
                return new ArrayList<>();
            }
            JsonNode notes =dataNode.path("data").path("notes");
            List<HashMap<String, Object>> noteList = new ArrayList<>();
            if (notes.isArray() && !notes.isMissingNode()) {
                for (Object item : notes) {
                    HashMap<String, Object> noteMap = new HashMap<>();
                    JsonNode note = (JsonNode) item;
                    noteMap.put("xsec_token",note.path("xsec_token").asText());
                    noteMap.put("comments_count",note.path("comments_count").asText());
                    noteMap.put("likes",note.path("likes").asText());
                    noteMap.put("share_count",note.path("share_count").asText());
                    noteMap.put("view_count",note.path("view_count").asText());
                    noteMap.put("collected_count",note.path("collected_count").asText());
                    noteMap.put("id",note.path("id").asText());
                    noteList.add(noteMap);
                }
                return noteList;
            }
            log.error("getNoteList 笔记列表数据错误: {}", body);
            return new ArrayList<>();
        } catch (Exception e) {
            log.error("小红书 获取笔记列表异常: {}", ExceptionUtil.getMessage(e), e);
            return new ArrayList<>();
        }
    }

    /**
     * 获取笔记详情
     * @param params
     * @return
     */
    public  HashMap<String, Object> getNoteDetail(HashMap<String, Object> params ) {
        // 【最小范围改造】try-with-resources包裹请求执行，JVM自动管理HttpResponse，自动释放资源
        String note_id = params.getOrDefault("note_id", "").toString();
        String xsec_token = params.getOrDefault("xsec_token", "").toString();
        if (StrUtil.isEmpty(note_id) || StrUtil.isEmpty(xsec_token)){
            return null;
        }
        try (HttpResponse response = HttpRequest.post(PublicMoreApiConfig.getXiaoHongShuNoteListUrl())
                .timeout(100_000)       // 100秒超时，保留原配置
                .body("{\"note_id\":\""+note_id+"\",\"xsec_token\":\""+xsec_token+"\"}")
                .execute()) {

            // 以下所有业务逻辑（状态判断、解析、返回）100%保留原代码
            if (!response.isOk()) {
                log.error("getNoteDetail 三方接口调用失败, 状态码: {}, 响应体: {}",
                        response.getStatus(), response.body());
                return null;
            }
            String body = response.body();
            JsonNode root = objectMapper.readTree(body);

            int code = root.path("code").asInt();
            String msg = root.path("msg").asText();

            if (code != 200) {
                log.error("getNoteDetail 接口返回错误: {} (code={}), 响应: {}", msg, code, body);
                return null;
            }
            JsonNode dataNode = root.path("data");


            JsonNode note =dataNode.path("interact_info");

            if (!note.isEmpty() && !note.isMissingNode()) {

                HashMap<String, Object> noteMap = new HashMap<>();

                noteMap.put("xsec_token", note.path("xsec_token").asText());
                noteMap.put("comments_count", StrUtil.isBlank(note.path("comments_count").asText()) ? "0" : note.path("comments_count").asText());
                noteMap.put("likes", StrUtil.isBlank(note.path("liked_count").asText()) ? "0" : note.path("liked_count").asText());
                noteMap.put("share_count", StrUtil.isBlank(note.path("share_count").asText()) ? "0" : note.path("share_count").asText());
                //noteMap.put("view_count", note.path("view_count").asText()); 没有这个字段
                noteMap.put("collected_count", StrUtil.isBlank(note.path("collected_count").asText()) ? "0" : note.path("collected_count").asText());
                noteMap.put("id", note_id);

                return noteMap;
            }
            return null;
        } catch (Exception e) {
            log.error("小红书 获取笔记列表异常: {}", ExceptionUtil.getMessage(e), e);
            return null;
        }
    }

}
