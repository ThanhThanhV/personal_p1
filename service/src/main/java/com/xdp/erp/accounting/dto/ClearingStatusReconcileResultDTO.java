package com.xdp.erp.accounting.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.util.List;

/**
 * Summary returned by {@link com.xdp.erp.accounting.service.ClearingStatusReconcileService#reconcile}.
 *
 * <p>Re-derives both ArTransDetails.clearingStatus/blockStatus and ApTransDetails.clearingStatus/
 * blockStatus from the current ArTransHeader/ApTransHeader state:</p>
 * <ul>
 *     <li>clearingStatus is CONTRA_STATUS_CLOSE iff at least one other active AR/AP detail row
 *     references it (referenceItemId, excluding self-reference) from a header that is active, approved
 *     and not reversed by a cancel document (cancelStatus &lt;&gt; CANCEL_STATUS_CANCEL).</li>
 *     <li>blockStatus is BLOCK_STATUS_CLOSE iff at least one other active AR/AP detail row references it
 *     (excluding self-reference) from a header that is active, a normal (non-cancel) document
 *     (cancelStatus = CANCEL_STATUS_NORMAL) and not rejected (transStage &lt;&gt; reject) — i.e. still a
 *     live draft/pending/approved reference.</li>
 * </ul>
 * <p>Diffs against what is currently persisted and — unless dryRun=true — overwrites the wrong ones.</p>
 */
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class ClearingStatusReconcileResultDTO {

    private Long companyId;

    private Boolean dryRun;

    private Integer arScanned;

    private Integer apScanned;

    private Integer arClearingStatusUpdated;

    private Integer apClearingStatusUpdated;

    private Integer arBlockStatusUpdated;

    private Integer apBlockStatusUpdated;

    private List<ClearingStatusReconcileChangeDTO> changes;
}
