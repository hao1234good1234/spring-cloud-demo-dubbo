package com.happy.listener;

import com.happy.message.DeductSuccessEvent;
import com.happy.service.LocalTransactionLogService;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

// 在 order-service 中
@Component
@RocketMQMessageListener(
        topic = "TOPIC_DEDUCT_SUCCESS",
        consumerGroup = "group-order-service"
)
@Slf4j
public class DeductSuccessListener implements RocketMQListener<DeductSuccessEvent> {

    @Autowired
    private LocalTransactionLogService localTransactionLogService;

    @Override
    public void onMessage(DeductSuccessEvent event) {
        String orderId = event.getOrderId();

        // ✅ 更新本地事务日志
        int updated = localTransactionLogService.updateStatusByBizId(orderId, 1); // CONFIRMED

        if (updated > 0) {
            log.info("✅ 本地事务日志更新成功: orderId={}, status=CONFIRMED", orderId);
        } else {
            log.warn("⚠️ 未找到待确认的日志记录: orderId={}", orderId);
        }
    }
}