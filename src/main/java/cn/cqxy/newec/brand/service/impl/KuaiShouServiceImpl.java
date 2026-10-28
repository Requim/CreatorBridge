package cn.cqxy.newec.brand.service.impl;

import cn.cqxy.newec.brand.entity.RichBrandContentPublicDetails;
import cn.cqxy.newec.brand.entity.account.RichBrandAccount;
import cn.cqxy.newec.brand.service.RichBrandContentPublicDetailsService;
import cn.cqxy.newec.brand.service.KuaiShouService;
import cn.cqxy.newec.brand.service.PlatformTypeBaseService;
import cn.cqxy.newec.brand.service.RichBrandAccountService;
import cn.cqxy.newec.task.QueueTask.TaskQueueManager;
import cn.cqxy.newec.task.QueueTask.TaskType;
import cn.cqxy.newec.utils.BrandUtils;
import cn.cqxy.newec.utils.FileOrUrlResource;
import cn.cqxy.newec.utils.SecurityUtil;
import cn.cqxy.newec.common.PublicEnums;
import cn.cqxy.newec.common.base.response.R;
import cn.cqxy.newec.config.PublicMoreApiConfig;
import cn.hutool.core.exceptions.ExceptionUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.http.HttpRequest;
import cn.hutool.http.HttpResponse;
import cn.hutool.http.HttpUtil;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.URISyntaxException;
import java.util.*;

/**
 * @author 12515
 * @version 1.0
 * @date 2025/12/22 15:13
 * @description: TODO
 */
@Slf4j
@Service
public class KuaiShouServiceImpl implements KuaiShouService, PlatformTypeBaseService {
    private final ObjectMapper objectMapper = new ObjectMapper();
    @Resource
    private RichBrandAccountService richBrandAccountService;
    @Resource
    private RichBrandContentPublicDetailsService richBrandContentPublicDetailsService;
    @Resource
    private TaskQueueManager taskQueueManager;
    @Resource
    private RedisTemplate<String, Object> redisTemplate;

    /**
     * 获取快手二维码
     *
     * @return
     */
    public R<Object> getLoginQrCode11(String accountId) {
        try {
            HttpResponse response = HttpRequest.post(PublicMoreApiConfig.getKuaiSHouLoginQrCodeUrl())
                    .timeout(100_000)       // 100秒超时
                    .form(null)            // 发送空 multipart 请求
                    .execute();

            if (!response.isOk()) {
                log.error("三方接口调用失败, 状态码: {}, 响应体: {}",
                        response.getStatus(), response.body());
                response.close();
                return R.fail("三方接口调用失败");
            }

            String body = response.body();
            response.close();
            JsonNode root = objectMapper.readTree(body);

            int code = root.path("code").asInt();
            String msg = root.path("msg").asText();

            if (code != 200) {
                log.error("接口返回错误: {} (code={}), 响应: {}", msg, code, body);
                return R.fail("接口返回错误: " + msg + " (code=" + code + ")");
            }
            JsonNode dataNode = root.path("data");
            // 确保 dataNode 是一个对象（非 null 且是 ObjectNode）
            if (dataNode.isObject()) {
                ObjectNode dataObject = (ObjectNode) dataNode;
                if (accountId != null) {
                    dataObject.put("accountId", accountId);
                } else {
                    dataObject.put("accountId", "");
                }
            }
            return R.ok(dataNode);
        } catch (Exception e) {
            log.error("获取快手二维码异常: {}", ExceptionUtil.getMessage(e), e);
            return R.fail("获取快手二维码失败，请稍后重试");
        }

    }

    public R<Object> getLoginQrCode(String accountId) {
        // 1. 构建POST请求（对齐抖音请求风格：createPost+链式配置）
        HttpRequest request = HttpUtil.createPost(PublicMoreApiConfig.getKuaiSHouLoginQrCodeUrl())
                .timeout(100_000)       // 100秒超时（保持原超时时间）
                .form(null);            // 发送空 multipart 请求（保持原业务参数）

        // 2. try-with-resources自动关闭HttpResponse（避免手动close，防止资源泄漏）
        try (HttpResponse response = request.execute()) {
            // 3. HTTP响应状态判断（对齐抖音：!response.isOk()判定请求失败）
            if (!response.isOk()) {
                String body = response.body();
                log.error("快手获取登录二维码-三方接口调用失败,状态码:{},响应体:{}",
                        response.getStatus(), body);
                return R.fail("三方接口调用失败");
            }

            // 4. 解析响应体（保留原业务逻辑，仅优化日志）
            String body = response.body();
            log.info("快手获取登录二维码-三方接口返回:{}", body);
            JsonNode root = objectMapper.readTree(body);

            int code = root.path("code").asInt();
            String msg = root.path("msg").asText();

            if (code != 200) {
                log.error("快手获取登录二维码-接口返回错误:{}(code={}),响应体:{}", msg, code, body);
                return R.fail("接口返回错误: " + msg + " (code=" + code + ")");
            }

            JsonNode dataNode = root.path("data");
            if (dataNode.isObject()) {
                ObjectNode dataObject = (ObjectNode) dataNode;
                dataObject.put("accountId", accountId == null ? "" : accountId);
            }
            return R.ok(dataNode);

        } catch (JsonProcessingException e) {
            // 5. 细分异常类型（新增JSON解析异常，对齐抖音的精细化异常处理）
            log.error("快手获取登录二维码-三方接口返回数据解析失败", e);
            return R.fail("三方接口返回数据解析失败");
        } catch (Exception e) {
            // 6. 全局异常捕获（保留原兜底逻辑，优化日志格式）
            log.error("快手获取登录二维码异常:{}", ExceptionUtil.getMessage(e), e);
            return R.fail("获取快手二维码失败，请稍后重试");
        }
    }


