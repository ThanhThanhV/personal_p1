package com.xdp.erp.accounting.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class ArAgedTrialBalanceReportDTO {
    private Instant postingDate;

    private String documentNumber;

    private Instant billingDate;

    private String invoiceNumber;

    private String description;

    private Long customerId;

    private Long accountId;

    @Builder.Default
    private BigDecimal nonDueAmount = BigDecimal.ZERO;
    @Builder.Default
    private BigDecimal totalDebitAmount = BigDecimal.ZERO;
    @Builder.Default
    private BigDecimal totalDebitDueAmount = BigDecimal.ZERO;
    @Builder.Default
    private BigDecimal inDueAmount = BigDecimal.ZERO;
    @Builder.Default
    private BigDecimal dueAmount = BigDecimal.ZERO;

    private Instant inDueDate;
    @Builder.Default
    private BigDecimal overDue1_30Amount = BigDecimal.ZERO;
    @Builder.Default
    private BigDecimal overDue31_60Amount = BigDecimal.ZERO;
    @Builder.Default
    private BigDecimal overDueOver60Amount = BigDecimal.ZERO;
    @Builder.Default
    private BigDecimal overDueTotalAmount = BigDecimal.ZERO;

    private int dueDay;

    private Long invoiceId;

    private Long transHeaderId;
    // Trạng thái thanh toán: UNPAID = còn mở (chưa thanh toán / cấn trừ), PAID_LATE = đã thanh toán sau ngày đến hạn
    private String paymentStatus;
    // Ngày / số chứng từ thanh toán (chỉ có với PAID_LATE; nhiều chứng từ thì lấy ngày muộn nhất)
    private Instant paymentDate;
    private String paymentDocumentNumber;
}
