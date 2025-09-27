package com.happy.service.dubbo.impl;


import com.happy.api.dubbo.BalanceTccService;
import com.happy.entity.SeataBalance;
import com.happy.mapper.SeataBalanceMapper;
import com.happy.mapper.TccTransactionLogMapper;
import com.happy.utils.ActionContextUtils;
import io.seata.core.context.RootContext;
import io.seata.rm.tcc.api.BusinessActionContext;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboService;
import org.apache.dubbo.rpc.RpcContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
@DubboService(
        interfaceClass = BalanceTccService.class,
        version = "1.0.0",           // ✅ 显式指定版本
        timeout = 3000,
        group = "DUBBO_GROUP"
) // ✅ 替换 @Service 或与之并存，暴露为 Dubbo 服务
@RequiredArgsConstructor
public class BalanceTccServiceImpl implements BalanceTccService {
    private static final Logger log = LoggerFactory.getLogger(BalanceTccServiceImpl.class);

    private final SeataBalanceMapper seataBalanceMapper;
    private final TccTransactionLogMapper transactionLogMapper;

    /**
     * Try 阶段：冻结用户余额
     */
    @Transactional(rollbackFor = Exception.class)
    @Override
    public boolean tryFreeze(String userId, BigDecimal amount) {

        // 被调用时打印 Attachment
        log.info(">>> [DUBBO PROVIDER] 收到 Attachment: {}", RpcContext.getServerContext().getAttachments());
        // ✅ 获取当前全局事务 ID（XID）
        String xid = RootContext.getXID();

        log.info("【TCC-Try】开始冻结，XID={}, 用户={}, 金额={}", xid, userId, amount);

        // 1. 参数校验
        if (userId == null || amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            log.warn("【TCC-Try】参数非法: userId={}, amount={}", userId, amount);
            return false;
        }

        // 2. 查询余额
        var balance = seataBalanceMapper.selectByPrimaryKey(userId);
        if (balance == null || balance.getAvailable().compareTo(amount) < 0) {
            log.warn("【TCC-Try】余额不足或用户不存在，用户: {}, 可用金额: {}", userId, balance != null ? balance.getAvailable() : null);
            return false;
        }

        // 3. 冻结金额（available - amount, frozen + amount）
        int updated = seataBalanceMapper.freezeBalance(userId, amount);
        if (updated > 0) {
            transactionLogMapper.logTry(xid);
            log.info("【TCC-Try】冻结成功，用户: {}, 金额: {}", userId, amount);
            return true;
        } else {
            log.warn("【TCC-Try】冻结失败，可能并发冲突，用户: {}", userId);
            return false;
        }

    }

    /**
     * Confirm 阶段：确认扣款
     */
    @Transactional(rollbackFor = Exception.class)
    @Override
    public boolean confirmDeduct(BusinessActionContext context) {
        String xid = context.getXid();
        long branchId = context.getBranchId();
        String userId = ActionContextUtils.getString(context, "userId");
        BigDecimal amount = ActionContextUtils.getBigDecimal(context, "amount");

        log.info("【TCC-Confirm】开始执行，XID={},branchId={}, 用户={}, 金额={}", xid, branchId, userId, amount);

        // 1. 参数缺失 → 幂等返回 true
        if (userId == null || amount == null) {
            log.warn("【TCC-Confirm】参数缺失，视为已处理，XID: {}", xid);
            return true;
        }

        // 2. 金额非法
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            log.warn("【TCC-Confirm】金额非法: {}, XID: {}", amount, xid);
            return true;
        }

        // 🔁 1. 幂等性检查：防止重复提交
        if (isConfirmProcessed(xid)) {
            log.info("【TCC-Confirm】已处理，跳过: XID={}", xid);
            return true;
        }

        // 🔍 2. 检查 Try 是否成功（防悬挂：Confirm 比 Try 先到）
        if (!isTryProcessed(xid)) {
            log.warn("【TCC-Confirm】Try 未执行，可能是悬挂事务，跳过: XID={}", xid);
            // 记录 Confirm 已处理，防止后续重试
            transactionLogMapper.logConfirm(xid);
            return true;
        }

