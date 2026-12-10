package com.xdp.erp.accounting.new_feature.service;


import com.xdp.erp.accounting.dto.ApTransDetailDTO;
import com.xdp.erp.accounting.dto.ApTransHeaderDTO;
import com.xdp.erp.accounting.dto.CustomerDTO;
import com.xdp.erp.accounting.dto.TaskCountResponse;
import com.xdp.erp.accounting.model.CoElement;
import com.xdp.erp.accounting.model.CoElementDetail;
import com.xdp.erp.accounting.new_feature.dto.*;
import com.xdp.erp.accounting.model.GlTransHeader;
import com.xdp.erp.accounting.new_feature.dto.filter.TreasuryHeaderFilter;
import com.xdp.erp.accounting.new_feature.dto.request.TreasuryPaymentDetailReportRequest;
import com.xdp.erp.accounting.new_feature.dto.response.TreasuryPaymentDetailLineDTO;
import com.xdp.erp.accounting.new_feature.model.*;
import com.xdp.erp.accounting.new_feature.repo.*;
import com.xdp.erp.accounting.process.ExcelHeader;
import com.xdp.erp.accounting.process.ExcelRow;
import com.xdp.erp.accounting.repo.CoElementDetailRepo;
import com.xdp.erp.accounting.repo.CoElementRepo;
import com.xdp.erp.accounting.repo.GlTransHeaderRepo;
import com.xdp.erp.accounting.request.CreateApTransHeaderDTO;
import com.xdp.erp.accounting.service.ApTransHeaderService;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.erp.accounting.service.GlTransHeaderService;
import com.xdp.erp.accounting.service.SupportService;
import com.xdp.erp.accounting.share.dto.*;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.erp.accounting.utils.ConstantsAccounting;
import com.xdp.erp.accounting.utils.excel_helper.ExcelUtils;
import com.xdp.erp.accounting.utils.excel_helper.dto.ExcelHeaderDTO;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;
import com.xdp.lib.utils.CompareUtil;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.md.sdk.dto.erp.ErpAccountDTO;
import com.xdp.md.sdk.dto.erp.PeriodDTO;
import com.xdp.workflow.sdk.service.WorkflowService;
import io.vertx.core.json.JsonObject;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections.CollectionUtils;
import org.apache.commons.collections.MapUtils;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;


import static com.xdp.erp.accounting.utils.ErrorUtil.errorMessage;

@Service
@RequiredArgsConstructor
@Slf4j
public class TreasuryHeaderService {

    private final CommonErrorLogService commonErrorLogService;
    private final WorkflowService workflowService;
    private final TreasuryTransactionService treasuryTransactionService;
    private final TreasuryForecastService treasuryForecastService;
    private final GlTransHeaderService glTransHeaderService;
    private final ApTransHeaderService apTransHeaderService;
    private final SupportService supportService;
    private final ErpMdModuleService erpMdModuleService;
    private final TreasuryPaymentService treasuryPaymentService;
    private final AccountTreasuryHistoryService accountTreasuryHistoryService;

    private final TreasuryHeaderRepo treasuryHeaderRepo;
    private final TreasuryDetailsRepo treasuryDetailsRepo;
    private final TreasuryForecastRepo treasuryForecastRepo;
    private final CoElementRepo coElementRepo;
    private final CoElementDetailRepo coElementDetailRepo;
    private final TreasuryProfileRepo treasuryProfileRepo;
    private final GlTransHeaderRepo glTransHeaderRepo;
    private final TransactionPaymentHistoryRepo transactionPaymentHistoryRepo;
    private final ErpReferenceRepo erpReferenceRepo;
    private final TreasuryPaymentRepo treasuryPaymentRepo;
    private final ErpContractRepo erpContractRepo;

    @Transactional
    public TreasuryHeaderDTO create(Long cid, String uid, TreasuryHeaderDTO request) {
        // create header
        validateCreateRequest(request, cid);
        // Gắn tag hủy giao dịch NGAY LÚC TẠO MỚI, nhưng CHƯA đụng vào giao dịch gốc - giao dịch gốc chỉ
        // chính thức bị đánh dấu CANCEL khi giao dịch hủy này được DUYỆT (xem finishRequest()), vì lúc
        // tạo còn draft, có thể bị từ chối.
        TreasuryHeader rootTransaction = resolveRootTreasuryHeaderForCancel(cid, request);
        if (rootTransaction != null) {
            request.setCancelStatus(Constants.CANCEL_STATUS_OPEN);
            request.setRootDocumentNumber(rootTransaction.getDocumentNumber());
            request.setCancelFromId(rootTransaction.getId());
        }
        TreasuryHeader header = createHeader(cid, uid, request);
        applyPostingType(request.getTreasuryDetails(), header.getPostingType());
        applyPostingType(request.getTreasuryVendorDetails(), header.getPostingType());
        // create details
        List<TreasuryDetails> details = createDetails(cid, uid, header, request);
        // save segments
        processSegments(cid, uid, request.getTreasuryDetails(), details);
        // validate truoc khi sync GL cho GD thanh toan
        if (request.getTransDocType() == 1){
            validateDataSyncGL(cid, uid, header, details);
        }else {
            // validate truoc khi sync AP cho GD giai ngan
            validateDataSyncAP(cid, uid, header, details);
        }
        // Create histories mapping payment - transaction
        treasuryTransactionService.createTreasuryHistories(
                cid,
                uid,
                request.getTreasuryTransactionDTOS(),
                header.getTreasuryProfileId(),
                header.getId(),
                header.getCancelFromId(),
                header.getTransDocType());

        // build response
        TreasuryHeaderDTO result = TreasuryHeader.toDTO(header);
        result.setTreasuryDetails(TreasuryDetails.toDTOList(details));
        return result;
    }

    @Transactional
    public TreasuryHeaderDTO update(Long cid, String uid, TreasuryHeaderDTO headerDTO) {
        validateUpdateRequest(headerDTO, cid);
        TreasuryHeader oldHeader = getHeader(headerDTO.getId());
        // Update header
        TreasuryHeader newHeader = updateHeader(cid, uid, oldHeader, headerDTO);
        for (TreasuryDetailsDTO item : headerDTO.getTreasuryDetails()) {
            if (item.getId() != null) {
                coElementDetailRepo.deleteByTransactionItemId(item.getId());
                coElementRepo.deleteByTransactionItemId(item.getId());
            }
        }
        applyPostingType(headerDTO.getTreasuryDetails(), newHeader.getPostingType());
        applyPostingType(headerDTO.getTreasuryVendorDetails(), newHeader.getPostingType());
        // Update details
        List<TreasuryDetails> newDetails = processDetails(cid, uid, newHeader, headerDTO);
        processSegments(cid, uid, headerDTO.getTreasuryDetails(), newDetails);
        // validate before sync GL
        validateDataSyncGL(cid, uid, newHeader, newDetails);
        // Update histories
        treasuryTransactionService.updateTreasuryHistories(cid,
                uid,
                headerDTO.getTreasuryTransactionDTOS(),
                headerDTO.getTreasuryProfileId(),
                headerDTO.getId(),
                headerDTO.getCancelFromId(),
                headerDTO.getTransDocType());
        // build response
        TreasuryHeaderDTO result = TreasuryHeader.toDTO(newHeader);
        result.setTreasuryDetails(TreasuryDetails.toDTOList(newDetails));
        return result;
    }

    @Transactional
    public void delete(Long cid, String uid, Long id) {
        log.info("delete treasury header cid={}, uid={}", cid, uid);
        transactionPaymentHistoryRepo.deleteByTreasuryHeaderIdAndState(id, "DRAFT");
        TreasuryHeader header = getHeader(id);
        treasuryHeaderRepo.delete(header);
    }

    public TreasuryHeaderDTO getDetail(Long cid, String uid, Long id) {
        TreasuryHeader header = getHeader(id);
        List<TreasuryDetails> details = getDetails(id);
        TreasuryHeaderDTO dto = TreasuryHeader.toDTO(header);
        List<TreasuryDetailsDTO> detailsDTOS = TreasuryDetails.toDTOList(details);
        detailsDTOS = setSegments(detailsDTOS, cid);
        normalizedDetail(detailsDTOS);
        dto.setTreasuryDetails(detailsDTOS);
        dto.setTreasuryTransactionDTOS(treasuryTransactionService.getTransactionByTreasuryHeaderId(id, cid, uid));
        Map<String, Object> workflowConfig = getWorkflowConfig(id);
        dto.setWorkflowConfig(workflowConfig);
        return dto;
    }

    public Page<Map<String, Object>> search(Long cid, String uid, TreasuryHeaderFilter filter, Pageable pageable) {
        filter.normalize();
        Page<Map<String, Object>> page = treasuryHeaderRepo.searchList(filter, cid, uid, pageable);
        if (page.isEmpty()) {
            return page;
        }
        // Loại chứng từ (giấy báo nợ/giấy báo có): lấy treasuryType từ TreasuryPayment
        // có referenceTransactionId = id của TreasuryHeader
        Set<Long> headerIds = page.getContent().stream()
                .map(row -> row.get("id"))
                .filter(Number.class::isInstance)
                .map(id -> ((Number) id).longValue())
                .collect(Collectors.toSet());
        Map<Long, Integer> treasuryTypeMap = headerIds.isEmpty()
                ? Collections.emptyMap()
                : treasuryPaymentRepo.findByCompanyIdAndReferenceTransactionIdIn(cid, headerIds).stream()
                .filter(p -> p.getReferenceTransactionId() != null && p.getTreasuryType() != null)
                .collect(Collectors.toMap(TreasuryPayment::getReferenceTransactionId,
                        TreasuryPayment::getTreasuryType, (a, b) -> a));
        return page.map(row -> {
            Map<String, Object> result = new HashMap<>(row);
            Object id = row.get("id");
            result.put("treasuryType", id instanceof Number
                    ? treasuryTypeMap.get(((Number) id).longValue())
                    : null);
            return result;
        });
    }

    @Transactional
    public TreasuryHeader sendRequest(Long cid, Long id, String uid, Integer state, TreasuryHeaderDTO req, Set<String> include) {
        log.info("Send request include {}", include);
        TreasuryHeader form = treasuryHeaderRepo.findByCompanyIdAndIdForUpdate(cid, id)
                .orElseThrow(() -> new EntityNotFoundException(GlTransHeader.class, id));

        Integer currentStage = form.getTransactionStage();
        if (Objects.equals(state, Constants.TRANSACTION_HEADER_STATUS.reject.v())) {
            // Phiếu DRAFT chưa có workflow nên không gọi cancelRequest.
            // Phiếu WAITING mới cần thu hồi workflow trước khi chuyển REJECT.
            if (Objects.equals(currentStage, Constants.TRANSACTION_HEADER_STATUS.waiting.v())) {
                workflowService.cancelRequest(
                        RequestContext.of(cid, uid), form.getId(), "treasury_header", form.getType());
            } else if (!Objects.equals(currentStage, Constants.TRANSACTION_HEADER_STATUS.draft.v())) {
                throw new BusinessException(Constants.ValidationCode.invalid_workflow);
            }

            form.setTransactionStage(state);
            treasuryPaymentService.changeState(
                    cid, uid, Constants.CLASS_NAME.TREASURY_HEADER.v(), form.getId(), state);
            return treasuryHeaderRepo.save(form);
        }

        if (!Objects.equals(state, Constants.TRANSACTION_HEADER_STATUS.waiting.v())
                || !Objects.equals(currentStage, Constants.TRANSACTION_HEADER_STATUS.draft.v())) {
            throw new BusinessException(Constants.ValidationCode.invalid_workflow);
        }

        startProcess(cid, uid, form, req.getLocale());
        form.setTransactionStage(state);
        return treasuryHeaderRepo.save(form);
    }

