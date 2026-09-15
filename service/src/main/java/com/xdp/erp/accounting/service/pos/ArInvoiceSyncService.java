package com.xdp.erp.accounting.service.pos;

import com.xdp.erp.accounting.dto.CurrencyDetailDTO;
import com.xdp.erp.accounting.model.ArTransHeader;
import com.xdp.erp.accounting.repo.ArTransHeaderRepo;
import com.xdp.erp.accounting.request.oldMd.ApproveRequest;
import com.xdp.erp.accounting.service.ArTransHeaderService;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.erp.accounting.share.dto.ArTransDetailShareDto;
import com.xdp.erp.accounting.share.dto.ArTransHeaderShareDto;
import com.xdp.erp.accounting.share.dto.GlTransDetailsSegmentDTO;
import com.xdp.erp.accounting.share.dto.pos.ArInvoiceSyncDetail;
import com.xdp.erp.accounting.share.dto.pos.ArInvoiceSyncMessage;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.md.sdk.dto.erp.ErpAccountDTO;

import static com.xdp.erp.accounting.utils.ErrorUtil.errorMessage;
import com.xdp.md.sdk.dto.erp.PeriodDTO;
import com.xdp.md.sdk.dto.erp.SegmentDTO;
import com.xdp.md.sdk.dto.erp.TransCoaDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.text.ParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
public class ArInvoiceSyncService {

    private final ErpMdModuleService mdService;
    private final ArTransHeaderService arTransHeaderService;
    private final ArTransHeaderRepo repo;

