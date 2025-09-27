package com.happy.service.impl;

import com.happy.entity.LocalTransactionLog;
import com.happy.entity.Order;
import com.happy.mapper.LocalTransactionLogMapper;
import com.happy.mapper.OrderMapper;
import com.happy.message.DeductBalanceMessage;
import com.happy.service.OrderService;
import lombok.RequiredArgsConstructor;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@RequiredArgsConstructor
@Service
@Transactional
public class OrderServiceImpl implements OrderService {

    private static final Logger logger = LoggerFactory.getLogger(OrderServiceImpl.class);
    // 使用lombok的@RequiredArgsConstructor注解将private final属性自动注入
    private final OrderMapper orderMapper;
    private final LocalTransactionLogMapper localTransactionLogMapper;
    private final RocketMQTemplate rocketMQTemplate;

    public void createOrder(String orderId, String userId, BigDecimal amount) {
        // 1. 创建订单
        Order order = new Order();
        order.setOrderId(orderId);
        order.setUserId(userId);
        order.setAmount(amount);
        order.setStatus("CREATED");
        order.setCreateTime(LocalDateTime.now());
        orderMapper.insert(order);

        // 2. 写本地事务日志（关键！和订单在同一个事务）
        LocalTransactionLog log = new LocalTransactionLog();
        log.setTxId(UUID.randomUUID().toString());
        log.setServiceName("order-service");
        log.setBusinessType("create_order");
        log.setBizId(orderId);
        log.setUserId(userId);
        log.setAmount(amount);
        log.setStatus(0); // PREPARED
        log.setCreateTime(LocalDateTime.now());
        log.setUpdateTime(LocalDateTime.now());
        localTransactionLogMapper.insert(log);


        // 3. 发送普通消息（即使失败，补偿任务会重发）
        DeductBalanceMessage message = new DeductBalanceMessage(orderId, userId, amount);
        try {
            rocketMQTemplate.convertAndSend("TOPIC_DEDUCT_BALANCE", message);
            logger.info("✅ 消息发送成功: orderId={}", orderId);
        } catch (Exception e) {
            logger.warn("⚠️ 消息发送失败，将由补偿任务重试: orderId={}", orderId);
        }
    }

}
