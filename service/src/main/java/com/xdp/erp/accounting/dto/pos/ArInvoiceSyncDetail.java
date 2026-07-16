package com.xdp.erp.accounting.dto.pos;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ArInvoiceSyncDetail {
    private Long transactionId;
    private Long taxId;
    private Double quantity;
    private String glAccount;
    private String lineType;
    private String type;
    private BigDecimal localAmount;
    private BigDecimal originalAmount;
    private Map<Long, Long> elements;
}