        //  3. 检查冻结金额是否足够（业务安全）
        SeataBalance balance = seataBalanceMapper.selectByPrimaryKey(userId);
        if (balance == null || balance.getFrozen().compareTo(amount) < 0) {
            log.error("【TCC-Confirm】冻结金额不足，无法扣款: 用户={}, 当前冻结={}, 请求扣款={}", userId, balance != null ? balance.getFrozen() : null, amount);
            throw new RuntimeException("冻结金额不足，Confirm 失败");
        }

        // ✅ 4. 执行扣款（从 frozen 转移到已扣，available 减少）
        int updated = seataBalanceMapper.confirmDeduct(userId, amount);
        if (updated > 0) {
            // 📝 5. 记录 Confirm 已处理（幂等）
            transactionLogMapper.logConfirm(xid);
            log.info("【TCC-Confirm】扣款成功: 用户={}, 金额={}", userId, amount);
            return true;
        } else {
            log.error("【TCC-Confirm】扣款失败，可能并发问题: 用户={}, 金额={}", userId, amount);
            throw new RuntimeException("扣款失败");
        }


    }

    /**
     * Cancel 阶段：取消冻结
     */
    @Transactional(rollbackFor = Exception.class)
    @Override
    public boolean cancelDeduct(BusinessActionContext context) {
        String xid = context.getXid();
        long branchId = context.getBranchId();
        String userId = ActionContextUtils.getString(context, "userId");
        BigDecimal amount = ActionContextUtils.getBigDecimal(context, "amount");

        log.info("【TCC-Cancel】开始执行，XID={}, 用户={}, 金额={}", xid, userId, amount);
        // 1. 参数缺失
        if (userId == null || amount == null) {
            log.warn("【TCC-Cancel】参数缺失，视为已处理，XID: {}", xid);
            return true;
        }

        // 2. 金额非法
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            log.warn("【TCC-Cancel】金额非法: {}, XID: {}", amount, xid);
            return true;
        }
        // 🔥 第一步：检查是否已经处理过 CANCEL（幂等 + 防悬挂）
        if (isCancelProcessed(xid)) {
            log.info("【TCC-Cancel】已处理，跳过执行: XID={}", xid);
            return true; // 👈 直接返回 true，不要再执行任何业务更新！
        }

        // 🔥 第二步：检查是否 Try 成功（可选，用于防止 Cancel 比 Try 先执行）
        // 如果你担心 Cancel 比 Try 先到，可以查一下是否有 Try 记录
        if (!isTryProcessed(xid)) {
            log.warn("【TCC-Cancel】Try 未提交或失败，执行 Cancel 做幂等清理，跳过: XID={}", xid);
            // 记录已处理，防止后续重试
            transactionLogMapper.logCancel(xid);
            return true;
        }

        // 🔥 第三步：执行真正的解冻逻辑
        int updated = seataBalanceMapper.cancelFreeze(userId, amount);

        if (updated > 0) {
            log.info("【TCC-Cancel】解冻成功: 用户={}, 金额={}", userId, amount);
            transactionLogMapper.logCancel(xid); // 记录已处理
            return true;
        } else {
            log.warn("【TCC-Cancel】解冻失败，用户: {}, 可能冻结金额不足", userId);
            // 即使 updated == 0，也应记录已处理（除非你想重试）
            //transactionLogMapper.logCancel(xid);
            return true; // 👈 仍然返回 true，避免 Seata 无限重试
        }
    }

    // ---------------- 幂等性检查实现 ----------------

    private Boolean isConfirmProcessed(String xid) {
        return transactionLogMapper.isConfirmProcessed(xid);
    }

    private Boolean isCancelProcessed(String xid) {
        return transactionLogMapper.isCancelProcessed(xid);
    }

    private Boolean isTryProcessed(String xid) {
        return transactionLogMapper.isTryProcessed(xid);
    }
}