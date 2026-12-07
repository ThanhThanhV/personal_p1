package com.xdp.erp.accounting.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class ArDebtReconciliationDTO {

    private Long customerId;

    private String customerCode;

    private String customerName;

    private String taxCode;

    private String address;

    // 1. Số dư đầu kỳ (Nợ dương / Có âm)
    @Builder.Default
    private BigDecimal openAmount = BigDecimal.ZERO;

    // 2. Tổng phát sinh Nợ (Bên bán đã cung cấp)
    @Builder.Default
    private BigDecimal debitAmount = BigDecimal.ZERO;

    // 3. Tổng phát sinh Có (Bên mua đã thanh toán)
    @Builder.Default
    private BigDecimal creditAmount = BigDecimal.ZERO;

    // 4. Số dư cuối kỳ = openAmount + debitAmount - creditAmount
    @Builder.Default
    private BigDecimal closeAmount = BigDecimal.ZERO;

    // Số tiền dòng 4 viết bằng chữ
    private String amountInWords;
}
