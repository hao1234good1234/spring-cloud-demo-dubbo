package com.happy.api.dubbo;


import io.seata.rm.tcc.api.BusinessActionContext;
import io.seata.rm.tcc.api.BusinessActionContextParameter;
import io.seata.rm.tcc.api.LocalTCC;
import io.seata.rm.tcc.api.TwoPhaseBusinessAction;

import java.math.BigDecimal;
// ✅ 定义 TCC 接口 使用seata的tcc模式实现分布式事务
@LocalTCC // ⚠️ 标记为 TCC 资源
public interface BalanceTccService {

    /**
     * Try 阶段：冻结余额
     */
    @TwoPhaseBusinessAction(
            name = "deductBalanceTcc",        // ⚠️ 必须唯一，Seata 用它识别分支
            commitMethod = "confirmDeduct",   // Confirm 方法名
            rollbackMethod = "cancelDeduct"   // Cancel 方法名
    )
    boolean tryFreeze(
            @BusinessActionContextParameter(paramName = "userId") String userId,
            @BusinessActionContextParameter(paramName = "amount") BigDecimal amount
    );

    /**
     * Confirm 阶段：确认扣款
     */
    boolean confirmDeduct(BusinessActionContext context);

    /**
     * Cancel 阶段：取消冻结
     */
    boolean cancelDeduct(BusinessActionContext context);
}