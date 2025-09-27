package com.happy.service.impl;

import com.happy.api.dubbo.BalanceTccService;
import com.happy.entity.SeataOrder;
import com.happy.mapper.SeataOrderMapper;
import com.happy.service.SeataOrderService;
import io.seata.core.context.RootContext;
import io.seata.spring.annotation.GlobalTransactional;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboReference;
import org.apache.dubbo.rpc.RpcContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Seata 分布式事务订单服务实现类
 * 使用 Tcc 模式协调订单与余额服务
 */
@Service
@RequiredArgsConstructor
public class SeataOrderServiceImpl implements SeataOrderService {
    private static final Logger log = LoggerFactory.getLogger(SeataOrderServiceImpl.class);

    private final SeataOrderMapper seataOrderMapper;


    @DubboReference(version = "1.0.0", timeout = 3000, group = "DUBBO_GROUP")// ✅ 引用远程 Dubbo 服务
    private BalanceTccService balanceTccService;  // 使用seata的tcc模式，需要dubbo调用，需要dubbo服务

    @Override
    @GlobalTransactional(name = "create-order-at", rollbackFor = Exception.class)
    public void createOrderSeata(String userId, BigDecimal amount) {
        log.info("【Seata创建订单】当前 XID: {}", RootContext.getXID());  //获取当前线程绑定的全局事务ID（XID）
        log.info("【Seata创建订单】开始处理: 用户={}, 金额={}", userId, amount);

        // 1️⃣ 生成唯一订单号
        String orderId = generateOrderId();

        // 2️⃣ 创建订单（状态为 PAID）
        //当 seata_order 表中看到 status='PAID'，就说明订单创建成功，余额也冻结成功，全局事务已提交
        //如果是全局事务回滚的话，也看不到订单记录，所以只要有记录，就表示订单创建成功，余额冻结成功
        SeataOrder order = new SeataOrder();
        order.setOrderId(orderId);
        order.setUserId(userId);
        order.setAmount(amount);
        order.setStatus("PAID");
        order.setCreateTime(LocalDateTime.now());
        order.setUpdateTime(LocalDateTime.now());
        int result = seataOrderMapper.insert(order);
        if (result <= 0) {
            log.error("【Seata创建订单】订单插入失败: {}", orderId);
            throw new RuntimeException("订单创建失败");
        }
        log.info("【Seata创建订单】订单创建成功，订单号: {}, 状态: PAID", orderId);
        // 调用前打印 Attachment
        log.info(">>> [DUBBO CONSUMER] 当前 Attachment: {}", RpcContext.getContext().getAttachments());
        // 3️⃣ Try 阶段：调用 user-service 冻结余额（TCC Try）
        Boolean frozenSuccess = balanceTccService.tryFreeze(userId, amount);
        if (!frozenSuccess) {
            log.error("【Seata创建订单】余额冻结失败，用户: {}, 金额: {}", userId, amount);
            throw new RuntimeException("余额不足或冻结失败");
        }
        log.info("【Seata创建订单】余额冻结成功，用户: {}, 冻结金额: {}", userId, amount);

        // 4️⃣ 如果到这里没有异常，Seata 将自动提交事务
        // → Seata 会异步调用：
        //    - balanceTccAction.confirmDeduct()  确认扣款
        //    - （订单状态自然生效，无需 confirm）

        log.info("【Seata创建订单】订单创建流程完成，等待全局提交，订单号: {}", orderId);
    }

    /**
     * 生成唯一订单号（简单实现，生产环境可用雪花算法）
     */
    private String generateOrderId() {
        return "ORDER-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 8);
    }
}