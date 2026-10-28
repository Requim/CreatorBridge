package cn.cqxy.newec.utils;

import cn.hutool.http.HttpRequest;
import cn.hutool.http.HttpResponse;
import cn.hutool.http.HttpException;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.util.Objects;
import java.util.function.Predicate;

/**
 * @author 12515
 * @version 1.0
 * @date 2025/12/16 15:50
 * @description: TODO
 */
@Slf4j
public class RetryHttpUtil {

    private static boolean isRetryableServerError(int statusCode) {
        return statusCode == 502 || statusCode == 503 || statusCode == 504;
    }



    // 默认退避基数（毫秒），可根据需求调整
    private static final long DEFAULT_BACKOFF_BASE = 1000L;

    /**
     * 带重试的HTTP请求执行方法（默认重试502/503/504，指数退避）
     * @param request Hutool HttpRequest对象（需提前构建好url/参数/头信息）
     * @param maxRetries 最大重试次数（0表示不重试）
     * @return 最终的HttpResponse（由调用方关闭，保证灵活性）
     */
    public static HttpResponse doRetry(HttpRequest request, int maxRetries) {
        // 自定义可重试状态码：502/503/504
        Predicate<Integer> retryableStatus = status -> status == 502 || status == 503 || status == 504;
        // 自定义可重试异常：HttpException+IOException（覆盖网络/请求异常）
        Predicate<Exception> retryableException = e -> e instanceof HttpException || e instanceof IOException;
        // 调用通用重试方法，使用默认指数退避
        return doRetry(request, maxRetries, retryableStatus, retryableException, DEFAULT_BACKOFF_BASE);
    }

    /**
     * 通用可配置重试方法（核心方法，支持全自定义）
     * @param request Hutool HttpRequest对象
     * @param maxRetries 最大重试次数（0=不重试）
     * @param retryableStatus 可重试状态码判断器（null表示不根据状态码重试）
     * @param retryableException 可重试异常判断器（null表示不根据异常重试）
     * @param backoffBase 退避基数（毫秒，指数退避：base * 2^i）
     * @return 最终的HttpResponse（调用方关闭）
     */
    public static HttpResponse doRetry(
            HttpRequest request,
            int maxRetries,
            Predicate<Integer> retryableStatus,
            Predicate<Exception> retryableException,
            long backoffBase
    ) {
        // 校验参数合法性
        Objects.requireNonNull(request, "HttpRequest cannot be null");
        if (maxRetries < 0) {
            throw new IllegalArgumentException("maxRetries must be non-negative");
        }
        backoffBase = Math.max(100L, backoffBase); // 退避基数不小于100ms，避免过短重试

        Exception lastException = null;
        HttpResponse response = null;

        try {
            for (int retryCount = 0; retryCount <= maxRetries; retryCount++) {
                try {
                    // 执行HTTP请求
                    response = request.execute();
                    int statusCode = response.getStatus();

                    // 1. 非可重试状态码：直接返回（调用方关闭）
                    if (retryableStatus == null || !retryableStatus.test(statusCode)) {
                        return response;
                    }

                    // 2. 可重试状态码：判断是否最后一次重试
                    if (retryCount == maxRetries) {
                        return response; // 最后一次，返回未关闭的响应
                    }

                    // 3. 非最后一次：关闭响应后执行退避重试
                    safeClose(response);
                    response = null; // 置空，避免重复关闭

                } catch (Exception e) {
                    lastException = e;
                    // 1. 不可重试异常：直接抛出（不重试）
                    if (retryableException == null || !retryableException.test(e)) {
                        throw new RuntimeException("Non-retryable exception occurred", e);
                    }
                    // 2. 最后一次重试：抛出原始异常（不包装，保留根因）
                    if (retryCount == maxRetries) {
                        throw new RuntimeException("All retries failed, last exception", e);
                    }
                    // 3. 非最后一次：关闭残留响应，准备重试
                    safeClose(response);
                    response = null;
                }

                // 执行退避（非最后一次重试才执行）
                if (retryCount < maxRetries) {
                    doBackoff(retryCount, backoffBase);
                }
            }

            // 理论上不会执行到此处（循环条件retryCount<=maxRetries已覆盖所有情况）
            throw new RuntimeException("Retry loop completed unexpectedly", lastException);
        } finally {
            // 兜底关闭：仅当响应未返回（重试过程中异常）时，关闭响应
            // 若响应已return给调用方，此处response为null，不执行关闭
            if (response != null) {
                safeClose(response);
            }
        }
    }

    /**
     * 指数退避方法（保留中断状态，符合Java中断机制）
     * @param retryCount 当前重试次数（从0开始）
     * @param backoffBase 退避基数（毫秒）
     */
    private static void doBackoff(int retryCount, long backoffBase) {
        try {
            // 指数退避：base * 2^retryCount，避免数值过大，最大延迟30秒
            long delay = Math.min(backoffBase * (1L << retryCount), 30000L);
            Thread.sleep(delay);
        } catch (InterruptedException e) {
            // 保留中断标志，让上层感知
            Thread.currentThread().interrupt();
            throw new RuntimeException("Retry backoff interrupted", e);
        }
    }

    /**
     * 安全关闭HttpResponse（忽略关闭异常，避免覆盖核心业务异常）
     * @param response 待关闭的响应对象（允许null）
     */
    private static void safeClose(HttpResponse response) {
        if (response != null) {
            try {
                response.close();
            } catch (Exception e) {
                // 仅打印警告，不抛出，避免关闭异常覆盖重试的核心异常
                System.err.println("Warning: Failed to close HttpResponse, cause: " + e.getMessage());
            }
        }
    }
}
