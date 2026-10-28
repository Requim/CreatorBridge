package cn.cqxy.newec.brand.entity;

import java.io.Serializable;

import cn.cqxy.newec.common.base.mvc.BaseEntity;
import lombok.Data;
import com.baomidou.mybatisplus.annotation.TableField;

/**
 * 竞品分析任务表(RichBrandGeoAnalysisTask)实体类
 *
 * @author TGH
 * @since 2026-01-07 17:34:22
 */
@Data
public class RichBrandGeoAnalysisTask extends BaseEntity implements Serializable {
    private static final long serialVersionUID = -23500172418520011L;

    /**
     * 账号ID（多个，逗号分隔，如：1001,1002,1003）
     */
    @TableField("account_ids")
    private String accountIds;
    /**
     * 账号名称（与账号ID一一对应，逗号分隔，如：品牌A,品牌B,品牌C）
     */
    @TableField("account_names")
    private String accountNames;
    /**
     * 产品名称（多个，逗号分隔，如：XX护肤品,XX彩妆,XX洗护）
     */
    @TableField("product_names")
    private String productNames;
    /**
     * 目标地区（如：华东、华南、全国、美国）
     */
    @TableField("target_region")
    private String targetRegion;
    /**
     * 行业类别（如：电商、教育、金融）
     */
    @TableField("industry_category")
    private String industryCategory;
    /**
     * 目标平台（如：抖音、小红书、淘宝）
     */
    @TableField("target_platform")
    private String targetPlatform;
    /**
     * 分析时间（天），默认7天
     */
    @TableField("analysis_days")
    private Integer analysisDays;
    /**
     * 状态：VIEW-查看，ANALYZING-分析中
     */
    @TableField("status")
    private String status;
    /**
     * 竞品账号ID（多个，逗号分隔）
     */
    @TableField("competitor_account_ids")
    private String competitorAccountIds;
    /**
     * 竞品账号名称（与竞品账号ID一一对应，逗号分隔）
     */
    @TableField("competitor_account_names")
    private String competitorAccountNames;

    /**
     * 备注（可选）
     */
    @TableField("remark")
    private String remark;


}

