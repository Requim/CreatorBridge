package cn.cqxy.newec.business.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.io.Serializable;
import java.util.Date;

/**
 * 三段式话术库实体类
 * 对应数据库表: ec_hk_msg_three
 */
@Data
@TableName("ec_hk_msg_three")
public class EcHkMsgThree implements Serializable {

    private static final long serialVersionUID = 635448751324791L;

    /**
     * id
     */
    @TableId(value = "script_atid")
    private String scriptAtid;

    /**
     * 所属公司
     */
    @TableField("uid")
    private String belongUid;

    /**
     * 平台类型
     */
    @TableField("account_type")
    private String accountType;

    /**
     * 创建时间
     */
    @TableField("create_time")
    private Date createTime;

    /**
     * 调用次数
     */
    @TableField("get_count")
    private Integer getCount;

    /**
     * 是否删除 (0: 未删除, 1: 已删除)
     */
    @TableField("is_delete")
    private Integer isDelete;

    /**
     * 话术1
     */
    @TableField("part1")
    private String part1;

    /**
     * 话术2
     */
    @TableField("part2")
    private String part2;

    /**
     * 话术3
     */
    @TableField("part3")
    private String part3;

    /**
     * 用于ai生成话术库 (0: 否, 1: 是？根据业务确认)
     */
    @TableField("not_use")
    private Integer notUse;
}
