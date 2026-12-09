package com.xdp.erp.accounting.new_feature.service;

import com.xdp.erp.accounting.dto.ApTransHeaderDTO;
import com.xdp.erp.accounting.dto.ArTransHeaderDTO;
import com.xdp.erp.accounting.dto.TransCancelResult;
import com.xdp.erp.accounting.model.GlTransHeader;
import com.xdp.erp.accounting.new_feature.dto.TreasuryHeaderDTO;
import com.xdp.erp.accounting.new_feature.dto.TreasuryPaymentDTO;
import com.xdp.erp.accounting.new_feature.model.TreasuryPayment;
import com.xdp.erp.accounting.new_feature.repo.TreasuryPaymentRepo;
import com.xdp.erp.accounting.request.CancelMultiTransHeaderRequest;
import com.xdp.erp.accounting.service.ApTransHeaderService;
import com.xdp.erp.accounting.service.ArTransHeaderService;
import com.xdp.erp.accounting.service.GlTransHeaderService;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.erp.accounting.utils.ErrorUtil;
import com.xdp.lib.exceptions.BusinessException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationContext;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Điều phối kiểm tra và hủy chứng từ dòng tiền (Phiếu thu/chi, Giấy báo nợ/có) gắn với
 * chứng từ gốc tại AP / AR / GL / TreasuryHeader. Tách khỏi TreasuryPaymentService để tránh
 * vòng phụ thuộc với ApTransHeaderService / ArTransHeaderService / GlTransHeaderService / TreasuryHeaderService.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TreasuryPaymentCancelService {

    private final TreasuryPaymentRepo treasuryPaymentRepo;
    private final TreasuryPaymentService treasuryPaymentService;
    private final ApTransHeaderService apTransHeaderService;
    private final ArTransHeaderService arTransHeaderService;
    private final GlTransHeaderService glTransHeaderService;
    private final TreasuryHeaderService treasuryHeaderService;
    private final ApplicationContext applicationContext;

    public String checkCancel(Long cid, Long id) {
        TreasuryPayment root = id == null ? null : treasuryPaymentRepo.findByCompanyIdAndId(cid, id).orElse(null);
        Constants.ValidationCode reason = getCancelBlockReason(cid, root);
        if (reason != null) {
            throw new BusinessException(reason);
        }
        return "success";
    }

    public Page<TreasuryPaymentDTO> listCancelableDocuments(
            Long cid, Integer treasuryType, Instant fromDate, Instant toDate, Pageable pageable) {
        int typeFilter = treasuryType == null ? -1 : treasuryType;
        return treasuryPaymentRepo.listCancelableDocuments(cid, typeFilter, fromDate, toDate, pageable)
                .map(TreasuryPayment::toDTO);
    }

    // No @Transactional here: each item commits or rolls back independently inside cancelSingle (REQUIRES_NEW).
    public Map<String, Object> cancelMulti(Long cid, String uid, CancelMultiTransHeaderRequest request) {
        List<Long> ids = request.validateAndGetIds();
        List<TransCancelResult> successItems = new ArrayList<>();
        List<TransCancelResult> failedItems = new ArrayList<>();
        for (Long id : ids) {
            TransCancelResult result = cancelOne(cid, uid, id, request.getPostingType());
            (result.isSuccess() ? successItems : failedItems).add(result);
        }
        return Map.of("success", successItems, "failed", failedItems);
    }

    private TransCancelResult cancelOne(Long cid, String uid, Long id, Integer postingType) {
        TreasuryPayment root = treasuryPaymentRepo.findByCompanyIdAndId(cid, id).orElse(null);
        String documentNumber = root == null ? null : root.getDocumentNumber();
        try {
            TreasuryPaymentDTO cancelDoc = applicationContext.getBean(TreasuryPaymentCancelService.class)
                    .cancelSingle(cid, uid, id, postingType);
            return TransCancelResult.builder()
                    .id(id)
                    .success(true)
                    .documentNumber(documentNumber)
                    .cancelId(cancelDoc.getId())
                    .cancelDocumentNumber(cancelDoc.getDocumentNumber())
                    .build();
        } catch (BusinessException e) {
            return TransCancelResult.builder()
                    .id(id)
                    .success(false)
                    .documentNumber(documentNumber)
                    .errorCode(e.getCode())
                    .errorMessage(e.getMessage() != null ? ErrorUtil.translate(e.getMessage()) : null)
                    .build();
        } catch (Exception e) {
            log.error("Cancel TreasuryPayment {} failed", id, e);
            return TransCancelResult.builder()
                    .id(id)
                    .success(false)
                    .documentNumber(documentNumber)
                    .errorMessage(e.getMessage() != null ? ErrorUtil.translate(e.getMessage()) : e.getClass().getSimpleName())
                    .build();
        }
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public TreasuryPaymentDTO cancelSingle(Long cid, String uid, Long id, Integer postingType) {
        TreasuryPayment root = treasuryPaymentRepo.findByCompanyIdAndId(cid, id).orElse(null);
        Constants.ValidationCode reason = getCancelBlockReason(cid, root);
        if (reason != null) {
            throw new BusinessException(reason);
        }

        record CancelDraft(Long id, String docNumber, Instant docDate, Instant postingDate) {}
        String refType = root.getReferenceTransaction();
        Long refId = root.getReferenceTransactionId();
        CancelDraft draft = switch (refType) {
            case "AP" -> {
                ApTransHeaderDTO c = apTransHeaderService.createCancelDraft(cid, uid, refId, postingType);
                yield new CancelDraft(c.getId(), c.getDocumentNumber(), c.getDocDate(), c.getPostingDate());
            }
            case "AR" -> {
                ArTransHeaderDTO c = arTransHeaderService.createCancelDraft(cid, uid, refId, postingType);
                yield new CancelDraft(c.getId(), c.getDocumentNumber(), c.getDocDate(), c.getPostingDate());
            }
            case "GL" -> {
                GlTransHeader c = glTransHeaderService.createCancelDraft(cid, uid, refId, postingType);
                yield new CancelDraft(c.getId(), c.getDocumentNumber(), c.getDocDate(), c.getPostingDate());
            }
            case "TREASURY_HEADER" -> {
                TreasuryHeaderDTO c = treasuryHeaderService.createCancelDraft(cid, uid, refId, postingType);
                yield new CancelDraft(c.getId(), c.getDocumentNumber(), c.getDocDate(), c.getPostingDate());
            }
            default -> throw new BusinessException(Constants.ValidationCode.data_not_found);
        };

        TreasuryPaymentDTO cancelDto = TreasuryPayment.toDTO(root);
        cancelDto.setId(null);
        cancelDto.setState(null);
        cancelDto.setReferenceNumber(root.getReferenceNumber());
        cancelDto.setDocumentNumber(draft.docNumber());
        cancelDto.setDocDate(draft.docDate() != null ? draft.docDate() : root.getDocDate());
        cancelDto.setPostingDate(draft.postingDate() != null ? draft.postingDate() : root.getPostingDate());
        cancelDto.setReferenceTransactionId(draft.id());
        cancelDto.setTransactionStage(Constants.TRANSACTION_HEADER_STATUS.draft.v());
        cancelDto.setCancelStatus(Constants.CANCEL_STATUS_OPEN);
        cancelDto.setCancelFromId(root.getId());
        cancelDto.setRootDocumentNumber(root.getDocumentNumber());

        return treasuryPaymentService.create(cid, uid, cancelDto);
    }

    private Constants.ValidationCode getCancelBlockReason(Long cid, TreasuryPayment root) {
        if (root == null || !Objects.equals(root.getStatus(), Constants.ENTITY_ACTIVE)) {
            return Constants.ValidationCode.treasury_payment_not_found;
        }
        if (!Objects.equals(root.getTransactionStage(), Constants.TRANSACTION_HEADER_STATUS.approved.v())) {
            return Constants.ValidationCode.cancel_document_not_approved;
        }
        if (root.getCancelStatus() != null && !Objects.equals(root.getCancelStatus(), Constants.CANCEL_STATUS_NORMAL)) {
            return Constants.ValidationCode.cancel_document_invalid_cancel_status;
        }
        if (root.getReferenceTransaction() == null || root.getReferenceTransactionId() == null) {
            return Constants.ValidationCode.data_not_found;
        }
        if (treasuryPaymentRepo.existsByCompanyIdAndStatusAndCancelFromIdAndCancelStatusAndTransactionStageNot(
                cid, Constants.ENTITY_ACTIVE, root.getId(),
                Constants.CANCEL_STATUS_OPEN, Constants.TRANSACTION_HEADER_STATUS.reject.v())) {
            return Constants.ValidationCode.cancellation_record_already_exists;
        }
        return switch (root.getReferenceTransaction()) {
            case "AP" -> apTransHeaderService.checkCancelById(cid, root.getReferenceTransactionId());
            case "AR" -> arTransHeaderService.checkCancelById(cid, root.getReferenceTransactionId());
            case "GL" -> glTransHeaderService.checkCancelById(cid, root.getReferenceTransactionId());
            case "TREASURY_HEADER" -> treasuryHeaderService.checkCancelById(cid, root.getReferenceTransactionId());
            default -> Constants.ValidationCode.data_not_found;
        };
    }
}
