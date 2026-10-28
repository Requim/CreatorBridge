package cn.cqxy.newec.brand.entity.account;

import java.io.Serializable;

import cn.cqxy.newec.common.base.mvc.BaseEntity;
import lombok.Data;
import com.baomidou.mybatisplus.annotation.TableField;

/**
 * 品宣账号矩阵表(RichBrandAccount)实体类
 *
 * @author TGH
 * @since 2025-12-22 18:58:43
 */
@Data
public class RichBrandAccount extends BaseEntity implements Serializable {
    private static final long serialVersionUID = 628876116527367314L;

    /**
     * 平台类型，如: kuaishou, douyin
     */
    @TableField("platform_type")
    private String platformType;
    /**
     * 用户头像URL
     */
    @TableField("avatar_url")
    private String avatarUrl;

    @TableField("avatar_image")
    private String avatarImage;
    /**
     * 平台用户ID
     */
    @TableField("user_id")
    private String userId;
    /**
     * 平台用户名
     */
    @TableField("user_name")
    private String userName;
    /**
     * 粉丝数
     */
    @TableField("fans")
    private Long fans;

    /**
     * 账号类型(0:普通账号,1:企业账号)
     */
    @TableField("account_type")
    private String accountType;


    /**
     * 发布权限(0:失败,1:正常)
     */
    @TableField("publish_status")
    private Integer publishStatus;
    /**
     * 任务状态(0:请重新登录,1:发布视频)
     */
    @TableField("task_status")
    private Integer taskStatus;
    /**
     * 登录Cookie
     */
    @TableField("cookie")
    private String cookie;

    @TableField("mobile")
    private String mobile;

    /**
     * 特殊数据(每个平台)
     */
    @TableField("special_data")
    private String specialData;

    /**
     * 较昨日新增粉丝数
     */
    @TableField("fans_inc")
    private Long fansInc;
}
