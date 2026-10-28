package cn.cqxy.newec.brand.vo;

import java.io.Serializable;

import cn.cqxy.newec.common.base.mvc.Vo;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

@Data
public class RichBrandSysUserVo extends Vo implements Serializable {
    private static final long serialVersionUID = 210205738102695951L;
    /**
     * 主键
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;
    /**
     * 登录账号
     */
    private String account;
    /**
     * 加密密码
     */
    private String password;
    /**
     * 用户名称
     */
    private String userName;


}

