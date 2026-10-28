package cn.cqxy.newec.business.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * @author 12515
 * @version 1.0
 * @date 2026/2/5 23:22
 * @description: TODO
 */
@Data
public class PromptDto {
    private String api;
    private String videoApi; // video_api → videoApi

    private String productsServices;        // products_services
    private String requirementKeywords;     // requirement_keywords

    private List<String> accurateLabel;     // accurate_label

    private String detailedDescription;     // detailed_description
    private String productsDemand;          // products_demand

    private String p1Standard;              // P1级用户标准
    private String p2Standard;              // P2级
    private String p3Standard;              // P3级
    private String p4Standard;              // P4级
    private String p5Standard;              // P5级

    private String cPmtVision;              // c_pmt_vision (保留原始格式，如 "2025-11-01T14")
    private LocalDateTime cPmtVisionUpTime; // c_pmt_vision_up_time → 解析为 LocalDateTime

    private String vPmtVision;              // v_pmt_vision
    private LocalDateTime vPmtVisionUpTime; // v_pmt_vision_up_time
}
