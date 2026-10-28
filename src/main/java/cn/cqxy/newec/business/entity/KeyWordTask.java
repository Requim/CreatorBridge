package cn.cqxy.newec.business.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.io.Serializable;
import java.util.Date;

@Data
public class KeyWordTask implements Serializable {
    private static final long serialVersionUID = 6579832165479687L;

    /**
     * 自增id
     */
    @TableId(type = IdType.AUTO)
    @TableField("katid")
    private Integer katid;

    /**
     * 属于那个行业的
     */
    @TableField("belong_uid")
    private String belongUid;

    /**
     * 哪个平台
     */
    @TableField("account_type")
    private String accountType;

    /**
     * 那个账号拿的任务
     */
    @TableField("who_get_account_id")
    private String whoGetAccountId;

    /**
     * 那个设备拿的
     */
    @TableField("who_get_device_id")
    private String whoGetDeviceId;

    /**
     * 拿任务的时间
     */
    @TableField("get_time")
    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date getTimetime;

    /**
     * 创建时间
     */
    @TableField("create_time")
    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date createTime;

    /**
     * -1不能再搜索关键词
     */
    @TableField("state")
    private Integer state;

    /**
     * 关键词
     */
    @TableField("key_word")
    private String keyWord;

    /**
     * 是否分配
     */
    @TableField("is_fenpei")
    private Integer isFenpei;

    /**
     * 关键词等级
     */
    @TableField("key_word_class")
    private Integer keyWordClass;

    /**
     * 用法2是否分配
     */
    @TableField("fp2")
    private Integer fp2;

    /**
     * 用法3是否分配
     */
    @TableField("fp3")
    private Integer fp3;

    /**
     * 用法4是否分配
     */
    @TableField("fp4")
    private Integer fp4;

    /**
     * 用法5是否分配
     */
    @TableField("fp5")
    private Integer fp5;

    /**
     * 用法2是否分配
     */
    @TableField("st2")
    private Integer st2;

    /**
     * 用法3是否分配
     */
    @TableField("st3")
    private Integer st3;


    /**
     * 用法4是否分配
     */
    @TableField("st4")
    private Integer st4;

    /**
     * 用法5是否分配
     */
    @TableField("st5")
    private Integer st5;

    /**
     * 获取的账户id
     */
    @TableField("gtcid2")
    private String gtcid2;

    /**
     * 获取的账户id
     */
    @TableField("gtcid3")
    private String gtcid3;

    /**
     * 获取的账户id
     */
    @TableField("gtcid4")
    private String gtcid4;


    /**
     * 获取的账户id
     */
    @TableField("gtcid5")
    private String gtcid5;

    /**
     * 那个设备拿的
     */
    @TableField("gtdid2")
    private String gtdid2;

    /**
     * 那个设备拿的
     */
    @TableField("gtdid3")
    private String gtdid3;

    /**
     * 那个设备拿的
     */
    @TableField("gtdid4")
    private String gtdid4;

    /**
     * 那个设备拿的
     */
    @TableField("gtdid5")
    private String gtdid5;

    /**
     * 获取时间
     */
    @TableField("gtm2")
    private String gtm2;

    /**
     * 获取时间
     */
    @TableField("gtm3")
    private String gtm3;

    /**
     * 获取时间
     */
    @TableField("gtm4")
    private String gtm4;

    /**
     * 获取时间
     */
    @TableField("gtm5")
    private String gtm5;

    /**
     * 后期标签
     */
    @TableField("tipes")
    private String tipes;

    /**
     * 不知道
     */
    @TableField("source")
    private String source;

    /**
     * 启用时间
     */
    @TableField("enable_time")
    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date enable_time;

    /**
     * 淘汰，重置规则版本号
     */
    @TableField("bd_rs_vs")
    private String bdRsVs;

}