package cn.cqxy.newec.brand.bo;

import java.io.Serializable;
import lombok.Data;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableLogic;
import org.springframework.format.annotation.DateTimeFormat;
import com.fasterxml.jackson.annotation.JsonFormat;

@Data
public class RichBrandSysUserQuery implements Serializable {
    private static final long serialVersionUID = 147921875123027740L;
/**
     * 主键
     */    private Long id;
/**
     * 登录账号
     */    private String account;
/**
     * 加密密码
     */    private String password;
/**
     * 用户名称
     */    private String userName;



}

