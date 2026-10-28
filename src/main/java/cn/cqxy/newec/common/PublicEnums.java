package cn.cqxy.newec.common;

import java.util.HashMap;
import java.util.Map;

/**
 * @author 12515
 * @version 1.0
 * @date 2025/9/21 10:07
 * @description: TODO
 */
public class PublicEnums {

    /**
     * 标书段落分类类型
     */
    public enum PlatformType {
        DY( "DY","抖音"),
        KS( "KS","快手"),
        XHS( "XHS","小红书");
        private String code = "";
        private String description = "";

        PlatformType(String code, String description) {
            this.code = code;
            this.description = description;
        }
        public String getDescription() {
            return description;
        }
        public String getCode() {
            return code;
        }
    }

    /**
     * 标书段落分类类型
     */
    public enum AccountType {
        PT( "0","普通账号"),

        E( "1","企业账号");
        private String code = "";
        private String description = "";

        AccountType(String code, String description) {
            this.code = code;
            this.description = description;
        }
        public String getDescription() {
            return description;
        }
        public String getCode() {
            return code;
        }
    }

    public enum PublishStatus {
        Err( "0","失败"),

        Yes( "1","正常");
        private String code = "";
        private String description = "";

        PublishStatus(String code, String description) {
            this.code = code;
            this.description = description;
        }
        public String getDescription() {
            return description;
        }
        public String getCode() {
            return code;
        }
    }

    public enum PublishSource {
        GEO( "GEO","GEO");
        private String code = "";
        private String description = "";

        PublishSource(String code, String description) {
            this.code = code;
            this.description = description;
        }
        public String getDescription() {
            return description;
        }
        public String getCode() {
            return code;
        }
    }

    public enum PublishBussTypeEnum {
        IMAGE("1", "图片发布任务"),
        VIDEO("2", "视频发布任务");
        private String code = "";
        private String description = "";

        PublishBussTypeEnum(String code, String description) {
            this.code = code;
            this.description = description;
        }
        public String getDescription() {
            return description;
        }
        public String getCode() {
            return code;
        }
    }

    /**
     * 发布内容任务运行状态  2：执行完成，3：执行异常
     */
    public enum PublishRunStatus {
        NO( "0","未执行"),
        RUNING( "1","正在执行"),
        RUNED( "2","执行完成"),
        RUNERR( "3","执行失败"),
        RUNERR_Login_Invalid( "301","登录失效"),
        RUNERR_Verify( "302","需要验证");

        private String code = "";
        private String description = "";

        PublishRunStatus(String code, String description) {
            this.code = code;
            this.description = description;
        }
        public String getDescription() {
            return description;
        }
        public String getCode() {
            return code;
        }
    }

    public enum TaskStatus {
        ERR( "0","分析中..."),

        YES( "1","分析完成");
        private String code = "";
        private String description = "";

        TaskStatus(String code, String description) {
            this.code = code;
            this.description = description;
        }
        public String getDescription() {
            return description;
        }
        public String getCode() {
            return code;
        }
    }

    /**
     * 库类型,1：数字人形象库，2：音频库，3:视频素材库，4：已生成视频
     */
    public enum MaterialLibType {
        SZR( "1","数字人形象库"),

        MP3( "2","音频库"),
        VIDEO( "3","视频素材库"),
        VIDEOED( "4","已生成视频");
        private String code = "";
        private String description = "";

        MaterialLibType(String code, String description) {
            this.code = code;
            this.description = description;
        }
        public String getDescription() {
            return description;
        }
        public String getCode() {
            return code;
        }

        // 根据 code 获取枚举
        public static MaterialLibType fromCode(int code) {
            for (MaterialLibType type : values()) {
                if (type.code.equals(String.valueOf( code))) {
                    return type;
                }
            }
            throw new IllegalArgumentException("Invalid MaterialLibType code: " + code);
        }

        // 根据字符串 code 获取（兼容前端传 "1"）
        public static MaterialLibType fromCode(String codeStr) {
            if (codeStr == null || codeStr.trim().isEmpty()) {
                throw new IllegalArgumentException("code cannot be null or empty");
            }
            try {
                int code = Integer.parseInt(codeStr.trim());
                return fromCode(code);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Invalid code format: " + codeStr);
            }
        }
    }

    public enum LoginSoureType {
        ZN( "zhinao","请重新登录");
        private String code = "";
        private String description = "";

        LoginSoureType(String code, String description) {
            this.code = code;
            this.description = description;
        }
        public String getDescription() {
            return description;
        }
        public String getCode() {
            return code;
        }
    }


}
