package cn.cqxy.newec.utils;

import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.http.HttpResponse;
import cn.hutool.http.HttpUtil;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.file.Paths;

/**
 * @author 12515
 * @version 1.0
 * @date 2025/12/26 17:17
 * @description: TODO
 */
public class FileOrUrlResource implements AutoCloseable{
    private final InputStream inputStream;
    private final String filename;
    private final String contentType;

    private FileOrUrlResource(InputStream is, String filename, String contentType) {
        this.inputStream = is;
        this.filename = filename;
        this.contentType = contentType;
    }

    public static FileOrUrlResource of(String uriOrPath) throws IOException, URISyntaxException {
        if (StrUtil.isBlank(uriOrPath)) {
            throw new IllegalArgumentException("路径不能为空");
        }

        // 判断是否为 URL
        if (uriOrPath.startsWith("http://") || uriOrPath.startsWith("https://")) {
            return fromRemoteUrl(uriOrPath);
        }
        // 判断是否为 file:// 协议
        else if (uriOrPath.startsWith("file://")) {
            return fromLocalFile(new URI(uriOrPath).getPath());
        }
        // 否则视为本地绝对路径
        else {
            return fromLocalFile(uriOrPath);
        }
    }

    private static FileOrUrlResource fromRemoteUrl(String url) throws IOException {
        final int maxRetries = 3;
        final long baseDelayMs = 1000; // 初始延迟 1s

        HttpResponse response = null;
        IOException lastException = null;

        for (int attempt = 0; attempt <= maxRetries; attempt++) {
            try {
                response = HttpUtil.createGet(url)
                        .header("User-Agent", "Mozilla/5.0")
                        .setConnectionTimeout(10_000)
                        .setReadTimeout(10 * 60_000)
                        .execute();

                if (response.getStatus() == 200) {
                    // 成功！立即返回，不关闭 InputStream（由调用方管理）
                    InputStream is = response.bodyStream();
                    String filename = extractFilename(url);
                    String contentType = parseContentType(response.header("Content-Type"));
                    return new FileOrUrlResource(is, filename, contentType);
                } else {
                    // 非 200 状态码，视为失败，准备重试
                    lastException = new IOException("HTTP " + response.getStatus() + " for URL: " + url);
                }

            } catch (Exception e) {
                lastException = new IOException("Attempt " + (attempt + 1) + " failed for URL: " + url, e);
            }

            // 如果还有重试机会，等待后重试
            if (attempt < maxRetries) {
                long delay = baseDelayMs * (1L << attempt); // 指数退避：1s, 2s, 4s...
                try {
                    Thread.sleep(delay);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw new IOException("Download interrupted", ie);
                }
            }
        }

        // 所有重试都失败了
        throw lastException;
    }

    // 辅助方法：安全解析 Content-Type
    private static String parseContentType(String contentTypeHeader) {
        if (contentTypeHeader == null) return null;
        return contentTypeHeader.split(";")[0].trim();
    }

    private static FileOrUrlResource fromLocalFile(String path) throws IOException {
        File file = Paths.get(path).toFile();
        if (!file.exists()) {
            throw new FileNotFoundException("本地文件不存在: " + file.getAbsolutePath());
        }
        InputStream is = FileUtil.getInputStream(file);
        String filename = file.getName();
        String contentType = FileUtil.getMimeType(file.toPath()); // 如 image/jpeg
        return new FileOrUrlResource(is, filename, contentType);
    }

    private static String extractFilename(String url) {
        String clean = url.split("\\?")[0];
        int i = clean.lastIndexOf('/');
        return (i >= 0) ? clean.substring(i + 1) : "image.jpg";
    }

    // Getters
    public InputStream getInputStream() { return inputStream; }
    public String getFilename() { return filename; }
    public String getContentType() { return contentType; }

    @Override
    public void close() throws IOException {
        if (inputStream != null) {
            inputStream.close();
        }
    }
}
