package cn.cqxy.newec.brand.controller;

import cn.cqxy.newec.brand.bo.LoginRequest;
import cn.cqxy.newec.brand.entity.RichBrandSysUser;
import cn.cqxy.newec.brand.service.impl.RichBrandSysUserServiceImpl;
import cn.cqxy.newec.common.PublicEnums;
import cn.cqxy.newec.utils.JwtUtil;
import cn.cqxy.newec.utils.RedisUtil;
import cn.cqxy.newec.common.base.response.BaseEnums;
import cn.cqxy.newec.common.base.response.R;
import cn.cqxy.newec.utils.SecurityUtil;
import cn.hutool.core.util.StrUtil;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.IOException;
import java.net.URI;
import java.util.HashMap;

/**
 * @author 12515
 * @version 1.0
 * @date 2026/1/7 10:19
 * @description: TODO
 */
@Slf4j
@RestController
@RequestMapping("/brand/auth")
public class AuthController {

    @Resource
    private AuthenticationManager authenticationManager;
    @Resource
    private UserDetailsService userDetailsService;
    @Resource
    private JwtUtil jwtUtil;
    @Resource
    private RichBrandSysUserServiceImpl richSysUserService;
    @Resource
    private RedisUtil redisUtil;
    @Value("${system.autoLoginRedirectUrl}")
    private String autoLoginRedirectUrl;
    @Value("${system.geoAutoLoginRedirectUrl:http://fxiaoyigeotest.cqxy-ai.com/}")
    private String geoAutoLoginRedirectUrl;
    // 登录接口
    @PostMapping("/login")
    public R<HashMap<String, Object>> login(@RequestBody LoginRequest request, HttpServletResponse response) {
        if (request == null || StrUtil.isBlank(request.getAccount()) || StrUtil.isBlank(request.getPassword())) {
            return R.fail(BaseEnums.FAILURE_PARAMS, "账号或密码不能为空");
        }
        // 1. 认证账号密码
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.getAccount(), request.getPassword())
        );

        // 2. 检查是否已登录，失效旧Token
