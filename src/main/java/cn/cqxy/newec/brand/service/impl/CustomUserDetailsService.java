package cn.cqxy.newec.brand.service.impl;

import cn.cqxy.newec.brand.entity.RichBrandSysUser;
import cn.cqxy.newec.brand.mapper.RichBrandSysUserMapper;
import cn.cqxy.newec.utils.RedisUtil;
import cn.hutool.json.JSONUtil;
import jakarta.annotation.Resource;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.concurrent.TimeUnit;

/**
 * @author 12515
 * @version 1.0
 * @date 2026/1/7 10:16
 * @description: TODO
 */
@Service
public class CustomUserDetailsService implements UserDetailsService {
    @Resource
    private RichBrandSysUserMapper richSysUserMapper;
    @Resource
    private RedisUtil redisUtil;

    @Override
    public UserDetails loadUserByUsername(String account) throws UsernameNotFoundException {
        // 1. 先查Redis缓存
        Object object = redisUtil.get("rich:USER_INFO:" + account);
        RichBrandSysUser user=null;
        if (object != null) {
             user = JSONUtil.toBean(JSONUtil.toJsonStr(object), RichBrandSysUser.class);
            if (user != null) {
                return user;
            }
        }


        // 2. 缓存未命中，查数据库
        Optional<RichBrandSysUser> userOptional = richSysUserMapper.selectByAccount(account);
        user = userOptional.orElseThrow(() -> new UsernameNotFoundException("用户不存在：" + account));
        // 3. 存入Redis缓存（30分钟过期）
        redisUtil.set("rich:USER_INFO:" + account, user, 30, TimeUnit.MINUTES);

        return user;
    }
}
