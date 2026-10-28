package cn.cqxy.newec.brand.service.impl;

import cn.cqxy.newec.brand.entity.RichBrandSysUser;
import cn.cqxy.newec.brand.mapper.RichBrandSysUserMapper;
import cn.cqxy.newec.brand.service.RichBrandSysUserService;
import cn.cqxy.newec.utils.RedisUtil;
import cn.cqxy.newec.brand.vo.RichBrandSysUserVo;
import cn.hutool.crypto.digest.DigestUtil;
import cn.hutool.json.JSONUtil;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.concurrent.TimeUnit;

/**
 * 系统用户表(RichBrandSysUser)表服务实现类
 *
 * @author makejava
 * @since 2026-01-07 09:42:20
 */
@Slf4j
@Service
public class RichBrandSysUserServiceImpl extends BaseServiceImpl<RichBrandSysUser, RichBrandSysUserVo> 
    implements RichBrandSysUserService {
    @Resource
    private RedisUtil redisUtil;
    @Resource
    private RichBrandSysUserMapper richSysUserMapper;
    public RichBrandSysUserServiceImpl(RichBrandSysUserMapper  mapper) {
        super(mapper);
    }

    public RichBrandSysUser getUserByAccount(String account) throws UsernameNotFoundException {
        // 校验入参，避免空指针
        if (account == null || account.trim().isEmpty()) {
            throw new UsernameNotFoundException("账号不能为空");
        }
        String cleanAccount = account.trim();

        // 优化点1：将中文账号MD5哈希，避免中文key的编码问题
        String accountHash = DigestUtil.md5Hex(cleanAccount);
        // 1. 先查Redis缓存

        RichBrandSysUser user=null;
        try {
            Object object = redisUtil.get("rich:USER_INFO:" + accountHash);
            if (object != null) {
                // 优化点2：增加反序列化异常捕获
                user = JSONUtil.toBean(JSONUtil.toJsonStr(object), RichBrandSysUser.class);
                if (user != null) {
                    log.info("从Redis缓存获取用户成功，账号：{}", cleanAccount);
                    return user;
                }
            }
        } catch (Exception e) {
            log.error("从Redis缓存读取用户失败，账号：{}，异常：{}", cleanAccount, e.getMessage(), e);
            // 缓存读取失败不影响主流程，继续查数据库
        }

        // 2. 缓存未命中，查数据库
        Optional<RichBrandSysUser> userOptional = richSysUserMapper.selectByAccount(account);
        user = userOptional.orElseThrow(() -> new UsernameNotFoundException("用户不存在：" + account));

        // 3. 存入Redis缓存（30分钟过期）
        redisUtil.set("rich:USER_INFO:" + accountHash, user, 30, TimeUnit.MINUTES);

        return user;
    }
}