    @Transactional
    public void finishRequest(Long cid, String uid, Map<String, Object> payload, Integer state) {
        log.info("---> finishRequest() ---> payload: {}, uid {}", payload, uid);
        Long rootId = MapUtils.getLong(payload, "rootId", 0L);
        String logType = Constants.COMMON_ERR_TYPE.finish_request_treasury_header.v();
        try {
            Long processInstanceId = MapUtils.getLong(payload, "processInstanceId", 0L);
            if (CompareUtil.compare(rootId, 0L) && CompareUtil.compare(processInstanceId, 0L)) {
                throw new BusinessException(Constants.ValidationCode.invalid_workflow);
            }

            TreasuryHeader form = treasuryHeaderRepo.findByCompanyIdAndIdForUpdate(cid, rootId)
                    .orElseThrow(() -> new EntityNotFoundException(TreasuryHeader.class, rootId));

            boolean approved = Objects.equals(state, Constants.TRANSACTION_HEADER_STATUS.approved.v());
            boolean rejected = Objects.equals(state, Constants.TRANSACTION_HEADER_STATUS.reject.v());
            if (!approved && !rejected) {
                throw new BusinessException(Constants.ValidationCode.invalid_workflow);
            }
            Integer previousStage = form.getTransactionStage();
            if (Objects.equals(previousStage, state)) {
                commonErrorLogService.afterSuccess(cid, rootId, logType);
                return;
            }
            if (Objects.equals(previousStage, Constants.TRANSACTION_HEADER_STATUS.approved.v())
                    || Objects.equals(previousStage, Constants.TRANSACTION_HEADER_STATUS.reject.v())) {
                throw new BusinessException(Constants.ValidationCode.invalid_workflow);
            }

            boolean approving = approved;
            form.setTransactionStage(state);

            if (approving) {
                TreasuryProfile profile = treasuryProfileRepo
                        .findByIdAndCompanyIdAndStatus(
                                form.getTreasuryProfileId(), cid, Constants.ENTITY_ACTIVE)
                        .orElseThrow(() -> new BusinessException(Constants.ValidationCode.treasury_profile_not_found));

                // Chỉ cập nhật payment history, transaction, hồ sơ và forecast khi phiếu thực sự được duyệt.
                // REJECT không được ghi nhận thanh toán hoặc phát sinh đồng bộ GL/AP.
                treasuryTransactionService.updatePaidAmountByHeaderId(
                        cid, uid, form.getId(), profile, true);

                List<TreasuryDetails> details = getDetails(form.getId());
                syncErp(cid, uid, form, details);
                updateAccountTreasuryHistory(cid, uid, form, details);

                // Phiếu hủy chỉ đánh dấu phiếu gốc sau khi phiếu hủy được duyệt thành công.
                if (Objects.equals(form.getCancelStatus(), Constants.CANCEL_STATUS_OPEN)
                        && form.getCancelFromId() != null) {
                    treasuryHeaderRepo.findByCompanyIdAndId(cid, form.getCancelFromId()).ifPresent(rootHeader -> {
                        rootHeader.setCancelStatus(Constants.CANCEL_STATUS_CANCEL);
                        rootHeader.setCancelFromId(form.getId());
                        rootHeader.setUpdateBy(uid);
                        rootHeader.setModifiedDate(Instant.now());
                        treasuryHeaderRepo.save(rootHeader);
                    });
                    treasuryPaymentService.markCanceled(
                            cid, uid, Constants.CLASS_NAME.TREASURY_HEADER.v(), form.getCancelFromId(), form.getId());
                }

                if (profile.getUseForecast()) {
                    processForecast(cid, uid, form.getTreasuryProfileId());
                }
            }

            // Cập nhật trạng thái liên kết cho cả APPROVED và REJECT; thao tác này không tự tạo GL/AP.
            if (!Objects.equals(previousStage, state)) {
                treasuryPaymentService.changeState(
                        cid, uid, Constants.CLASS_NAME.TREASURY_HEADER.v(), form.getId(), state);
            }
            treasuryHeaderRepo.save(form);

            commonErrorLogService.afterSuccess(cid, rootId, logType);
        } catch (Exception e) {
            commonErrorLogService.createLog(cid, uid, logType, rootId, e);
            if (e instanceof BusinessException) {
                throw (BusinessException) e;
            }
            throw new BusinessException(Constants.ValidationCode.finish_request_failed);
        }
    }

    private void syncErp(Long cid, String uid, TreasuryHeader form, List<TreasuryDetails> details){
        if(form.getTransDocType() == 1){// GD Thanh toan -> sync GL
            GlTransHeaderDTO syncGl = createTreasuryGeneralLedger(cid, uid, form, details);
            log.info("---> TH.finishRequest() ---> syncGl success id {}", syncGl.getId());
        }else { // GD Giai ngan -> sync AP, GL
            List<Long> apIdsToSync = new ArrayList<>();
            Long disbursementApId = syncDisbursementVendorAp(cid, uid, form, details);// NCC giai ngan
            if (disbursementApId != null) {
                apIdsToSync.add(disbursementApId);
            }
            List<Long> vendorApIds = syncVendorsAp(cid, uid, form, details); //NCC nhan tien (chi giai ngan gian tiep)
            if (!vendorApIds.isEmpty()) {
                apIdsToSync.addAll(vendorApIds);
            }
            // approve each AP
            for (Long apId : apIdsToSync){
                // create GL & approved
                Map<String, Object> payload = new HashMap<>();
                payload.put("rootId", apId);
                apTransHeaderService.finishRequest(cid, "system", payload, Constants.WORKFLOW_STATUS.approved.v());
            }
        }
    }

    private List<Long> syncVendorsAp(Long cid,
                                 String uid,
                                 TreasuryHeader treasuryHeader,
                                 List<TreasuryDetails> treasuryDetails){
        List<Long> apResponseToApprove = new ArrayList<>();
        if (treasuryHeader.getTransDocType() != 3 || treasuryHeader.getVendorIds().isEmpty()){
            return apResponseToApprove; // //chỉ giai ngan gian tiep
        }

        List<ErpReference> documentReferences = new ArrayList<>();

        // build AP each vendor
        for (Long vendorId : treasuryHeader.getVendorIds()){
            // build AP request
            CreateApTransHeaderDTO createApTransHeaderDTO = buildCreateApTransHeaderRequest(cid, uid, treasuryHeader, 3, vendorId);
            // document number cho rieng AP
            String documentNumber = generateCode(cid, uid, treasuryHeader.getPostingDate());
            createApTransHeaderDTO.setDocumentNumber(documentNumber);
            // get vendor detail
            List<TreasuryDetails> vendorDetails = treasuryDetails.stream()
                    .filter(detail -> Objects.equals(detail.getVendorId(), vendorId))
                    .toList();
            // build vendor detail
            List<ApTransDetailDTO> items = buildCreateApTransDetailsRequest(cid, vendorDetails);
            // Set payment accountId, vendorId and return type payment
            Integer treasuryType = normalizedPaymentInfo(cid, uid, createApTransHeaderDTO, items, vendorId);
            createApTransHeaderDTO.setItems(items);
            // create AP
            ApTransHeaderDTO res = apTransHeaderService.create(cid, uid, createApTransHeaderDTO);
            createTreasuryPayment(cid, uid, res, treasuryHeader.getTotalAmount(), Constants.TRANSACTION_HEADER_STATUS.approved.v(), treasuryType);
            // add to approve
            if (res.getId() != null){
                apResponseToApprove.add(res.getId());
                ErpReference reference = new ErpReference();
                reference.setReferenceId(res.getId());
                reference.setRootStrField(treasuryHeader.getDocumentNumber());// root document number
                reference.setReferenceStrField(documentNumber); // payment document number
                reference.setFieldType(Constants.FIELD_TYPE.document_number.v());
                reference.setDescription("AP");
                documentReferences.add(reference);
            }
        }
        // save reference info
        erpReferenceRepo.saveAll(documentReferences);
        return apResponseToApprove;
    }


    private Integer normalizedPaymentInfo(
            Long cid,
            String uid,
            CreateApTransHeaderDTO headerDTO,
            List<ApTransDetailDTO> details,
            Long vendorId
    ) {
        if (CollectionUtils.isEmpty(details)) {
            throw new BusinessException(Constants.ValidationCode.finish_request_failed);
        }

        Long creditAccountId = null;
        // Normalize debit / credit accounts
        for (ApTransDetailDTO detail : details) {
            detail.setDocumentNumberHeader(headerDTO.getDocumentNumber());
            detail.setVendorId(vendorId);
            if (Objects.equals(detail.getRecordType(), 1)) {
                creditAccountId = detail.getAccountId();
            }
        }

        if (creditAccountId == null) {
            throw new BusinessException(Constants.ValidationCode.finish_request_failed);
        }

        // Identify new credit account code
        String creditAccountCode = null;
        List<ErpAccountDTO> accounts = erpMdModuleService.getAllByCid(cid, uid);
        for (ErpAccountDTO account : accounts) {
            if (Objects.equals(account.getId(), creditAccountId)) {
                creditAccountCode = account.getAccountCode();
                break;
            }
        }
        /*
         * 111 -> Phiếu chi
         * 112 -> Giấy báo nợ
         */
        if (creditAccountCode != null && creditAccountCode.startsWith("111")) {
            return 1;
        }

        if (creditAccountCode != null && creditAccountCode.startsWith("112")) {
            return 3;
        }

        throw new BusinessException(Constants.ValidationCode.finish_request_failed);
    }

