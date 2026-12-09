package org.example.zhiku.config;

import org.example.zhiku.interceptor.JwtInterceptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {
    @Autowired
    private JwtInterceptor jwtInterceptor;

    @Value("${file.storage.base_path}")
    private String basePath;


    //配置拦截器
    @Override
    public void addInterceptors(InterceptorRegistry registry){
        // 原错误代码：整个 registry.addInterceptor(jwtInterceptor) 被注释。
        // 为什么改：拦截器没有注册，意味着 JWT 校验代码即使写对了也不会执行。
        // 改完后：除登录、注册、公开封面和错误页外，接口都会先经过 JWT 校验。
        registry.addInterceptor(jwtInterceptor)
                .addPathPatterns("/**")
                .excludePathPatterns(
                        "/Login",
                        "/Register",
                        "/covers/**",
                        "/error"
                );
    }

    //配置静态资源
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry){
        registry.addResourceHandler("/covers/**")
                .addResourceLocations("file:" + basePath + "/covers/");
    }

    //配置跨域请求
//    @Override
//    public void addCorsMappings(CorsRegistry registry) {
//        registry.addMapping("/**")
//                .allowedOriginPatterns("*")
//                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
//                .allowedHeaders("*")
//                .allowCredentials(true);
//    }
}
