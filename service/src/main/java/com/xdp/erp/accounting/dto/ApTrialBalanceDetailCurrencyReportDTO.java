package com.xdp.erp.accounting.dto;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;

/**
 * Dòng Sổ chi tiết công nợ phải trả theo ngoại tệ.
 * debitAmount/creditAmount (kế thừa) = số tiền quy đổi (tiền hạch toán);
 * transactionDebitAmount/transactionCreditAmount = số tiền nguyên tệ.
 */
@Data
@EqualsAndHashCode(callSuper = true)
@SuperBuilder
@NoArgsConstructor
public class ApTrialBalanceDetailCurrencyReportDTO extends ApTrialBalanceDetailReportDTO {

    private Long currencyId;

    private BigDecimal transactionDebitAmount = BigDecimal.ZERO;

    private BigDecimal transactionCreditAmount = BigDecimal.ZERO;

}
