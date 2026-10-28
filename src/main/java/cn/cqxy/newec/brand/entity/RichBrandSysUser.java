package cn.cqxy.newec.brand.entity;

import java.util.Collection;
import java.util.Collections;

import cn.cqxy.newec.common.base.mvc.BaseEntity;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;
import com.baomidou.mybatisplus.annotation.TableField;
import lombok.EqualsAndHashCode;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/**
 * 系统用户表(RichBrandSysUser)实体类
 *
 * @author TGH
 * @since 2026-01-07 09:42:20
 */
@EqualsAndHashCode(callSuper = true)
@JsonIgnoreProperties(ignoreUnknown = true)
@Data
public class RichBrandSysUser extends BaseEntity implements UserDetails {
    // private static final long serialVersionUID = -70961470830245275L;

    /**
     * 登录账号
     */
    @TableField("account")
    private String account;
    /**
     * 加密密码
     */
    @TableField("password")
    private String password;
    /**
     * 用户名称
     */
    @TableField("user_name")
    private String userName;



    @Override
    public String getPassword() {
        return password;
    }

    public String getUserName() {
        return this.userName;
    }

    @JsonIgnore
    // 核心：Spring Security登录账号取account字段
    @Override
    public String getUsername() {
        return this.account;
    }

    @JsonIgnore
    // UserDetails接口默认实现（无权限控制）
    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return Collections.emptyList();
    }
    @JsonIgnore
    @Override
    public boolean isAccountNonExpired() {
        return true;
    }
    @JsonIgnore
    @Override
    public boolean isAccountNonLocked() {
        return true;
    }
    @JsonIgnore
    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }
    @JsonIgnore
    @Override
    public boolean isEnabled() {
        return true;
    }
}

