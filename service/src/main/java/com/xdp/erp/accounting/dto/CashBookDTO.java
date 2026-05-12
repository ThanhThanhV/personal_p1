package com.xdp.erp.accounting.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class CashBookDTO {
    private Instant postingDate;
    private Instant docDate;

    private String receiptNumber;   // Số phiếu thu
    private String paymentNumber;   // Số phiếu chi

    private String description;

    private String accountCode;         // TK tiền
    private String contraAccount;   // TK đối ứng

    private BigDecimal transactionDrAmount;
    private BigDecimal transactionCrAmount;

    private BigDecimal closingBalance;     // số tồn lũy kế
    private Boolean isSummary; // dòng "Cộng"
    private BigDecimal exchangeRate;

}
