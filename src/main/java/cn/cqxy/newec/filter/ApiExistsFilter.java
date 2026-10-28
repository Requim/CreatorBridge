package cn.cqxy.newec.filter;
import cn.cqxy.newec.common.base.response.BaseEnums;
import cn.cqxy.newec.common.base.response.R;
import cn.hutool.json.JSONUtil;
import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerExecutionChain;
import org.springframework.web.servlet.HandlerMapping;

import java.io.IOException;
import java.util.Map;
/**
 * @author 12515
 * @version 1.0
 * @date 2026/1/7 15:30
 * @description: TODO
 */
@Component
public class ApiExistsFilter implements Filter{
    @Autowired
    private HandlerMapping requestMappingHandlerMapping;

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse resp = (HttpServletResponse) response;

        // 1. 判断请求的接口是否存在
        try {
            // 尝试匹配请求映射，若匹配失败会抛出异常
            HandlerExecutionChain handler = requestMappingHandlerMapping.getHandler(req);
            if (handler == null) {
                // 匹配失败
                // 2. 接口不存在 → 直接返回404 JSON
                resp.setContentType("application/json;charset=UTF-8");
                resp.setStatus(HttpServletResponse.SC_NOT_FOUND);
                resp.getWriter().write(JSONUtil.toJsonStr(R.fail(BaseEnums.FAILURE_INTERFACE)) );
                return;
            }
            // 接口存在 → 继续执行过滤器链
            chain.doFilter(request, response);
        } catch (Exception e) {
            // 2. 接口不存在 → 直接返回404 JSON
            resp.setContentType("application/json;charset=UTF-8");
            resp.setStatus(HttpServletResponse.SC_NOT_FOUND);
            resp.getWriter().write(JSONUtil.toJsonStr(R.fail(BaseEnums.FAILURE_INTERFACE)) );
            return;
        }
    }


}
