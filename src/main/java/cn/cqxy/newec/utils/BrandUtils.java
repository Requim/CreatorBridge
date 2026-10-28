package cn.cqxy.newec.utils;

import cn.hutool.core.exceptions.ExceptionUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.http.HttpRequest;
import cn.hutool.http.HttpResponse;
import cn.hutool.http.HttpUtil;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.*;
import java.net.URL;
import java.net.URLConnection;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * @author 12515
 * @version 1.0
 * @date 2025/12/23 15:00
 * @description: TODO
 */
@Component
@Slf4j
public class BrandUtils {
    @Resource
    RedisUtil redisUtil;
    @Value("${proxyip.url:}")
    private String proxyIp;
    @Value("${proxyip.account:}")
    private String proxyIpAccount;
    @Value("${proxyip.pwd:}")
    private String proxyIpPwd;

    static String ffmpegPath = "/usr/local/bin/ffmpeg_new";

    public static String fixMojibake(String text) {
        if (StrUtil.isBlank(text) || !looksLikeMojibake(text)) {
            return text;
        }
        try {
            String fixed = new String(text.getBytes("GB18030"), StandardCharsets.UTF_8);
            return scoreReadableChinese(fixed) > scoreReadableChinese(text) ? fixed : text;
        } catch (Exception ignored) {
            return text;
        }
    }

    private static boolean looksLikeMojibake(String text) {
        String markers = "äåæçèéÃÂ鐧璐鑾鏌寮傚紓甯夸俊鍙彿鏄涓嶆壘鏈湡杩囩爜绉诲啀绋嶅悗";
        for (int i = 0; i < text.length(); i++) {
            if (markers.indexOf(text.charAt(i)) >= 0) {
                return true;
            }
        }
        return false;
    }