    private CreateApTransHeaderDTO buildCreateApTransHeaderRequest(Long cid,
                                                                   String uid,
                                                                   TreasuryHeader treasuryHeader,
                                                                   Integer apDocType,
                                                                   Long vendorId){
        // build AP request
        return CreateApTransHeaderDTO.builder()
                .vendorId(vendorId)
                .paymentMethod(treasuryHeader.getPaymentMethod())
                .transactionTypeId(treasuryHeader.getTransactionTypeId())
                .postingType(treasuryHeader.getPostingType())
                .isClearing(false)
                .isPaymentBlock(false)
                .documentNumber(treasuryHeader.getDocumentNumber())
                .cancelStatus(treasuryHeader.getCancelStatus())
                .accountBank(treasuryHeader.getAccountBankId())
                .sobId(treasuryHeader.getSobId())
                .exchangeRate(treasuryHeader.getExchangeRate())
                .exchangeRateType(treasuryHeader.getExchangeRateType())
                .accountBank(treasuryHeader.getAccountBankId())
                .houseBankId(treasuryHeader.getHouseBankId())
                .fromCurrencyId(treasuryHeader.getCurrencyId())
                .docDate(treasuryHeader.getDocDate())
                .postingDate(treasuryHeader.getPostingDate())
                .periodId(treasuryHeader.getPeriodId())
                .description(treasuryHeader.getDescription())
                .transStage(Constants.TRANSACTION_HEADER_STATUS.draft.v())
                .cashflowTypeId(treasuryHeader.getCashflowTypeId())
                .paymentMethod(treasuryHeader.getPaymentMethod())
                .cancelStatus(treasuryHeader.getCancelStatus())
                .moduleId(5L)// module AP
                .apDocType(apDocType)// 1: Tang giam cong no, 2: Tra truoc NCC, 3: Thanh toan
                .rootDocumentNumber(treasuryHeader.getRootDocumentNumber())
                .companyId(cid)
                .createBy(uid)
                .createDate(Instant.now())
                .build();
    }

    private List<ApTransDetailDTO> buildCreateApTransDetailsRequest(Long cid, List<TreasuryDetails> treasuryDetails){
        // Load CoElement for build segments
        List<Long> detailIds = treasuryDetails.stream()
                .map(TreasuryDetails::getId)
                .filter(Objects::nonNull)
                .toList();

        List<CoElement> listCoElements = detailIds.isEmpty()
                ? Collections.emptyList()
                : coElementRepo.findByCompanyIdAndTransactionItemIdIn(cid, detailIds);

        Map<Long, CoElement> coElementMap = listCoElements.stream()
                .collect(Collectors.toMap(
                        CoElement::getTransactionItemId,
                        Function.identity()
                ));

        return treasuryDetails.stream()
                .sorted(Comparator.comparing(TreasuryDetails::getIndexItem, Comparator.nullsLast(Integer::compareTo)))
                .map(detail -> buildApTransDetailDTO(cid, detail, coElementMap))
                .toList();
    }

    private Long syncDisbursementVendorAp(Long cid,
                          String uid,
                          TreasuryHeader treasuryHeader,
                          List<TreasuryDetails> treasuryDetails) {
        // build AP request
        CreateApTransHeaderDTO createApTransHeaderDTO = buildCreateApTransHeaderRequest(cid, uid, treasuryHeader, 1, treasuryHeader.getDisbursementVendorId());
        // detail disburse vendor
        List<TreasuryDetails> disburseDetails = treasuryDetails.stream()
                .filter(detail -> Objects.equals(detail.getVendorId(), treasuryHeader.getDisbursementVendorId()))
                .toList();
        // build detail
        List<ApTransDetailDTO> items = buildCreateApTransDetailsRequest(cid, disburseDetails);
        createApTransHeaderDTO.setItems(items);
        // create AP
        ApTransHeaderDTO res = apTransHeaderService.create(cid, uid, createApTransHeaderDTO);
        //createTreasuryPayment(cid, uid, res, treasuryHeader.getTreasuryType(), Constants.TRANSACTION_HEADER_STATUS.approved.v());
        return res.getId();
    }

    private void createTreasuryPayment(Long cid,
                                       String uid,
                                       ApTransHeaderDTO header,
                                       BigDecimal amount,
                                       Integer state,
                                       Integer treasuryType){
        TreasuryPaymentDTO request = TreasuryPaymentDTO.builder()
                .apDocType(header.getApDocType())
                .cashflowTypeId(header.getCashflowTypeId())
                .docDate(header.getDocDate())
                .documentNumber(header.getDocumentNumber())
                .paymentMethod(header.getPaymentMethod())
                .postingDate(header.getPostingDate())
                .transactionStage(state)
                .referenceTransactionId(header.getId())
                .treasuryType(treasuryType)
                .typeCreate(3)
                .currencyId(header.getFromCurrencyId())
                .vendorId(header.getVendorId())
                .description(header.getDescription())
                .referenceTransaction("AP")
                .localAmount(amount)
                .companyId(cid)
                .createBy(uid)
                .build();

        treasuryPaymentService.create(cid, uid, request);
    }

    private ApTransDetailDTO buildApTransDetailDTO(Long cid, TreasuryDetails detail, Map<Long, CoElement> coElementMap) {
        ApTransDetailDTO item = new ApTransDetailDTO();
        item.setVendorId(detail.getVendorId());
        item.setBaseAmount(detail.getBaseAmount().abs());
        item.setLocalAmount(detail.getLocalAmount().abs());
        item.setReferenceItemId(detail.getReferenceItemId() != null ? detail.getReferenceItemId() : detail.getId());
        item.setDescription(detail.getDescription());
        item.setRecordType(detail.getRecordType());
        item.setClearingStatus(1);
        item.setBlockStatus(1);
        item.setIndexItem(detail.getIndexItem());
        item.setAccountId(detail.getAccountId());
        item.setCompanyId(detail.getCompanyId());
        item.setCreateBy(detail.getCreateBy());
        item.setCreateDate(Instant.now());

        CoElement coElement = coElementMap.get(detail.getId());
        if (coElement != null){
            item.setControllingAreaId(coElement.getControllingAreaId());
            item.setSecondaryCostElementId(coElement.getSecondaryCostElementId());
        }

        // Build segments
        item.setSegments(buildSegments(cid, detail.getId(), coElementMap));
        return item;
    }

