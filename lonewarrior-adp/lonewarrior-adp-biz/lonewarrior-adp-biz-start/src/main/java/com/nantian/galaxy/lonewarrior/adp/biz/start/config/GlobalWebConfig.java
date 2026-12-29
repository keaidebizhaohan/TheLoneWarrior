package com.nantian.galaxy.lonewarrior.adp.biz.start.config;

import com.nantian.galaxy.lonewarrior.adp.biz.adapter.interceptor.ServerVersionInterceptor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Start 层全局跨域与 HTTP 协议拦截器注册配置。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Configuration
public class GlobalWebConfig implements WebMvcConfigurer {

    private final ServerVersionInterceptor serverVersionInterceptor;

    public GlobalWebConfig(ServerVersionInterceptor serverVersionInterceptor) {
        this.serverVersionInterceptor = serverVersionInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(serverVersionInterceptor).addPathPatterns("/api/**");
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/**")
                .allowedOriginPatterns("*")
                .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .exposedHeaders("Server-Version", "X-Engine-Upstream", "X-Sticky-Route-Key")
                .allowCredentials(true);
    }
}
