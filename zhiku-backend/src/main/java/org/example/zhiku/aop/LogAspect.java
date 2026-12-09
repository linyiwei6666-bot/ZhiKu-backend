package org.example.zhiku.aop;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.example.zhiku.common.dao.OperationLogMapper;
import org.example.zhiku.common.entity.OperationLog;
import org.example.zhiku.interceptor.JwtInterceptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Aspect  //定义一个切面
@Component
public class LogAspect {
    private static final int MAX_PARAM_LENGTH = 2000;
    private static final int MAX_ERROR_LENGTH = 1000;

    @Autowired
    private OperationLogMapper operationLogMapper;
    @Autowired
    private ObjectMapper objectMapper;

    @Around("@annotation(logAnnotation)")
    public Object recordLog(ProceedingJoinPoint joinPoint, Log logAnnotation) throws Throwable {
        long start = System.currentTimeMillis();
        HttpServletRequest request = currentRequest();
        OperationLog operationLog = OperationLog.builder()
                .operation(logAnnotation.value())
                .method(joinPoint.getSignature().getDeclaringTypeName() + "." + joinPoint.getSignature().getName())
                .requestParam(buildRequestParam(joinPoint))
                .createdAt(LocalDateTime.now())
                .build();
        if (request != null) {
            operationLog.setRequestMethod(request.getMethod());
            operationLog.setRequestUrl(request.getRequestURI());
            operationLog.setIp(resolveIp(request));
            Object userId = request.getAttribute(JwtInterceptor.USER_ID_ATTRIBUTE);
            if (userId instanceof Long id) {
                operationLog.setUserId(id);
            }
        }

        try {
            Object result = joinPoint.proceed();
            operationLog.setResult("SUCCESS");
            return result;
        } catch (Throwable e) {
            operationLog.setResult("FAIL");
            operationLog.setErrorMessage(abbreviate(e.getMessage(), MAX_ERROR_LENGTH));
            throw e;
        } finally {
            operationLog.setCostTime(System.currentTimeMillis() - start);
            try {
                operationLogMapper.insert(operationLog);
            } catch (Exception e) {
                log.warn("写入操作日志失败: {}", e.getMessage());
            }
        }
    }

    private HttpServletRequest currentRequest() {
        if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes)) {
            return null;
        }
        return attributes.getRequest();
    }

    private String buildRequestParam(ProceedingJoinPoint joinPoint) {
        try {
            MethodSignature signature = (MethodSignature) joinPoint.getSignature();
            String[] names = signature.getParameterNames();
            Object[] args = joinPoint.getArgs();
            List<Object> safeArgs = new ArrayList<>();
            for (int i = 0; i < args.length; i++) {
                Object arg = args[i];
                String name = names != null && i < names.length ? names[i] : "arg" + i;
                if (arg instanceof HttpServletRequest || arg instanceof MultipartFile) {
                    if (arg instanceof MultipartFile file) {
                        Map<String, Object> fileInfo = new LinkedHashMap<>();
                        fileInfo.put("parameter", name);
                        fileInfo.put("originalFilename", file.getOriginalFilename());
                        fileInfo.put("size", file.getSize());
                        safeArgs.add(fileInfo);
                    }
                    continue;
                }
                safeArgs.add(maskSensitive(arg));
            }
            return abbreviate(objectMapper.writeValueAsString(safeArgs), MAX_PARAM_LENGTH);
        } catch (Exception e) {
            return "unavailable";
        }
    }

    @SuppressWarnings("unchecked")
    private Object maskSensitive(Object arg) {
        if (arg == null) {
            return null;
        }
        try {
            if (arg.getClass().getName().startsWith("org.example.zhiku.DTO")) {
                Map<String, Object> map = objectMapper.convertValue(arg, Map.class);
                for (String key : List.of("password", "pd_again", "pdAgain")) {
                    if (map.containsKey(key) && map.get(key) != null) {
                        map.put(key, "******");
                    }
                }
                return map;
            }
        } catch (Exception ignored) {
        }
        return arg;
    }

    private String resolveIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    private String abbreviate(String text, int max) {
        if (text == null) {
            return null;
        }
        return text.length() <= max ? text : text.substring(0, max);
    }
}
