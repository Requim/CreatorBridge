package cn.cqxy.newec.business.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.io.Serializable;
import java.util.Date;

/**
 * 话术库实体类
 * 对应数据库表: chat_script_library
 */
@Data
@TableName("chat_script_library")
public class ChatScriptLibrary implements Serializable {

    private static final long serialVersionUID = 235468751324791L;

    /**
     * 自增id
     */
    @TableId(value = "script_atid", type = IdType.AUTO)
    private Integer scriptAtid;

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
     * 创建时间
     */
    @TableField("create_time")
    private Date createTime;

    /**
     * 上传人
     */
    @TableField("up_man")
    private String upMan;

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
     * 话术
     */
    @TableField("chat_script")
    private String chatScript;

    /**
     * 用于ai生成话术库 (0: 否, 1: 是？根据业务确认)
     */
    @TableField("not_use")
    private Integer notUse;

    /**
     * 被风控停用的依据-drfw_id 关联douyin_ruler_fire_wall 感觉没啥用
     */
    @TableField("band_drfw_id")
    private Integer bandDrfwId;
}
