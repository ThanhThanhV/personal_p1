package com.xdp.erp.accounting.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ApTrialBalanceItemDTO {
    private Long transactionId;
    private Long itemId;
    private String itemCode;
    private String itemName;
    private String unit;
    private Double quantity;
    private BigDecimal unitPrice;
    private BigDecimal amountBeforeTax;
    private BigDecimal taxAmount;
    private Double taxRate;
    private BigDecimal discountAmount;
}
