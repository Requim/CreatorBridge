package cn.cqxy.newec.brand.vo;

import cn.cqxy.newec.brand.entity.RichBrandSysUser;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

@Data
public class AuthUserInfoVo {
    private String token;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long userId;

    private String userName;

    private String userAccount;

    public static AuthUserInfoVo of(String token, RichBrandSysUser user) {
        AuthUserInfoVo vo = new AuthUserInfoVo();
        vo.setToken(token);
        if (user != null) {
            vo.setUserId(user.getId());
            vo.setUserName(user.getUserName());
            vo.setUserAccount(user.getAccount());
        }
        return vo;
    }
}
