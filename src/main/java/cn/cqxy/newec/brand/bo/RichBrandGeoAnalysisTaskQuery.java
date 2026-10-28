package cn.cqxy.newec.brand.bo;

import java.util.Date;
import java.io.Serializable;
import lombok.Data;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableLogic;
import org.springframework.format.annotation.DateTimeFormat;
import com.fasterxml.jackson.annotation.JsonFormat;

@Data
public class RichBrandGeoAnalysisTaskQuery implements Serializable {
    private static final long serialVersionUID = 584872380559749067L;
    /**
     * 主键ID
     */
    private Integer id;
    /**
     * 账号ID（多个，逗号分隔，如：1001,1002,1003）
     */
    private String accountIds;
    /**
     * 账号名称（与账号ID一一对应，逗号分隔，如：品牌A,品牌B,品牌C）
     */
    private String accountNames;
    /**
     * 产品名称（多个，逗号分隔，如：XX护肤品,XX彩妆,XX洗护）
     */
    private String productNames;
    /**
     * 目标地区（如：华东、华南、全国、美国）
     */
    private String targetRegion;
    /**
     * 行业类别（如：电商、教育、金融）
     */
    private String industryCategory;
    /**
     * 目标平台（如：抖音、小红书、淘宝）
     */
    private String targetPlatform;
    /**
     * 分析时间（天），默认7天
     */
    private Integer analysisDays;
    /**
     * 状态：VIEW-查看，ANALYZING-分析中
     */
    private String status;
    /**
     * 竞品账号ID（多个，逗号分隔）
     */
    private String competitorAccountIds;
    /**
     * 竞品账号名称（与竞品账号ID一一对应，逗号分隔）
     */
    private String competitorAccountNames;
    /**
     * 创建人（账号/用户名）
     */
    private Long createdId;
    /**
     * 创建时间
     */
    private Date createdTime;
    /**
     * 更新人（账号/用户名）
     */
    private Long updatedId;
    /**
     * 更新时间
     */
    private Date updatedTime;
    /**
     * 备注（可选）
     */
    private String remark;


}

