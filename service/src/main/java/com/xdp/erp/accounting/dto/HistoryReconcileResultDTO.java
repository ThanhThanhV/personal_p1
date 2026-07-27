package com.xdp.erp.accounting.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.util.List;

/**
 * Summary returned by the reconcile/rebuild endpoints for AccountHistory, AccountCustomerHistory,
 * AccountVendorHistory and OffsettingAccountHistory.
 *
 * <p>These endpoints re-derive the correct set of (account[, customer/vendor], period) rows from the
 * current, already-corrected source tables (ApTransHeader/ArTransHeader/GlTransHeader/OffsettingAccountItem),
 * diff against what currently exists in the history table, and — unless dryRun=true — create the missing
 * rows, fix the wrong ones, soft-delete (status = ENTITY_INACTIVE) the orphaned ones left over from the
 * old wrong periodId, then recompute the running opening/closing balance chain in period order.</p>
 */
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class HistoryReconcileResultDTO {

    private Long companyId;

    private Boolean dryRun;

    /** number of distinct (account[, customer/vendor], period) keys examined */
    private Integer groupsScanned;

    private Integer created;

    private Integer updated;

    private Integer deleted;

    private Integer unchanged;

    private List<HistoryReconcileChangeDTO> changes;
}
