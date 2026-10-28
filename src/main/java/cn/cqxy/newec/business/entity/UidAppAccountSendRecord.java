package cn.cqxy.newec.business.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.io.Serializable;
import java.util.Date;

/**
 * 账号发送记录实体类
 */
@Data
public class UidAppAccountSendRecord implements Serializable {
    private static final long serialVersionUID = -321657466546194L;

    /**
     * 主键ID
     */
    @TableId(value = "id",type = IdType.AUTO)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;
    /**
     * 账号的id
     */
    @TableField("account_id")
    private String accountId;

    /**
     * 账号名称
     */
    @TableField("account_name")
    private String accountName;

    /**
     * 所属uid
     */
    @TableField("belong_uid")
    private String belongUid;

    /**
     * 账号类型【抖音】【快手】
     */
    @TableField("account_type")
    private String accountType;

    /**
     * 账号目前所属设备
     */
    @TableField("belong_device_id")
    private String belongDeviceId;

    /**
     * 账号状态
     */
    @TableField("account_state")
    private String accountState;

    /**
     * 账号其他信息
     */
    @TableField("account_information")
    private String accountInformation;

    /**
     * 已发送私信数量
     */
    @TableField("send_count")
    private Integer sendCount;

    /**
     * 发送私信失败数量
     */
    @TableField("send_failed_count")
    private Integer sendFailedCount;

    /**
     * 发送私信触发频繁数量
     */
    @TableField("send_pinfan_count")
    private Integer sendPinfanCount;

    /**
     * 时间记录
     */
    @TableField("run_date")
    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date runDate;

    /**
     * pinfan_time，默认 '2000-01-01 00:00:00'
     */
    @TableField("pinfan_time")
    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date pinfanTime;

    /**
     * search_pinfan_time，默认 '2000-01-01 00:00:00'
     */
    @TableField("search_pinfan_time")
    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date searchPinfanTime;

    /**
     * shangxian_time，NOT NULL，默认 '2000-01-01 00:00:00'
     */
    @TableField("shangxian_time")
    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date shangxianTime;
}
