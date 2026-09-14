package com.xdp.erp.accounting.share.dto.pos;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.Map;

@Builder
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ArInvoiceSyncDetail {
    private Long transactionId;
    private Long cashflowTypeId;
    private Long taxId;
    private Double quantity;
    private String glAccount;
    private String lineType;
    private String type;
    private BigDecimal localAmount;
    private BigDecimal originalAmount;
    private Map<Long, Long> elements;
}