//        String existingToken = jwtUtil.getExistingToken(request.getAccount());
//        if (existingToken != null) {
//            jwtUtil.invalidateToken(existingToken);
//        }

        // 3. 查询用户信息
        //final UserDetails userDetails = userDetailsService.loadUserByUsername(request.getAccount());

        RichBrandSysUser user = richSysUserService.getUserByAccount(request.getAccount());
        if (user == null) {
            return R.fail(BaseEnums.UN_AUTHORIZATION, "账号不存在");
        }
        // 4. 生成新Token
        final String token = jwtUtil.generateToken(user);
        response.setHeader("Authorization", "Bearer " + token);
        HashMap<String, Object> result = new HashMap<>();
        result.put("token", token);
        result.put("authorization", "Bearer " + token);
        if (user != null) {
            result.put("userName", user.getUserName());
            result.put("userId", user.getId());
            result.put("userAccount", user.getAccount());
        }
        return R.ok(result);
    }


    @GetMapping("/AutoLogin")
    public void AutoLogin(@RequestParam(value = "phone", required = true) String phone,
                                                @RequestParam(value = "type", required = true) String type, HttpServletResponse response) {
        //PublicEnums publicEnums = PublicEnums.LoginSoureType.valueOf(type);
        log.info("用户{}登录,type:{} ", phone, type);
        //如果手机号和type为null 就返回错误
        if (StrUtil.isBlank(phone) || StrUtil.isBlank(type)) {
            log.error("用户{}登录失败,手机号或type为空", phone);
            return ;
        }
        RichBrandSysUser user=null;
        try {
            user= richSysUserService.getUserByAccount(phone);
        }catch (Exception e){

        }

        if (user == null || StrUtil.isBlank(user.getAccount())){
            user = new RichBrandSysUser();
            user.setAccount(phone);
            user.setPassword(new BCryptPasswordEncoder().encode("123456"));
            user.setUserName(phone);
            user.setCreatedId(-1l);
            richSysUserService.save( user);
        }
        LoginRequest request = new LoginRequest();
        request.setAccount(phone);
        request.setPassword("123456");
        // 1. 认证账号密码
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.getAccount(), request.getPassword())
        );

       // RichBrandSysUser user = richSysUserService.getUserByAccount(request.getAccount());
        // 4. 生成新Token
        final String token = jwtUtil.generateToken(user);
        response.setHeader("Authorization", "Bearer " + token);
        HashMap<String, Object> result = new HashMap<>();
        result.put("token", token);
        result.put("authorization", "Bearer " + token);

            result.put("userName", user.getUserName());
            result.put("userId", user.getId());
            result.put("userAccount", user.getAccount());

       // String targetUrl = "http://your-frontend.com/home";

        // 使用 Spring 的 UriComponentsBuilder 自动处理编码和拼接 (推荐)
        String redirectUrl = UriComponentsBuilder.fromHttpUrl(autoLoginRedirectUrl)
                .queryParam("token", token)
                .queryParam("userName", user.getUserName())
                .queryParam("userId", user.getId())
                .queryParam("userAccount", user.getAccount())
                .build()
                .toUriString();
        // 5. 执行重定向
        try {
            log.info("重定向到{}", redirectUrl);
            response.sendRedirect(redirectUrl);
        } catch (IOException e) {
            log.error("重定向失败", e);
            throw new RuntimeException(e);
        }
    }


    @GetMapping("/AutoLoginGEO")
    public Object AutoLoginGEO(@RequestParam(value = "phone", required = true) String phone,
                          @RequestParam(value = "type", required = true) String type,
                          @RequestParam(value = "redirect", required = false) Boolean redirect,
                          HttpServletRequest httpRequest,
                          HttpServletResponse response) {
        //PublicEnums publicEnums = PublicEnums.LoginSoureType.valueOf(type);
        log.info("用户{}登录,type:{} ", phone, type);
        //如果手机号和type为null 就返回错误
        if (StrUtil.isBlank(phone) || StrUtil.isBlank(type)) {
            log.error("用户{}登录失败,手机号或type为空", phone);
            return R.fail("登录失败,手机号或type为空");
        }
        RichBrandSysUser user=null;
        try {
            user= richSysUserService.getUserByAccount(phone);
        }catch (Exception e){

        }

        if (user == null || StrUtil.isBlank(user.getAccount())){
            user = new RichBrandSysUser();
            user.setAccount(phone);
            user.setPassword(new BCryptPasswordEncoder().encode("123456"));
            user.setUserName(phone);
            user.setCreatedId(-1l);
            richSysUserService.save( user);
        }
        LoginRequest request = new LoginRequest();
        request.setAccount(phone);
        request.setPassword("123456");
        // 1. 认证账号密码
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.getAccount(), request.getPassword())
        );

        // RichBrandSysUser user = richSysUserService.getUserByAccount(request.getAccount());
        // 4. 生成新Token
        final String token = jwtUtil.generateToken(user);
        HashMap<String, Object> result = new HashMap<>();
        result.put("token", token);

        result.put("userName", user.getUserName());
        result.put("userId", user.getId());
        result.put("userAccount", user.getAccount());

        boolean shouldRedirect = Boolean.TRUE.equals(redirect)
                || (redirect == null && StrUtil.containsIgnoreCase(httpRequest.getHeader("Accept"), "text/html"));
        if (shouldRedirect) {
            String redirectUrl = UriComponentsBuilder.fromHttpUrl(geoAutoLoginRedirectUrl)
                    .queryParam("token", token)
                    .queryParam("userName", user.getUserName())
                    .queryParam("userId", user.getId())
                    .queryParam("userAccount", user.getAccount())
                    .build()
                    .toUriString();
            return ResponseEntity.status(HttpStatus.FOUND).location(URI.create(redirectUrl)).build();
        }

        response.setHeader("Authorization", "Bearer " + token);
        return R.ok(result);
    }


    @GetMapping("/userInfo")
    public R<HashMap<String, Object>> userInfo(@RequestHeader(value = "Authorization", required = false) String authHeader) {
        if (StrUtil.isBlank(authHeader) || !authHeader.startsWith("Bearer ")) {
            return R.fail(BaseEnums.UN_AUTHORIZATION, "Token格式错误");
        }

        String jwt = authHeader.substring(7);
        String account = jwtUtil.extractUsername(jwt);
        RichBrandSysUser user = richSysUserService.getUserByAccount(account);
        if (user == null) {
            return R.fail(BaseEnums.UN_AUTHORIZATION, "Token用户不存在");
        }

        HashMap<String, Object> result = new HashMap<>();
        result.put("userName", user.getUserName());
        result.put("userId", user.getId());
        result.put("userAccount", user.getAccount());
        return R.ok(result);
    }


    @GetMapping("/getUserId")
    public R<HashMap<String, Object>> getUserId(@RequestParam(value = "phone", required = true) String phone,
                          @RequestParam(value = "type", required = true) String type, HttpServletResponse response) {
        log.info("getUserId phone：{},type:{} ", phone, type);
        //如果手机号和type为null 就返回错误
        if (StrUtil.isBlank(phone) || StrUtil.isBlank(type)) {
            log.error("手机号或type为空", phone);
            return R.fail("手机号或type不能为空");
        }
        RichBrandSysUser user=null;
        try {
            user= richSysUserService.getUserByAccount(phone);
        }catch (Exception e){
           // log.error("getUserId 异常", e);
        }
        if (user == null || StrUtil.isBlank(user.getAccount())){
            user = new RichBrandSysUser();
            user.setAccount(phone);
            user.setPassword(new BCryptPasswordEncoder().encode("123456"));
            user.setUserName(phone);
            user.setCreatedId(-1l);
            richSysUserService.save( user);
        }
        HashMap<String, Object> result = new HashMap<>();
       // result.put("token", token);

        result.put("userName", user.getUserName());
        result.put("userId", user.getId());
        result.put("userAccount", user.getAccount());

        return R.ok(result);
    }

    // 退出登录接口
    @PostMapping("/logout")
    public R<String> logout(@RequestHeader("Authorization") String authHeader) {
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return R.fail(BaseEnums.FAILURE_PARAMS,"Token格式错误", null);
        }

        String jwt = authHeader.substring(7);
        jwtUtil.invalidateToken(jwt);

        return R.ok("退出登录成功", null);
    }

   //生成密码
    @GetMapping("/generatePassword")
    public R<String> generatePassword(@RequestParam String password) {
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
        // 生成 123456 的加密串
        String encodedPassword = encoder.encode("123456");
        System.out.println(encodedPassword);
        return R.ok(encodedPassword);
    }
}
