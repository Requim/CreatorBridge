package cn.cqxy.newec.utils;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Date;

/**
 * @author 12515
 * @version 1.0
 * @date 2026/1/30 16:19
 * @description: TODO
 */
public class NewDateUtils {
    private static final ZoneId BEIJING = ZoneId.of("Asia/Shanghai");

    // ========== 毫秒时间戳 ==========

    /** 毫秒时间戳 → java.util.Date（逻辑上代表北京时间） */
    public static Date toDateFromMillis(long timestampMillis) {
        return new Date(timestampMillis); // Date 本质是 UTC 毫秒，但可配合时区解释
    }

    /** 毫秒时间戳 → LocalDateTime（北京时间） */
    public static LocalDateTime toLocalDateTimeFromMillis(long timestampMillis) {
        return Instant.ofEpochMilli(timestampMillis)
                .atZone(BEIJING)
                .toLocalDateTime();
    }

    /** 毫秒时间戳 → LocalTime（北京时间的时间部分） */
    public static LocalTime toLocalTimeFromMillis(long timestampMillis) {
        return Instant.ofEpochMilli(timestampMillis)
                .atZone(BEIJING)
                .toLocalTime();
    }

    // ========== 秒时间戳 ==========

    /** 秒时间戳 → java.util.Date */
    public static Date toDateFromSeconds(long timestampSeconds) {
        return new Date(timestampSeconds * 1000L);
    }

    /** 秒时间戳 → LocalDateTime（北京时间） */
    public static LocalDateTime toLocalDateTimeFromSeconds(long timestampSeconds) {
        return Instant.ofEpochSecond(timestampSeconds)
                .atZone(BEIJING)
                .toLocalDateTime();
    }

    /** 秒时间戳 → LocalTime（北京时间） */
    public static LocalTime toLocalTimeFromSeconds(long timestampSeconds) {
        return Instant.ofEpochSecond(timestampSeconds)
                .atZone(BEIJING)
                .toLocalTime();
    }
}
