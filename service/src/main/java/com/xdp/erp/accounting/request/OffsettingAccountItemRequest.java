package com.xdp.erp.accounting.request;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class OffsettingAccountItemRequest {
    private Long debitAcct;
    private Long creditAcct;
    private BigDecimal localAmount;
    private BigDecimal transactionAmount;
    private Long referenceDebitId;
    private Long referenceCreditId;
}

