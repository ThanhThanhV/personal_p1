package com.xdp.erp.accounting.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import jakarta.persistence.Column;
import java.math.BigDecimal;
import java.time.Instant;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class ApAgedTrialBalanceReportDTO {
    private Instant postingDate;

    private String documentNumber;

    private Instant billingDate;

    private String invoiceNumber;

    private String description;

    private Long vendorId;

    private Long accountId;

    private BigDecimal nonDueAmount = BigDecimal.ZERO;

    private BigDecimal inDueAmount = BigDecimal.ZERO;

    private BigDecimal dueAmount = BigDecimal.ZERO;

    private Instant inDueDate;

    private BigDecimal totalDebitAmount = BigDecimal.ZERO;

    private BigDecimal totalDebitDueAmount = BigDecimal.ZERO;

    private BigDecimal beforeDue1_30Amount = BigDecimal.ZERO;

    private BigDecimal beforeDue31_60Amount = BigDecimal.ZERO;

    private BigDecimal beforeDueOver60Amount = BigDecimal.ZERO;

    private int dueDay;

    private Long invoiceId;

    private Long transHeaderId;

    // Trạng thái thanh toán: UNPAID (còn mở) / PAID_LATE (đã thanh toán sau ngày đến hạn)
    private String paymentStatus;

    // Ngày thanh toán (muộn nhất) và số chứng từ thanh toán - chỉ có với PAID_LATE
    private Instant paymentDate;

    private String paymentDocumentNumber;
}