    private static int scoreReadableChinese(String text) {
        int score = 0;
        String common = "的一是在不了有和人这中大为上个国我以要他时来用们生到作地于出就分对成会可主发年动同工也能下过子说产种面而方后多定行学法所民得经";
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (ch >= '\u4e00' && ch <= '\u9fff') {
                score++;
            }
            if (common.indexOf(ch) >= 0) {
                score += 2;
            }
        }
        return score;
    }

    public static String findFieldInJson(JsonNode node, String fieldName) {
        if (node == null || fieldName == null) return null;

        // 如果是对象
        if (node.isObject()) {
            if (node.has(fieldName)) {
                JsonNode value = node.get(fieldName);
                return value.isTextual() ? value.asText() : value.toString();
            }
            // 递归子节点
            for (JsonNode child : node) {
                String result = findFieldInJson(child, fieldName);
                if (result != null) return result;
            }
        }
        // 如果是数组
        else if (node.isArray()) {
            for (JsonNode item : node) {
                String result = findFieldInJson(item, fieldName);
                if (result != null) return result;
            }
        }
        return null;
    }

    /**
     * 根据图片 URL 下载并转为 Base64 字符串
     * @param imageUrl 头像 URL（如 https://example.com/avatar.jpg）
     * @return Base64 字符串（格式：data:image/jpeg;base64,...）
     * @throws IOException 网络或 IO 异常
     */
    public static String downloadAvatarToBase64(String imageUrl) throws IOException {
        if (imageUrl == null || imageUrl.trim().isEmpty()) {
            throw new IllegalArgumentException("Image URL cannot be null or empty");
        }

        URL url = new URL(imageUrl);
        URLConnection connection = url.openConnection();

        // 设置 User-Agent 防止被反爬
        connection.setRequestProperty("User-Agent", "Mozilla/5.0 (compatible; AvatarDownloader/1.0)");

        try (InputStream in = connection.getInputStream();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {

            byte[] buffer = new byte[8192];
            int bytesRead;
            while ((bytesRead = in.read(buffer)) != -1) {
                out.write(buffer, 0, bytesRead);
            }

            byte[] imageBytes = out.toByteArray();
            String mimeType = getMimeType(imageUrl, connection.getContentType());
            String base64Image = Base64.getEncoder().encodeToString(imageBytes);

            return "data:" + mimeType + ";base64," + base64Image;
        }
    }
    /**
     * 根据文件扩展名简单推断 MIME 类型
     */
    private static String getMimeType(String url, String contentType) {
        if (StrUtil.isNotBlank(contentType)) {
            String mimeType = contentType.split(";")[0].trim();
            if (mimeType.startsWith("image/")) {
                return mimeType;
            }
        }
        String lowerUrl = url.toLowerCase();
        int queryStart = lowerUrl.indexOf('?');
        if (queryStart >= 0) {
            lowerUrl = lowerUrl.substring(0, queryStart);
        }
        if (lowerUrl.endsWith(".png")) return "image/png";
        if (lowerUrl.endsWith(".jpg") || lowerUrl.endsWith(".jpeg")) return "image/jpeg";
        if (lowerUrl.endsWith(".gif")) return "image/gif";
        if (lowerUrl.endsWith(".webp")) return "image/webp";
        return "image/jpeg"; // 默认
    }

    /**
     * 抓取远程视频第一帧到临时文件
     */
    public static File grabFrameToTempFile1(String videoPath) throws IOException, InterruptedException {
        // 创建临时文件
        File tempFile = File.createTempFile("frame_", ".jpg");
        tempFile.deleteOnExit(); // JVM退出时自动删除
        videoPath="C:\\Users\\12515\\AppData\\Local\\Temp\\obs_video_6291842480291515648.mp4";
        String[] cmd = {
                "ffmpeg",
                "-ss", "00:00:01",
                "-i", videoPath,
                "-vframes", "1",
                tempFile.getAbsolutePath()
        };

        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.redirectErrorStream(true);
        Process process = pb.start();
        process.waitFor();

        if (process.exitValue() != 0) {
            throw new RuntimeException("FFmpeg 提取第一帧失败");
        }

        return tempFile;
    }



    public static File grabFrameToTempFileold(String videoPath) throws IOException, InterruptedException {
        File tempFile = File.createTempFile("frame_", ".jpg");
        tempFile.deleteOnExit();
       // videoPath="C:\\Users\\12515\\AppData\\Local\\Temp\\obs_video_6291842480291515648.mp4";
        String[] cmd = {
                "ffmpeg",
                "-ss", "00:00:01",
                "-user_agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36",
                "-i", videoPath,
                "-vframes", "1",
                "-y", // 覆盖输出文件
                tempFile.getAbsolutePath()
        };
        int count=3;
        for (int i = 0; i < count; i++) {
            ProcessBuilder pb = new ProcessBuilder(cmd);
            pb.redirectErrorStream(true); // 合并 stderr 到 stdout
            Process process = pb.start();

            // 启动一个线程读取输出，防止阻塞
            new Thread(() -> {
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        // 可选：打印日志
                        System.out.println("FFmpeg: " + line);
                    }
                } catch (IOException e) {
                    e.printStackTrace();
                }
            }).start();

            // 等待命令结束（最多30秒）
            boolean finished = process.waitFor(30, TimeUnit.SECONDS);
            if (!finished) {
                process.destroy();
                if (i < count-1) {
                    continue;
                }
                throw new RuntimeException("FFmpeg 执行超时");
            }

            if (process.exitValue() != 0) {
                if (i < count-1) {
                    continue;
                }
                throw new RuntimeException("FFmpeg 提取第一帧失败，退出码: " + process.exitValue());
            }

            if (!tempFile.exists() || tempFile.length() == 0) {
                if (i < count-1) {
                    continue;
                }
                throw new RuntimeException("封面文件为空");
            }
            break;
        }

        return tempFile;
    }


    public static File grabFrameToTempFile(String videoPath) throws IOException, InterruptedException {
//        File sourceFile = new File(videoPath);
//        if (!sourceFile.exists()) {
//            throw new IllegalArgumentException("视频文件不存在: " + videoPath);
//        }

        File tempFile = null;
        String[] cmdBase = {
                ffmpegPath,
                "-y",
                "-ss", "00:00:01",
                "-i", videoPath,
                "-frames:v", "1",
                "-f", "image2",
                "-q:v", "5"
        };

        int maxRetries = 3;
        for (int i = 0; i < maxRetries; i++) {
            // 每次重试创建新文件
            tempFile = File.createTempFile("frame_", ".jpg");
            // 注意：这里不要急着 deleteOnExit，如果成功返回，调用者负责删除或移动；
            // 如果失败，循环内会删除。最终成功返回后，建议由业务层管理生命周期。

            // 构建完整命令
            String[] cmd = java.util.Arrays.copyOf(cmdBase, cmdBase.length + 1);
            cmd[cmd.length - 1] = tempFile.getAbsolutePath();

            ProcessBuilder pb = new ProcessBuilder(cmd);
            pb.redirectErrorStream(true); // 合并 stderr 到 stdout

            // 【关键修改】使用 ByteArrayOutputStream 捕获输出，而不是丢弃
            Process process = null;
            StringBuilder outputLog = new StringBuilder();

            try {
                process = pb.start();

                // 异步读取输出流，防止缓冲区填满导致进程阻塞 (Deadlock)
                Process finalProcess = process;
                Thread readerThread = new Thread(() -> {
                    try (BufferedReader reader = new BufferedReader(new InputStreamReader(finalProcess.getInputStream(), StandardCharsets.UTF_8))) {
                        String line;
                        while ((line = reader.readLine()) != null) {
                            outputLog.append(line).append("\n");
                        }
                    } catch (IOException e) {
                        // 忽略读取异常
                    }
                });
                readerThread.start();

                // 等待完成
                boolean finished = process.waitFor(10, TimeUnit.SECONDS);

                // 确保读取线程结束
                readerThread.join(2000);

                if (!finished) {
                    process.destroyForcibly();
                    readerThread.interrupt();
                    System.err.println("FFmpeg 执行超时 (Attempt " + (i + 1) + ")");
                    // 超时通常是临时资源竞争，可以重试
                    if (tempFile.exists()) tempFile.delete();
                    continue;
                }

                int exitCode = process.exitValue();

                if (exitCode == 0 && tempFile.exists() && tempFile.length() > 0) {
                    // 成功！
                    return tempFile;
                }

                // === 失败处理 ===
                String errorMsg = outputLog.toString();

                // 【关键】打印详细错误日志
                System.err.println("FFmpeg 失败 (Attempt " + (i + 1) + "/" + maxRetries + "). Exit Code: " + exitCode);
                System.err.println("Command: " + String.join(" ", cmd));
                System.err.println("Error Details:\n" + errorMsg);

                // 【智能重试策略】
                // 如果错误日志包含某些关键词，说明是永久性错误，重试也没用，直接抛出
                if (errorMsg.contains("Invalid data found when processing input") ||
                        errorMsg.contains("No such file or directory") || // 输入文件问题
                        errorMsg.contains("Codec not found") ||
                        errorMsg.contains("Invalid argument")) {

                    throw new RuntimeException("FFmpeg 致命错误 (无需重试): " + exitCode + ". 详情: " + errorMsg.substring(0, Math.min(200, errorMsg.length())));
                }

                // 如果是其他错误 (如偶尔的锁竞争、内存波动)，则继续重试
                if (tempFile.exists()) tempFile.delete();
                Thread.sleep(500); // 退避等待

            } catch (Exception e) {
                if (process != null) process.destroyForcibly();
                System.err.println("执行过程异常 (Attempt " + (i + 1) + "): " + e.getMessage());
                if (tempFile != null && tempFile.exists()) tempFile.delete();
                if (i == maxRetries - 1) throw e;
            }
        }

        throw new RuntimeException("无法提取封面，多次重试失败且未恢复");
    }

    /**
     * 获取本地视频的第一帧（保存到临时图片文件）

     * @return 临时图片文件对象
     */