    /**
     * Cộng phát sinh Nợ/Có của các dòng TreasuryDetails thuộc tài khoản "tiền" (accountType = 4) vào
     * AccountTreasuryHistory của hồ sơ vay/tiền gửi tương ứng, phục vụ báo cáo chi tiết thanh
     * toán vay/tiền gửi (Số dư đầu kỳ/cuối kỳ). Gom theo accountId trước khi upsert để 1 chứng từ có
     * nhiều dòng trên cùng 1 TK tiền chỉ tạo/cập nhật đúng 1 lần thay vì lặp theo từng dòng.
     */
    void updateAccountTreasuryHistory(Long cid, String uid, TreasuryHeader form, List<TreasuryDetails> details) {
        if (form.getTreasuryProfileId() == null) {
            return;
        }

        Set<Long> cashAccountIds = erpMdModuleService
                .listAccountIds(cid, uid, String.valueOf(Constants.ACCOUNT_TYPE_CASH))
                .stream()
                .map(ErpAccountDTO::getId)
                .collect(Collectors.toSet());
        if (cashAccountIds.isEmpty()) {
            return;
        }

        List<TreasuryDetails> cashDetails = details.stream()
                .filter(d -> cashAccountIds.contains(d.getAccountId()))
                .toList();
        boolean dropDisbVendor = Objects.equals(form.getTransDocType(), 3)
                && form.getDisbursementVendorId() != null
                && cashDetails.stream().anyMatch(d -> !Objects.equals(d.getVendorId(), form.getDisbursementVendorId()));

        // accountId -> {debitDelta, creditDelta}, cả hai không âm - đúng contract của
        // AccountTreasuryHistoryService#upsert (tự quy ước dấu khi lưu).
        Map<Long, BigDecimal[]> deltaByAccount = new HashMap<>();
        for (TreasuryDetails detail : cashDetails) {
            if (dropDisbVendor && Objects.equals(detail.getVendorId(), form.getDisbursementVendorId())) {
                continue;
            }
            BigDecimal[] delta = deltaByAccount.computeIfAbsent(detail.getAccountId(), k -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
            BigDecimal amount = detail.getLocalAmount() == null ? BigDecimal.ZERO : detail.getLocalAmount().abs();
            if (Constants.TRANSACTION_RECORD_TYPE_DEBIT.equals(detail.getRecordType())) {
                delta[0] = delta[0].add(amount);
            } else {
                delta[1] = delta[1].add(amount);
            }
        }

        for (var entry : deltaByAccount.entrySet()) {
            accountTreasuryHistoryService.upsert(
                    cid, uid, form.getTreasuryProfileId(), entry.getKey(),
                    form.getPostingDate(), entry.getValue()[0], entry.getValue()[1]);
        }
    }


    public TaskCountResponse countTask(RequestContext context) {
        return treasuryHeaderRepo.countTaskSummary(context.getCompanyId(), context.getRequester());
    }

    //Báo cáo chi tiết thanh toán vay/tiền gửi
    public List<TreasuryPaymentDetailLineDTO> paymentDetailReport(Long cid, String uid, TreasuryPaymentDetailReportRequest request) {
        validatePaymentDetailReportRequest(request);
        request.normalized();

        List<Long> allCashAccountIds = getCashAccountIds(cid, uid);
        if (allCashAccountIds.isEmpty()) {
            throw new BusinessException(Constants.ValidationCode.treasury_payment_detail_report_no_cash_account_found);
        }

        List<Long> cashAccountIds = request.getAccountIds().isEmpty()
                ? allCashAccountIds
                : allCashAccountIds.stream().filter(request.getAccountIds()::contains).toList();
        if (cashAccountIds.isEmpty()) {
            return Collections.emptyList();
        }

        List<Long> requestedProfileIds = request.getTreasuryProfileIds().isEmpty()
                ? List.of(0L)
                : new ArrayList<>(request.getTreasuryProfileIds());

        List<TreasuryPaymentDetailRawDTO> rawLines = treasuryHeaderRepo.listPaymentDetailLines(
                cid, requestedProfileIds, cashAccountIds, request.getFromDate(), request.getToDate());
        if (rawLines.isEmpty()) {
            return Collections.emptyList();
        }

        List<Long> headerIds = rawLines.stream().map(TreasuryPaymentDetailRawDTO::getTreasuryHeaderId).distinct().toList();
        Map<Long, List<Long>> counterAccountIdsByHeader = treasuryHeaderRepo.listCounterAccounts(headerIds, allCashAccountIds).stream()
                .collect(Collectors.groupingBy(TreasuryCounterAccountRawDTO::getTreasuryHeaderId,
                        Collectors.mapping(TreasuryCounterAccountRawDTO::getAccountId, Collectors.toList())));

        Set<Long> offsetAccountIds = request.getOffsetAccountIds();
        if (!offsetAccountIds.isEmpty()) {
            rawLines = rawLines.stream()
                    .filter(row -> !Collections.disjoint(
                            counterAccountIdsByHeader.getOrDefault(row.getTreasuryHeaderId(), Collections.emptyList()),
                            offsetAccountIds))
                    .toList();
            if (rawLines.isEmpty()) {
                return Collections.emptyList();
            }
            headerIds = rawLines.stream().map(TreasuryPaymentDetailRawDTO::getTreasuryHeaderId).distinct().toList();
        }

        Map<Long, List<TreasuryPaymentDetailRawDTO>> linesByProfile = rawLines.stream()
                .collect(Collectors.groupingBy(TreasuryPaymentDetailRawDTO::getTreasuryProfileId, LinkedHashMap::new, Collectors.toList()));
        List<TreasuryPaymentDetailRawDTO> orderedProfiles = linesByProfile.values().stream().map(List::getFirst).toList();

        Map<Long, TreasuryPayment> paymentByHeaderId = treasuryPaymentRepo.findByCompanyIdAndReferenceTransactionIdIn(cid, headerIds).stream()
                .filter(p -> Objects.equals(p.getStatus(), Constants.ENTITY_ACTIVE)
                        && Constants.CLASS_NAME.TREASURY_HEADER.v().equals(p.getReferenceTransaction())
                        && p.getReferenceTransactionId() != null)
                .collect(Collectors.toMap(
                        TreasuryPayment::getReferenceTransactionId,
                        Function.identity(),
                        (a, b) -> a));

        Set<Long> allAccountIds = new HashSet<>(cashAccountIds);
        headerIds.forEach(hid -> allAccountIds.addAll(counterAccountIdsByHeader.getOrDefault(hid, Collections.emptyList())));
        Map<Long, String> accountCodeById = erpMdModuleService.listAccountByIds(cid, uid, allAccountIds).stream()
                .collect(Collectors.toMap(ErpAccountDTO::getId, ErpAccountDTO::getAccountCode, (a, b) -> a));

        Map<Long, AccountTreasuryHistoryService.PartnerRef> profilePartnerById =
                resolveProfilePartners(cid, orderedProfiles);

        Set<Long> vendorIds = new HashSet<>();
        Set<Long> customerIds = new HashSet<>();
        for (TreasuryPaymentDetailRawDTO row : rawLines) {
            AccountTreasuryHistoryService.PartnerRef partner =
                    resolveLinePartner(row, profilePartnerById.get(row.getTreasuryProfileId()));
            if (partner == null) continue;
            if (partner.vendorId() != null) vendorIds.add(partner.vendorId());
            if (partner.customerId() != null) customerIds.add(partner.customerId());
        }

        Map<Long, VendorDTO> vendorById = vendorIds.isEmpty()
                ? Collections.emptyMap()
                : erpMdModuleService.findByVendorIds(cid, uid, vendorIds).stream()
                        .collect(Collectors.toMap(VendorDTO::getId, v -> v, (a, b) -> a));
        Map<Long, CustomerDTO> customerById = customerIds.isEmpty()
                ? Collections.emptyMap()
                : erpMdModuleService.listCustomerByIds(cid, uid, customerIds).stream()
                        .collect(Collectors.toMap(CustomerDTO::getId, c -> c, (a, b) -> a));

        List<TreasuryPaymentDetailLineDTO> result = new ArrayList<>();
        for (TreasuryPaymentDetailRawDTO info : orderedProfiles) {
            result.addAll(buildPaymentDetailProfileLines(cid, uid, request.getFromDate(), info, linesByProfile,
                    counterAccountIdsByHeader, paymentByHeaderId, profilePartnerById,
                    accountCodeById, vendorById, customerById, cashAccountIds));
        }

        return result;
    }

    public ResponseEntity<?> exportPaymentDetailReport(Long cid, String uid, MultipartFile file, String jsonData) throws Exception {
        validatePaymentDetailExportInput(file, jsonData);
        TreasuryPaymentDetailReportRequest reportRequest = convertJsonToPaymentDetailRequest(jsonData);

        List<TreasuryPaymentDetailLineDTO> flatLines = paymentDetailReport(cid, uid, reportRequest);

        List<ExcelRow> excelRows = new ArrayList<>();
        appendPaymentDetailRows(flatLines, excelRows);

        Map<String, Object> styleWidthRow = createPaymentDetailStyleWidthRow();
        List<ExcelHeader> excelHeaders = renderPaymentDetailExcelHeader(styleWidthRow);

        Map<String, Object> template = createPaymentDetailReportTemplate(cid, reportRequest);

        return ExcelUtils.processExportDataV2(file, template, excelHeaders, excelRows, reportRequest.getExportType());
    }

    private List<TreasuryPaymentDetailLineDTO> buildPaymentDetailProfileLines(
            Long cid,
            String uid,
            Instant fromDate,
            TreasuryPaymentDetailRawDTO info,
            Map<Long, List<TreasuryPaymentDetailRawDTO>> linesByProfile,
            Map<Long, List<Long>> counterAccountIdsByHeader,
            Map<Long, TreasuryPayment> paymentByHeaderId,
            Map<Long, AccountTreasuryHistoryService.PartnerRef> profilePartnerById,
            Map<Long, String> accountCodeById,
            Map<Long, VendorDTO> vendorById,
            Map<Long, CustomerDTO> customerById,
            List<Long> cashAccountIds
    ) {
        Long profileId = info.getTreasuryProfileId();
        AccountTreasuryHistoryService.PartnerRef profilePartner = profilePartnerById.get(profileId);

        // Cộng dồn Nợ/Có đầu kỳ theo TỪNG TK tiền rồi mới phân loại (signum), KHÔNG net hết các TK lại
        // với nhau rồi mới phân loại 1 lần - mirror đúng ArTransHeaderService#trialBalanceDetailReportV2
        // (xem sumAmount.signum() ở đó): nếu hồ sơ có TK tiền A dư Nợ và TK tiền B dư Có, phải hiển thị
        // đồng thời cả 2 cột Nợ đầu kỳ/Có đầu kỳ thay vì bù trừ ẩn đi trước khi hiển thị.
        BigDecimal openingDebit = BigDecimal.ZERO;
        BigDecimal openingCredit = BigDecimal.ZERO;
        for (Long accountId : cashAccountIds) {
            BigDecimal[] opening = accountTreasuryHistoryService.getOpeningBalance(cid, uid, profileId, accountId, fromDate);
            BigDecimal accountNet = opening[0].add(opening[1]);
            if (accountNet.signum() > 0) {
                openingDebit = openingDebit.add(accountNet);
            } else if (accountNet.signum() < 0) {
                openingCredit = openingCredit.add(accountNet.abs());
            }
        }

        List<TreasuryPaymentDetailRawDTO> rows = linesByProfile.getOrDefault(profileId, Collections.emptyList());
        List<TreasuryPaymentDetailLineDTO> lines = new ArrayList<>();
        BigDecimal turnoverDebit = BigDecimal.ZERO;
        BigDecimal turnoverCredit = BigDecimal.ZERO;

        for (TreasuryPaymentDetailRawDTO row : rows) {
            BigDecimal amount = row.getLocalAmount() == null ? BigDecimal.ZERO : row.getLocalAmount().abs();
            BigDecimal debit = Constants.TRANSACTION_RECORD_TYPE_DEBIT.equals(row.getRecordType()) ? amount : BigDecimal.ZERO;
            BigDecimal credit = Constants.TRANSACTION_RECORD_TYPE_CREDIT.equals(row.getRecordType()) ? amount : BigDecimal.ZERO;
            turnoverDebit = turnoverDebit.add(debit);
            turnoverCredit = turnoverCredit.add(credit);

            String counterAccountCode = counterAccountIdsByHeader.getOrDefault(row.getTreasuryHeaderId(), Collections.emptyList())
                    .stream()
                    .map(accountId -> accountCodeById.getOrDefault(accountId, ""))
                    .filter(StringUtils::isNotBlank)
                    .distinct()
                    .collect(Collectors.joining("/"));

            String[] rowObject = resolveObjectInfo(resolveLinePartner(row, profilePartner), vendorById, customerById);
            TreasuryPayment payment = paymentByHeaderId.get(row.getTreasuryHeaderId());

            lines.add(TreasuryPaymentDetailLineDTO.builder()
                    .treasuryProfileId(profileId)
                    .treasuryProfileCode(info.getTreasuryProfileCode())
                    .treasuryProfileName(info.getTreasuryProfileName())
                    .treasuryPaymentId(payment != null ? payment.getId() : null)
                    .treasuryType(payment != null ? payment.getTreasuryType() : null)
                    .documentNumber(row.getDocumentNumber())
                    .postingDate(row.getPostingDate())
                    .objectCode(rowObject[0])
                    .objectName(rowObject[1])
                    .description(row.getDescription())
                    .accountCode(accountCodeById.getOrDefault(row.getAccountId(), ""))
                    .counterAccountCode(counterAccountCode)
                    .debitAmount(debit)
                    .creditAmount(credit)
                    .build());
        }

        // Số dư cuối kỳ đi theo số dư RÒNG (Nợ đầu kỳ - Có đầu kỳ + Nợ PS - Có PS), rồi mới phân loại 1
        // lần vào đúng 1 cột (Nợ nếu > 0, Có nếu < 0) - mirror ArTransHeaderService#trialBalanceDetailReportV2
        // (runningBalance = openDebit.subtract(openCredit), rồi cộng/trừ dồn qua từng dòng chứng từ).
        // Khác với Số dư đầu kỳ, Số dư cuối kỳ KHÔNG tách theo từng TK vì các dòng phát sinh trong kỳ đã
        // gộp chung Nợ/Có của mọi TK tiền vào turnoverDebit/turnoverCredit.
        BigDecimal closingNet = openingDebit.subtract(openingCredit).add(turnoverDebit).subtract(turnoverCredit);
        BigDecimal closingDebit = closingNet.compareTo(BigDecimal.ZERO) > 0 ? closingNet : BigDecimal.ZERO;
        BigDecimal closingCredit = closingNet.compareTo(BigDecimal.ZERO) < 0 ? closingNet.abs() : BigDecimal.ZERO;

        String profileCode = info.getTreasuryProfileCode();
        String profileName = info.getTreasuryProfileName();

        List<TreasuryPaymentDetailLineDTO> result = new ArrayList<>();
        result.add(paymentDetailPeriodLine(profileId, profileCode, profileName,
                ConstantsAccounting.TRANSACTION_PERIOD.OPEN_BALANCE.v(), openingDebit, openingCredit));
        result.addAll(lines);
        result.add(paymentDetailPeriodLine(profileId, profileCode, profileName,
                ConstantsAccounting.TRANSACTION_PERIOD.ARISED_AMOUNT.v(), turnoverDebit, turnoverCredit));
        result.add(paymentDetailPeriodLine(profileId, profileCode, profileName,
                ConstantsAccounting.TRANSACTION_PERIOD.END_BALANCE.v(), closingDebit, closingCredit));
        return result;
    }

    private Map<Long, AccountTreasuryHistoryService.PartnerRef> resolveProfilePartners(
            Long cid, Collection<TreasuryPaymentDetailRawDTO> profiles
    ) {
        Map<Long, AccountTreasuryHistoryService.PartnerRef> partnerByProfileId = new HashMap<>();
        Set<Long> contractIds = new HashSet<>();
        List<TreasuryPaymentDetailRawDTO> unresolved = new ArrayList<>();

        for (TreasuryPaymentDetailRawDTO info : profiles) {
            Long profileId = info.getTreasuryProfileId();
            boolean isDeposit = Objects.equals(info.getTreasuryType(), 1);
            Long id = isDeposit ? info.getBorrowerId() : info.getLenderId();
            if (id != null) {
                partnerByProfileId.put(profileId, new AccountTreasuryHistoryService.PartnerRef(isDeposit ? null : id, isDeposit ? id : null));
                continue;
            }
            unresolved.add(info);
            if (info.getContractId() != null) {
                contractIds.add(info.getContractId());
            }
        }

        if (unresolved.isEmpty()) {
            return partnerByProfileId;
        }

        Map<Long, ErpContract> contractById = contractIds.isEmpty()
                ? Collections.emptyMap()
                : erpContractRepo.findAllById(contractIds).stream()
                        .filter(c -> cid.equals(c.getCompanyId()))
                        .collect(Collectors.toMap(ErpContract::getId, Function.identity(), (a, b) -> a));

        Set<Long> stillUnresolvedIds = new HashSet<>();
        for (TreasuryPaymentDetailRawDTO info : unresolved) {
            ErpContract contract = info.getContractId() == null ? null : contractById.get(info.getContractId());
            if (contract != null && contract.getObjectId() != null) {
                AccountTreasuryHistoryService.PartnerRef partner = "CUSTOMER".equalsIgnoreCase(contract.getObjectType())
                        ? new AccountTreasuryHistoryService.PartnerRef(null, contract.getObjectId())
                        : new AccountTreasuryHistoryService.PartnerRef(contract.getObjectId(), null);
                partnerByProfileId.put(info.getTreasuryProfileId(), partner);
            } else {
                stillUnresolvedIds.add(info.getTreasuryProfileId());
            }
        }

        if (!stillUnresolvedIds.isEmpty()) {
            for (Object[] row : treasuryHeaderRepo.findFallbackPartnerByProfileIds(cid, stillUnresolvedIds)) {
                if (row[1] == null && row[2] == null) continue;
                partnerByProfileId.putIfAbsent((Long) row[0], row[1] != null
                        ? new AccountTreasuryHistoryService.PartnerRef((Long) row[1], null)
                        : new AccountTreasuryHistoryService.PartnerRef(null, (Long) row[2]));
            }
        }

        return partnerByProfileId;
    }

    private AccountTreasuryHistoryService.PartnerRef resolveLinePartner(
            TreasuryPaymentDetailRawDTO row,
            AccountTreasuryHistoryService.PartnerRef profilePartner
    ) {
        Long vendorId = ObjectUtils.firstNonNull(
                row.getDetailVendorId(), row.getHeaderVendorId(), row.getDisbursementVendorId());
        if (vendorId != null) {
            return new AccountTreasuryHistoryService.PartnerRef(vendorId, null);
        }
        return row.getHeaderCustomerId() != null
                ? new AccountTreasuryHistoryService.PartnerRef(null, row.getHeaderCustomerId())
                : profilePartner;
    }

    private String[] resolveObjectInfo(
            AccountTreasuryHistoryService.PartnerRef partner,
            Map<Long, VendorDTO> vendorById,
            Map<Long, CustomerDTO> customerById
    ) {
        if (partner == null) {
            return new String[]{"", ""};
        }
        if (partner.customerId() != null) {
            CustomerDTO c = customerById.get(partner.customerId());
            return c == null ? new String[]{"", ""}
                    : new String[]{Objects.toString(c.getAccountCode(), ""), Objects.toString(c.getAccountName(), "")};
        }
        VendorDTO v = partner.vendorId() == null ? null : vendorById.get(partner.vendorId());
        return v == null ? new String[]{"", ""}
                : new String[]{Objects.toString(v.getVendorCode(), ""), Objects.toString(v.getVendorName(), "")};
    }

    private TreasuryPaymentDetailLineDTO paymentDetailPeriodLine(
            Long profileId, String profileCode, String profileName, String periodType, BigDecimal debit, BigDecimal credit
    ) {
        return TreasuryPaymentDetailLineDTO.builder()
                .treasuryProfileId(profileId)
                .treasuryProfileCode(profileCode)
                .treasuryProfileName(profileName)
                .description(periodType)
                .debitAmount(debit)
                .creditAmount(credit)
                .build();
    }

    private void validatePaymentDetailReportRequest(TreasuryPaymentDetailReportRequest request) {
        if (request == null || request.getFromDate() == null || request.getToDate() == null) {
            throw new BusinessException(Constants.ValidationCode.treasury_payment_detail_report_date_range_is_required);
        }
    }

    private void validatePaymentDetailExportInput(MultipartFile file, String jsonData) {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException("treasury-payment-detail-report-not-input");
        }
    }

