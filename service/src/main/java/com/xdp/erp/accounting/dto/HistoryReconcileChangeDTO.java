package com.xdp.erp.accounting.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.util.Map;

/**
 * One detected diff between source transactions (ApTransHeader/ArTransHeader/GlTransHeader/OffsettingAccountItem)
 * and the corresponding *History table row, produced by the reconcile/rebuild endpoints.
 */
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class HistoryReconcileChangeDTO {

    /** CREATE, UPDATE or DELETE */
    private String action;

    private Long accountId;

    /** customerId / vendorId — null for AccountHistory (GL) and OffsettingAccountHistory */
    private Long subKeyId;

    private Long periodId;

    /** OffsettingAccountHistory only */
    private Long fiscalYearId;

    /** null for CREATE */
    private Map<String, BigDecimal> before;

    /** null for DELETE */
    private Map<String, BigDecimal> after;
}