//    public static File grabFrameToTempFile(String localVideoPath) throws IOException, InterruptedException {
//        // 创建临时图片文件
//        File tempFile = File.createTempFile("frame_", ".jpg");
//        tempFile.deleteOnExit(); // JVM退出时自动删除
//
//        // FFmpeg 命令：提取本地视频第一帧
//        String[] cmd = {
//                "ffmpeg",
//                "-ss", "00:00:01",          // 从视频第1秒开始
//                "-i", localVideoPath,       // 本地视频路径
//                "-vframes", "1",            // 只提取1帧
//                tempFile.getAbsolutePath()  // 保存到临时图片
//        };
//
//        ProcessBuilder pb = new ProcessBuilder(cmd);
//        pb.redirectErrorStream(true); // 合并标准输出和错误输出
//        Process process = pb.start();
//        process.waitFor();
//
//        if (process.exitValue() != 0) {
//            throw new RuntimeException("FFmpeg 提取第一帧失败");
//        }
//
//        return tempFile;
//    }

    public static File downloadToTempFile(String url) throws Exception {
        String suffix=url.substring(url.lastIndexOf('.') + 1);
        File tempFile = File.createTempFile("obs_file_", suffix);
        tempFile.deleteOnExit(); // JVM退出时自动删除

        // 用 Hutool 下载
        HttpUtil.downloadFile(url, tempFile);
        // 检查文件是否下载成功
        if (!tempFile.exists() || tempFile.length() == 0) {
            throw new IOException("下载的文件为空或不存在: " + url);
        }

        System.out.println("文件下载成功，路径: " + tempFile.getAbsolutePath() + "，大小: " + tempFile.length() + " bytes");

        return tempFile;
    }

    public static boolean checkPublishTime(String publishTime) {

        // 解析 ISO 8601 格式时间   2026-01-19T13:33:23.000Z
        Instant instant = Instant.parse(publishTime);

        // 转成北京时间的 LocalDateTime
        LocalDateTime publishBeijing = instant.atZone(ZoneId.of("Asia/Shanghai")).toLocalDateTime();

        // 当前北京时间
        LocalDateTime nowBeijing = LocalDateTime.now(ZoneId.of("Asia/Shanghai"));

        // 判断时间是否晚于当前时间
        if (publishBeijing.isBefore(nowBeijing)) {
            throw new RuntimeException("发布时间必须晚于当前时间");
        }

        // 计算时间差
        Duration duration = Duration.between(nowBeijing, publishBeijing);
        long minutes = duration.toMinutes();
        long hoursDiff = duration.toHours();
        long daysDiff = ChronoUnit.DAYS.between(nowBeijing, publishBeijing);

        // 判断条件：大于 2 小时，且小于 14 天
        if (minutes < 121 || minutes >60*24*14) {
            throw new RuntimeException("发布时间必须大于当前时间 2 小时，且小于当前时间 14 天");
        }
        return true;
    }


    public static String toTimestamp(String publishTime) {
        // 定义时间格式
//        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
//        sdf.setTimeZone(TimeZone.getTimeZone("GMT+8")); // 按 UTC 解析
//
//        try {
//            // 解析成 Date
//            Date publishDate = sdf.parse(publishTime);
//
//            // 当前时间
//            Date nowDate = new Date();
//
//            // 判断时间是否大于当前时间
//            if (publishDate.before(nowDate)) {
//                throw new RuntimeException("发布时间必须晚于当前时间");
//            }
//
//            // 转成秒级时间戳
//            long epochSecond = publishDate.getTime() / 1000;
//            return String.valueOf(epochSecond);
//
//        } catch (ParseException e) {
//            throw new RuntimeException("时间格式错误: " + publishTime);
//        } 2026-01-19T13:33:23.000Z

        // 解析 ISO 8601 格式时间
        Instant instant = Instant.parse(publishTime);

        // 转成北京时间的 LocalDateTime
        LocalDateTime publishBeijing = instant.atZone(ZoneId.of("Asia/Shanghai")).toLocalDateTime();

        // 当前北京时间
        LocalDateTime nowBeijing = LocalDateTime.now(ZoneId.of("Asia/Shanghai"));

        // 判断时间是否晚于当前时间
        if (publishBeijing.isBefore(nowBeijing)) {
            throw new RuntimeException("发布时间必须晚于当前时间");
        }

        // 计算时间差
        Duration duration = Duration.between(nowBeijing, publishBeijing);
        long hoursDiff = duration.toHours();
        long minutes = duration.toMinutes();
        long daysDiff = ChronoUnit.DAYS.between(nowBeijing, publishBeijing);

        // 判断条件：大于 2 小时，且小于 14 天
        if (minutes < 121 || minutes >60*24*14) {
            throw new RuntimeException("发布时间必须大于当前时间 2 小时，且小于当前时间 14 天");
        }

        // 把北京时间当成 UTC 来生成时间戳
//        long epochSecond1 = publishBeijing.atZone(ZoneId.of("UTC"))
//                .toInstant()
//                .getEpochSecond();
//        System.out.println("时间戳1: " + epochSecond1);
        // 转成北京时间对应的秒级时间戳
        long epochSecond = instant.getEpochSecond();
        System.out.println("时间戳: " + epochSecond);
        return String.valueOf(epochSecond);
    }

    public String getProxyIp(String id,boolean isNewIP){
        if (isNewIP) {
            return toSocks5Proxy(getProxyIp());
//            if (StrUtil.isNotBlank(proxyIpAccount)){
//                return String.format("socks5://%s:%s@%s", proxyIpAccount,proxyIpPwd,ip);
//            }else {
//                return "socks5://" + ip;
//            }
        }else {
            String key = "rich:proxyIp:" + id;
            Object object = redisUtil.get(key);
            if (object != null) {
                return object.toString();
            }
            String ip = toSocks5Proxy(getProxyIp());
            if (StrUtil.isBlank(ip)) {
                log.warn("代理服务未返回有效代理，本次请求将不使用代理");
                return "";
            }
//            if (StrUtil.isNotBlank(proxyIpAccount)){
//                ip= String.format("socks5://%s:%s@%s", proxyIpAccount,proxyIpPwd,ip);
//            }else {
//                ip= "socks5://" + ip;
//            }
            redisUtil.set(key, ip, 8, TimeUnit.MINUTES);
            return ip;

        }

    }

    private String toSocks5Proxy(String rawProxy) {
        if (StrUtil.isBlank(rawProxy)) {
            return "";
        }
        String[] parts = rawProxy.trim().split(":", 4);
        if (parts.length != 4) {
            log.warn("代理服务响应格式无效，已忽略本次代理");
            return "";
        }
        for (String part : parts) {
            if (StrUtil.isBlank(part)) {
                log.warn("代理服务响应格式无效，已忽略本次代理");
                return "";
            }
        }
        return String.format("socks5://%s:%s@%s:%s", parts[2], parts[3], parts[0], parts[1]);
    }

    //获取代理ip

    public String getProxyIp() {
        String ip = "";
        String url = proxyIp;
        if (StrUtil.isBlank(url)){
            url="http://v2.api.juliangip.com/company/postpay/getips?auth_type=2&auto_white=1&num=1&pt=2&result_type=text&split=1&trade_no=6913115406100208&sign=7b5be9bbefc959cdb69947e26f58ba5d";
        }
        String body = ""; // 移除手动声明的 HttpResponse response

        for (int i = 0; i < 3; i++) {
            // 非首次重试，休眠100ms并让步
            if (i > 0) {
                try {
                    Thread.sleep(100);
                    Thread.yield();
                } catch (InterruptedException e) {
                    throw new RuntimeException(e);
                }
            }

            // 核心改造：try-with-resources 声明请求，自动关闭 HttpResponse，无需手动管理
            try (HttpResponse response = HttpRequest.get(url)
                    .timeout(30_000)
                    .execute()) {

                body = response.body();
                // 检查响应是否成功，失败则记录日志并继续重试
                if (!response.isOk()) {
                    log.error("getProxyIp接口返回失败,重试次数：{}, {}", i, body);
                    continue;
                }

                log.info("getProxyIp接口返回，重试次数：{}: {}", i, body);
                // 响应体为空，继续重试
                if (body == null || body.trim().isEmpty()) {
                    continue;
                }

                // 非JSON格式（直接返回IP），满足条件则立即返回
                if (!body.startsWith("{")) {
                    return body;
                }

                // JSON格式解析处理
                ObjectMapper objectMapper = new ObjectMapper();
                try {
                    JsonNode root = objectMapper.readTree(body);
                    int code = root.path("code").asInt();
                    // 业务码非200，继续重试
                    if (code != 200) {
                        continue;
                    }

                    JsonNode data = root.path("data");
                    JsonNode proxyList = data.path("proxy_list");
                    // 解析到有效代理IP，休眠5秒等待生效后返回
                    if (proxyList.isArray() && !proxyList.isEmpty()) {
                        ip = proxyList.get(0).asText().trim();
                        try {
                            Thread.sleep(5000); // 休眠5秒，等待代理IP生效
                        } catch (InterruptedException e) {
                            // 忽略休眠中断异常，不影响IP返回
                        }
                        return ip;
                    }
                } catch (JsonProcessingException e) {
                    log.error("getProxyIp 解析JSON异常,重试次数：{}", i, e);
                    // JSON解析失败，继续重试
                }

            } catch (Exception e) {
                // 请求过程异常（连接超时、网络错误等），记录日志并继续重试
                log.error("getProxyIp接口调用失败,重试次数：{}, {}", i, ExceptionUtil.getMessage(e), e);
                // 无需手动continue，异常后自然进入下一次循环
            }
            // 移除原finally块：try-with-resources 自动完成资源关闭，杜绝资源泄漏
        }
        // 3次重试均失败，返回空字符串
        return ip;
    }

    public   static String safeGetText(JsonNode node, String field) {
        return node.path(field).isMissingNode() ? null : node.path(field).asText();
    }

    public static void putIfNotNull(Map<String, Object> map, String key, String value) {
        if (value != null) {
            map.put(key, value);
        }
    }
}
