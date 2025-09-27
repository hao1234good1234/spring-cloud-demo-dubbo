package com.happy.controller;

import com.happy.api.client.user.UserClient;
import com.happy.dto.CreateOrderRequest;
import com.happy.exception.BusinessException;
import com.happy.result.GlobalResult;
import com.happy.service.OrderService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.web.bind.annotation.*;

@RestController
@RefreshScope  // ✅ 关键注解：开启配置刷新
@RequestMapping("/api/order")
public class OrderController {
    private static final Logger logger = LoggerFactory.getLogger(OrderController.class);
    @Autowired
    private OrderService orderService;

    @Value("${custom.msg:默认消息}")
    private String customMsg;

    @Autowired
    private UserClient userClient;

    @GetMapping("/{id}")
    public GlobalResult<String> getOrder(@PathVariable("id") Long id, @RequestHeader("X-Auth-User") String username,
                                         @RequestHeader("X-Auth-Roles") String roles) {
        System.out.println("✅ 当前用户：" + username + " 角色是：" + roles + " 正在访问订单 " + id + " 的详情页面");
        if (username == null || username.isEmpty()) {
            throw new BusinessException(404, "用户不存在");
        }
        long start = System.currentTimeMillis();
        // 模拟订单数据
        String order = "订单ID: " + id + ", 商品: iPhone, 价格: 9999";
        // 调用 user-service 获取用户信息
        String user = userClient.getUserById(id);
        long cost = System.currentTimeMillis() - start;
        System.out.println("✅ 调用 user-service 耗时: " + cost + "ms");
        return GlobalResult.success(order + " | " + user);
    }

    @GetMapping("/test")
    public GlobalResult<String> testConfig() {
        return GlobalResult.success("当前配置消息：" + customMsg);
    }

    @GetMapping("/test-exception")
    public String testException() {
        throw new RuntimeException("测试全局异常");
    }


    @PostMapping("/create")
    public GlobalResult<?> createOrder(@ModelAttribute CreateOrderRequest req) {
        try {
            orderService.createOrder(req.getOrderId(), req.getUserId(), req.getAmount());
            logger.info("✅ 创建订单成功: orderId={}, userId={}, amount={}", req.getOrderId(), req.getUserId(), req.getAmount());
            return GlobalResult.success();
        } catch (Exception e) {
            logger.error("❌ 创建订单失败: orderId={}, userId={}, amount={}", req.getOrderId(), req.getUserId(), req.getAmount(), e);
            return GlobalResult.error(400, "创建订单失败");
        }
    }


}

