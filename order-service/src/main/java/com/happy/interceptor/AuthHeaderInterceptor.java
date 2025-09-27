//package com.happy.order.interceptor;
//
//import feign.RequestInterceptor;
//import feign.RequestTemplate;
//import jakarta.servlet.http.HttpServletRequest;
//import org.springframework.stereotype.Component;
//import org.springframework.web.context.request.RequestAttributes;
//import org.springframework.web.context.request.RequestContextHolder;
//import org.springframework.web.context.request.ServletRequestAttributes;
//
///**
// * ✅ 这个拦截器的作用：
// *
// * 每次你调用 UserClient 时
// * Feign 会自动执行这个 apply 方法
// * 把当前请求的 X-Auth-User 等头，自动加到远程调用的请求中
// */
//@Component
//public class AuthHeaderInterceptor implements RequestInterceptor {
//
//    @Override
//    public void apply(RequestTemplate template) {
//        // 1. 获取当前请求的 Header（来自网关）
//        RequestAttributes requestAttributes = RequestContextHolder.getRequestAttributes();
//        if (requestAttributes instanceof ServletRequestAttributes) {
//            HttpServletRequest request = ((ServletRequestAttributes) requestAttributes).getRequest();
//
//            // 2. 获取我们关心的 Header
//            String user = request.getHeader("X-Auth-User");
//            String roles = request.getHeader("X-Auth-Roles"); // 可选：角色
//            // 其他你需要透传的 header...
//
//            // 3. 把这些 Header 加到 Feign 调用中
//            if (user != null) {
//                template.header("X-Auth-User", user);
//            }
//            if (roles != null) {
//                template.header("X-Auth-Roles", roles);
//            }
//        }
//    }
//}