    private TreasuryPaymentDetailReportRequest convertJsonToPaymentDetailRequest(String jsonData) {
        TreasuryPaymentDetailReportRequest reportRequest;
        try {
            tools.jackson.databind.ObjectMapper objectMapper = new tools.jackson.databind.ObjectMapper();
            jsonData = jsonData.replace("\n", StringUtils.EMPTY);
            reportRequest = objectMapper.readValue(jsonData, TreasuryPaymentDetailReportRequest.class);
        } catch (Exception e) {
            log.error(e.getMessage());
            throw new BusinessException(Constants.ValidationCode.error_convert_json);
        }

        if (ObjectUtils.isEmpty(reportRequest.getExportType())) {
            throw new BusinessException(Constants.ValidationCode.common_export_not_found_file);
        }

        return reportRequest;
    }

    private List<Long> getCashAccountIds(Long cid, String uid) {
        return erpMdModuleService.listAccountIds(cid, uid, String.valueOf(Constants.ACCOUNT_TYPE_CASH))
                .stream()
                .map(ErpAccountDTO::getId)
                .distinct()
                .toList();
    }

    private void appendPaymentDetailRows(List<TreasuryPaymentDetailLineDTO> flatLines, List<ExcelRow> excelRows) {
        BigDecimal totalTurnoverDebit = BigDecimal.ZERO;
        BigDecimal totalTurnoverCredit = BigDecimal.ZERO;

        for (TreasuryPaymentDetailLineDTO line : flatLines) {
            String periodLabel = paymentDetailPeriodLabel(line.getDescription());
            if (periodLabel != null) {
                excelRows.add(paymentDetailBalanceRow(periodLabel, line.getDebitAmount(), line.getCreditAmount()));

                if (ConstantsAccounting.TRANSACTION_PERIOD.ARISED_AMOUNT.v().equals(line.getDescription())) {
                    totalTurnoverDebit = totalTurnoverDebit.add(orZero(line.getDebitAmount()));
                    totalTurnoverCredit = totalTurnoverCredit.add(orZero(line.getCreditAmount()));
                } else if (ConstantsAccounting.TRANSACTION_PERIOD.END_BALANCE.v().equals(line.getDescription())) {
                    // Dòng "Số dư cuối kỳ" luôn là dòng cuối của 1 hồ sơ (xem buildPaymentDetailProfileLines)
                    // -> chèn dòng trắng ngăn cách với hồ sơ tiếp theo ngay tại đây.
                    excelRows.add(new ExcelRow(new LinkedHashMap<>(), null, false, new java.util.concurrent.ConcurrentHashMap<>()));
                }
                continue;
            }

            Map<String, Object> rowData = new LinkedHashMap<>();
            rowData.put("documentNumber", line.getDocumentNumber());
            rowData.put("postingDate", ExcelUtils.formatDate(line.getPostingDate()));
            rowData.put("treasuryProfileCode", line.getTreasuryProfileCode());
            rowData.put("objectCode", line.getObjectCode());
            rowData.put("objectName", line.getObjectName());
            rowData.put("description", line.getDescription());
            rowData.put("accountCode", line.getAccountCode());
            rowData.put("counterAccountCode", line.getCounterAccountCode());
            rowData.put("debitAmount", zeroToNull(line.getDebitAmount()));
            rowData.put("creditAmount", zeroToNull(line.getCreditAmount()));

            ExcelRow excelRow = new ExcelRow();
            excelRow.setData(rowData);
            excelRows.add(excelRow);
        }

        Map<String, Object> totalRow = new LinkedHashMap<>();
        totalRow.put("documentNumber", "Tổng cộng");
        totalRow.put("debitAmount", zeroToNull(totalTurnoverDebit));
        totalRow.put("creditAmount", zeroToNull(totalTurnoverCredit));

        Map<String, Object> style = Map.of(
                "mergeColumn", 6,
                com.xdp.document.utils.Constants.FONT_STYLE_KEY, List.of("B"),
                com.xdp.document.utils.Constants.ALIGN_KEY, com.xdp.document.utils.Constants.ALIGN_CENTER_KEY
        );

        ExcelRow totalExcelRow = new ExcelRow();
        totalExcelRow.setData(totalRow);
        totalExcelRow.setStyle(Map.of("documentNumber", style));
        excelRows.add(totalExcelRow);
    }

    /** Nhãn hiển thị của dòng tổng hợp theo mã ConstantsAccounting.TRANSACTION_PERIOD, null nếu không phải dòng tổng hợp. */
    private String paymentDetailPeriodLabel(String description) {
        if (ConstantsAccounting.TRANSACTION_PERIOD.OPEN_BALANCE.v().equals(description)) {
            return "Số dư đầu kỳ";
        }
        if (ConstantsAccounting.TRANSACTION_PERIOD.ARISED_AMOUNT.v().equals(description)) {
            return "Số phát sinh trong kỳ";
        }
        if (ConstantsAccounting.TRANSACTION_PERIOD.END_BALANCE.v().equals(description)) {
            return "Số dư cuối kỳ";
        }
        return null;
    }

    private ExcelRow paymentDetailBalanceRow(String label, BigDecimal debit, BigDecimal credit) {
        Map<String, Object> rowData = new LinkedHashMap<>();
        rowData.put("objectName", label);
        rowData.put("debitAmount", zeroToNull(debit));
        rowData.put("creditAmount", zeroToNull(credit));

        Map<String, Object> boldStyle = Map.of(com.xdp.document.utils.Constants.FONT_STYLE_KEY, List.of("B"));

        ExcelRow excelRow = new ExcelRow();
        excelRow.setData(rowData);
        excelRow.setStyle(Map.of(
                "objectName", boldStyle,
                "debitAmount", boldStyle,
                "creditAmount", boldStyle
        ));
        return excelRow;
    }

    private BigDecimal zeroToNull(BigDecimal value) {
        return (value == null || value.compareTo(BigDecimal.ZERO) == 0) ? null : value;
    }

