package com.happy.service;

import java.math.BigDecimal;


public interface OrderService {
    void createOrder(String orderId, String userId, BigDecimal amount);
}