    public void syncInvoiceToAr(Long cid, ArInvoiceSyncMessage message) {
        String uid = message.getUid() != null ? message.getUid() : "system";
        log.info("---> ArInvoiceSyncService.syncInvoiceToAr() START cid={}, invoiceId={}, docNo={}, detailCount={}",
                cid, message.getInvoiceId(), message.getDocNo(),
                message.getDetails() != null ? message.getDetails().size() : 0);

        ArTransHeader arTransHeader = repo.findByCompanyIdAndReferenceDocumentAndBillId(cid,message.getDocNo(),message.getPartnerInvoiceId());
        if (arTransHeader != null){
            log.info("Exist arTransHeader billId{} refDoc {} ", arTransHeader.getBillId(), arTransHeader.getReferenceDocument());
            return;
        }

        List<TransCoaDTO> transCoaDTOS = mdService.getTransCoaByCode(cid, uid, message.getTransCode());
        if (ObjectUtils.isEmpty(transCoaDTOS)) {
            throw new BusinessException(errorMessage("transaction-type-not-found-by-code", message.getTransCode()));
        }
        TransCoaDTO transCoaDTO = transCoaDTOS.get(0);

        CurrencyDetailDTO currencyDTO = mdService.getCurrencyByCode(cid, uid, message.getCurrency());
        if (currencyDTO == null) {
            throw new BusinessException(errorMessage("currency-not-found-message", message.getCurrency()));
        }

        PeriodDTO periodDTO = mdService.getPeriodByDate(cid, uid, message.getPostingDate());
        if (periodDTO == null) {
            throw new BusinessException(errorMessage("period-not-found-for-date", message.getPostingDate()));
        }

        Map<String, Long> accountCodeToIdMap = mdService.getAllAccountByCid(cid, uid)
                .stream()
                .collect(Collectors.toMap(
                        ErpAccountDTO::getAccountCode,
                        ErpAccountDTO::getId,
                        (existing, replacement) -> existing
                ));

        // đổi tượng quan tri
//        List<SegmentValueDTO> segmentValueDTOS = mdService.getAllSegmentValue(cid, uid);
        // chiều quan trị
        Map<Long, SegmentDTO> segmentDTOMap = mdService.getAllSegment(cid, uid)
                .stream()
                .collect(Collectors.toMap(SegmentDTO::getId, segmentDTO -> segmentDTO));

        List<ArTransDetailShareDto> details = new ArrayList<>();
        if (message.getDetails() != null) {
            int index = 1;
            for (ArInvoiceSyncDetail d : message.getDetails()) {
                Long accountId = accountCodeToIdMap.get(d.getGlAccount());
                if (accountId == null) {
                    log.warn("---> ArInvoiceSyncService: account not found code={}, skip line", d.getGlAccount());
                    continue;
                }
                int recordType = "CREDIT".equalsIgnoreCase(d.getType())
                        ? Constants.TRANSACTION_RECORD_TYPE_CREDIT
                        : Constants.TRANSACTION_RECORD_TYPE_DEBIT;
                boolean isTax = "VAT".equalsIgnoreCase(d.getLineType());
                BigDecimal amount = "CREDIT".equalsIgnoreCase(d.getType())
                        ? (d.getLocalAmount() != null ? d.getLocalAmount().negate() : BigDecimal.ZERO)
                        : (d.getLocalAmount() != null ? d.getLocalAmount() : BigDecimal.ZERO);

                //map vùng quan trị từ invoice
                List<GlTransDetailsSegmentDTO> segments = new ArrayList<>();
                if (!isTax && d.getElements() != null && !d.getElements().isEmpty()) {
                    d.getElements().forEach((segmentId, segmentValueId) -> {
                        GlTransDetailsSegmentDTO segmentDTO = new GlTransDetailsSegmentDTO();
                        segmentDTO.setSegmentId(segmentId);
                        segmentDTO.setSegmentValueId(segmentValueId);
                        SegmentDTO segment = segmentDTOMap.get(segmentId);
                        if (segment != null) {
                            segmentDTO.setSegmentValueName(segment.getSegmentName());
                        }
                        segments.add(segmentDTO);
                    });
                }

                ArTransDetailShareDto detail = new ArTransDetailShareDto();
                detail.setAccountId(accountId);
                detail.setRecordType(recordType);
                detail.setLocalAmount(amount);
                detail.setBaseAmount(amount);
                detail.setIsTax(isTax);
                detail.setTaxId(d.getTaxId());
                detail.setQuantity(d.getQuantity() != null ? d.getQuantity().intValue() : 0);
                detail.setReferenceItemId(d.getTransactionId());
                detail.setCustomerId(message.getCustomerId());
                detail.setClearingStatus(1);
                detail.setBlockStatus(1);
                detail.setIndexItem(index++);
                detail.setCashflowTypeId(d.getCashflowTypeId());
                detail.setSegments(segments);
                details.add(detail);
            }
        }

        if (details.isEmpty()) {
            throw new BusinessException(errorMessage("no-valid-gl-line-to-create-ar", message.getDocNo()));
        }

        ArTransHeaderShareDto dto = new ArTransHeaderShareDto();
        dto.setCustomerId(message.getCustomerId());
        dto.setCashflowTypeId(message.getCashflowTypeId());
        dto.setDocDate(message.getDocDate());
        dto.setPostingDate(message.getPostingDate());
        dto.setDueDate(message.getDueDate());
        dto.setDescription("scm-invoice :" + message.getDocNo() + " " + message.getDescription());
        dto.setReferenceDocument(message.getDocNo());
        dto.setBillId(message.getPartnerInvoiceId()); // billId
        dto.setDeliveryOrderIds(message.getInvoiceId() != null ? message.getInvoiceId().toString() : null); // invocieId
        dto.setTransactionTypeId(transCoaDTO.getTransactionTypeId());
        dto.setSobId(transCoaDTO.getSetOfBooksId());
        dto.setFromCurrencyId(currencyDTO.getId());
        dto.setPeriodId(periodDTO.getId());
        dto.setFiscalYearId(periodDTO.getFiscalYearId());
        dto.setExchangeRate(message.getExchangeRate() != null ? BigDecimal.valueOf(message.getExchangeRate()) : BigDecimal.ONE);
        dto.setModuleId(2L);
        dto.setPostingType(1);
        dto.setCancelStatus(message.getCancelStatus() != null ? message.getCancelStatus() : 0);
        dto.setArDocType(Constants.AR_DOC_TYPE.customerInvoice.v());
        dto.setIsClearing(false);
        dto.setTaxCal(1);
        dto.setTransStage(1);
        dto.setStatus(1);
        dto.setCreateInvoice(true);
        dto.setInvoiceNo(message.getInvoiceNo());
        dto.setInvoiceSign(message.getInvoiceSign());
        dto.setInvoiceFormat(message.getInvoiceFormat());
        dto.setInvoiceDate(message.getInvoiceDate());
        dto.setCompanyId(cid);
        dto.setCreateBy(uid);
        dto.setDetails(details);

        ArTransHeaderShareDto result = arTransHeaderService.createByDo(cid, uid, dto);
        if (result == null) return;
        log.info("---> ArInvoiceSyncService: created AR headerId={}", result.getId());

        try {
            arTransHeaderService.changeStage(cid, uid, new ApproveRequest(result.getId(), Constants.TRANSACTION_HEADER_STATUS.approved.v()));
            log.info("---> ArInvoiceSyncService.syncInvoiceToAr() DONE cid={}, invoiceId={}, arHeaderId={}", cid, message.getInvoiceId(), result.getId());
        } catch (ParseException e) {
            log.error("---> ArInvoiceSyncService: changeStage FAILED headerId={}: {}", result.getId(), e.getMessage(), e);
            throw new BusinessException(errorMessage("approve-ar-trans-failed", e.getMessage()));
        }
    }
}
