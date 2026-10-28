package cn.cqxy.newec.filter;

import cn.cqxy.newec.brand.entity.RichBrandSysUser;
import cn.cqxy.newec.brand.service.impl.RichBrandSysUserServiceImpl;
import cn.cqxy.newec.utils.JwtUtil;
import cn.cqxy.newec.utils.RedisUtil;
import cn.cqxy.newec.common.base.response.BaseEnums;
import cn.cqxy.newec.common.base.response.R;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.MalformedJwtException;
import jakarta.annotation.Resource;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * @author 12515
 * @version 1.0
 * @date 2026/1/7 10:14
 * @description: TODO
 */
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {
    @Resource
    private JwtUtil jwtUtil;
    @Resource
    private UserDetailsService userDetailsService;
    @Resource
    private RedisUtil redisUtil;
    private final ObjectMapper objectMapper = new ObjectMapper();
    @Resource
    RichBrandSysUserServiceImpl userService;
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        // 从请求头获取Token（格式：Bearer <token>）
        final String authHeader = request.getHeader("Authorization");
        final String jwt;
        final String account;

        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            chain.doFilter(request, response);
            return;
        }
        try {
            // 提取Token
            jwt = authHeader.substring(7);

            // 检查Token是否在黑名单
            if (redisUtil.hasKey("BLACKLIST:" + jwt)) {
                chain.doFilter(request, response);
                return;
            }

            // 提取账号
            account = jwtUtil.extractUsername(jwt);

            // 账号存在且未认证
            if (account != null && SecurityContextHolder.getContext().getAuthentication() == null) {
              //  UserDetails userDetails = this.userDetailsService.loadUserByUsername(account);
                RichBrandSysUser user=userService.getUserByAccount(account);
                // 验证Token
                if (jwtUtil.validateToken(jwt, user)) {

                    //RichBrandSysUser user=null ;// getUserFromRedis(account); // 你的逻辑

                    UsernamePasswordAuthenticationToken auth =
                            new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities());
                    auth.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));

                    // 存入 SecurityContext
                    SecurityContextHolder.getContext().setAuthentication(auth);

                    String renewedToken = jwtUtil.renewTokenIfNecessary(jwt, user);
                    if (renewedToken != null) {
                        response.setHeader("Authorization", "Bearer " + renewedToken);
                        response.setHeader("X-Token-Renewed", "true");
                    }

//                    UsernamePasswordAuthenticationToken authToken = new UsernamePasswordAuthenticationToken(
//                            userDetails, null, userDetails.getAuthorities());
//                    authToken.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                    // 存入Security上下文
                    //SecurityContextHolder.getContext().setAuthentication(authToken);
                }
            }

            chain.doFilter(request, response);

        } catch (ExpiredJwtException e) {
            // Token过期
            sendErrorResponse(response, request, R.fail(BaseEnums.UN_AUTHORIZATION,"登录过期"));
        } catch (MalformedJwtException | IllegalArgumentException e) {
            // Token格式错误/无效
            sendErrorResponse(response, request, R.fail(BaseEnums.UN_AUTHORIZATION,"Token签名错误"));
        }
    }

    /**
     * 发送自定义错误响应
     */
    private void sendErrorResponse(HttpServletResponse response, HttpServletRequest request,
                                   R errorResponse) throws IOException {
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.getWriter().write(objectMapper.writeValueAsString(errorResponse));
    }

    // 核心修改2：跳过OPTIONS请求（避免预检请求被拦截）
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) throws ServletException {
        String path = request.getRequestURI();
        return org.springframework.http.HttpMethod.OPTIONS.name().equals(request.getMethod())
                || path.startsWith("/brand/auth/")
                || path.startsWith("/api_client/");
    }
}