    private BigDecimal orZero(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private List<ExcelHeader> renderPaymentDetailExcelHeader(Map<String, Object> styleWidthRow) {
        Map<String, ExcelHeaderDTO> renderHeaderExcel = new LinkedHashMap<>();

        Map<String, Object> styleAlignLeft = Map.of(
                com.xdp.document.utils.Constants.ALIGN_KEY,
                com.xdp.document.utils.Constants.ALIGN_LEFT_KEY
        );

        Map<String, Object> styleWidthAlignRight = Map.of(
                com.xdp.document.utils.Constants.ALIGN_KEY,
                com.xdp.document.utils.Constants.ALIGN_RIGHT_KEY,
                "format", "#,##0",
                "isWrapText", false,
                "width", 20d
        );

        addPaymentDetailHeader(renderHeaderExcel, "documentNumber", "Số chứng từ", styleAlignLeft, styleWidthRow);
        addPaymentDetailHeader(renderHeaderExcel, "postingDate", "Ngày tháng", styleAlignLeft, styleWidthRow);
        addPaymentDetailHeader(renderHeaderExcel, "treasuryProfileCode", "Hồ sơ vay/tiền gửi", styleAlignLeft, styleWidthRow);
        addPaymentDetailHeader(renderHeaderExcel, "objectCode", "Mã đối tượng", styleAlignLeft, styleWidthRow);
        addPaymentDetailHeader(renderHeaderExcel, "objectName", "Tên đối tượng", styleAlignLeft, styleWidthRow);
        addPaymentDetailHeader(renderHeaderExcel, "description", "Diễn giải", styleAlignLeft, styleWidthRow);
        addPaymentDetailHeader(renderHeaderExcel, "accountCode", "Tài khoản", styleAlignLeft, styleWidthRow);
        addPaymentDetailHeader(renderHeaderExcel, "counterAccountCode", "Tài khoản đối ứng", styleAlignLeft, styleWidthRow);
        addPaymentDetailHeader(renderHeaderExcel, "debitAmount", "Nợ", styleWidthAlignRight, styleWidthRow);
        addPaymentDetailHeader(renderHeaderExcel, "creditAmount", "Có", styleWidthAlignRight, styleWidthRow);

        return ExcelUtils.convertToHeaders(renderHeaderExcel);
    }

    private void addPaymentDetailHeader(
            Map<String, ExcelHeaderDTO> headers,
            String key,
            String title,
            Map<String, Object> baseStyle,
            Map<String, Object> styleWidthRow
    ) {
        Map<String, Object> style = new HashMap<>(baseStyle);
        if (styleWidthRow.containsKey(key)) {
            style.put("widthRow", Map.of(key, styleWidthRow.get(key)));
        }
        headers.put(key, new ExcelHeaderDTO(title, style));
    }

    private Map<String, Object> createPaymentDetailStyleWidthRow() {
        Map<String, Object> styleWidthRow = new LinkedHashMap<>();

        styleWidthRow.put("documentNumber", 20D);
        styleWidthRow.put("treasuryProfileCode", 16D);
        styleWidthRow.put("objectCode", 16D);
        styleWidthRow.put("objectName", 30D);
        styleWidthRow.put("description", 30D);
        styleWidthRow.put("accountCode", 14D);
        styleWidthRow.put("counterAccountCode", 16D);

        return styleWidthRow;
    }

    private Map<String, Object> createPaymentDetailReportTemplate(Long cid, TreasuryPaymentDetailReportRequest reportRequest) {
        List<Object[]> resultList = treasuryProfileRepo.getCompanyInfo(cid);

        String companyName = "";
        String address = "";

        if (!resultList.isEmpty()) {
            Object[] row = resultList.getFirst();
            companyName = row.length > 0 && row[0] != null ? (String) row[0] : "";
            address = row.length > 1 && row[1] != null ? (String) row[1] : "";
        }

        Map<String, Object> template = new HashMap<>();

        template.put("reportTitle", "BÁO CÁO CHI TIẾT THANH TOÁN VAY/TIỀN GỬI");
        template.put("companyName", companyName.toUpperCase());
        template.put("fromDate", ExcelUtils.formatDate(reportRequest.getFromDate()));
        template.put("toDate", ExcelUtils.formatDate(reportRequest.getToDate()));
        template.put("address", address);

        return template;
    }

    private void validateCreateRequest(TreasuryHeaderDTO createRequest, Long cid) {
        if (createRequest == null) {
            throw new BusinessException(Constants.ValidationCode.treasury_header_is_required);
        }

        if (createRequest.getTreasuryDetails() == null || createRequest.getTreasuryDetails().isEmpty()) {
            throw new BusinessException(Constants.ValidationCode.treasury_details_is_required);
        }

        if (createRequest.getTreasuryTransactionDTOS() == null || createRequest.getTreasuryTransactionDTOS().isEmpty()){
            throw new BusinessException(Constants.ValidationCode.treasury_transaction_dto_is_required);
        }

        if (createRequest.getTransDocType() == null){
            throw new BusinessException(Constants.ValidationCode.treasury_transaction_dto_is_required);
        }

        TreasuryProfile profile = treasuryProfileRepo.findByIdAndCompanyIdAndStatus(createRequest.getTreasuryProfileId(), cid, Constants.ENTITY_ACTIVE)
                .orElseThrow(() -> new BusinessException(Constants.ValidationCode.treasury_profile_not_found));

        createRequest.setCashflowTypeId(profile.getCashflowTypeId());
        createRequest.setExchangeRate(profile.getExchangeRate());
        createRequest.setExchangeRateTypeId(profile.getExchangeRateTypeId());
        createRequest.setExchangeRateType(profile.getExchangeRateType());

        // effect interest khi huy thi payment khi tao chi duoc 1 transacion
        if (Boolean.TRUE.equals(profile.getAllowInterestEffect())
                && createRequest.getTransDocType() == 1
                && createRequest.getTreasuryTransactionDTOS().size() != 1) {
            throw new BusinessException(Constants.ValidationCode.one_transaction_only);
        }
    }

    private void validateUpdateRequest(TreasuryHeaderDTO updateRequest, Long cid) {
        if (updateRequest == null) {
            throw new BusinessException(Constants.ValidationCode.treasury_header_is_required);
        }

        if (updateRequest.getTreasuryDetails() == null || updateRequest.getTreasuryDetails().isEmpty()) {
            throw new BusinessException(Constants.ValidationCode.treasury_details_is_required);
        }

        if (updateRequest.getTreasuryTransactionDTOS() == null || updateRequest.getTreasuryTransactionDTOS().isEmpty()){
            throw new BusinessException(Constants.ValidationCode.treasury_transaction_dtos_is_required);
        }

        TreasuryProfile profile = treasuryProfileRepo.findByIdAndCompanyIdAndStatus(updateRequest.getTreasuryProfileId(), cid, Constants.ENTITY_ACTIVE)
                .orElseThrow(() -> new BusinessException(Constants.ValidationCode.treasury_profile_not_found));

        updateRequest.setCashflowTypeId(profile.getCashflowTypeId());

        if (Boolean.TRUE.equals(profile.getAllowInterestEffect())
                && updateRequest.getTransDocType() == 1
                && updateRequest.getTreasuryTransactionDTOS().size() != 1) {
            throw new BusinessException(Constants.ValidationCode.one_transaction_only);
        }
    }

    private TreasuryHeader createHeader(Long cid, String uid, TreasuryHeaderDTO headerDTO) {
        if (headerDTO.getPostingType() == null) {
            // Chứng từ bình thường -> lưu rõ postingType = common (1), không để null
            headerDTO.setPostingType(Constants.TRANSACTION_POSTING_TYPE.common.v());
        }

        TreasuryHeader rootHeader = resolveRootHeaderForCancel(cid, headerDTO);
        if (rootHeader != null) {
            headerDTO.setCancelStatus(Constants.CANCEL_STATUS_OPEN);
            headerDTO.setRootDocumentNumber(rootHeader.getDocumentNumber());
            headerDTO.setCancelFromId(rootHeader.getId());
        }

        TreasuryHeader header = TreasuryHeader.of(cid, uid, headerDTO);
        header.setType("TREASURY_HEADER");
        header.setTransactionStage(Constants.WORKFLOW_STATUS.draft.v());
        header.setStatus(Constants.ENTITY_ACTIVE);
        header.setDocumentNumber(generateCode(cid, uid, header.getPostingDate()));
        header.setFiscalYearId(getFiscalYearId(cid, uid, header.getPeriodId()));
        header.setId((SnowflakeId.getInstance().nextId()));
        updateTotalAmount(header, headerDTO);
        return treasuryHeaderRepo.save(header);
    }

    private TreasuryHeader resolveRootHeaderForCancel(Long cid, TreasuryHeaderDTO headerDTO) {
        if (headerDTO.getCancelFromId() == null) {
            return null;
        }
        // Chặn tạo chứng từ hủy thứ 2 cho cùng 1 chứng từ gốc (nếu chứng từ hủy trước đó chưa bị từ
        // chối) - xem checkCancel(). Nên gọi trước khi tạo (không chỉ để FE tự pre-check như GL/FA) để
        // tránh race khi FE không gọi /check-cancel trước.
        checkCancel(cid, headerDTO.getCancelFromId());
        return treasuryHeaderRepo.findByCompanyIdAndId(cid, headerDTO.getCancelFromId()).orElse(null);
    }

    /**
     * Kiểm tra 1 chứng từ có đang được phép tạo chứng từ hủy hay không - dùng cho FE pre-check trước khi
     * cho người dùng bấm "Hủy chứng từ", và cũng được gọi lại ở createHeader() để chặn race. Mirror
     * GlTransHeaderService/FaTransHeaderService#checkCancel.
     */
    public String checkCancel(Long cid, Long id) {
        TreasuryHeader canceled = treasuryHeaderRepo.getByCancelFromIdAndTransactionStage(
                cid, Constants.ENTITY_ACTIVE, id, Constants.TRANSACTION_HEADER_STATUS.reject.v());
        if (canceled != null) {
            throw new BusinessException(Constants.ValidationCode.cancellation_record_already_exists);
        }
        return "success";
    }

    /**
     * Kiểm tra chứng từ TreasuryHeader có đủ điều kiện hủy hay không (null = hợp lệ).
     */
    public Constants.ValidationCode checkCancelById(Long cid, Long id) {
        TreasuryHeader root = id == null ? null : treasuryHeaderRepo.findByCompanyIdAndId(cid, id).orElse(null);
        if (root == null || !Objects.equals(root.getStatus(), Constants.ENTITY_ACTIVE)) {
            return Constants.ValidationCode.treasury_header_not_found;
        }
        if (!Objects.equals(root.getTransactionStage(), Constants.TRANSACTION_HEADER_STATUS.approved.v())) {
            return Constants.ValidationCode.cancel_document_not_approved;
        }
        if (root.getCancelStatus() != null && !Objects.equals(root.getCancelStatus(), Constants.CANCEL_STATUS_NORMAL)) {
            return Constants.ValidationCode.cancel_document_invalid_cancel_status;
        }
        TreasuryHeader canceled = treasuryHeaderRepo.getByCancelFromIdAndTransactionStage(
                cid, Constants.ENTITY_ACTIVE, id, Constants.TRANSACTION_HEADER_STATUS.reject.v());
        if (canceled != null) {
            return Constants.ValidationCode.cancellation_record_already_exists;
        }
        return null;
    }

    /**
     * Tạo chứng từ hủy nháp trong transaction hiện tại (dùng cho TreasuryPaymentCancelService).
     */
    @Transactional
    public TreasuryHeaderDTO createCancelDraft(Long cid, String uid, Long id, Integer postingType) {
        Constants.ValidationCode reason = checkCancelById(cid, id);
        if (reason != null) {
            throw new BusinessException(reason);
        }
        TreasuryHeaderDTO cancelDto = getDetail(cid, uid, id);
        String rootDocumentNumber = cancelDto.getDocumentNumber();
        cancelDto.setId(null);
        cancelDto.setDocumentNumber(null);
        cancelDto.setWorkflowConfig(null);
        cancelDto.setCancelFromId(id);
        cancelDto.setRootDocumentNumber(rootDocumentNumber);
        cancelDto.setCancelStatus(Constants.CANCEL_STATUS_OPEN);
        cancelDto.setPostingType(postingType);
        cancelDto.setTransactionStage(Constants.TRANSACTION_HEADER_STATUS.draft.v());
        cancelDto.setTreasuryVendorDetails(Collections.emptyList());
        if (cancelDto.getTreasuryDetails() != null) {
            for (TreasuryDetailsDTO detail : cancelDto.getTreasuryDetails()) {
                detail.setId(null);
                detail.setTreasuryHeaderId(null);
                if (detail.getSegments() != null) {
                    for (GlTransDetailsSegmentDTO seg : detail.getSegments()) {
                        seg.setId(null);
                        seg.setGlTransHeaderId(null);
                        seg.setTransDetailId(null);
                    }
                }
            }
        }
        return create(cid, uid, cancelDto);
    }

    private List<TreasuryDetails> createDetails(Long cid, String uid, TreasuryHeader header, TreasuryHeaderDTO dto) {
        List<TreasuryDetails> detailsListSave = new ArrayList<>();
        List<TreasuryDetailsDTO> detailsDTOs = dto.getTreasuryDetails() != null ? dto.getTreasuryDetails() : new ArrayList<>();
        List<TreasuryDetailsDTO> vendorDetailsDTOs = dto.getTreasuryVendorDetails();
        if (!vendorDetailsDTOs.isEmpty()){
            detailsDTOs.addAll(vendorDetailsDTOs);
        }

        if (!detailsDTOs.isEmpty()){
            detailsDTOs. forEach(detailsDTO -> {
                TreasuryDetails treasuryDetails = TreasuryDetails.of(cid, uid, detailsDTO);
                treasuryDetails.setTransactionAmount(detailsDTO.getTransactionAmount());
                treasuryDetails.setTreasuryHeaderId(header.getId());
                treasuryDetails.setVendorId(detailsDTO.getVendorId());
                treasuryDetails.setId((SnowflakeId.getInstance().nextId()));
                detailsListSave.add(treasuryDetails);
            });
        }

        return treasuryDetailsRepo.saveAll(detailsListSave);
    }

    private TreasuryHeader getHeader(Long id) {
        return treasuryHeaderRepo.findById(id)
                .orElseThrow(() -> new BusinessException(Constants.ValidationCode.treasury_header_not_found));
    }

    private List<TreasuryDetails> getDetails(Long treasuryHeaderId) {
        List<TreasuryDetails> details = treasuryDetailsRepo.findAllByTreasuryHeaderId(treasuryHeaderId);
        if (details == null || details.isEmpty()) {
            throw new BusinessException(Constants.ValidationCode.treasury_details_not_found);
        }
        return details;
    }

    private void normalizedDetail(List<TreasuryDetailsDTO> dtos){
        if(!dtos.isEmpty()){
            for(TreasuryDetailsDTO dto : dtos){
                if (dto.getRecordType() != null){
                    dto.setBaseAmount(dto.getBaseAmount().abs());
                    dto.setTransactionAmount(dto.getTransactionAmount().abs());
                    dto.setLocalAmount(dto.getLocalAmount().abs());
                }
            }
        }
    }


    private void applyPostingType(List<TreasuryDetailsDTO> dtos, Integer postingType) {
        if (dtos == null || dtos.isEmpty()) {
            return;
        }
        for (TreasuryDetailsDTO dto : dtos) {
            if (postingType == null || postingType.equals(Constants.TRANSACTION_POSTING_TYPE.common.v())) {
                if (Constants.TRANSACTION_RECORD_TYPE_CREDIT.equals(dto.getRecordType())) {
                    negateAmounts(dto);
                }
            } else if (postingType.equals(Constants.TRANSACTION_POSTING_TYPE.invert.v())) { //ghi dao
                if (Constants.TRANSACTION_RECORD_TYPE_DEBIT.equals(dto.getRecordType())) {
                    dto.setRecordType(Constants.TRANSACTION_RECORD_TYPE_CREDIT);
                    negateAmounts(dto);
                } else if (Constants.TRANSACTION_RECORD_TYPE_CREDIT.equals(dto.getRecordType())) {
                    dto.setRecordType(Constants.TRANSACTION_RECORD_TYPE_DEBIT);
                }
            } else if (postingType.equals(Constants.TRANSACTION_POSTING_TYPE.negative.v())) { // ghi am
                if (Constants.TRANSACTION_RECORD_TYPE_DEBIT.equals(dto.getRecordType())) {
                    negateAmounts(dto);
                }
            }
        }
    }

    private void negateAmounts(TreasuryDetailsDTO dto) {
        if (dto.getLocalAmount() != null) {
            dto.setLocalAmount(dto.getLocalAmount().negate());
        }
        if (dto.getBaseAmount() != null) {
            dto.setBaseAmount(dto.getBaseAmount().negate());
        }
        if (dto.getTransactionAmount() != null) {
            dto.setTransactionAmount(dto.getTransactionAmount().negate());
        }
    }

    private TreasuryHeader updateHeader(Long cid, String uid, TreasuryHeader header, TreasuryHeaderDTO headerDTO) {
        if (headerDTO.getPostingType() == null) {
            // Chứng từ bình thường -> lưu rõ postingType = common (1), không để null
            headerDTO.setPostingType(Constants.TRANSACTION_POSTING_TYPE.common.v());
        }
        header.updateFromDTO(cid, uid, headerDTO);
        header.setFiscalYearId(getFiscalYearId(cid, uid, header.getPeriodId()));
        updateTotalAmount(header, headerDTO);
        return treasuryHeaderRepo.save(header);
    }

    private List<TreasuryDetails> processDetails(Long cid, String uid, TreasuryHeader header, TreasuryHeaderDTO headerDTO) {
        // Lấy danh sách details cũ
        List<TreasuryDetails> oldDetails = getDetails(header.getId());
        // Map id -> TreasuryDetails
        Map<Long, TreasuryDetails> oldDetailsMap = new java.util.HashMap<>();
        for (TreasuryDetails d : oldDetails) {
            oldDetailsMap.put(d.getId(), d);
        }
        Set<Long> newDetailIds = new java.util.HashSet<>();
        List<TreasuryDetails> detailsListSave = new ArrayList<>();
        // disburse detail
        List<TreasuryDetailsDTO> detailsDTOs = headerDTO.getTreasuryDetails() != null
                ? headerDTO.getTreasuryDetails()
                : new ArrayList<>();
        // vendors detail
        if (!headerDTO.getTreasuryVendorDetails().isEmpty()){
            detailsDTOs.addAll(headerDTO.getTreasuryVendorDetails());
        }
        for (TreasuryDetailsDTO detailsDTO : detailsDTOs) {
            if (detailsDTO.getId() != null && oldDetailsMap.containsKey(detailsDTO.getId())) {
                // Update bản ghi cũ
                TreasuryDetails details = oldDetailsMap.get(detailsDTO.getId());
                details.updateFromDTO(cid, uid, detailsDTO);
                detailsListSave.add(details);
                newDetailIds.add(details.getId());
            } else {
                // Thêm mới
                TreasuryDetails details = TreasuryDetails.of(cid, uid, detailsDTO);
                details.setTreasuryHeaderId(header.getId());
                detailsListSave.add(details);
            }
        }

        // Xóa các bản ghi cũ không còn trong danh sách mới
        List<TreasuryDetails> detailsListDelete = new ArrayList<>();
        for (TreasuryDetails oldDetail : oldDetails) {
            if (!newDetailIds.contains(oldDetail.getId())) {
                detailsListDelete.add(oldDetail);
            }
        }
        if (!detailsListDelete.isEmpty()) {
            treasuryDetailsRepo.deleteAll(detailsListDelete);
        }
        return treasuryDetailsRepo.saveAll(detailsListSave);
    }

    private Map<String, Object> getWorkflowConfig(Long id) {
        Map<String, Object> workflowConfig = new HashMap<>();
        workflowConfig.put("refType", Constants.CLASS_NAME.TREASURY_HEADER.v());
        workflowConfig.put("refApp", Constants.APP_NAME);
        workflowConfig.put("refEntity", "treasury_header");
        workflowConfig.put("refId", id);
        return workflowConfig;
    }

    private CreateGlTransHeader buildCreateGlRequest(
            Long cid,
            TreasuryHeader header,
            List<TreasuryDetails> details
    ) {
        CreateGlTransHeader request = new CreateGlTransHeader();

        request.setDocumentNumber(header.getDocumentNumber());
        request.setDocDate(header.getDocDate());
        request.setPostingDate(header.getPostingDate());
        request.setPeriodId(header.getPeriodId());
        request.setSobId(header.getSobId());
        request.setPostingType(header.getPostingType());
        request.setTransactionStage(header.getTransactionStage());
        request.setFiscalYearId(header.getFiscalYearId());
        request.setPaymentMethod(header.getPaymentMethod());

        request.setDescription(header.getDescription());

        request.setTransactionTypeId(header.getTransactionTypeId());

        request.setCurrencyId(header.getCurrencyId());
        request.setPaymentMethod(header.getPaymentMethod());

        request.setExchangeRate(header.getExchangeRate());
        request.setExchangeRateType(header.getExchangeRateType());
        request.setCashflowTypeId(header.getCashflowTypeId());

        request.setFuncId(header.getId());

        request.setTaxId(header.getTaxId());

        request.setType(header.getType());
        request.setState(header.getState());

        request.setFuncType(Constants.FUNC_TYPE.TREASURY_PAYMENT.v());
        request.setModuleId(Constants.MODULE_ID.TREASURY.v());

        request.setCancelStatus(header.getCancelStatus() == null ? Constants.CANCEL_STATUS_NORMAL : header.getCancelStatus());

        if (Objects.equals(header.getCancelStatus(), Constants.CANCEL_STATUS_OPEN)) {
            GlTransHeader rootGl = glTransHeaderRepo.findByCompanyIdAndDocumentNumberAndPeriodIdAndStatus(
                    cid, header.getRootDocumentNumber(), header.getPeriodId(), Constants.ENTITY_ACTIVE
            ).orElse(new GlTransHeader());
            request.setCancelFromId(rootGl.getId());
        }

        // Load CoElement for build segments
        List<Long> detailIds = details.stream()
                .map(TreasuryDetails::getId)
                .filter(Objects::nonNull)
                .toList();

        List<CoElement> listCoElements = detailIds.isEmpty()
                ? Collections.emptyList()
                : coElementRepo.findByCompanyIdAndTransactionItemIdIn(cid, detailIds);

        Map<Long, CoElement> coElementMap = listCoElements.stream()
                .collect(Collectors.toMap(
                        CoElement::getTransactionItemId,
                        Function.identity()
                ));

        List<GlTransDetailsDTO> items = details.stream()
                .sorted(Comparator.comparing(TreasuryDetails::getIndexItem, Comparator.nullsLast(Integer::compareTo)))
                .map(detail -> buildGlDetail(cid, detail, coElementMap))
                .toList();

        request.setItems(items);

        return request;
    }

    private GlTransDetailsDTO buildGlDetail(
            Long cid,
            TreasuryDetails detail,
            Map<Long, CoElement> coElementMap
    ) {
        GlTransDetailsDTO item = new GlTransDetailsDTO();

        item.setAccountId(detail.getAccountId());
        item.setRecordType(detail.getRecordType());
        item.setTransactionAmount(detail.getTransactionAmount());
        item.setLocalAmount(detail.getLocalAmount());
        item.setDescription(detail.getDescription());
        item.setReferenceItemId(detail.getReferenceItemId() != null ? detail.getReferenceItemId() : detail.getId());
        item.setTaxId(detail.getTaxId());
        item.setIsTax(detail.getIsTax());

        CoElement coElement = coElementMap.get(detail.getId());
        if (coElement != null){
            item.setControllingAreaId(coElement.getControllingAreaId());
            item.setSecondaryCostElementId(coElement.getSecondaryCostElementId());
        }

        // Build segments
        item.setSegments(buildSegments(cid, detail.getId(), coElementMap));

        return item;
    }

    private List<GlTransDetailsSegmentDTO> buildSegments(
            Long cid,
            Long transactionItemId,
            Map<Long, CoElement> coElementMap
    ) {
        CoElement coElement = coElementMap.get(transactionItemId);

        if (coElement == null || coElement.isNew()) {
            return Collections.emptyList();
        }

        List<CoElementDetail> coElementDetails = coElementDetailRepo.findByCompanyIdAndCoElementIdAndTypeAndStatus(
                                cid,
                                coElement.getId(),
                                ConstantsAccounting.CO_ELEMENT_TYPE.CO_ELEMENT.v(),
                                Constants.STATUS_ACTIVE
                        ).orElse(Collections.emptyList());

        return coElementDetails.stream()
                .map(CoElementDetail::toDTOTrans)
                .toList();
    }

    public GlTransHeaderDTO createTreasuryGeneralLedger(
            Long cid,
            String uid,
            TreasuryHeader treasuryHeader,
            List<TreasuryDetails> treasuryDetails
    ) {
        if (treasuryHeader == null) {
            throw new BusinessException(Constants.ValidationCode.treasury_header_obj_not_found);
        }

        if (treasuryDetails == null || treasuryDetails.isEmpty()) {
            throw new BusinessException(Constants.ValidationCode.treasury_details_obj_not_found);
        }

        CreateGlTransHeader request = buildCreateGlRequest(cid, treasuryHeader, treasuryDetails);

        GlTransHeaderDTO glHeaderDTO = glTransHeaderService.createGeneralLedgerV2(cid, uid, request);

        if (Objects.equals(treasuryHeader.getCancelStatus(), Constants.CANCEL_STATUS_OPEN)) {
            glTransHeaderRepo.findByCompanyIdAndDocumentNumberAndPeriodIdAndStatus(
                    cid, treasuryHeader.getRootDocumentNumber(), treasuryHeader.getPeriodId(), Constants.ENTITY_ACTIVE
            ).ifPresent(rootGl -> {
                rootGl.setCancelStatus(Constants.CANCEL_STATUS_CANCEL);
                rootGl.setCancelFromId(glHeaderDTO.getId());
                rootGl.setUpdateBy(uid);
                glTransHeaderRepo.save(rootGl);
                glHeaderDTO.setCancelFromId(rootGl.getId());
            });
        }

        return glHeaderDTO;
    }

    private Long getFiscalYearId(Long cid, String uid, Long periodId) {
        PeriodDTO periodDTO = erpMdModuleService.getPeriod(cid, uid, periodId);
        if (periodDTO == null) {
            throw new BusinessException(errorMessage("period-not-found-with-id", periodId));
        }
        return periodDTO.getFiscalYearId();
    }

    public void processSegments(
            Long cid,
            String uid,
            List<TreasuryDetailsDTO> detailDTOs,
            List<TreasuryDetails> detailsSaved
    ) {
        for (int i = 0; i < detailDTOs.size(); i++) {

            TreasuryDetailsDTO item = detailDTOs.get(i);
            TreasuryDetails detail = detailsSaved.get(i);

            if (detail.getId() == null || item.getLocalAmount() == null || !hasSegment(item)) {
                continue;
            }

            CoElementDTO coElementDTO = CoElement.toDTOFromTreasuryTransactionDetailsDTO(cid, uid, item);

            CoElement coElement = CoElement.of(cid, uid, coElementDTO);

            coElement.setCompanyId(cid);
            coElement.setCreateBy(uid);
            coElement.setUpdateBy(uid);
            coElement.setStatus(Constants.ENTITY_ACTIVE);
            coElement.setTransactionItemId(detail.getId());

            coElement = coElementRepo.save(coElement);

            for (GlTransDetailsSegmentDTO segment : item.getSegments()) {
                glTransHeaderService.createCoElementDetail(
                        cid,
                        uid,
                        segment,
                        coElement
                );
            }
        }
    }

    private boolean hasSegment(TreasuryDetailsDTO item) {
        return item.getSegments() != null && !item.getSegments().isEmpty();
    }

    private List<TreasuryDetailsDTO> setSegments(
            List<TreasuryDetailsDTO> items,
            Long cid
    ) {
        if (items == null || items.isEmpty()) {
            return items;
        }

        List<TreasuryDetailsDTO> result = new ArrayList<>();

        List<Long> itemIds = items.stream()
                .map(TreasuryDetailsDTO::getId)
                .filter(Objects::nonNull)
                .toList();

        if (itemIds.isEmpty()) {
            return items;
        }

        var listCoElements = coElementRepo.findByCompanyIdAndTransactionItemIdIn(cid, itemIds);

        for (var item : items) {
            var coElement = listCoElements.stream()
                    .filter(x -> Objects.equals(
                            x.getTransactionItemId(),
                            item.getId()
                    ))
                    .findFirst()
                    .orElse(null);

            if (coElement == null || coElement.isNew()) {
                result.add(item);
                continue;
            }

            List<CoElementDetail> coElementDetails = coElementDetailRepo
                    .findByCompanyIdAndCoElementIdAndTypeAndStatus(
                            cid,
                            coElement.getId(),
                            ConstantsAccounting.CO_ELEMENT_TYPE.CO_ELEMENT.v(),
                            Constants.STATUS_ACTIVE
                    ).orElse(new ArrayList<>());

            List<GlTransDetailsSegmentDTO> coElementDetailDTOS = coElementDetails.stream()
                    .map(CoElementDetail::toDTOTrans)
                    .toList();

            result.add(TreasuryDetailsDTO.setSegment(item, coElement, coElementDetailDTOS));
        }

        return result;
    }

    private String generateCode(Long cid, String uid, Instant date) {
        return supportService.generateCode(
                cid, uid,
                ConstantsAccounting.EntityType.gl_trans_header,
                null, date
        );
    }

    private void startProcess(Long cid, String uid, TreasuryHeader treasuryHeader, String locale) {
        log.info("Start process with locacle {}", locale);
        Map<String, Object> variables = com.xdp.erp.accounting.utils.MapUtils.processMapperData(JsonObject.mapFrom(treasuryHeader).getMap());
        workflowService.startRequest(RequestContext.of(cid, uid), treasuryHeader.getId(), "treasury_header", treasuryHeader.getType(), Constants.CLASS_NAME.TREASURY_HEADER.v(), variables);
        treasuryPaymentService.changeState(cid, uid, Constants.CLASS_NAME.TREASURY_HEADER.v(), treasuryHeader.getId(), Constants.TRANSACTION_HEADER_STATUS.waiting.v());
    }

    private void updateTotalAmount(TreasuryHeader header, TreasuryHeaderDTO headerDTO){
        BigDecimal totalAmount = BigDecimal.ZERO;
        for (TreasuryTransactionDTO transactionDTO : headerDTO.getTreasuryTransactionDTOS()) {
            totalAmount = totalAmount.add(transactionDTO.getPayAmount());
        }
        header.setTotalAmount(totalAmount);
    }

    private void processForecast(Long cid, String uid, Long profileId){
        // gen du bao neu HSV dung du bao
        List<TreasuryForecast> existingForecasts = treasuryForecastRepo
                    .findByTreasuryProfileIdOrderByPaymentDateAsc(profileId);
        if (existingForecasts.isEmpty()){
                treasuryForecastService.generate(cid, uid, profileId);
        }else {
                treasuryForecastService.reGenerate(cid, uid, profileId);
        }
    }

    private void validateDataSyncGL(Long cid, String uid,
                                    TreasuryHeader header,
                                    List<TreasuryDetails> details){
        // build request before sync GL
        CreateGlTransHeader request = buildCreateGlRequest(cid, header, details);
        // validate
        glTransHeaderService.validateCreateGlTransRequest(cid, uid, request);
    }

    private void validateDataSyncAP(Long cid, String uid, TreasuryHeader treasuryHeader, List<TreasuryDetails> treasuryDetails){
        // build request AP to validate
        CreateApTransHeaderDTO createApTransHeaderDTO = buildCreateApTransHeaderRequest(cid, uid, treasuryHeader, 1, treasuryHeader.getDisbursementVendorId());
        List<ApTransDetailDTO> items = buildCreateApTransDetailsRequest(cid, treasuryDetails);
        createApTransHeaderDTO.setItems(items);
        // validate
        apTransHeaderService.validateTransactionRequest(cid, uid, createApTransHeaderDTO);

        // validate rieng cho giai ngan gian tiep
        if (treasuryHeader.getTransDocType() == 3){

            Long disbursementVendorId = treasuryHeader.getDisbursementVendorId();

            BigDecimal disbursementAmount = treasuryDetails.stream()
                    .filter(detail -> Objects.equals(detail.getVendorId(), disbursementVendorId))
                    .filter(detail -> Objects.equals(detail.getRecordType(), 1))
                    .map(TreasuryDetails::getBaseAmount)
                    .filter(Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            BigDecimal vendorAmount = treasuryDetails.stream()
                    .filter(detail -> !Objects.equals(detail.getVendorId(), disbursementVendorId))
                    .filter(detail -> Objects.equals(detail.getRecordType(), 1))
                    .map(TreasuryDetails::getBaseAmount)
                    .filter(Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            // Tổng amount của nhà cung cấp giai ngan phải bằng tổng amount của các nhà cung cấp nhan tien
            if (disbursementAmount.compareTo(vendorAmount) != 0) {
                throw new BusinessException(Constants.ValidationCode.total_disbursement_vendor_not_equals);
            }

            for (Long vendorId: treasuryHeader.getVendorIds()){
                // Set payment accountId, vendorId to validate
                normalizedPaymentInfo(cid, uid, createApTransHeaderDTO, items, vendorId);
                // validate
                apTransHeaderService.validateTransactionRequest(cid, uid, createApTransHeaderDTO);
            }
        }
    }

    private TreasuryHeader resolveRootTreasuryHeaderForCancel(Long cid, TreasuryHeaderDTO dto) {
        if (dto.getCancelFromId() == null) {
            return null;
        }
        return treasuryHeaderRepo.findByCompanyIdAndId(cid, dto.getCancelFromId()).orElse(null);
    }

}