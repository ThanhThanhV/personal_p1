package com.xdp.erp.accounting.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

/**
 * One detected diff between a field (clearingStatus or blockStatus) re-derived from current
 * ArTransHeader/ApTransHeader data and what is currently persisted on an ArTransDetails/ApTransDetails
 * row, produced by {@link com.xdp.erp.accounting.service.ClearingStatusReconcileService#reconcile}.
 */
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class ClearingStatusReconcileChangeDTO {

    /** "AR" or "AP" */
    private String module;

    /** "clearingStatus" or "blockStatus" */
    private String field;

    private Long detailId;

    private Long transHeaderId;

    /** value currently persisted (may be null) */
    private Integer before;

    /** value re-derived from current ArTransHeader/ApTransHeader data */
    private Integer after;
}
