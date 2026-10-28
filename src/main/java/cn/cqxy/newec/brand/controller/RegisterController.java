package cn.cqxy.newec.brand.controller;

import cn.cqxy.newec.brand.bo.RegisterRequest;
import cn.cqxy.newec.brand.entity.RichBrandSysUser;
import cn.cqxy.newec.brand.service.impl.RichBrandSysUserServiceImpl;
import cn.cqxy.newec.utils.JwtUtil;
import cn.cqxy.newec.brand.vo.AuthUserInfoVo;
import cn.cqxy.newec.common.base.response.BaseEnums;
import cn.cqxy.newec.common.base.response.R;
import cn.hutool.core.util.StrUtil;
import jakarta.annotation.Resource;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 系统用户注册
 */
@RestController
@RequestMapping("/brand/auth")
public class RegisterController {

    @Resource
    private RichBrandSysUserServiceImpl richBrandSysUserService;

    @Resource
    private PasswordEncoder passwordEncoder;

    @Resource
    private JwtUtil jwtUtil;

    @PostMapping("/register")
    public R<AuthUserInfoVo> register(@RequestBody RegisterRequest request) {
        if (request == null) {
            return R.fail(BaseEnums.FAILURE_PARAMS, "参数不能为空", null);
        }

        if (StrUtil.isBlank(request.getNickname())) {
            return R.fail(BaseEnums.FAILURE_PARAMS, "用户名不能为空", null);
        }
        if (StrUtil.isBlank(request.getPhone())) {
            return R.fail(BaseEnums.FAILURE_PARAMS, "手机号不能为空", null);
        }
        if (StrUtil.isBlank(request.getPassword())) {
            return R.fail(BaseEnums.FAILURE_PARAMS, "密码不能为空", null);
        }
        if (StrUtil.isBlank(request.getConfirmPassword())) {
            return R.fail(BaseEnums.FAILURE_PARAMS, "确认密码不能为空", null);
        }

        String nickname = request.getNickname().trim();
        String phone = request.getPhone().trim();
        String password = request.getPassword();
        String confirmPassword = request.getConfirmPassword();

        if (!phone.matches("^\\d{11}$") || phone.startsWith("12")) {
            return R.fail(BaseEnums.FAILURE_PARAMS, "手机号格式不正确", null);
        }

        if (!password.equals(confirmPassword)) {
            return R.fail(BaseEnums.FAILURE_PARAMS, "两次密码不一致", null);
        }

        try {
            richBrandSysUserService.getUserByAccount(phone);
            return R.fail(BaseEnums.FAILURE_EXIST, "手机号已注册", null);
        } catch (Exception ignored) {
        }

        RichBrandSysUser user = new RichBrandSysUser();
        user.setAccount(phone);
        user.setUserName(nickname);
        user.setPassword(passwordEncoder.encode(password));

        boolean success = richBrandSysUserService.save(user);
        if (!success) {
            return R.fail(BaseEnums.FAILURE, "注册失败", null);
        }

        String token = jwtUtil.generateToken(user);
        return R.ok("注册成功", AuthUserInfoVo.of(token, user));
    }
}