    public R<Object> checkScan1(String accountId, String qrLoginToken, String qrLoginSignature) {
        HttpResponse response=null ;
        try {
             response = HttpRequest.post(PublicMoreApiConfig.getKuaiSHouCheckScanStatusUrl())
                    .timeout(100000)       // 100秒超时
                    .form("qr_login_token", qrLoginToken)          // 自动加入 multipart
                    .form("qr_login_signature", qrLoginSignature)           // 发送空 multipart 请求
                    .execute();
            if (!response.isOk()) {
                log.error("check_scan三方接口调用失败,HTTP 请求失败，状态码: " + response.getStatus());
                return R.fail("三方接口调用失败");
            }
            String body = response.body();
            JsonNode root = objectMapper.readTree(body);

            int code = root.path("code").asInt();
            String msg = root.path("msg").asText();

            if (code != 200) {
                log.error("check_scan接口返回错误: " + msg + " (code=" + code + ")");
                return R.fail("接口返回错误: " + msg + " (code=" + code + ")");
            }

            JsonNode dataNode = root.path("data");
            if (dataNode.path("result").asText().equals("707")) {
                log.error("check_scan 失败," + body);
                return R.fail("登录二维码已过期");
            }
            String cookie = dataNode.path("cookie").asText();

            if (cookie.isEmpty()) {
                log.error("check_scan未获取到 cookie，跳过用户信息查询");
                return R.fail(); // 直接返回原始 data
            }

            String userId = getUserId(cookie);

            RichBrandAccount richBrandAccount = new RichBrandAccount();
            if (StrUtil.isNotBlank(accountId)) {
                richBrandAccount.setId(Long.parseLong(accountId));
            }
            richBrandAccount.setUserId(userId);
            richBrandAccount.setCookie(cookie);
            richBrandAccount.setPlatformType(PublicEnums.PlatformType.KS.getCode());
            richBrandAccount.setPublishStatus(0);
            richBrandAccount.setTaskStatus(0);

            LambdaQueryWrapper<RichBrandAccount> queryWrapper = new LambdaQueryWrapper<>();
            queryWrapper.eq(RichBrandAccount::getUserId, richBrandAccount.getUserId());
            //queryWrapper.ne(RichBrandAccount::getCreatedId, SecurityUtil.getCurrentUserId());
            queryWrapper.eq(RichBrandAccount::getPlatformType, PublicEnums.PlatformType.KS.getCode());
            List<RichBrandAccount> richBrandAccounts = richBrandAccountService.list(queryWrapper);
            long count = richBrandAccounts.stream().filter(item -> !Objects.equals(item.getCreatedId(), SecurityUtil.getCurrentUserId())).count();
            if (count > 0) {
                return R.fail("该账号已存在");
            }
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
                richBrandAccount.setId(StrUtil.isNotBlank(accountId)?Long.parseLong(accountId):richBrandAccounts.getFirst().getId());
            }
            RichBrandAccount richBrandAccount1 = checkLogin(richBrandAccount.getId().toString(), cookie);
            if (richBrandAccount1 == null) {
                log.error("check_scan 成功，登录验证失败");
                return R.ok();
            }
            richBrandAccountService.updateById(richBrandAccount1);
            return R.ok();
        } catch (Exception e) {
            log.error("check_scan检查快手扫码状态异常: {}", ExceptionUtil.getMessage(e), e);
            return R.fail(ExceptionUtil.getMessage(e));
        }
        finally {
            if (response != null)
                response.close();
        }
    }

    public R<Object> checkScan(String accountId, String qrLoginToken, String qrLoginSignature) {
        // 核心改造：try-with-resources 声明请求，JVM自动关闭HttpResponse，杜绝资源泄漏
        try (HttpResponse response = HttpRequest.post(PublicMoreApiConfig.getKuaiSHouCheckScanStatusUrl())
                .timeout(100000)       // 100秒超时（保留原配置）
                .form("qr_login_token", qrLoginToken)
                .form("qr_login_signature", qrLoginSignature)
                .execute()) {

            // HTTP响应状态判断（保留原逻辑）
            if (!response.isOk()) {
                log.error("check_scan三方接口调用失败,HTTP 请求失败，状态码: " + response.getStatus());
                return R.fail("三方接口调用失败");
            }

            // 解析响应体（保留所有原业务解析逻辑）
            String body = response.body();
            JsonNode root = objectMapper.readTree(body);

            int code = root.path("code").asInt();
            String msg = root.path("msg").asText();

            if (code != 200) {
                log.error("check_scan接口返回错误: " + msg + " (code=" + code + ")");
                return R.fail("接口返回错误: " + msg + " (code=" + code + ")");
            }

            JsonNode dataNode = root.path("data");
            // 二维码过期判断（707结果码）
            if (dataNode.path("result").asText().equals("707")) {
                log.error("check_scan 失败," + body);
                return R.fail("登录二维码已过期");
            }

            // 获取Cookie并校验
            String cookie = dataNode.path("cookie").asText();
            if (cookie.isEmpty()) {
                log.error("check_scan未获取到 cookie，跳过用户信息查询");
                return R.fail();
            }

            // 获取用户ID并构建账号实体
            String userId = getUserId(cookie);
            RichBrandAccount richBrandAccount = new RichBrandAccount();
            if (StrUtil.isNotBlank(accountId)) {
                richBrandAccount.setId(Long.parseLong(accountId));
            }
            richBrandAccount.setUserId(userId);
            richBrandAccount.setCookie(cookie);
            richBrandAccount.setPlatformType(PublicEnums.PlatformType.KS.getCode());
            richBrandAccount.setPublishStatus(0);
            richBrandAccount.setTaskStatus(0);

            // 数据库查询校验账号唯一性
            LambdaQueryWrapper<RichBrandAccount> queryWrapper = new LambdaQueryWrapper<>();
            queryWrapper.eq(RichBrandAccount::getUserId, richBrandAccount.getUserId());
            queryWrapper.eq(RichBrandAccount::getPlatformType, PublicEnums.PlatformType.KS.getCode());
            List<RichBrandAccount> richBrandAccounts = richBrandAccountService.list(queryWrapper);

            // 校验当前用户外的账号重复
            long count = richBrandAccounts.stream()
                    .filter(item -> !Objects.equals(item.getCreatedId(), SecurityUtil.getCurrentUserId()))
                    .count();
            if (count > 0) {
                return R.fail("该账号已存在");
            }

            // 账号新增/更新ID赋值逻辑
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
                richBrandAccount.setId(StrUtil.isNotBlank(accountId)
                        ? Long.parseLong(accountId)
                        : richBrandAccounts.getFirst().getId());
            }

            // 登录验证并更新账号信息
            RichBrandAccount richBrandAccount1 = checkLogin(richBrandAccount.getId().toString(), cookie);
            if (richBrandAccount1 == null) {
                log.error("check_scan 成功，登录验证失败");
                return R.ok();
            }
            richBrandAccountService.updateById(richBrandAccount1);
            return R.ok();

        } catch (Exception e) {
            // 全局异常捕获（保留原日志和返回逻辑）
            log.error("check_scan检查快手扫码状态异常: {}", ExceptionUtil.getMessage(e), e);
            return R.fail(ExceptionUtil.getMessage(e));
        }
        // 移除原finally块：try-with-resources 自动完成HttpResponse关闭，无需手动处理
    }

    public RichBrandAccount checkLogin(String accountId, String cookie) throws IOException {
        String body="";
// 核心改造：try-with-resources 声明请求，自动关闭HttpResponse，杜绝资源泄漏
        try (HttpResponse response = HttpRequest.post(PublicMoreApiConfig.getKuaiSHouLoginStatusUrl())
                .timeout(100_000)                     // 保留原100秒超时配置
                .body("")                            // 保留空请求体设置
                .header("Content-Type", "text/plain") // 保留显式Content-Type
                .header("Cookie", cookie)                // 保留Cookie请求头
                .execute()) {

            if (!response.isOk()) {
                log.error("check_login三方接口调用失败,HTTP 请求失败，状态码: " + response.getStatus());
                return null;
            }
            body = response.body(); // 保留响应体获取逻辑

        } catch (Exception e) {
            log.error("check_login获取快手登录状态异常: {}", ExceptionUtil.getMessage(e), e);
            return null;
        }

        JsonNode root = objectMapper.readTree(body);

        int code = root.path("code").asInt();
        String msg = root.path("msg").asText();

        if (code != 200) {
            log.error("check_login接口返回错误: " + msg + " (code=" + code + ")");
            return null;
        }
        RichBrandAccount richBrandAccount = new RichBrandAccount();
        if (StrUtil.isNotBlank(accountId)) {
            richBrandAccount.setId(Long.parseLong(accountId));
        }
        richBrandAccount.setAvatarUrl(root.path("data").path("data").path("userAvatar").asText());
        if (StrUtil.isNotBlank(richBrandAccount.getAvatarUrl())) {
            richBrandAccount.setAvatarImage(BrandUtils.downloadAvatarToBase64(richBrandAccount.getAvatarUrl()));
        }
        richBrandAccount.setUserId(root.path("data").path("data").path("userId").asText());
        richBrandAccount.setUserName(root.path("data").path("data").path("userName").asText());
        richBrandAccount.setCookie(cookie);
        richBrandAccount.setPlatformType(PublicEnums.PlatformType.KS.getCode());
        richBrandAccount.setPublishStatus(1);
        richBrandAccount.setTaskStatus(1);
        return richBrandAccount;
    }

    private String getUserId(String cookie) {
        // 按分号分割每个键值对
        String[] pairs = cookie.split(";");
        for (String pair : pairs) {
            // 去除前后空格
            pair = pair.trim();
            if (pair.startsWith("userId=")) {
                return pair.substring("userId=".length());
            }
        }
        return "";
    }

    public Boolean checkLoginState(Map<String, Object> params) {
        log.info("check_login 检查快手登录状态开始");
        String accountId = params.getOrDefault("id", "").toString();
        String cookie = params.getOrDefault("cookie", "").toString();
        if (StrUtil.isBlank(cookie))
            return false;
//         String platformType = params.get("platformType").toString();
//         if (!platformType.equals(PublicEnums.PlatformType.KS.getCode())){
//             return null;
//         }
        try {
            RichBrandAccount richBrandAccount = checkLogin(accountId, cookie);
            if (richBrandAccount == null) {
                log.error("check_login 登录验证失败");
                return false;
            }
            log.info("check_login 登录验证成功");
            return true;
        } catch (IOException e) {
            log.error("checkLoginState 检查快手登录状态异常: {}", ExceptionUtil.getMessage(e), e);
            return false;

        }

    }

    public PublicEnums.PlatformType getPlatformType() {
        return PublicEnums.PlatformType.KS;
    }

    public List<HashMap<String, Object>> publicImagesOld(Map<String, Object> params) throws RuntimeException {
        log.info("快手 图片发布:{}", JSONUtil.toJsonStr(params));
        String publishTime = params.getOrDefault("publishTime", "").toString();
        if (!StrUtil.isBlank(publishTime)) {
            if (!publishTime.equals("0")) {
                publishTime = BrandUtils.toTimestamp(publishTime);
            }
        } else {
            publishTime = "0";
        }

        List<String> images = new ArrayList<>();
        images = (List<String>) params.getOrDefault("images", new ArrayList<>());
        String title = params.getOrDefault("title", "").toString();
        String des = params.getOrDefault("content", "").toString();
        Long bussId = (Long) params.getOrDefault("bussId", "0");
        Long createdId = (Long) params.getOrDefault("createdId", 0);
        // 查询所有可用的账号
        LambdaQueryWrapper<RichBrandAccount> queryWrapper = new LambdaQueryWrapper<RichBrandAccount>();
        queryWrapper.eq(RichBrandAccount::getPublishStatus, Integer.parseInt(PublicEnums.PublishStatus.Yes.getCode()));
        queryWrapper.eq(RichBrandAccount::getPlatformType, PublicEnums.PlatformType.KS.getCode());
        queryWrapper.eq(RichBrandAccount::getCreatedId, createdId);
        queryWrapper.last("LIMIT 500");

        List<RichBrandAccount> richBrandAccounts = richBrandAccountService.list(queryWrapper);
        log.info("快手 视频发布，此次账号个数：{}", richBrandAccounts.size());
        List<HashMap<String, Object>> resList = new ArrayList<>();
        title = title + des;
        Integer publishTimeInt = Integer.parseInt(publishTime);
        List<RichBrandContentPublicDetails> publicDetailsList = new ArrayList<>();
        for (RichBrandAccount richBrandAccount : richBrandAccounts) {
            String cookie = "kuaishou.web.cp.api_ph=" + richBrandAccount.getCookie();
            RichBrandContentPublicDetails publicDetails = new RichBrandContentPublicDetails();
            publicDetails.setAccountId(richBrandAccount.getId());
            publicDetails.setPlatformType(richBrandAccount.getPlatformType());
            publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNED.getCode()));
            publicDetails.setBussId(bussId);
            publicDetails.setContent(title);
            publicDetails.setTitle(title);
            publicDetails.setCreatedId(createdId);

            HttpRequest request = HttpUtil.createPost(PublicMoreApiConfig.getKuaiSHouCreateNoteUrl())
                    .header("Cookie", cookie)
                    .form("caption", title)
                    .form("publish_time", publishTimeInt)
                    .form("visibility_type", "0");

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
                    log.error("publicImages ks图片上传异常IOException :accountId:{}, {}", richBrandAccount.getUserId(), ExceptionUtil.getMessage(e), e);
                    // throw new RuntimeException(e);
                    break;
                } catch (Exception e) {
                    imageupload = false;
                    log.error("publicImages ks图片上传异常:accountId:{}, {}", richBrandAccount.getUserId(), ExceptionUtil.getMessage(e), e);
                    // throw new RuntimeException(e);
                    break;
                }
            }
            if (!imageupload) {

                publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNERR.getCode()));
                //publicDetails.setSubmitRes();
                publicDetails.setRemark("图片上传失败");
                publicDetailsList.add(publicDetails);
                continue;
            }


            HttpResponse response = null;
            try {
                response = request.execute();
            } catch (Exception e) {
                log.error("publicImages ks三方接口调用失败,accountId:{}, {}", richBrandAccount.getUserId(), ExceptionUtil.getMessage(e), e);
                response.close();
                publicDetails.setRemark("三方接口调用异常");
                publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNERR.getCode()));
                publicDetailsList.add(publicDetails);
                continue;
            }
            if (!response.isOk()) {
                String body = response.body();
                response.close();
                log.error("publicImages ks三方接口调用失败,HTTP 请求失败，accountId:{},状态码:{},body:{} "
                        , richBrandAccount.getUserId(), response.getStatus(), body);

                if (body.contains("获取上传token失败")) {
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
                log.info("ks publicImages accountId:{},三方接口返回:{}: ", richBrandAccount.getUserId(), body);
                root = objectMapper.readTree(body);
            } catch (JsonProcessingException e) {
                log.error("ks publicImages accountId:{},三方接口调数据解析失败", richBrandAccount.getUserId());
                publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNERR.getCode()));
                publicDetails.setRemark("三方接口调数据解析失败");
                publicDetails.setSubmitRes(body);
                publicDetailsList.add(publicDetails);
                continue;
            }
            int code = root.path("code").asInt();
            String msg = root.path("msg").asText();
            if (code != 200) {
                log.error("publicImages countId:{}  ks接口返回错误:{}", richBrandAccount.getUserId(), msg + " (code=" + code + ")");

                publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNERR.getCode()));
                publicDetails.setRemark("ks接口返回错误");
                publicDetails.setSubmitRes(body);
                publicDetailsList.add(publicDetails);
                continue;
            }
            String message = root.path("data").path("message").asText();
            String resultCode = root.path("data").path("result").asText();

            publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNED.getCode()));
            //publicDetails.setStatus(resultCode.equals("0")?2:3);
            publicDetails.setRemark(message);
            publicDetails.setSubmitRes(body);
            publicDetailsList.add(publicDetails);
        }
        if (publicDetailsList.size() > 0) {
            richBrandContentPublicDetailsService.saveBatch(publicDetailsList);
        }
        return resList;
    }

    public List<HashMap<String, Object>> publicImages(Map<String, Object> params) throws RuntimeException {
        log.info("快手 图片发布:{}", JSONUtil.toJsonStr(params));
        String publishTime = params.getOrDefault("publishTime", "").toString();
        List<String> images = new ArrayList<>();
        images = (List<String>) params.getOrDefault("images", new ArrayList<>());
        String title = params.getOrDefault("title", "").toString();
        String des = params.getOrDefault("content", "").toString();
        Long bussId = (Long) params.getOrDefault("bussId", "0");
        Long createdId = (Long) params.getOrDefault("createdId", 0L);
        // 查询所有可用的账号
//        LambdaQueryWrapper<RichBrandAccount> queryWrapper = new LambdaQueryWrapper<RichBrandAccount>();
//        queryWrapper.eq(RichBrandAccount::getPublishStatus, Integer.parseInt(PublicEnums.PublishStatus.Yes.getCode()));
//        queryWrapper.eq(RichBrandAccount::getPlatformType, PublicEnums.PlatformType.KS.getCode());
//        queryWrapper.eq(RichBrandAccount::getCreatedId, createdId);
//        queryWrapper.last("LIMIT 500");
//
//        List<RichBrandAccount> richBrandAccounts = richBrandAccountService.list(queryWrapper);

        List<RichBrandAccount> richBrandAccounts = richBrandAccountService.getAccountByPublicDescBussId(bussId,PublicEnums.PlatformType.KS.getCode());
        log.info("快手 图片发布，此次账号个数：{}", richBrandAccounts.size());
        List<HashMap<String, Object>> resList = new ArrayList<>();


        List<RichBrandContentPublicDetails> publicDetailsList = new ArrayList<>();
        for (RichBrandAccount richBrandAccount : richBrandAccounts) {
            log.info("快手 图片,开始对UserId:{} 发布", richBrandAccount.getUserId());
            HashMap<String, Object> publicParam = new HashMap<>();
            publicParam.put("title", title);
            publicParam.put("content", des);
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
            updateWrapper.eq(RichBrandContentPublicDetails::getPlatformType, PublicEnums.PlatformType.KS.getCode());
            updateWrapper.set(RichBrandContentPublicDetails::getStatus, Integer.parseInt(PublicEnums.PublishRunStatus.RUNING.getCode()));
            richBrandContentPublicDetailsService.update(updateWrapper);

            RichBrandContentPublicDetails publicDetails = publicImagesOneAccount(publicParam);
            updateWrapper.clear();
            updateWrapper.eq(RichBrandContentPublicDetails::getBussId, bussId);
            updateWrapper.eq(RichBrandContentPublicDetails::getAccountId, publicDetails.getAccountId());
            updateWrapper.eq(RichBrandContentPublicDetails::getPlatformType, PublicEnums.PlatformType.KS.getCode());
            richBrandContentPublicDetailsService.update(publicDetails, updateWrapper);
            publicDetailsList.add(publicDetails);
        }
//        if (!publicDetailsList.isEmpty()) {
//            richBrandContentPublicDetailsService.saveBatch(publicDetailsList);
//        }
        return resList;
    }

    public RichBrandContentPublicDetails publicImagesOneAccount(Map<String, Object> params) throws RuntimeException {
        log.info("快手 图片发布:{}", JSONUtil.toJsonStr(params));
        String publishTime = params.getOrDefault("publishTime", "").toString();
        if (!StrUtil.isBlank(publishTime)) {
            if (!publishTime.equals("0")) {
                publishTime = BrandUtils.toTimestamp(publishTime);
            }
        } else {
            publishTime = "0";
        }
        RichBrandAccount richBrandAccount = (RichBrandAccount) params.get("richBrandAccount");
        List<String> images = new ArrayList<>();
        images = (List<String>) params.getOrDefault("images", new ArrayList<>());
        String title = params.getOrDefault("title", "").toString();
        String des = params.getOrDefault("content", "").toString();
        Long bussId = (Long) params.getOrDefault("bussId", "0");
        Long createdId = (Long) params.getOrDefault("createdId", 0);
        // 查询所有可用的账号
        log.info("快手 图片发布,开始对UserId:{} 发布", richBrandAccount.getUserId());

        title = title + des;
        Integer publishTimeInt = Integer.parseInt(publishTime);
        List<RichBrandContentPublicDetails> publicDetailsList = new ArrayList<>();

        String cookie = "kuaishou.web.cp.api_ph=" + richBrandAccount.getCookie();
        RichBrandContentPublicDetails publicDetails = new RichBrandContentPublicDetails();
        publicDetails.setAccountId(richBrandAccount.getId());
        publicDetails.setPlatformType(richBrandAccount.getPlatformType());
        publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNED.getCode()));
        publicDetails.setBussId(bussId);
        publicDetails.setContent(title);
        publicDetails.setTitle(title);
        publicDetails.setCreatedId(createdId);
        publicDetails.setCreatedTime(new Date());
        publicDetails.setSendPath(JSONUtil.toJsonStr(images));

        HttpRequest request = HttpUtil.createPost(PublicMoreApiConfig.getKuaiSHouCreateNoteUrl())
                .header("Cookie", cookie)
                .form("caption", title)
                .form("publish_time", publishTimeInt)
                .form("visibility_type", "0");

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
                log.error("publicImages ks图片上传异常IOException :accountId:{}, {}", richBrandAccount.getUserId(), ExceptionUtil.getMessage(e), e);
                break;
            } catch (Exception e) {
                imageupload = false;
                log.error("publicImages ks图片上传异常:accountId:{}, {}", richBrandAccount.getUserId(), ExceptionUtil.getMessage(e), e);
                break;
            }
        }
        if (!imageupload) {

            publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNERR.getCode()));
            //publicDetails.setSubmitRes();
            publicDetails.setRemark("图片上传失败");
            publicDetailsList.add(publicDetails);
            return publicDetails;
        }

        String body = "";
        try (HttpResponse response = request.execute()) {
            body = response.body();

            // 关键优化：将响应状态判断移至try块内（原代码在外部存在空指针风险）
            if (!response.isOk()) {
                log.error("publicImages ks三方接口调用失败,HTTP 请求失败，accountId:{},状态码:{},body:{} "
                        , richBrandAccount.getUserId(), response.getStatus(), body);

                if (body.contains("获取上传token失败")) {
                    taskQueueManager.submitTask(richBrandAccount.getId().toString(), "", TaskType.TaskTypeEnum.LoginStateTask.getCode(), richBrandAccount.getId());
                    publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNERR_Login_Invalid.getCode()));
                    publicDetails.setRemark("登录失效");
                } else {
                    publicDetails.setRemark("三方接口调用失败");
                    publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNERR.getCode()));
                }
                publicDetails.setSubmitRes(body);
                publicDetailsList.add(publicDetails);
                return publicDetails;
            }

        } catch (Exception e) {
            log.error("publicImages ks三方接口调用失败,accountId:{}, {}", richBrandAccount.getUserId(), ExceptionUtil.getMessage(e), e);
            publicDetails.setRemark("三方接口调用异常");
            publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNERR.getCode()));
            publicDetailsList.add(publicDetails);
            return publicDetails;
        }


        JsonNode root = null;
        try {
            log.info("ks publicImages accountId:{},三方接口返回:{}: ", richBrandAccount.getUserId(), body);
            root = objectMapper.readTree(body);
        } catch (JsonProcessingException e) {
            log.error("ks publicImages accountId:{},三方接口调数据解析失败", richBrandAccount.getUserId());
            publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNERR.getCode()));
            publicDetails.setRemark("三方接口调数据解析失败");
            publicDetails.setSubmitRes(body);
            publicDetailsList.add(publicDetails);
            return publicDetails;
        }
        int code = root.path("code").asInt();
        String msg = root.path("msg").asText();
        if (code != 200) {
            log.error("publicImages countId:{}  ks接口返回错误:{}", richBrandAccount.getUserId(), msg + " (code=" + code + ")");

            publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNERR.getCode()));
            publicDetails.setRemark("ks接口返回错误");
            publicDetails.setSubmitRes(body);
            publicDetailsList.add(publicDetails);
            return publicDetails;
        }
        String message = root.path("data").path("message").asText();
        String resultCode = root.path("data").path("result").asText();

        publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNED.getCode()));
        //publicDetails.setStatus(resultCode.equals("0")?2:3);
        publicDetails.setRemark(message);
        publicDetails.setSubmitRes(body);
        KuaiShouPublishSupport.applyPublishIdentity(publicDetails, body);
        completePublishDetail(publicDetails);
        markNoContentId(publicDetails, message);
        publicDetailsList.add(publicDetails);

        return publicDetails;
    }

    public List<HashMap<String, Object>> publicVideoOld(Map<String, Object> params) throws RuntimeException {
        log.info("快手 视频发布:{}", JSONUtil.toJsonStr(params));
        String publishTime = params.getOrDefault("publishTime", "").toString();
        if (!StrUtil.isBlank(publishTime)) {
            if (!publishTime.equals("0")) {
                publishTime = BrandUtils.toTimestamp(publishTime);
            }
        } else {
            publishTime = "0";
        }

        String videoUrl = params.getOrDefault("videoUrl", "").toString();
        // File video= (File) params.getOrDefault("video",null  ) ;
        String title = params.getOrDefault("title", "").toString();
        String des = params.getOrDefault("content", "").toString();
        Long bussId = (Long) params.getOrDefault("bussId", "0");
        Long createdId = (Long) params.getOrDefault("createdId", 0l);
        // 查询所有可用的账号
        LambdaQueryWrapper<RichBrandAccount> queryWrapper = new LambdaQueryWrapper<RichBrandAccount>();
        queryWrapper.eq(RichBrandAccount::getPublishStatus, Integer.parseInt(PublicEnums.PublishStatus.Yes.getCode()));
        queryWrapper.eq(RichBrandAccount::getPlatformType, PublicEnums.PlatformType.KS.getCode());
        queryWrapper.eq(RichBrandAccount::getCreatedId, createdId);
        queryWrapper.last("LIMIT 500");

        List<RichBrandAccount> richBrandAccounts = richBrandAccountService.list(queryWrapper);
        log.info("快手 视频发布，此次账号个数：{}", richBrandAccounts.size());
        List<HashMap<String, Object>> resList = new ArrayList<>();
        title = title + des;
        Integer publishTimeInt = Integer.parseInt(publishTime);
        List<RichBrandContentPublicDetails> publicDetailsList = new ArrayList<>();
        for (RichBrandAccount richBrandAccount : richBrandAccounts) {
            RichBrandContentPublicDetails publicDetails = new RichBrandContentPublicDetails();
            publicDetails.setAccountId(richBrandAccount.getId());
            publicDetails.setPlatformType(richBrandAccount.getPlatformType());
            publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNED.getCode()));
            publicDetails.setBussId(bussId);
            publicDetails.setContent(title);
            publicDetails.setTitle(title);
            publicDetails.setCreatedId(createdId);

            // String cookie ="kuaishou.web.cp.api_ph="+ richBrandAccount.getCookie();
            String cookie = richBrandAccount.getCookie();
            HttpRequest request = HttpUtil.createPost(PublicMoreApiConfig.getKuaiSHouCreateVodUrl())
                    .header("Cookie", cookie)
                    .form("caption", title)
                    .form("publish_time", publishTimeInt)
                    .form("video", videoUrl);
            //.form("visibility_type", "0");
            HttpResponse response = null;
            try {
                response = request.execute();
            } catch (Exception e) {
                response.close();
                log.error("publicVideo ks三方接口调用失败,accountId:{}, {}", richBrandAccount.getUserId(), ExceptionUtil.getMessage(e), e);
                publicDetails.setRemark("三方接口调用异常");
                publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNERR.getCode()));
                publicDetailsList.add(publicDetails);
                continue;
            }


            if (!response.isOk()) {
                String body = response.body();
                response.close();
                log.error("publicVideo ks三方接口调用失败,HTTP 请求失败，accountId:{},状态码:{},body:{} "
                        , richBrandAccount.getUserId(), response.getStatus(), body);
                if (body.contains("获取上传token失败")) {
                    taskQueueManager.submitTask(richBrandAccount.getId().toString(), "", TaskType.TaskTypeEnum.LoginStateTask.getCode(), richBrandAccount.getId());
                }
                HashMap<String, Object> result = new HashMap<>();
                result.put("state", "1");
                result.put("code", response.getStatus());
                result.put("msg", "publicVideo 三方接口调用失败");
                result.put("account", richBrandAccount.getUserId());
                resList.add(result);

                publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNERR.getCode()));
                publicDetails.setRemark("三方接口调用失败");
                publicDetails.setSubmitRes(body);
                publicDetailsList.add(publicDetails);
                continue;
            }

            String body = response.body();
            response.close();
            //String body = responseBody;
            JsonNode root = null;
            try {
                log.info("ks publicVideo accountId:{},三方接口返回:{}: ", richBrandAccount.getUserId(), body);
                root = objectMapper.readTree(body);
            } catch (JsonProcessingException e) {
                log.error("ks publicVideo accountId:{},三方接口调数据解析失败", richBrandAccount.getUserId());
                HashMap<String, Object> result = new HashMap<>();
                result.put("state", "1");
                //  result.put("code",  response.getStatus());
                result.put("msg", "publicVideo 三方接口调数据解析失败");
                result.put("account", richBrandAccount.getUserId());
                resList.add(result);

                publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNERR.getCode()));
                publicDetails.setRemark("三方接口调数据解析失败");
                publicDetails.setSubmitRes(body);
                publicDetailsList.add(publicDetails);
                continue;
            }
            int code = root.path("code").asInt();
            String msg = root.path("msg").asText();
            if (code != 200) {
                log.error("publicImages countId:{}  ks接口返回错误:{}", richBrandAccount.getUserId(), msg + " (code=" + code + ")");
                HashMap<String, Object> result = new HashMap<>();
                result.put("state", "1");
                result.put("code", response.getStatus());
                result.put("msg", msg);
                result.put("account", richBrandAccount.getUserId());
                resList.add(result);

                publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNERR.getCode()));
                publicDetails.setRemark("ks接口返回错误");
                publicDetails.setSubmitRes(body);
                publicDetailsList.add(publicDetails);
                continue;
            }
            String message = root.path("data").path("message").asText();
            String resultCode = root.path("data").path("result").asText();
            HashMap<String, Object> result = new HashMap<>();
            result.put("state", "0");
            result.put("code", resultCode);
            result.put("msg", message);
            result.put("account", richBrandAccount.getUserId());
            resList.add(result);

            publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNED.getCode()));
            publicDetails.setRemark(result.get("msg").toString());
            publicDetails.setSubmitRes(body);
            publicDetailsList.add(publicDetails);
        }
        if (!publicDetailsList.isEmpty()) {
            richBrandContentPublicDetailsService.saveBatch(publicDetailsList);
        }
        return resList;
    }

    public List<HashMap<String, Object>> publicVideo(Map<String,Object> params) throws RuntimeException {
        log.info("kS Video发布:{}", JSONUtil.toJsonStr(params));

        String publishSource = params.getOrDefault("publishSource", "").toString();
        if (!StrUtil.isBlank(publishSource) && publishSource.equals(PublicEnums.PublishSource.GEO.getCode())) {
            publicVideoGEO(params);
        }else {
            publicVideoNormal(params);
        }
        return null;
    }

    public List<RichBrandContentPublicDetails> publicVideoNormal(Map<String, Object> params) throws RuntimeException {
        log.info("快手 视频发布:{}", JSONUtil.toJsonStr(params));
        String publishTime = params.getOrDefault("publishTime", "").toString();
        String videoUrl = params.getOrDefault("videoUrl", "").toString();
        String title = params.getOrDefault("title", "").toString();
        String des = params.getOrDefault("content", "").toString();
        Long bussId = (Long) params.getOrDefault("bussId", "0");
        Long createdId = (Long) params.getOrDefault("createdId", 0l);
        // 查询所有可用的账号
//        LambdaQueryWrapper<RichBrandAccount> queryWrapper = new LambdaQueryWrapper<RichBrandAccount>();
//        queryWrapper.eq(RichBrandAccount::getPublishStatus, Integer.parseInt(PublicEnums.PublishStatus.Yes.getCode()));
//        queryWrapper.eq(RichBrandAccount::getPlatformType, PublicEnums.PlatformType.KS.getCode());
//        queryWrapper.eq(RichBrandAccount::getCreatedId, createdId);
//        queryWrapper.last("LIMIT 500");
//
//        List<RichBrandAccount> richBrandAccounts = richBrandAccountService.list(queryWrapper);
        List<RichBrandAccount> richBrandAccounts = richBrandAccountService.getAccountByPublicDescBussId(bussId,PublicEnums.PlatformType.KS.getCode());
        log.info("快手 视频发布，此次账号个数：{}", richBrandAccounts.size());
        List<RichBrandContentPublicDetails> publicDetailsList = new ArrayList<>();
        for (RichBrandAccount richBrandAccount : richBrandAccounts) {
            log.info("快手 Video,开始对UserId:{} 发布", richBrandAccount.getUserId());
            HashMap<String, Object> publicParam = new HashMap<>();
            publicParam.put("title", title);
            publicParam.put("content", des);
            publicParam.put("videoUrl", videoUrl);
            publicParam.put("publishTime", publishTime);
            publicParam.put("richBrandAccount", richBrandAccount);
            publicParam.put("publishSource", params.getOrDefault("publishSource",""));
            publicParam.put("geoTaskId", params.getOrDefault("geoTaskId",""));
            publicParam.put("bussId", bussId);
            publicParam.put("publishType", params.getOrDefault("publishType",""));
            publicParam.put("createdId", createdId);

            LambdaUpdateWrapper<RichBrandContentPublicDetails> updateWrapper = new LambdaUpdateWrapper<>();
            updateWrapper.eq(RichBrandContentPublicDetails::getBussId, bussId);
            updateWrapper.eq(RichBrandContentPublicDetails::getAccountId, richBrandAccount.getId());
            updateWrapper.eq(RichBrandContentPublicDetails::getPlatformType, PublicEnums.PlatformType.KS.getCode());
            updateWrapper.set(RichBrandContentPublicDetails::getStatus, Integer.parseInt(PublicEnums.PublishRunStatus.RUNING.getCode()));
            richBrandContentPublicDetailsService.update(updateWrapper);

            RichBrandContentPublicDetails richBrandContentPublicDetails = publicOneVideoOneAccount(publicParam);
            updateWrapper.clear();
            updateWrapper.eq(RichBrandContentPublicDetails::getBussId, bussId);
            updateWrapper.eq(RichBrandContentPublicDetails::getAccountId, richBrandContentPublicDetails.getAccountId());
            updateWrapper.eq(RichBrandContentPublicDetails::getPlatformType, PublicEnums.PlatformType.KS.getCode());
            richBrandContentPublicDetailsService.update(richBrandContentPublicDetails, updateWrapper);

            publicDetailsList.add(richBrandContentPublicDetails);
        }
//        if (!publicDetailsList.isEmpty()) {
//            richBrandContentPublicDetailsService.saveBatch(publicDetailsList);
//        }
        return publicDetailsList;
    }

    public List<RichBrandContentPublicDetails> publicVideoGEO(Map<String, Object> params) throws RuntimeException {
        log.info("快手 publicVideoGEO 视频发布:{}", JSONUtil.toJsonStr(params));
        String publishTime = params.getOrDefault("publishTime", "").toString();
        Long bussId = (Long) params.getOrDefault("bussId", 0L);
        Long createdId = (Long) params.getOrDefault("createdId", 0L);
        List<HashMap<String, Object>> videoAndTitleList= (List<HashMap<String, Object>>)params.getOrDefault("videoAndTitleList",new ArrayList<>());
        // 查询所有可用的账号
//        LambdaQueryWrapper<RichBrandAccount> queryWrapper = new LambdaQueryWrapper<RichBrandAccount>();
//        queryWrapper.eq(RichBrandAccount::getPublishStatus, Integer.parseInt(PublicEnums.PublishStatus.Yes.getCode()));
//        queryWrapper.eq(RichBrandAccount::getPlatformType, PublicEnums.PlatformType.KS.getCode());
//        queryWrapper.eq(RichBrandAccount::getCreatedId, createdId);
//        queryWrapper.last("LIMIT 500");
//
//        List<RichBrandAccount> richBrandAccounts = richBrandAccountService.list(queryWrapper);
        List<RichBrandAccount> richBrandAccounts = richBrandAccountService.getAccountByPublicDescBussId(bussId,PublicEnums.PlatformType.KS.getCode());
        int loopCount= Math.min(richBrandAccounts.size(),videoAndTitleList.size());
        log.info("快手 视频发布，此次账号个数：{},需要发布视频数：{}，实际发布数：{}",richBrandAccounts.size(),videoAndTitleList.size(),loopCount);

        List<RichBrandContentPublicDetails> publicDetailsList = new ArrayList<>();

        for (int i = 0; i < loopCount; i++) {
            RichBrandAccount richBrandAccount =richBrandAccounts.get(i);
            HashMap<String, Object> videoAndTitle=videoAndTitleList.get(i);
            String title= videoAndTitle.getOrDefault("title","").toString();
            String content= videoAndTitle.getOrDefault("content","").toString();
           // File cover= (File) videoAndTitle.getOrDefault("cover",null  ) ;
            String videoUrl=  videoAndTitle.getOrDefault("videoUrl","").toString() ;
            log.info("快手VideoGEO,开始对UserId:{} 发布,videoUrl:{} ", richBrandAccount.getUserId(),videoUrl);

            HashMap<String, Object> publicParam = new HashMap<>();
            publicParam.put("title", title);
            publicParam.put("content", content);
           // publicParam.put("cover", cover);
            publicParam.put("videoUrl", videoUrl);
            publicParam.put("publishTime", publishTime);
            publicParam.put("richBrandAccount", richBrandAccount);
            publicParam.put("publishSource", params.getOrDefault("publishSource",""));
            publicParam.put("geoTaskId", params.getOrDefault("geoTaskId",""));
            publicParam.put("bussId", bussId);
            publicParam.put("createdId", createdId);

            LambdaUpdateWrapper<RichBrandContentPublicDetails> updateWrapper = new LambdaUpdateWrapper<>();
            updateWrapper.eq(RichBrandContentPublicDetails::getBussId, bussId);
            updateWrapper.eq(RichBrandContentPublicDetails::getAccountId, richBrandAccount.getId());
            updateWrapper.eq(RichBrandContentPublicDetails::getPlatformType, PublicEnums.PlatformType.KS.getCode());
            updateWrapper.set(RichBrandContentPublicDetails::getStatus, Integer.parseInt(PublicEnums.PublishRunStatus.RUNING.getCode()));
            richBrandContentPublicDetailsService.update(updateWrapper);

            RichBrandContentPublicDetails richBrandContentPublicDetails = publicOneVideoOneAccount(publicParam);
            updateWrapper.clear();
            updateWrapper.eq(RichBrandContentPublicDetails::getBussId, bussId);
            updateWrapper.eq(RichBrandContentPublicDetails::getAccountId, richBrandContentPublicDetails.getAccountId());
            updateWrapper.eq(RichBrandContentPublicDetails::getPlatformType, PublicEnums.PlatformType.KS.getCode());
            richBrandContentPublicDetailsService.update(richBrandContentPublicDetails, updateWrapper);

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
    public RichBrandContentPublicDetails publicOneVideoOneAccount(Map<String, Object> params) throws RuntimeException {
        log.info("快手 publicOneVideoOneAccount 视频发布:{}", JSONUtil.toJsonStr(params));
        String title = params.getOrDefault("title", "").toString();
        String content = params.getOrDefault("content", "").toString();
        String videoUrl = params.getOrDefault("videoUrl", "").toString();
        Long bussId = (Long) params.getOrDefault("bussId", "0");
        RichBrandAccount richBrandAccount = (RichBrandAccount) params.get("richBrandAccount");
        Long createdId = Long.parseLong(params.getOrDefault("createdId", "0").toString());
        String publishTime = params.getOrDefault("publishTime", "").toString();
        if (!StrUtil.isBlank(publishTime)) {
            if (!publishTime.equals("0")) {
                publishTime = BrandUtils.toTimestamp(publishTime);
            }
        } else {
            publishTime = "0";
        }

        title = title + content;
        Integer publishTimeInt = Integer.parseInt(publishTime);

        RichBrandContentPublicDetails publicDetails = new RichBrandContentPublicDetails();
        publicDetails.setAccountId(richBrandAccount.getId());
        publicDetails.setPlatformType(richBrandAccount.getPlatformType());
        publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNED.getCode()));
        publicDetails.setBussId(bussId);
        publicDetails.setContent(title);
        publicDetails.setTitle(title);
        publicDetails.setCreatedId(createdId);
        publicDetails.setSendPath(videoUrl);
        publicDetails.setCreatedTime(new Date());
        // String cookie ="kuaishou.web.cp.api_ph="+ richBrandAccount.getCookie();
        String cookie = richBrandAccount.getCookie();
        HttpRequest request = HttpUtil.createPost(PublicMoreApiConfig.getKuaiSHouCreateVodUrl())
                .header("Cookie", cookie)
                .form("caption", title)
                .form("publish_time", publishTimeInt)
                .form("video", videoUrl);
        //.form("visibility_type", "0");
        String body="";
        // 核心改造：try-with-resources 声明，JVM自动关闭HttpResponse，杜绝资源泄漏
        try (HttpResponse response = request.execute()) {
            body = response.body();

            // 关键优化：响应状态判断移至try块内，修复原代码空指针风险
            if (!response.isOk()) {
                log.error("publicVideo ks三方接口调用失败,HTTP 请求失败，accountId:{},状态码:{},body:{} "
                        , richBrandAccount.getUserId(), response.getStatus(), body);
                if (body.contains("获取上传token失败")) {
                    taskQueueManager.submitTask(richBrandAccount.getId().toString(), "",
                            TaskType.TaskTypeEnum.LoginStateTask.getCode(), richBrandAccount.getId());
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
            // 保留原有异常捕获和业务处理逻辑
            log.error("publicVideo ks三方接口调用失败,accountId:{}, {}", richBrandAccount.getUserId(), ExceptionUtil.getMessage(e), e);
            publicDetails.setRemark("三方接口调用异常");
            publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNERR.getCode()));
            return publicDetails;
        }
        JsonNode root = null;
        try {
            log.info("ks publicVideo accountId:{},三方接口返回:{}: ", richBrandAccount.getUserId(), body);
            root = objectMapper.readTree(body);
        } catch (JsonProcessingException e) {
            log.error("ks publicVideo accountId:{},三方接口调数据解析失败", richBrandAccount.getUserId());

            publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNERR.getCode()));
            publicDetails.setRemark("三方接口调数据解析失败");
            publicDetails.setSubmitRes(body);
            return publicDetails;
        }
        int code = root.path("code").asInt();
        String msg = root.path("msg").asText();
        if (code != 200) {
            log.error("publicImages countId:{}  ks接口返回错误:{}", richBrandAccount.getUserId(), msg + " (code=" + code + ")");

            publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNERR.getCode()));
            publicDetails.setRemark("ks接口返回错误");
            publicDetails.setSubmitRes(body);
            return publicDetails;
        }
        String message = root.path("data").path("message").asText();
        String resultCode = root.path("data").path("result").asText();

        publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.RUNED.getCode()));
        publicDetails.setRemark(message);
        publicDetails.setSubmitRes(body);
        KuaiShouPublishSupport.applyPublishIdentity(publicDetails, body);
        completePublishDetail(publicDetails);
        markNoContentId(publicDetails, message);
        return publicDetails;
    }

    /**
     * 获取快手账号主页作品列表。
     *
     * @param params 查询参数，包含 user_id、cookie 等字段
     * @return 统一后的作品列表
     */
    @Override
    public List<HashMap<String, Object>> getUserPost(HashMap<String, Object> params) {
        String userId = params.getOrDefault("user_id", params.getOrDefault("userId", "")).toString();
        String cookie = params.getOrDefault("cookie", "").toString();
        Object brandAccountId = params.getOrDefault("brandAccountId", "");
        if (StrUtil.isBlank(userId)) return new ArrayList<>();

        HashMap<String, Object> reqbody = new HashMap<>();
        reqbody.put("user_id", userId);
        reqbody.put("pcursor", params.getOrDefault("pcursor", ""));
        reqbody.put("proxy", params.getOrDefault("proxy", null));

        try (HttpResponse response = HttpUtil.createPost(PublicMoreApiConfig.getKuaiShouUserPostV3Url())
                .timeout(100_000)
                .header("Cookie", cookie)
                .header("Content-Type", "application/json;charset=utf-8")
                .body(JSONUtil.toJsonStr(reqbody))
                .execute()) {
            String body = response.body();
            if (!response.isOk()) {
                log.error("快手用户作品列表接口失败,userId:{},状态码:{},body:{}", userId, response.getStatus(), body);
                submitLoginStateTaskIfInvalid(body, brandAccountId);
                return new ArrayList<>();
            }
            return KuaiShouPublishSupport.parseAwemeDetails(body);
        } catch (Exception e) {
            log.error("快手用户作品列表查询异常,userId:{},{}", userId, ExceptionUtil.getMessage(e), e);
            return new ArrayList<>();
        }
    }

    /**
     * 批量获取快手作品详情。
     *
     * @param params 查询参数，包含 ids 字段
     * @return 统一后的作品详情列表
     */
    @Override
    public List<HashMap<String, Object>> getAwemeDetails(HashMap<String, Object> params) {
        List<String> ids = getStringList(params.get("ids"));
        if (ids.isEmpty()) return new ArrayList<>();

        HashMap<String, Object> reqbody = new HashMap<>();
        reqbody.put("photo_id", ids);
        reqbody.put("proxy", params.getOrDefault("proxy", null));

        try (HttpResponse response = HttpUtil.createPost(PublicMoreApiConfig.getKuaiShouAwemeDetailAppUrl())
                .timeout(100_000)
                .header("Content-Type", "application/json;charset=utf-8")
                .body(JSONUtil.toJsonStr(reqbody))
                .execute()) {
            String body = response.body();
            if (!response.isOk()) {
                log.error("快手作品详情接口失败,ids:{},状态码:{},body:{}", ids, response.getStatus(), body);
                return new ArrayList<>();
            }
            return KuaiShouPublishSupport.parseAwemeDetails(body);
        } catch (Exception e) {
            log.error("快手作品详情查询异常,ids:{},{}", ids, ExceptionUtil.getMessage(e), e);
            return new ArrayList<>();
        }
    }

    /**
     * 获取快手账号详情。
     *
     * @param userId 快手用户ID
     * @param cookie 登录 Cookie
     * @return 账号详情
     */
    @Override
    public RichBrandAccount getUserDetail(String userId, String cookie) {
        if (StrUtil.isBlank(userId)) return null;
        String cookieValue = cookie == null ? "" : cookie;
        HashMap<String, Object> reqbody = new HashMap<>();
        reqbody.put("user_id", userId);

        try (HttpResponse response = HttpUtil.createPost(PublicMoreApiConfig.getKuaiShouUserDataUrl())
                .timeout(100_000)
                .header("Cookie", cookieValue)
                .header("Content-Type", "application/json;charset=utf-8")
                .body(JSONUtil.toJsonStr(reqbody))
                .execute()) {
            String body = response.body();
            if (!response.isOk()) {
                log.error("快手用户详情接口失败,userId:{},状态码:{},body:{}", userId, response.getStatus(), body);
                return null;
            }
            return buildUserDetail(userId, body);
        } catch (Exception e) {
            log.error("快手用户详情查询异常,userId:{},{}", userId, ExceptionUtil.getMessage(e), e);
            return null;
        }
    }

    /**
     * 发布成功后补齐快手作品详情。
     *
     * @param publicDetails 发布详情
     */
    private void completePublishDetail(RichBrandContentPublicDetails publicDetails) {
        String contentId = publicDetails.getPlatformContentId();
        if (StrUtil.isBlank(contentId)) return;

        HashMap<String, Object> reqData = new HashMap<>();
        reqData.put("ids", List.of(contentId));
        List<HashMap<String, Object>> details = getAwemeDetails(reqData);
        findDetail(details, contentId).ifPresent(detail -> KuaiShouPublishSupport.applyMetrics(publicDetails, detail));

        if (StrUtil.isBlank(publicDetails.getContentUrl())) {
            getAwemeShareLink(contentId).ifPresent(publicDetails::setContentUrl);
        }
        queueDetailRetry(publicDetails);
    }

    /**
     * 解析快手用户详情响应。
     *
     * @param userId 快手用户ID
     * @param body 第三方响应体
     * @return 账号详情
     * @throws JsonProcessingException JSON 解析异常
     */
    private RichBrandAccount buildUserDetail(String userId, String body) throws JsonProcessingException {
        JsonNode root = objectMapper.readTree(body);
        if (root.path("code").asInt(200) != 200) return null;
        JsonNode userNode = resolveUserNode(root);

        RichBrandAccount account = new RichBrandAccount();
        account.setUserId(firstText(userNode, userId, "userId", "user_id", "id"));
        account.setUserName(firstText(userNode, "", "userName", "user_name", "name", "nickname"));
        account.setAvatarUrl(firstText(userNode, "", "userAvatar", "avatar", "avatarUrl", "headUrl"));
        account.setFans(parseLong(firstText(userNode, "0", "fans", "fan_count", "follower_count")));
        account.setPlatformType(PublicEnums.PlatformType.KS.getCode());
        return account;
    }

    /**
     * 获取快手作品分享链接。
     *
     * @param contentId 快手作品ID
     * @return 分享链接
     */
    private Optional<String> getAwemeShareLink(String contentId) {
        HashMap<String, Object> reqbody = new HashMap<>();
        reqbody.put("aweme_id", contentId);
        try (HttpResponse response = HttpUtil.createPost(PublicMoreApiConfig.getKuaiShouAwemeShareLinkUrl())
                .timeout(100_000)
                .header("Content-Type", "application/json;charset=utf-8")
                .body(JSONUtil.toJsonStr(reqbody))
                .execute()) {
            String body = response.body();
            return response.isOk() ? KuaiShouPublishSupport.extractContentUrl(body) : Optional.empty();
        } catch (Exception e) {
            log.warn("快手分享链接查询失败,contentId:{},{}", contentId, ExceptionUtil.getMessage(e));
            return Optional.empty();
        }
    }

    /**
     * 将缺少链接的快手作品加入详情补全队列。
     *
     * @param publicDetails 发布详情
     */
    private void queueDetailRetry(RichBrandContentPublicDetails publicDetails) {
        String contentId = publicDetails.getPlatformContentId();
        if (StrUtil.isBlank(contentId) || StrUtil.isNotBlank(publicDetails.getContentUrl())) return;
        redisTemplate.opsForHash().put("rick:ksPublicDetailsAdd", contentId, 0);
    }

    /**
     * 发布成功但缺少作品ID时标记提示。
     *
     * @param publicDetails 发布详情
     * @param message 第三方返回消息
     */
    private void markNoContentId(RichBrandContentPublicDetails publicDetails, String message) {
        if (StrUtil.isNotBlank(publicDetails.getPlatformContentId())) return;
        String prefix = StrUtil.isBlank(message) ? "发布成功" : message;
        publicDetails.setRemark(prefix + "，未返回作品ID");
    }

    /**
     * 查找指定快手作品详情。
     *
     * @param details 作品详情列表
     * @param contentId 作品ID
     * @return 作品详情
     */
    private Optional<HashMap<String, Object>> findDetail(List<HashMap<String, Object>> details, String contentId) {
        if (details == null || details.isEmpty()) return Optional.empty();
        return details.stream()
                .filter(detail -> contentId.equals(String.valueOf(detail.getOrDefault("photo_id", ""))))
                .findFirst();
    }

    /**
     * 将对象转换成字符串列表。
     *
     * @param value 原始对象
     * @return 字符串列表
     */
    private List<String> getStringList(Object value) {
        if (!(value instanceof List<?> list)) return new ArrayList<>();
        return list.stream()
                .map(String::valueOf)
                .filter(StrUtil::isNotBlank)
                .toList();
    }

    /**
     * 识别 Cookie 失效响应并提交登录状态检查任务。
     *
     * @param body 响应体
     * @param brandAccountId 品牌账号ID
     */
    private void submitLoginStateTaskIfInvalid(String body, Object brandAccountId) {
        String accountId = String.valueOf(brandAccountId);
        if (StrUtil.isBlank(accountId) || "null".equals(accountId)) return;
        if (body != null && body.contains("cookie")) {
            taskQueueManager.submitTask(accountId, "", TaskType.TaskTypeEnum.LoginStateTask.getCode(), brandAccountId);
        }
    }

    /**
     * 定位快手用户详情节点。
     *
     * @param root 响应根节点
     * @return 用户详情节点
     */
    private JsonNode resolveUserNode(JsonNode root) {
        JsonNode data = root.path("data");
        for (String key : List.of("data", "user", "user_info", "profile")) {
            if (data.path(key).isObject()) return data.path(key);
        }
        return data;
    }

    /**
     * 获取第一个非空字段值。
     *
     * @param node JSON 节点
     * @param defaultValue 默认值
     * @param keys 候选字段名
     * @return 字段值
     */
    private String firstText(JsonNode node, String defaultValue, String... keys) {
        for (String key : keys) {
            String value = node.path(key).asText("");
            if (StrUtil.isNotBlank(value)) return value;
        }
        return defaultValue;
    }

    /**
     * 安全解析长整型。
     *
     * @param value 原始值
     * @return 长整型值
     */
    private Long parseLong(String value) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    public HashMap<String, Object> getTopic(HashMap<String, Object>  params) {
        HashMap<String, Object> result = new HashMap<>();
        result.put("isSupport", false);
        result.put("data", null);
        return result;
    }
}
