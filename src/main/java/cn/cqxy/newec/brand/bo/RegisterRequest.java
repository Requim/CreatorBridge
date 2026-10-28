package cn.cqxy.newec.brand.bo;

import lombok.Data;

/**
 * 系统用户注册请求
 */
@Data
public class RegisterRequest {
    /**
     * 昵称
     */
    private String nickname;

    /**
     * 电话/账号
     */
    private String phone;

    /**
     * 密码
     */
    private String password;

    /**
     * 确认密码
     */
    private String confirmPassword;
}
