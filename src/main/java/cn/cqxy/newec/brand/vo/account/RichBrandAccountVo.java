package cn.cqxy.newec.brand.vo.account;

import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.io.Serializable;

import cn.cqxy.newec.common.base.mvc.Vo;
import cn.cqxy.newec.common.PublicEnums;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;
import com.fasterxml.jackson.annotation.JsonFormat;

@Data
public class RichBrandAccountVo extends Vo implements Serializable {
    private static final long serialVersionUID = 662453473526386844L;
    /**
     * 主键ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;
    /**
     * 平台类型，如: kuaishou, douyin
     */
    private String platformType;

    /**
     * 用户头像URL
     */
    private String avatarUrl;

    private String avatarImage;

    /**
     * 平台用户ID
     */
    private String userId;
    /**
     * 平台用户名
     */
    private String userName;
    /**
     * 粉丝数
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long fans;

    /**
     * 账号类型(0:普通账号,1:企业账号)
     */

    private String accountType;
    /**
     * 发布权限(0:失败,1:正常)
     */
    private Integer publishStatus;
    /**
     * 任务状态(0:请重新登录,1:发布视频)
     */
    private Integer taskStatus;
    /**
     * 登录Cookie
     */
    private String cookie;
    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date createdTime;
    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date updatedTime;
    /**
     * 创建人ID
     */
    private String createdId;
    /**
     * 更新人ID
     */
    private String updatedId;


    public String getUserName() {
        if (userName == null) {
            return "";
        }
        return userName;
    }

    public String getAvatarUrl() {
        if (isUsableAvatarUrl(avatarUrl)) {
            return avatarUrl.trim();
        }
        if (isUsableAvatarImage(avatarImage)) {
            return normalizeAvatarImage(avatarImage);
        }
        return "";
    }

    private boolean isUsableAvatarUrl(String url) {
        if (url == null || url.isBlank()) {
            return false;
        }
        String value = url.trim();
        if (isPlaceholderAvatar(value)) {
            return false;
        }
        return value.startsWith("http://") || value.startsWith("https://") || value.startsWith("data:image/");
    }

    private boolean isPlaceholderAvatar(String value) {
        String lowerValue = value.toLowerCase();
        return lowerValue.contains("example.com/avatar")
                || lowerValue.contains("placeholder")
                || lowerValue.contains("default-avatar");
    }

    private boolean isUsableAvatarImage(String image) {
        if (image == null || image.isBlank()) {
            return false;
        }
        String value = image.trim();
        if (value.startsWith("http://") || value.startsWith("https://")) {
            return true;
        }
        if (value.startsWith("data:image/")) {
            return value.contains(";base64,") && value.length() > 64;
        }
        return value.length() > 64
                && !value.startsWith("{")
                && !value.startsWith("<")
                && !value.contains(" ")
                && !value.contains("\n")
                && !value.contains("\r");
    }

    private String normalizeAvatarImage(String image) {
        String value = image.trim();
        if (value.startsWith("data:image/") || value.startsWith("http://") || value.startsWith("https://")) {
            return value;
        }
        return "data:image/jpeg;base64," + value;
    }

    public String getNickname() {
        return getUserName();
    }

    public String getAvatar() {
        return getAvatarUrl();
    }

    public String getPlatformTypeName() {
        if (platformType == null)
            return "";
        return PublicEnums.PlatformType.valueOf(platformType).getDescription();
    }

    public String getAccountTypeName() {
        if (accountType == null)
            return "";
        if (accountType == "0")
            return "普通账号";
        if (accountType == "1")
            return "企业账号";
        return "";
       // return PublicEnums.AccountType.valueOf(accountType).getDescription();
    }

    public String getPublishStatusName() {
        if (publishStatus == null)
            return "";
        if (publishStatus == 0)
            return "失败";
        if (publishStatus == 1)
            return "正常";
        return "";
      //  return PublicEnums.PublishStatus.valueOf(publishStatus.toString()).getDescription();
    }

    public String getTaskStatusName() {
        if (taskStatus == null)
            return "";
        if (taskStatus == 0)
            return isAnalysisFinished() ? "分析完成" : "分析中...";
        if (taskStatus == 1)
            return "分析完成";
        return "";
       // return PublicEnums.TaskStatus.valueOf(taskStatus.toString()).getDescription();
    }

    public String getAnalysisStatus() {
        if (taskStatus == null)
            return "";
        return isAnalysisFinished() ? "FINISHED" : "ANALYZING";
    }

    public Map<String, Object> getAnalysisMockData() {
        if (!isAnalysisFinished()) {
            return null;
        }

        long seed = id == null ? 0L : Math.abs(id);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("analysisScore", 82 + (int) (seed % 12));
        data.put("audiencePortrait", "女性用户占比" + (58 + seed % 18) + "%，核心年龄段为24-35岁");
        data.put("contentPreference", "种草测评、生活方式、价格对比");
        data.put("activeTime", "20:00-23:00");
        data.put("conversionPotential", seed % 2 == 0 ? "高" : "中高");
        data.put("summary", "账号画像已生成，可用于内容选题和投放人群参考");
        return data;
    }

    private boolean isAnalysisFinished() {
        if (taskStatus != null && taskStatus == 1) {
            return true;
        }
        Date baseTime = updatedTime != null ? updatedTime : createdTime;
        if (baseTime == null) {
            return false;
        }
        long delayMinutes = 3 + Math.abs(id == null ? 0L : id) % 3;
        long elapsedMillis = System.currentTimeMillis() - baseTime.getTime();
        return elapsedMillis >= TimeUnit.MINUTES.toMillis(delayMinutes);
    }

}

