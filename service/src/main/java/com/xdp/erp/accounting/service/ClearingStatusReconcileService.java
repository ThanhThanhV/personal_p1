package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.ClearingStatusReconcileChangeDTO;
import com.xdp.erp.accounting.dto.ClearingStatusReconcileResultDTO;
import com.xdp.erp.accounting.model.ApTransDetails;
import com.xdp.erp.accounting.model.ArTransDetails;
import com.xdp.erp.accounting.repo.ApTransDetailsRepo;
import com.xdp.erp.accounting.repo.ArTransDetailsRepo;
import com.xdp.erp.accounting.utils.Constants;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Re-derives ArTransDetails/ApTransDetails.clearingStatus and .blockStatus from the current state of
 * ArTransHeader/ApTransHeader instead of trusting whatever the various changeStage()/cancel() code paths
 * wrote over time.
 *
 * <p>A detail row (AR or AP) is {@code CONTRA_STATUS_CLOSE} (clearingStatus = 0) iff at least one other
 * active AR or AP detail row references it (referenceItemId = row.id, excluding self-reference — several
 * create paths default referenceItemId to the row's own id as a placeholder when the caller doesn't pass
 * one, which is not a real cross-reference) from a header that is currently active, approved
 * (transStage = 3) and not itself reversed by a cancel document (cancelStatus &lt;&gt;
 * CANCEL_STATUS_CANCEL). Otherwise it is {@code CONTRA_STATUS_OPEN} (1).</p>
 *
 * <p>A detail row is {@code BLOCK_STATUS_CLOSE} (blockStatus = 0) iff at least one other active AR or AP
 * detail row references it (same self-reference exclusion) from a header that is active, a normal
 * (non-cancel) document (cancelStatus = CANCEL_STATUS_NORMAL) and not rejected (transStage &lt;&gt;
 * reject) — i.e. still a live draft/waiting/approved reference. Unlike clearingStatus, a cancel-document
 * header never counts here: approving a cancel document always reopens (blockStatus = OPEN) everything it
 * touches, it never closes anything. Otherwise blockStatus is {@code BLOCK_STATUS_OPEN} (1).</p>
 *
 * <p>Both rules mirror exactly what {@code ArTransHeaderService}/{@code ApTransHeaderService.changeStage()}
 * (and its create()/reject() paths) set — they just re-derive the final state from current data instead of
 * replaying history, so they self-heal rows that ended up with a stale/wrong clearingStatus or
 * blockStatus.</p>
 */
@Service
@RequiredArgsConstructor
@Transactional
public class ClearingStatusReconcileService {

    private final ArTransDetailsRepo arTransDetailsRepo;

    private final ApTransDetailsRepo apTransDetailsRepo;

    private final HeaderClearingService headerClearingService;

