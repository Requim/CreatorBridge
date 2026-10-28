package cn.cqxy.newec.config;

import cn.cqxy.newec.common.base.response.BaseEnums;
import cn.cqxy.newec.common.base.response.R;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * @author 12515
 * @version 1.0
 * @date 2026/1/7 14:43
 * @description: TODO
 */
@Component
public class CustomAuthenticationEntryPoint implements AuthenticationEntryPoint {
    // Jackson对象映射器（用于将错误响应转为JSON）
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException authException) throws IOException {
        // 1. 设置响应头（JSON格式、编码）
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED); // 401状态码

        // 2. 构建自定义错误响应
        //R.fail(BaseEnums.UN_AUTHORIZATION);

        // 3. 将错误响应写入响应体
        response.getWriter().write(objectMapper.writeValueAsString(R.fail(BaseEnums.UN_AUTHORIZATION)));
    }
}
