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
public class CreateFaTransHeaderDetailDTO {
    private Long assetId;
    private String assetCode;
    private Long currencyId;
    private String currencyCode;
    private String description;
    private Long creditAccountId; // có
    private Long debitAccountId; // nợ
    private Instant startDate;
    private BigDecimal localAmount;  // Số tiền nguyên tệ
    private BigDecimal transactionAmount;         // Số tiền quy đổi
    private String reference;               // Tham chiếu
}

