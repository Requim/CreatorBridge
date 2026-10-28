package cn.cqxy.newec.utils;

import cn.cqxy.newec.brand.entity.RichBrandSysUser;
import cn.hutool.crypto.digest.DigestUtil;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import jakarta.annotation.Resource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;

import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

/**
 * @author 12515
 * @version 1.0
 * @date 2026/1/7 10:11
 * @description: TODO
 */
@Component
public class JwtUtil {
    @Value("${jwt.secret}")
    private String secret;

    @Value("${jwt.expiration}")
    private long expiration;

    @Value("${jwt.renew-threshold:600000}")
    private long renewThreshold;

    @Resource
    private RedisUtil redisUtil;

    // 从Token提取账号
    public String extractUsername(String token) {
        return extractClaim(token, Claims::getSubject);
    }

    // 从Token提取过期时间
    public Date extractExpiration(String token) {
        return extractClaim(token, Claims::getExpiration);
    }

    public long getRemainingTime(String token) {
        return extractExpiration(token).getTime() - System.currentTimeMillis();
    }

    // 通用提取Claim方法
    public <T> T extractClaim(String token, Function<Claims, T> claimsResolver) {
        final Claims claims = extractAllClaims(token);
        return claimsResolver.apply(claims);
    }

    // 提取所有Claim
    private Claims extractAllClaims(String token) {
        return Jwts.parserBuilder()
                .setSigningKey(secret.getBytes())
                .build()
                .parseClaimsJws(token)
                .getBody();
    }

    // 判断Token是否过期
    private Boolean isTokenExpired(String token) {
        return extractExpiration(token).before(new Date());
    }

    // 生成Token
    public String generateToken(RichBrandSysUser userDetails) {
        Map<String, Object> claims = buildClaims(userDetails);
        String token = createToken(claims, userDetails.getUsername());
        String accountHash = DigestUtil.md5Hex(userDetails.getUsername());
        // 缓存Token-账号关联（过期时间与Token一致）
        redisUtil.set("rich:"+token, userDetails.getId().toString()+"_"+userDetails.getUsername(), expiration, TimeUnit.MILLISECONDS);
        // 防重复登录：缓存账号-Token关联
        redisUtil.set("rich:USER_TOKEN:" + accountHash, token, expiration, TimeUnit.MILLISECONDS);

        return token;
    }

    // 创建Token
    public String renewTokenIfNecessary(String token, RichBrandSysUser userDetails) {
        long remainingTime = getRemainingTime(token);
        if (remainingTime <= 0 || remainingTime > renewThreshold) {
            return null;
        }

        String newToken = createToken(buildClaims(userDetails), userDetails.getUsername());
        String accountHash = DigestUtil.md5Hex(userDetails.getUsername());
        redisUtil.set("rich:"+newToken, userDetails.getId().toString()+"_"+userDetails.getUsername(), expiration, TimeUnit.MILLISECONDS);
        redisUtil.set("rich:USER_TOKEN:" + accountHash, newToken, expiration, TimeUnit.MILLISECONDS);
        redisUtil.delete("rich:" + token);
        return newToken;
    }

    private String createToken(Map<String, Object> claims, String subject) {
        return Jwts.builder()
                .setClaims(claims)
                .setSubject(subject)
                .setIssuedAt(new Date(System.currentTimeMillis()))
                .setExpiration(new Date(System.currentTimeMillis() + expiration))
                .signWith(SignatureAlgorithm.HS256, secret.getBytes())
                .compact();
    }

    private Map<String, Object> buildClaims(RichBrandSysUser userDetails) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("userId", userDetails.getId());
        claims.put("id", userDetails.getId());
        claims.put("account", userDetails.getUsername());
        claims.put("userName", userDetails.getUserName());
        return claims;
    }

    // 验证Token有效性
    public Boolean validateToken(String token, UserDetails userDetails) {
        final String username = extractUsername(token);
        // 账号匹配 + Token未过期 + 不在黑名单
        return (username.equals(userDetails.getUsername())
                && !isTokenExpired(token)
                && !redisUtil.hasKey("rich:BLACKLIST:" + token));
    }

    // 失效Token（加入黑名单）
    public void invalidateToken(String token) {
        // 计算Token剩余有效期
        long remainingTime = extractExpiration(token).getTime() - System.currentTimeMillis();
        if (remainingTime > 0) {
            redisUtil.set("rich:BLACKLIST:" + token, "invalid", remainingTime, TimeUnit.MILLISECONDS);
        }

        // 删除关联缓存
        String account = (String) redisUtil.get("rich:"+token);
        if (account != null) {
            String accountHash = DigestUtil.md5Hex(account);
            redisUtil.delete("rich:USER_TOKEN:" + accountHash);
        }
        redisUtil.delete("rich:"+token);
    }

    // 获取账号已登录的Token（防重复登录）
    public String getExistingToken(String account) {
        String accountHash = DigestUtil.md5Hex(account);
        return (String) redisUtil.get("rich:USER_TOKEN:" + accountHash);
    }


}
