package org.example.zhiku.interceptor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.example.zhiku.common.enums.ErrorCode;
import org.example.zhiku.common.exception.BusinessException;
import org.example.zhiku.utils.JwtUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
public class JwtInterceptor implements HandlerInterceptor {

    public static final String USER_ID_ATTRIBUTE = "userId";

    @Autowired
    private JwtUtil jwtUtil;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        // 原错误代码：
        // if ("OPTIONS".equalsIgnoreCase(response.getHeader(request.getMethod()))){
        //     return true;
        // }
        // 为什么改：预检请求的方法应该直接从 request.getMethod() 获取，response.getHeader() 是读取响应头，
        // 用它判断 HTTP 方法本身就是错误的。
        // 改完后：浏览器的 CORS OPTIONS 预检请求可以正常通过。
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }

        String token = request.getHeader("Authorization");

        if (token == null || token.isBlank()) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }

        // 同时兼容前端传原始 token 和标准的 "Bearer token" 格式。
        if (token.startsWith("Bearer ")) {
            token = token.substring(7).trim();
        }

        try {
            Long userId = jwtUtil.getUserIdIfValid(token);
            request.setAttribute(USER_ID_ATTRIBUTE, userId);
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.INVALID);
        }

        // 原错误代码：
        // if (jwtUtil.validateToken(token)){
        //     throw new BusinessException(ErrorCode.INVALID);
        // }
        // 为什么改：原代码把“验证成功”写成了“验证失败”。validateToken=true 时反而抛异常。
        // 改完后：有效 token 正常进入 Controller，无效/过期/被 Redis 删除的 token 会被拦截。
        return true;
    }
}
