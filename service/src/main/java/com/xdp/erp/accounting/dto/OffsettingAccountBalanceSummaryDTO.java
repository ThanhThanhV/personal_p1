package com.xdp.erp.accounting.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Output tổng hợp số dư tài khoản bù trừ theo kỳ hoặc khoảng ngày.
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class OffsettingAccountBalanceSummaryDTO {

    private Long accountId;

    /** Số dư đầu kỳ - Nợ */
    private BigDecimal openingDebitBalance;

    /** Số dư đầu kỳ - Có */
    private BigDecimal openingCreditBalance;

    /** Phát sinh trong kỳ - Nợ */
    private BigDecimal periodDebitAmount;

    /** Phát sinh trong kỳ - Có */
    private BigDecimal periodCreditAmount;

    /** Số dư cuối kỳ - Nợ */
    private BigDecimal closingDebitBalance;

    /** Số dư cuối kỳ - Có */
    private BigDecimal closingCreditBalance;
}