    public ClearingStatusReconcileResultDTO reconcile(Long cid, String uid, Boolean dryRun) {
        boolean isDryRun = dryRun == null || dryRun;

        Set<Long> clearedIds = new HashSet<>();
        clearedIds.addAll(arTransDetailsRepo.findActiveClearingReferenceIds(cid));
        clearedIds.addAll(apTransDetailsRepo.findActiveClearingReferenceIds(cid));

        Set<Long> blockedIds = new HashSet<>();
        blockedIds.addAll(arTransDetailsRepo.findActiveBlockingReferenceIds(cid));
        blockedIds.addAll(apTransDetailsRepo.findActiveBlockingReferenceIds(cid));

        List<ArTransDetails> arRows = arTransDetailsRepo.getAll(cid, Constants.ENTITY_ACTIVE);
        List<ApTransDetails> apRows = apTransDetailsRepo.getAll(cid, Constants.ENTITY_ACTIVE);

        List<ClearingStatusReconcileChangeDTO> changes = new ArrayList<>();
        List<ArTransDetails> arToSave = new ArrayList<>();
        List<ApTransDetails> apToSave = new ArrayList<>();
        int arClearingUpdated = 0, apClearingUpdated = 0, arBlockUpdated = 0, apBlockUpdated = 0;

        for (ArTransDetails row : arRows) {
            boolean dirty = false;

            Integer correctClearing = clearedIds.contains(row.getId()) ? Constants.CONTRA_STATUS_CLOSE : Constants.CONTRA_STATUS_OPEN;
            if (!Objects.equals(row.getClearingStatus(), correctClearing)) {
                changes.add(ClearingStatusReconcileChangeDTO.builder()
                        .module("AR").field("clearingStatus")
                        .detailId(row.getId()).transHeaderId(row.getArTransHeaderId())
                        .before(row.getClearingStatus()).after(correctClearing)
                        .build());
                arClearingUpdated++;
                if (!isDryRun) row.setClearingStatus(correctClearing);
                dirty = true;
            }

            Integer correctBlock = blockedIds.contains(row.getId()) ? Constants.BLOCK_STATUS_CLOSE : Constants.BLOCK_STATUS_OPEN;
            if (!Objects.equals(row.getBlockStatus(), correctBlock)) {
                changes.add(ClearingStatusReconcileChangeDTO.builder()
                        .module("AR").field("blockStatus")
                        .detailId(row.getId()).transHeaderId(row.getArTransHeaderId())
                        .before(row.getBlockStatus()).after(correctBlock)
                        .build());
                arBlockUpdated++;
                if (!isDryRun) row.setBlockStatus(correctBlock);
                dirty = true;
            }

            if (dirty && !isDryRun) {
                row.setUpdateBy(uid);
                arToSave.add(row);
            }
        }

        for (ApTransDetails row : apRows) {
            boolean dirty = false;

            Integer correctClearing = clearedIds.contains(row.getId()) ? Constants.CONTRA_STATUS_CLOSE : Constants.CONTRA_STATUS_OPEN;
            if (!Objects.equals(row.getClearingStatus(), correctClearing)) {
                changes.add(ClearingStatusReconcileChangeDTO.builder()
                        .module("AP").field("clearingStatus")
                        .detailId(row.getId()).transHeaderId(row.getApTransHeaderId())
                        .before(row.getClearingStatus()).after(correctClearing)
                        .build());
                apClearingUpdated++;
                if (!isDryRun) row.setClearingStatus(correctClearing);
                dirty = true;
            }

            Integer correctBlock = blockedIds.contains(row.getId()) ? Constants.BLOCK_STATUS_CLOSE : Constants.BLOCK_STATUS_OPEN;
            if (!Objects.equals(row.getBlockStatus(), correctBlock)) {
                changes.add(ClearingStatusReconcileChangeDTO.builder()
                        .module("AP").field("blockStatus")
                        .detailId(row.getId()).transHeaderId(row.getApTransHeaderId())
                        .before(row.getBlockStatus()).after(correctBlock)
                        .build());
                apBlockUpdated++;
                if (!isDryRun) row.setBlockStatus(correctBlock);
                dirty = true;
            }

            if (dirty && !isDryRun) {
                row.setUpdateBy(uid);
                apToSave.add(row);
            }
        }

        if (!isDryRun) {
            if (!arToSave.isEmpty()) arTransDetailsRepo.saveAll(arToSave);
            if (!apToSave.isEmpty()) apTransDetailsRepo.saveAll(apToSave);
            // Thanh toán theo hoá đơn (docs/thanh-toan-theo-hoa-don.md): trạng thái theo dòng ở trên chỉ là quy tắc cũ;
            // sau khi transaction này commit, tính lại header và đồng bộ trạng thái hoá đơn xuống các dòng công nợ.
            // Chạy sau commit (không trong cùng transaction) để kết quả theo dòng ở trên không ghi đè lại.
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    headerClearingService.recalcAll(cid, uid);
                }
            });
        }

        return ClearingStatusReconcileResultDTO.builder()
                .companyId(cid)
                .dryRun(isDryRun)
                .arScanned(arRows.size())
                .apScanned(apRows.size())
                .arClearingStatusUpdated(arClearingUpdated)
                .apClearingStatusUpdated(apClearingUpdated)
                .arBlockStatusUpdated(arBlockUpdated)
                .apBlockStatusUpdated(apBlockUpdated)
                .changes(changes)
                .build();
    }
}
