package cn.cqxy.newec.config;

import cn.cqxy.newec.filter.ApiExistsFilter;
import cn.cqxy.newec.filter.JwtAuthenticationFilter;
import jakarta.annotation.Resource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.Arrays;

/**
 * @author 12515
 * @version 1.0
 * @date 2026/1/7 10:06
 * @description: TODO
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {
    @Resource
    private JwtAuthenticationFilter jwtAuthFilter;
    @Resource
    private UserDetailsService userDetailsService;
    // 注入自定义认证入口点
    @Resource
    private CustomAuthenticationEntryPoint customAuthenticationEntryPoint;
    // 在 SecurityConfig 中注入并配置
    @Resource
    private ApiExistsFilter apiExistsFilter;
    // 密码加密器
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    // 认证管理器
    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    // 安全过滤链
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        // 核心：将接口存在性过滤器添加到 Security 过滤器链最前面
        http.addFilterBefore(apiExistsFilter, UsernamePasswordAuthenticationFilter.class);
        http
                // 关闭CSRF（前后端分离场景）
                .csrf(csrf -> csrf.disable())
                // 核心1：配置CORS，放行OPTIONS预检请求（避免跨域+401冲突）
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                // 授权规则
                .authorizeHttpRequests(auth -> auth
                        // 核心2：放行所有OPTIONS请求（预检请求）
                        .requestMatchers(org.springframework.http.HttpMethod.OPTIONS, "/**").permitAll()
                        // 登录/退出接口白名单
                        .requestMatchers("/brand/auth/**").permitAll()
                        .requestMatchers("/api_client/**").permitAll()
                        // 核心3：只对「存在的受保护接口」要求认证，而非所有接口
                        // （让不存在的接口先通过Security，走到MVC触发404）
                        .anyRequest().authenticated()
                )
                // 无状态会话（不创建Session）
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                // 核心：配置自定义认证入口点（处理未登录）
                .exceptionHandling(ex ->
                        ex.authenticationEntryPoint(customAuthenticationEntryPoint))
                // 添加JWT过滤器
                .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    // 配置CORS，放行OPTIONS请求
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        // 允许前端域名（生产环境替换为真实域名）
        configuration.setAllowedOriginPatterns(Arrays.asList("*"));
        configuration.setAllowedMethods(Arrays.asList("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(Arrays.asList("Authorization", "Content-Type"));
        configuration.setExposedHeaders(Arrays.asList("Authorization"));
        configuration.setAllowCredentials(true);
        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }




}
