package cn.cqxy.newec.business.entity;

import java.util.Date;
import java.io.Serializable;
import lombok.Data;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableLogic;
import org.springframework.format.annotation.DateTimeFormat;
import com.fasterxml.jackson.annotation.JsonFormat;

/**
 * (UidPrompt)实体类
 *
 * @author TGH
 */
@Data
public class UidPrompt implements Serializable {
    private static final long serialVersionUID = -84401185624623975L;
    @TableField("id")
    private Integer id;
    @TableField("uid")
    private String uid;
    @TableField("api")
    private String api;
    @TableField("prompt")
    private String prompt;
    @TableField("comment_filter")
    private String commentFilter;
    @TableField("comment_time_filter")
    private String commentTimeFilter;
    @TableField("ai_result_filter")
    private String aiResultFilter;
    @TableField("account_type")
    private String accountType;
    @TableField("customer_name_filter")
    private String customerNameFilter;
    @TableField("video_api")
    private String videoApi;
    @TableField("video_prompt")
    private String videoPrompt;
    @TableField("video_filte_result")
    private String videoFilteResult;
    @TableField("auto_submit")
    private Integer autoSubmit;
    @TableField("auto_submit_time")
    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date autoSubmitTime;
    @TableField("is_filteing")
    private Integer isFilteing;
    /**
     * 智能私信配置
     */
    @TableField("smart_chat_cfg")
    private String smartChatCfg;
    /**
     * 地区筛选规则
     */
    @TableField("location_filte")
    private String locationFilte;
    /**
     * 每日预计发送数量
     */
    @TableField("everyday_send_number")
    private Integer everydaySendNumber;


}

