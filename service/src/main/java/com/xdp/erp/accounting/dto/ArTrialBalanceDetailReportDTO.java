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
public class ArTrialBalanceDetailReportDTO {

    private String documentNumber;

    private Instant postingDate;

    private String description;

    private Long offsetAccountId;

    private BigDecimal debitAmount = BigDecimal.ZERO;

    private BigDecimal creditAmount = BigDecimal.ZERO;

    private String noted;

    private Long customerId;

    private Long accountId;

    private String invoiceNumber;

    private Long transHeaderId;

    private Integer arDocType;

    private Long referenceItemId;

}
