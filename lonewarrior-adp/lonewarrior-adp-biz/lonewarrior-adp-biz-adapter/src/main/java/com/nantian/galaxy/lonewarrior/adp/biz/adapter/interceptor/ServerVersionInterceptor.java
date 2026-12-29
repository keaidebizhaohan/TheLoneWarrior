package com.nantian.galaxy.lonewarrior.adp.biz.adapter.interceptor;

import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.common.AdpConstants;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 统一在 HTTP 响应头写入 Server-Version 的协议拦截器（URL 路径不携带版本号）。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Component
public class ServerVersionInterceptor implements HandlerInterceptor {

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        response.setHeader(AdpConstants.HEADER_SERVER_VERSION, AdpConstants.SERVER_VERSION_V1);
        return true;
    }
}
