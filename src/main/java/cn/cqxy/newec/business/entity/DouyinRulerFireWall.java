package cn.cqxy.newec.business.entity;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.io.Serializable;
import java.util.Date;

/**
 * 抖音规则防火墙实体类
 */
@Data
@TableName("douyin_ruler_fire_wall")
public class DouyinRulerFireWall implements Serializable {

    private static final long serialVersionUID = 132578946213546L;

    /**
     * 自增主键
     */
    @TableId(value = "drfw_id", type = IdType.AUTO)
    @JsonSerialize(using = ToStringSerializer.class) // 防止前端 JS 精度丢失
    private Long drfwId;

    /**
     * 所属公司
     */
    @TableField("belong_uid")
    private String belongUid;

    /**
     * 平台类型
     */
    @TableField("account_type")
    private String accountType;

    /**
     * 规则适用类型
     */
    @TableField("ruler_type")
    private String rulerType;

    /**
     * 规则详情
     */
    @TableField("ruler")
    private String ruler;

    /**
     * 原因/说明
     */
    @TableField("reason")
    private String reason;

    /**
     * 创建时间
     */
    @TableField("create_time")
    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date createTime;
}
