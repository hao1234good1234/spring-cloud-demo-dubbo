package com.happy.job.service;

import com.happy.entity.LocalTransactionLog;
import com.happy.mapper.LocalTransactionLogMapper;
import com.happy.message.DeductBalanceMessage;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(rollbackFor = Exception.class)
public class TransactionCompensationService {
    private static final Logger logger = LoggerFactory.getLogger(TransactionCompensationService.class);
    @Autowired
    private LocalTransactionLogMapper localTransactionLogMapper;

    @Autowired
    private RocketMQTemplate rocketMQTemplate;

    /**
     * 执行补偿：查找超时的 PREPARED 事务并重新发送消息
     */
    public void compensatePendingTransactions() {
        // 1. 查找超时（5 分钟）的 PREPARED 状态的事务
        List<LocalTransactionLog> pendingLogs = localTransactionLogMapper.findPendingBefore(1);

        for (LocalTransactionLog log : pendingLogs) {
            try {
                String orderId = log.getBizId();

                // 方案一 1. 先查 user-service 是否已处理（通过 HTTP 或 RPC）
//                boolean deducted = remoteDeductService.isDeducted(orderId); // Feign / Dubbo 调用
//
//                if (deducted) {
//                    // ✅ 已处理，直接标记为 CONFIRMED
//                    localTransactionLogMapper.updateStatusByBizId(orderId, 1);
//                    log.info("🔁 自愈：检测到已扣款，自动确认事务: orderId={}", orderId);
//                } else {
//                    // ❌ 未处理，重发业务消息
//                    rocketMQTemplate.convertAndSend("TOPIC_DEDUCT_BALANCE", buildMessage(log));
//                }
                // 方案二 1. 重新发送消息
                DeductBalanceMessage message = new DeductBalanceMessage(
                        log.getBizId(), log.getUserId(), log.getAmount()
                );
                rocketMQTemplate.convertAndSend("TOPIC_DEDUCT_BALANCE", message);

                // 2. 更新重试次数或状态（可选）
                // log.setRetryCount(log.getRetryCount() + 1);
                // localTransactionLogMapper.update(log);

                logger.info("🔄 补偿发送消息: txId={}, bizId={}", log.getTxId(), log.getBizId());
            } catch (Exception e) {
                logger.error("补偿发送失败: txId={}", log.getTxId(), e);
                // 可以记录失败日志，但不要 throw，避免影响其他任务
            }
        }
    }
}