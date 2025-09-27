package com.happy.dto;

import lombok.Data;

import javax.validation.constraints.DecimalMin;
import java.math.BigDecimal;

@Data
public class CreateOrderRequest {
    private String orderId;

    private String userId;

    private BigDecimal amount;
}