package com.happy.config;

import feign.Feign;
import feign.RequestInterceptor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import javax.servlet.http.HttpServletRequest;
import java.util.Arrays;
import java.util.List;

// 这个配置的作用是：feign调用的服务之间实现数据透传
@Configuration
@ConditionalOnClass(Feign.class)
@EnableConfigurationProperties
public class FeignAutoConfiguration {

    private static final List<String> HEADERS_TO_PROPAGATE = Arrays.asList(
            "X-Auth-User",
            "X-Auth-Roles",
            "X-Request-Id",
            "X-Trace-Id",
            "Authorization"
    );

    @Bean
    @ConditionalOnMissingBean // 避免重复注册
    public RequestInterceptor requestInterceptor() {
        return template -> {
            ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attributes == null) return;

            HttpServletRequest request = attributes.getRequest();

            // 自动透传指定 Header
            HEADERS_TO_PROPAGATE.forEach(headerName -> {
                String value = request.getHeader(headerName);
                if (value != null && !value.isEmpty()) {
                    template.header(headerName, value);
                }
            });

            // 如果没有 X-Request-Id，生成一个
            if (request.getHeader("X-Request-Id") == null) {
                template.header("X-Request-Id", java.util.UUID.randomUUID().toString());
            }
        };
    }
}
