package com.happy.controller;

import com.happy.exception.BusinessException;
import com.happy.result.GlobalResult;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.core.env.Environment;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.Random;

@RestController
@RefreshScope  // ✅ 支持刷新
@RequestMapping("/api/user")
public class UserController {
    @Value("${custom.welcome:默认欢迎语}")
    private String welcomeMsg;
    @Autowired
    private Environment environment;


    private final Random random = new Random();

    @GetMapping("/test")
    public GlobalResult<String> hello() {
        return GlobalResult.success(welcomeMsg);
    }

    @GetMapping("/{id}")
    public GlobalResult<String> getUserById(@PathVariable("id") Long id,
                                            @RequestHeader("X-Auth-User") String username,
                                            @RequestHeader("X-Auth-Roles") String roles) {
        System.out.println("✅ 当前用户：" + username + " 角色是：" + roles + " 正在访问订单 " + id + " 的详情页面");
        if (username == null || username.isEmpty()) {
            throw new BusinessException(404, "用户不存在");
        }

        String port = environment.getProperty("server.port");
        System.out.println("请求被 " + port + " 处理");
        return GlobalResult.success("服务端口：" + port + " | 用户信息: ID=" + id + ", 姓名=张三, 邮箱=zhangsan@example.com");
    }

    @GetMapping("/info")
    public GlobalResult<Map> getUserInfo(@RequestHeader("X-Auth-User") String username,
                                         @RequestHeader("X-Auth-Roles") String roles) {
        return GlobalResult.success(
                Map.of(
                        "username", username,
                        "roles", roles,
                        "port", port
                )
        );
    }

    // 测试限流
    @GetMapping("/testLimit")
    public GlobalResult<String> testLimit() {
        return GlobalResult.success("Hello from user-service!");
    }

    @Value("${server.port}")
    private String port;


}

