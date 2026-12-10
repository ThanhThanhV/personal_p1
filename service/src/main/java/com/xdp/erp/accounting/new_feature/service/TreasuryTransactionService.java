package com.xdp.erp.accounting.new_feature.service;


import com.xdp.erp.accounting.dto.TaskCountResponse;
import com.xdp.erp.accounting.model.CoElement;
import com.xdp.erp.accounting.model.CoElementDetail;
import com.xdp.erp.accounting.model.GlTransHeader;
import com.xdp.erp.accounting.new_feature.constant.SequenceCode;
import com.xdp.erp.accounting.new_feature.dto.TreasuryTransactionDTO;
import com.xdp.erp.accounting.new_feature.dto.TreasuryTransactionDetailDTO;
import com.xdp.erp.accounting.new_feature.dto.TreasuryTransactionReportDTO;
import com.xdp.erp.accounting.new_feature.dto.filter.TreasuryTransactionFilter;
import com.xdp.erp.accounting.new_feature.dto.request.TreasuryTransactionReportRequest;
import com.xdp.erp.accounting.new_feature.dto.request.TreasuryTransactionRequest;
import com.xdp.erp.accounting.new_feature.model.*;
import com.xdp.erp.accounting.new_feature.repo.*;
import com.xdp.erp.accounting.process.ExcelHeader;
import com.xdp.erp.accounting.process.ExcelRow;
import com.xdp.erp.accounting.repo.CoElementDetailRepo;
import com.xdp.erp.accounting.repo.CoElementRepo;
import com.xdp.erp.accounting.repo.GlTransHeaderRepo;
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

import static com.xdp.erp.accounting.utils.ErrorUtil.errorMessage;
import com.xdp.lib.utils.CompareUtil;
import com.xdp.md.sdk.dto.erp.PeriodDTO;
import com.xdp.workflow.sdk.service.WorkflowService;
import io.vertx.core.json.JsonObject;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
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
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class TreasuryTransactionService {

    private final CommonErrorLogService commonErrorLogService;
    private final ErpMdModuleService erpMdModuleService;
    private final WorkflowService workflowService;
    private final GlTransHeaderService glTransHeaderService;
    private final SupportService supportService;
    private final SequenceService sequenceService;

    private final TreasuryTransactionRepo transactionRepo;
    private final TreasuryProfileRepo profileRepo;
    private final TreasuryForecastRepo forecastRepo;
    private final TreasuryProfileRepo treasuryProfileRepo;
    private final ContractCreditGuard contractCreditGuard;
    private final CoElementRepo coElementRepo;
    private final CoElementDetailRepo coElementDetailRepo;
    private final TreasuryTransactionDetailRepo treasuryTransactionDetailRepo;
    private final TransactionPaymentHistoryRepo transactionPaymentHistoryRepo;
    private final GlTransHeaderRepo glTransHeaderRepo;

    @Transactional
    public TreasuryTransactionDTO create(Long cid, String uid, TreasuryTransactionDTO dto) {
        // lay thong tin HSV
        TreasuryProfile profile = profileRepo.findByIdAndCompanyIdAndStatus(dto.getTreasuryProfileId(), cid, Constants.ENTITY_ACTIVE)
                .orElseThrow(() -> new BusinessException(Constants.ValidationCode.treasury_profile_obj_not_found));
        // validate input data
        validateCreateRequest(dto, profile);
        // init input header
        normalizedCreate(cid, uid, dto, profile);
        // Gắn tag hủy giao dịch NGAY LÚC TẠO MỚI, nhưng CHƯA đụng vào giao dịch gốc - giao dịch gốc chỉ
        // chính thức bị đánh dấu CANCEL khi giao dịch hủy này được DUYỆT (xem finishRequest()), vì lúc
        // tạo còn draft, có thể bị từ chối. Mirror TreasuryHeaderService#createHeader (và đúng cách
        // AP/AR chỉ update cancelStatus của bản ghi gốc trong changeStage() - duyệt, không phải lúc tạo).
        TreasuryTransaction rootTransaction = resolveRootTransactionForCancel(cid, dto);
        if (rootTransaction != null) {
            dto.setCancelStatus(Constants.CANCEL_STATUS_OPEN);
            dto.setRootDocumentNumber(rootTransaction.getDocumentNumber());
            dto.setCancelFromId(rootTransaction.getId());
        }
        // create header
        TreasuryTransaction transaction = TreasuryTransaction.of(cid, uid, dto);
        // init ky thanh toan theo du bao
        updatePeriod(transaction, dto);
        // init code
        transaction.setCode(sequenceService.nextTreasuryProfileCode(cid, SequenceCode.TREASURY_TRANSACTION));
        // save header
        TreasuryTransaction saved = transactionRepo.save(transaction);
        // init input detail
        normalizedDetail(dto.getTreasuryTransactionDetailDTOS());
        // create detail
        List<TreasuryTransactionDetail> details = createDetails(cid, uid, dto.getTreasuryTransactionDetailDTOS(), saved.getId());
        // save detail
        List<TreasuryTransactionDetail> detailsSaved = treasuryTransactionDetailRepo.saveAll(details);
        // save vung quan tri
        processSegments(cid, uid, dto.getTreasuryTransactionDetailDTOS(), detailsSaved);
        // validate data to sync GL
        validateDataSyncGL(cid, uid, saved, detailsSaved);
        // build response
        TreasuryTransactionDTO result = TreasuryTransaction.toDTO(saved);
        result.setTreasuryTransactionDetailDTOS(TreasuryTransactionDetail.toListDTO(detailsSaved));
        return result;
    }

    private TreasuryTransaction resolveRootTransactionForCancel(Long cid, TreasuryTransactionDTO dto) {
        if (dto.getCancelFromId() == null) {
            return null;
        }
        return transactionRepo.findByCompanyIdAndId(cid, dto.getCancelFromId()).orElse(null);
    }

    @Transactional
    public TreasuryTransactionDTO update(Long cid, String uid, TreasuryTransactionDTO dto) {
        // validate
        validateUpdateRequest(dto, cid);
        TreasuryTransaction header = getById(dto.getId());
        // update new data
        header = updateHeader(cid, uid, header, dto);
        List<TreasuryTransactionDetailDTO> detailDTOs = dto.getTreasuryTransactionDetailDTOS();
        // Xóa dữ liệu segment cũ trước khi xóa detail
        for (TreasuryTransactionDetailDTO item : detailDTOs) {
            if (item.getId() != null) {
                coElementDetailRepo.deleteByTransactionItemId(item.getId());
                coElementRepo.deleteByTransactionItemId(item.getId());
            }
        }
        // Xoa detail
        treasuryTransactionDetailRepo.deleteByTreasuryTransactionId(header.getId());
        // init input
        normalizedDetail(dto.getTreasuryTransactionDetailDTOS());
        // create new detail
        List<TreasuryTransactionDetail> details = createDetails(cid, uid, dto.getTreasuryTransactionDetailDTOS(), header.getId());
        // save detail
        List<TreasuryTransactionDetail> detailsSaved = treasuryTransactionDetailRepo.saveAll(details);
        // create new vung quan tri
        processSegments(cid, uid, detailDTOs, detailsSaved);
        // validate data to sync GL
        validateDataSyncGL(cid, uid, header, detailsSaved);
        // build response
        TreasuryTransactionDTO result = TreasuryTransaction.toDTO(header);
        result.setTreasuryTransactionDetailDTOS(TreasuryTransactionDetail.toListDTO(detailsSaved));
        return result;
    }

    @Transactional
    public void delete(Long cid, String uid, Long id) {
        log.info("delete treasury tran cid={}, uid={}", cid, uid);
        TreasuryTransaction header = getById(id);
        //softDelete(uid, header);
        transactionRepo.delete(header);
    }

    @Transactional
    public TreasuryTransaction sendRequest(Long cid, Long id, String uid, Integer state,
                                           TreasuryTransactionDTO req, Set<String> include) {
        log.info("send request treasury tran include {}", include);
        TreasuryTransaction form = transactionRepo.findByCompanyIdAndId(cid, id).
                orElseThrow(() -> new EntityNotFoundException(TreasuryProfile.class, id));
        if (Objects.equals(state, Constants.WORKFLOW_STATUS.reject.v())) {
            if (Objects.equals(form.getTreasuryTransactionState(), Constants.WORKFLOW_STATUS.waiting.v())){
                String rootType = "TREASURY_TRANSACTION";
                workflowService.cancelRequest(RequestContext.of(cid, uid), form.getId(), "treasury_transaction", rootType);
            }
            form.setTreasuryTransactionState(state);
            transactionRepo.save(form);
            return form;
        }
        startProcess(cid, uid, form, req.getLocale());
        form.setTreasuryTransactionState(state);
        transactionRepo.save(form);
        return form;
    }

    @Transactional
    public void finishRequest(Long cid, String uid, Map<String, Object> payload, Integer state) {
        log.info("finish request treasury tran by uid {}", uid);
        Long rootId = MapUtils.getLong(payload, "rootId", 0L);
        String logType = Constants.COMMON_ERR_TYPE.finish_request_treasury_transaction.v();
        try {
            Long processInstanceId = MapUtils.getLong(payload, "processInstanceId", 0L);
            if (CompareUtil.compare(rootId, 0L) && CompareUtil.compare(processInstanceId, 0L)) {
                throw new BusinessException(Constants.ValidationCode.invalid_workflow);
            }

            TreasuryTransaction form = transactionRepo
                    .findByCompanyIdAndIdForUpdate(cid, rootId)
                    .orElseThrow(() -> new EntityNotFoundException(TreasuryTransaction.class, rootId));

            boolean approved = Objects.equals(state, Constants.WORKFLOW_STATUS.approved.v());
            boolean rejected = Objects.equals(state, Constants.WORKFLOW_STATUS.reject.v());
            if (!approved && !rejected) {
                throw new BusinessException(Constants.ValidationCode.invalid_workflow);
            }
            Integer previousState = form.getTreasuryTransactionState();
            if (Objects.equals(previousState, state)) {
                commonErrorLogService.afterSuccess(cid, rootId, logType);
                return;
            }
            if (Objects.equals(previousState, Constants.WORKFLOW_STATUS.approved.v())
                    || Objects.equals(previousState, Constants.WORKFLOW_STATUS.reject.v())) {
                throw new BusinessException(Constants.ValidationCode.invalid_workflow);
            }

            boolean approving = approved;
            form.setTreasuryTransactionState(state);

            // Chỉ đồng bộ GL khi giao dịch thực sự được duyệt lần đầu.
            // Callback REJECT tuyệt đối không tạo bút toán; callback APPROVED lặp lại không tạo GL trùng.
            if (approving) {
                List<TreasuryTransactionDetail> details = getDetailsById(form.getId());
                GlTransHeaderDTO syncGl = createTreasuryGeneralLedger(cid, uid, form, details);
                log.info("finish request treasury tran by uid {}", syncGl.getCreateBy());

                // Giao dịch hủy chỉ đánh dấu giao dịch gốc sau khi chứng từ hủy được duyệt.
                if (Objects.equals(form.getCancelStatus(), Constants.CANCEL_STATUS_OPEN)
                        && form.getCancelFromId() != null) {
                    transactionRepo.findByCompanyIdAndId(cid, form.getCancelFromId()).ifPresent(rootTransaction -> {
                        rootTransaction.setCancelStatus(Constants.CANCEL_STATUS_CANCEL);
                        rootTransaction.setCancelFromId(form.getId());
                        rootTransaction.setUpdateBy(uid);
                        rootTransaction.setModifiedDate(Instant.now());
                        rootTransaction.setTreasuryTransactionState(Constants.WORKFLOW_STATUS.reject.v());
                        transactionRepo.save(rootTransaction);
                    });
                }
            }

            transactionRepo.save(form);
            commonErrorLogService.afterSuccess(cid, rootId, logType);
        } catch (Exception e) {
            commonErrorLogService.createLog(cid, uid, logType, rootId, e);
            if (e instanceof BusinessException) {
                throw (BusinessException) e;
            }
            throw new BusinessException(Constants.ValidationCode.finish_request_failed);
        }
    }

    public TaskCountResponse countTask(RequestContext context) {
        return transactionRepo.countTaskSummary(context.getCompanyId(), context.getRequester());
    }

    //Báo cáo giao dịch vay/tiền gửi
    public List<TreasuryTransactionReportDTO> transactionReport(Long cid, String uid, TreasuryTransactionReportRequest request) {
        return getDataReport(request, cid);
    }

    public ResponseEntity<?> exportTransactionReport(Long cid, String uid, MultipartFile file, String jsonData) throws Exception {
        validateExportInput(file, jsonData);
        TreasuryTransactionReportRequest reportRequest = convertJsonToRequest(jsonData);

        List<TreasuryTransactionReportDTO> data = getDataReport(reportRequest, cid);

        List<ExcelRow> excelRows = new ArrayList<>();
        appendBodyRows(data, excelRows);
        appendSumRow(data, excelRows);

        Map<String, Object> styleWidthRow = createStyleWidthRow();
        List<ExcelHeader> excelHeaders = renderExcelHeader(styleWidthRow);

        Map<String, Object> template = createReportTemplate(reportRequest, data, cid);

        return ExcelUtils.processExportDataV2(file, template, excelHeaders, excelRows, reportRequest.getExportType());
    }

    // Kỳ thanh toán (yyyyMM) suy ra từ postingDate, ví dụ 09/2026 -> "202609"
    private String toPaymentPeriod(Instant postingDate) {
        if (postingDate == null) {
            return "";
        }
        java.time.ZonedDateTime zoned = postingDate.atZone(java.time.ZoneId.of("Asia/Ho_Chi_Minh"));
        return String.format("%04d%02d", zoned.getYear(), zoned.getMonthValue());
    }

    private void startProcess(Long cid, String uid, TreasuryTransaction transaction, String locale) {
        log.info("start treasury tran locale={}", locale);
        String entityName = Pattern.compile("(?=\\p{Upper})")
                .splitAsStream(TreasuryTransaction.class.getSimpleName())
                .map(String::toLowerCase)
                .collect(Collectors.joining("_"));
        // ? requestCode TODO
        Map<String, Object> variables = com.xdp.erp.accounting.utils.MapUtils.processMapperData(JsonObject.mapFrom(transaction).getMap());
        workflowService.startRequest(RequestContext.of(cid, uid), transaction.getId(), entityName, transaction.getRootType(), Constants.CLASS_NAME.TREASURY_TRANSACTION.v(), variables);

    }

    private List<TreasuryTransactionDetail> createDetails(Long cid,
                                                          String uid,
                                                          List<TreasuryTransactionDetailDTO> dtos,
                                                          Long headerId) {
        List<TreasuryTransactionDetail> saved = new ArrayList<>();
        for (TreasuryTransactionDetailDTO dto : dtos) {
            TreasuryTransactionDetail detail = TreasuryTransactionDetail.of(cid, uid, dto, headerId);
            saved.add(detail);
        }
        return saved;
    }

    public List<TreasuryTransactionDTO> getByProfileIds(Long cid, String uid, TreasuryTransactionRequest request) {

        log.info("Get profile info by uid {}", uid);
        // Normalized states
        if (request.getStates() == null || request.getStates().isEmpty()) {
            request.setStates(List.of("PENDING", "PARTIAL", "OVERDUE"));
        }

        if (request.getTypes() == null || request.getTypes().isEmpty()) {
            request.setTypes(List.of(Constants.TREASURY_TRANSACTION_TYPE.principal.v(),
                    Constants.TREASURY_TRANSACTION_TYPE.interest.v(),
                    Constants.TREASURY_TRANSACTION_TYPE.penalty.v()));
        }

        List<TreasuryTransaction> transactions = transactionRepo.findTransactionsForProcessing(
                        cid,
                        Constants.WORKFLOW_STATUS.approved.v(),
                        request.getProfileIds(),
                        request.getStates(),
                        request.getTypes(),
                        List.of(Constants.CANCEL_STATUS_NORMAL)
                );

        if (transactions.isEmpty()) {
            return Collections.emptyList();
        }

        return convertToDTO(transactions, cid);
    }

    public List<TreasuryTransactionDTO> getByPaymentIds(Long cid, String uid, TreasuryTransactionRequest request) {

        log.info("Get profile info by uid {}, cid {}", uid, cid);
        List<TreasuryTransaction> transactions = transactionRepo.findByPaymentIdIn(request.getPaymentIds());

        if (transactions.isEmpty()) {
            return Collections.emptyList();
        }

        return convertToDTO(transactions, cid);
    }

    List<TreasuryTransactionDTO> convertToDTO(List<TreasuryTransaction> transactions, Long cid) {

        List<TreasuryTransactionDTO> result = TreasuryTransaction.toListDTO(transactions);

        // Get transaction IDs
        List<Long> transactionIds = transactions.stream()
                .map(TreasuryTransaction::getId)
                .toList();

        // Load all details in one query
        List<TreasuryTransactionDetail> details = treasuryTransactionDetailRepo
                .findByTreasuryTransactionIdIn(transactionIds);

        // Group details by transaction ID
        Map<Long, List<TreasuryTransactionDetail>> detailMap = details
                .stream()
                .collect(Collectors.groupingBy(TreasuryTransactionDetail::getTreasuryTransactionId));

        // Attach details to DTO
        for (TreasuryTransactionDTO dto : result) {
            List<TreasuryTransactionDetail> transactionDetails = detailMap.getOrDefault(
                    dto.getId(),
                    Collections.emptyList()
            );

            List<TreasuryTransactionDetailDTO> detailsDTO = TreasuryTransactionDetail.toListDTO(transactionDetails);
            detailsDTO = setSegments(detailsDTO, cid);
            dto.setTreasuryTransactionDetailDTOS(detailsDTO);
            dto.setWorkflowConfig(getWorkflowConfig(dto.getId()));
        }

        return result;
    }

    public TreasuryTransactionDTO getDetail(Long cid, String uid, Long id) {
        log.info("Get transaction detail for cid {}, uid {}", cid, uid);
        TreasuryTransaction transaction = getById(id);
        TreasuryTransactionDTO result = TreasuryTransaction.toDTO(transaction);
        List<TreasuryTransactionDetail> details = treasuryTransactionDetailRepo.findByTreasuryTransactionId(id);
        List<TreasuryTransactionDetailDTO> detailDTO = TreasuryTransactionDetail.toListDTO(details);
        detailDTO = setSegments(detailDTO, cid);
        normalizedDetail(detailDTO);
        result.setTreasuryTransactionDetailDTOS(detailDTO);
        Map<String, Object> workflowConfig = getWorkflowConfig(id);
        result.setWorkflowConfig(workflowConfig);
        return result;
    }

    public void createDisbursement(Long cid, String uid, Long treasuryProfileId){
        TreasuryProfile profile = treasuryProfileRepo.findByCompanyIdAndId(cid, treasuryProfileId)
                .orElseThrow(() -> new BusinessException(Constants.ValidationCode.treasury_profile_obj_not_found));

        TreasuryTransaction existingDisbursement = transactionRepo.findByTreasuryProfileIdAndCompanyIdAndType(
                profile.getId(), cid, Constants.TREASURY_TRANSACTION_TYPE.disbursement.v()).orElse(null);

        if (existingDisbursement == null) {
            TreasuryTransaction transaction = TreasuryTransaction.builder()
                    .sobId(profile.getSobId())
                    .treasuryProfileId(profile.getId())
                    .code(profile.getCode())
                    .cashflowTypeId(profile.getCashflowTypeId())
                    .description(profile.getDescription())
                    .currencyId(profile.getCurrencyId())
                    .exchangeRateTypeId(profile.getExchangeRateTypeId())
                    .exchangeRate(profile.getExchangeRate())
                    .exchangeRateType(profile.getExchangeRateType())
                    .treasuryType(profile.getTreasuryType())
                    .paymentMethod(profile.getPaymentMethod())
                    .profileAmount(profile.getAmount())
                    .totalDue(profile.getAmount())
                    .transactionTypeId(profile.getTransactionTypeId())
                    .paidAmount(BigDecimal.ZERO)
                    .state(Constants.TREASURY_TRANSACTION_STATE.pending.v())
                    .type(Constants.TREASURY_TRANSACTION_TYPE.disbursement.v())
                    .periodFrom(profile.getDisbursementDate())
                    .periodTo(profile.getDisbursementDate())
                    .code(sequenceService.nextTreasuryProfileCode(cid, SequenceCode.TREASURY_TRANSACTION))
                    .treasuryTransactionState(Constants.WORKFLOW_STATUS.approved.v())
                    .cancelStatus(Constants.CANCEL_STATUS_NORMAL)
                    .companyId(cid)
                    .createBy(uid)
                    .build();

            if (profile.getProfileType().equals(Constants.PROFILE_TYPE.LOAN.v())
                    || profile.getProfileType().equals(Constants.PROFILE_TYPE.DEPOSIT.v())) {
                if (profile.getTreasuryType() == 1){ // treasuryType = 1(cho vay) -> gd thu
                    transaction.setCustomerId(profile.getBorrowerId());
                    transaction.setBankAccount(profile.getBorrowerBankAccount());
                    transaction.setBank(profile.getBorrowerBank());
                }else { // treasuryType = 0(vay) -> gd chi
                    transaction.setVendorId(profile.getLenderId());
                    transaction.setBankAccount(profile.getLenderBankAccount());
                    transaction.setBank(profile.getLenderBank());
                }
            }else {
                transaction.setCustomerId(profile.getCustomerId());
                transaction.setVendorId(profile.getVendorId());
            }

            transactionRepo.save(transaction);
        }
    }


    public void checkCancel(Long cid, Long transactionId){
        TreasuryTransaction canceled = transactionRepo.getByCancelFromIdAndTransactionStage(
                cid, Constants.ENTITY_ACTIVE, transactionId, Constants.TRANSACTION_HEADER_STATUS.reject.v());
        if (canceled != null) {
            throw new BusinessException(Constants.ValidationCode.cancellation_record_already_exists);
        }


        TreasuryTransaction transaction = transactionRepo.findByCompanyIdAndId(cid, transactionId)
                .orElseThrow(() -> new BusinessException(Constants.ValidationCode.treasury_transaction_not_found));

        List<TreasuryTransaction> existingPayments = transactionRepo.getExistingPaymentByTransactionId(
                cid, transactionId, Constants.TRANSACTION_PAYMENT_HISTORY_STATE.active.v());

        if (existingPayments != null && !existingPayments.isEmpty()) {
            throw new BusinessException(Constants.ValidationCode.treasury_transaction_already_paid);
        }

        if (!transaction.getTreasuryTransactionState().equals(Constants.WORKFLOW_STATUS.approved.v())) {
            throw new BusinessException(Constants.ValidationCode.treasury_transaction_state_invalid);
        }

        if (!Constants.CANCEL_STATUS_NORMAL.equals(transaction.getCancelStatus())){
            throw new BusinessException(Constants.ValidationCode.treasury_transaction_cancel_status_invalid);
        }
    }

    private List<TreasuryTransactionDetailDTO> setSegments(
            List<TreasuryTransactionDetailDTO> items,
            Long cid
    ) {
        if (items == null || items.isEmpty()) {
            return items;
        }

        List<TreasuryTransactionDetailDTO> result = new ArrayList<>();

        List<Long> itemIds = items.stream()
                .map(TreasuryTransactionDetailDTO::getId)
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

            result.add(TreasuryTransactionDetailDTO.setSegment(item, coElement, coElementDetailDTOS));
        }

        return result;
    }

    public Page<Map<String, Object>> search(Long cid, String uid, TreasuryTransactionFilter filter, Pageable pageable){
        filter.normalize();
        return transactionRepo.search(filter, cid, uid, pageable);
    }

    private void validateUpdateRequest(TreasuryTransactionDTO dto, Long cid) {

        if (dto == null) {
            throw new BusinessException(Constants.ValidationCode.treasury_transaction_is_required);
        }

        TreasuryProfile profile = profileRepo.findByIdAndCompanyIdAndStatus(dto.getTreasuryProfileId(), cid, Constants.ENTITY_ACTIVE)
                .orElseThrow(() -> new BusinessException(Constants.ValidationCode.treasury_profile_obj_not_found));

        if (profile.getUseForecast()){
            if (dto.getPeriodFrom() == null
                    && dto.getPeriodTo() == null
                    && dto.getRefForecastId() == null) {
                throw new BusinessException(Constants.ValidationCode.period_id_is_null);
            }

            if (Objects.requireNonNull(dto.getPeriodFrom()).isAfter(dto.getPeriodTo())) {
                throw new BusinessException(Constants.ValidationCode.period_from_must_be_before_period_to);
            }
        }

        if (dto.getType() == null){
            throw new BusinessException(Constants.ValidationCode.invalid_treasury_transaction_type);
        }

        // Validate giai ngan xong moi duoc thanh toan
        if (profile.getTotalDisbursedAmountFcy().compareTo(BigDecimal.ZERO) <= 0
                || profile.getTotalDisbursedAmountLcy().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException(Constants.ValidationCode.total_disbursement_amount_invalid);
        }
    }

    private void validateCreateRequest(TreasuryTransactionDTO dto, TreasuryProfile profile) {

        if (dto == null) {
            throw new BusinessException(Constants.ValidationCode.treasury_transaction_is_required);
        }

        if (profile.getUseForecast()){
            if (dto.getPeriodFrom() == null
                    && dto.getPeriodTo() == null
                    && dto.getRefForecastId() == null) {
                throw new BusinessException(Constants.ValidationCode.period_id_is_null);
            }

            if (Objects.requireNonNull(dto.getPeriodFrom()).isAfter(dto.getPeriodTo())) {
                throw new BusinessException(Constants.ValidationCode.period_from_must_be_before_period_to);
            }
        }

        if (dto.getType() == null){
            throw new BusinessException(Constants.ValidationCode.invalid_treasury_transaction_type);
        }

        // Validate giai ngan xong moi duoc thanh toan
        if (profile.getTotalDisbursedAmountFcy().compareTo(BigDecimal.ZERO) <= 0
                || profile.getTotalDisbursedAmountLcy().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException(Constants.ValidationCode.total_disbursement_amount_invalid);
        }
    }

    private void validateDataSyncGL(Long cid, String uid,
                                    TreasuryTransaction header,
                                    List<TreasuryTransactionDetail> details){
        // build request before sync GL
        CreateGlTransHeader request = buildCreateGlRequest(cid, header, details);
        // validate
        glTransHeaderService.validateCreateGlTransRequest(cid, uid, request);
    }

    private void normalizedCreate(Long cid, String uid, TreasuryTransactionDTO dto, TreasuryProfile profile) {
        dto.setState("PENDING");
        dto.setTreasuryTransactionState(Constants.WORKFLOW_STATUS.draft.v());
        dto.setStatus(Constants.ENTITY_ACTIVE);
        dto.setRootType("TREASURY_TRANSACTION");
        dto.setDocumentNumber(generateCode(cid, uid, dto.getPostingDate()));
        dto.setFiscalYearId(getFiscalYearId(cid, uid, dto.getPeriodId()));
        dto.setSobId(dto.getSobId() != null ? dto.getSobId() : profile.getSobId());
        dto.setPostingType(dto.getPostingType() != null ? dto.getPostingType() : profile.getPostingType());
        dto.setTaxId(dto.getTaxId() != null ? dto.getTaxId() : profile.getTaxId());
        dto.setExchangeRate(dto.getExchangeRate() != null ? dto.getExchangeRate() : profile.getExchangeRate());
        dto.setExchangeRateTypeId(dto.getExchangeRateTypeId() != null ? dto.getExchangeRateTypeId() : profile.getExchangeRateTypeId());
        dto.setPostingDate(dto.getPostingDate() != null ? dto.getPostingDate() : profile.getEffectiveDate());
        dto.setCancelStatus(dto.getCancelStatus() != null ? dto.getCancelStatus() : Constants.CANCEL_STATUS_NORMAL);
        dto.setCurrencyId(dto.getCurrencyId() != null ? dto.getCurrencyId() : profile.getCurrencyId());
    }

    private void normalizedDetail(List<TreasuryTransactionDetailDTO> dtos){
        if (!dtos.isEmpty()){
            for (TreasuryTransactionDetailDTO dto : dtos) {
                // Dao amount
                if (dto.getRecordType() == 2){
                    dto.setLocalAmount(dto.getLocalAmount().negate());
                    dto.setBaseAmount(dto.getBaseAmount() != null
                            ? dto.getBaseAmount().negate()
                            : dto.getLocalAmount().negate());
                    dto.setTransactionAmount(dto.getTransactionAmount() != null
                            ? dto.getTransactionAmount().negate()
                            : dto.getLocalAmount().negate());
                }
            }
        }
    }

    private TreasuryTransaction updateHeader(Long cid, String uid, TreasuryTransaction header, TreasuryTransactionDTO dto) {
        header.updateFromDTO(cid, uid, dto);
        header.setFiscalYearId(getFiscalYearId(cid, uid, dto.getPeriodId()));
        updatePeriod(header, dto);
        return transactionRepo.save(header);
    }

    private void updatePeriod(TreasuryTransaction header, TreasuryTransactionDTO dto) {
        if (dto.getRefForecastId() == null) {
            return;
        }
        TreasuryForecast forecast = forecastRepo.findByIdForUpdate(dto.getRefForecastId())
                .orElseThrow(() -> new BusinessException(Constants.ValidationCode.forecast_not_found));
        header.setPeriodFrom(forecast.getPeriodFrom());
        header.setPeriodTo(forecast.getPeriodTo());
    }

    private TreasuryTransaction getById(Long id) {
        TreasuryTransaction transaction = transactionRepo.findByIdAndStatus(id, Constants.ENTITY_ACTIVE);
        if (transaction == null) {
            throw new BusinessException(Constants.ValidationCode.treasury_transaction_not_found);
        }
        return transaction;
    }

    private List<TreasuryTransactionDetail> getDetailsById(Long id) {
        List<TreasuryTransactionDetail> details = treasuryTransactionDetailRepo.findByTreasuryTransactionId(id);
        if (details.isEmpty()) {
            throw new BusinessException(Constants.ValidationCode.treasury_transaction_detail_not_found);
        }
        return details;
    }

    private void updateTreasuryProfile(String uid, TreasuryTransaction transaction, TreasuryProfile profile,
                                       TransactionPaymentHistory history){

        BigDecimal exchangeRate = profile.getExchangeRate();

        if (Constants.TREASURY_TRANSACTION_TYPE.principal.v().equals(transaction.getType())) {
            // Tổng tiền gốc đã trả (nguyên tệ)
            BigDecimal totalPrincipalPaidFcy = profile.getTotalPrincipalPaidFcy().add(history.getAmount());
            // Tổng tiền gốc đã trả (bản tệ)
            BigDecimal totalPrincipalPaidLcy = totalPrincipalPaidFcy.multiply(exchangeRate);
            // Số dư nợ gốc còn lại (nguyên tệ)
            BigDecimal remainingPrincipalFcy = profile.getRemainingPrincipalFcy().subtract(history.getAmount());
            // Số dư nợ gốc còn lại (bản tệ)
            BigDecimal remainingPrincipalLcy = remainingPrincipalFcy.multiply(exchangeRate);
            profile.setTotalPrincipalPaidLcy(totalPrincipalPaidLcy);
            profile.setTotalPrincipalPaidFcy(totalPrincipalPaidFcy);
            profile.setRemainingPrincipalLcy(remainingPrincipalLcy);
            profile.setRemainingPrincipalFcy(remainingPrincipalFcy);
        }

        if (Constants.TREASURY_TRANSACTION_TYPE.interest.v().equals(transaction.getType())) {
            // Tổng tiền lãi đã trả (nguyên tệ)
            BigDecimal totalInterestPaidFcy = profile.getTotalInterestPaidFcy().add(history.getAmount());
            // Tổng tiền lãi đã trả (bản tệ)
            BigDecimal totalInterestPaidLcy = totalInterestPaidFcy.multiply(exchangeRate);
            profile.setTotalInterestPaidLcy(totalInterestPaidLcy);
            profile.setTotalInterestPaidFcy(totalInterestPaidFcy);
        }

        if (Constants.TREASURY_TRANSACTION_TYPE.penalty.v().equals(transaction.getType())) {
            // Tổng tiền lãi phạt đã trả (nguyên tệ)
            BigDecimal totalPenaltyInterestPaidFcy = profile.getTotalPenaltyInterestPaidFcy().add(history.getAmount());
            // Tổng tiền lãi phạt đã trả (bản tệ)
            BigDecimal totalPenaltyInterestPaidLcy = totalPenaltyInterestPaidFcy.multiply(exchangeRate);
            profile.setTotalPenaltyInterestLcy(totalPenaltyInterestPaidLcy);
            profile.setTotalPenaltyInterestFcy(totalPenaltyInterestPaidFcy);
        }

        if (Constants.TREASURY_TRANSACTION_TYPE.disbursement.v().equals(transaction.getType())) {
            // Tổng tiền đã giải ngân
            BigDecimal totalDisbursedAmountFcy = profile.getTotalDisbursedAmountFcy().add(history.getAmount());
            BigDecimal totalDisbursedAmountLcy = totalDisbursedAmountFcy.multiply(exchangeRate);
            profile.setTotalDisbursedAmountFcy(totalDisbursedAmountFcy);
            profile.setTotalDisbursedAmountLcy(totalDisbursedAmountLcy);
        }

        if (Constants.TREASURY_TRANSACTION_TYPE.fee.v().equals(transaction.getType())) {
            // Tổng tiền phí phát sinh khác đã trả
            BigDecimal totalFeePaidFcy = profile.getTotalFeePaidFcy().add(history.getAmount());
            BigDecimal totalFeePaidLcy = totalFeePaidFcy.multiply(exchangeRate);
            profile.setTotalFeePaidFcy(totalFeePaidFcy);
            profile.setTotalFeePaidLcy(totalFeePaidLcy);
        }

        profile.setUpdateBy(uid);
        profile.setModifiedDate(Instant.now());
    }

    private void validatePaymentOrder(Long treasuryProfileId, Set<Long> selectedForecastIds) {
        List<TreasuryForecast> forecasts =
                forecastRepo.findByTreasuryProfileIdOrderByPaymentDateAsc(
                        treasuryProfileId);

        for (TreasuryForecast forecast : forecasts) {
            if ("PAID".equals(forecast.getState())) {
                continue;
            }

            if (!selectedForecastIds.contains(forecast.getId())) {
                // Gặp kỳ unpaid đầu tiên không được chọn
                // => tất cả kỳ phía sau cũng không được chọn
                boolean hasLaterSelected = forecasts.stream()
                        .filter(f -> f.getPaymentDate().isAfter(forecast.getPaymentDate()))
                        .anyMatch(f -> selectedForecastIds.contains(f.getId()));

                if (hasLaterSelected) {
                    throw new BusinessException(errorMessage("pay-installment-first", forecast.getInstallmentNo()));
                }

                break;
            }
        }
    }

    private Map<String, Object> getWorkflowConfig(Long id) {
        Map<String, Object> workflowConfig = new HashMap<>();
        workflowConfig.put("refType", Constants.CLASS_NAME.TREASURY_TRANSACTION.v());
        workflowConfig.put("refApp", Constants.APP_NAME);
        workflowConfig.put("refEntity", "treasury_transaction");
        workflowConfig.put("refId", id);
        return workflowConfig;
    }

    private TreasuryProfile getActiveProfile(Long treasuryProfileId, Long cid) {
        return profileRepo.findByIdAndCompanyIdAndStatus(treasuryProfileId, cid, Constants.ENTITY_ACTIVE)
                .orElseThrow(() -> new BusinessException(Constants.ValidationCode.treasury_profile_obj_not_found));
    }

    private List<Long> getTransactionIds(List<TreasuryTransactionDTO> dtos) {
        return dtos.stream()
                .map(TreasuryTransactionDTO::getId)
                .toList();
    }

    private List<Long> getTransactionIdsByPayment(List<TransactionPaymentHistory> dtos) {
        return dtos.stream()
                .map(TransactionPaymentHistory::getTreasuryTransactionId)
                .toList();
    }

    private List<TreasuryTransaction> getTransactions(List<Long> transactionIds, Long cid) {
        return transactionRepo.findByIdInAndCompanyId(transactionIds, cid).orElse(Collections.emptyList());
    }

    private Map<Long, TreasuryTransaction> toTransactionMap(List<TreasuryTransaction> transactions) {
        return transactions.stream().collect(Collectors.toMap(
                        TreasuryTransaction::getId,
                        Function.identity()));
    }

    private Set<Long> getForecastIds(List<TreasuryTransaction> transactions) {
        return transactions.stream()
                .map(TreasuryTransaction::getForecastId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
    }

    private Map<Long, TreasuryForecast> getForecastMap(Set<Long> forecastIds) {
        if (forecastIds.isEmpty()) {
            return new HashMap<>();
        }
        return forecastRepo.findByIdIn(forecastIds)
                .stream()
                .collect(Collectors.toMap(
                        TreasuryForecast::getId,
                        Function.identity()
                ));
    }

    private List<TransactionPaymentHistory> createHistories(
            Long cid,
            String uid,
            List<TreasuryTransactionDTO> dtos,
            TreasuryProfile profile,
            Long treasuryHeaderId,
            Long referenceId,
            Integer transDocType) {

        List<TransactionPaymentHistory> histories = new ArrayList<>();

        for (TreasuryTransactionDTO dto : dtos) {

            BigDecimal amount = referenceId == null ? dto.getPayAmount() : dto.getPayAmount().negate();

            histories.add(TransactionPaymentHistory.of(
                    cid,
                    uid,
                    profile.getId(),
                    profile.getContractId(),
                    dto.getId(),
                    treasuryHeaderId,
                    amount,
                    transDocType,
                    referenceId,
                    "DRAFT"));
        }

        return histories;
    }

    private void updateTransactionPayment(TreasuryTransaction transaction, TransactionPaymentHistory history) {

        BigDecimal currentPaidAmount = Optional.ofNullable(transaction.getPaidAmount()).orElse(BigDecimal.ZERO);
        BigDecimal paymentAmount = Optional.ofNullable(history.getAmount()).orElse(BigDecimal.ZERO);
        BigDecimal totalDue = Optional.ofNullable(transaction.getTotalDue()).orElse(BigDecimal.ZERO);
        BigDecimal paidAmount = currentPaidAmount.add(paymentAmount);

        transaction.setPaidAmount(paidAmount);

        if (paidAmount.compareTo(BigDecimal.ZERO) == 0) {
            transaction.setState("PENDING");
        } else if (paidAmount.compareTo(totalDue) >= 0) {
            transaction.setState("PAID");
        } else {
            transaction.setState("PARTIAL");
        }
        // Trả gốc KHÔNG khôi phục hạn mức hợp đồng: khả dụng = tổng hạn mức − Σ đã giải ngân thực tế.
    }

    /**
     * Σ tiền giải ngân (bản tệ) trong các dòng lịch sử thanh toán. Dòng huỷ mang số âm nên tự trừ đi.
     */
    private BigDecimal disbursementLcy(List<TransactionPaymentHistory> histories,
                                       Map<Long, TreasuryTransaction> transactionMap, TreasuryProfile profile) {
        BigDecimal rate = Optional.ofNullable(profile.getExchangeRate()).orElse(BigDecimal.ONE);
        return histories.stream()
                .filter(h -> {
                    TreasuryTransaction tx = transactionMap.get(h.getTreasuryTransactionId());
                    return tx != null && Constants.TREASURY_TRANSACTION_TYPE.disbursement.v().equals(tx.getType());
                })
                .map(h -> Optional.ofNullable(h.getAmount()).orElse(BigDecimal.ZERO))
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .multiply(rate);
    }

    private void updateForecasts(Set<Long> forecastIds, Map<Long, TreasuryForecast> forecastMap) {

        if (forecastIds.isEmpty()) {
            return;
        }

        List<TreasuryTransaction> forecastTransactions = transactionRepo
                .findByForecastIdInAndTreasuryTransactionStateIn(forecastIds, List.of(Constants.WORKFLOW_STATUS.approved.v()));

        Map<Long, List<TreasuryTransaction>> transactionsByForecast = forecastTransactions.stream()
                        .filter(t -> t.getForecastId() != null)
                        .collect(Collectors.groupingBy(
                                TreasuryTransaction::getForecastId
                        ));

        for (Long forecastId : forecastIds) {

            TreasuryForecast forecast = Optional.ofNullable(forecastMap.get(forecastId))
                            .orElseThrow(() -> new BusinessException("Forecast not found with id: " + forecastId));

            List<TreasuryTransaction> transactions = transactionsByForecast.getOrDefault(
                            forecastId,
                            Collections.emptyList()
                    );

            updateForecastPayment(forecast, transactions);
        }
    }

    private void updateForecastPayment(TreasuryForecast forecast, List<TreasuryTransaction> transactions) {
        BigDecimal paidAmount = transactions.stream()
                .filter(t -> "PRINCIPAL".equals(t.getType()) || "INTEREST".equals(t.getType()))
                .map(t -> { // Đảo dau chung tu huy
                    BigDecimal amount = Optional.ofNullable(t.getPaidAmount()).orElse(BigDecimal.ZERO);
                    if (Constants.CANCEL_STATUS_OPEN.equals(t.getCancelStatus())) {
                        amount = amount.negate();
                    }
                    return amount;
                })
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalDue = Optional.ofNullable(forecast.getTotalDue())
                .orElse(BigDecimal.ZERO);

        BigDecimal remainingAmount = totalDue.subtract(paidAmount).max(BigDecimal.ZERO);

        forecast.setPaidAmount(paidAmount);
        forecast.setRemainingAmount(remainingAmount);

        if (paidAmount.compareTo(BigDecimal.ZERO) == 0) {
            forecast.setState("PENDING");
        } else if (paidAmount.compareTo(totalDue) >= 0) {
            forecast.setState("PAID");
        } else {
            forecast.setState("PARTIAL");
        }
    }

    public void createTreasuryHistories(
            Long cid,
            String uid,
            List<TreasuryTransactionDTO> dtos,
            Long treasuryProfileId,
            Long treasuryHeaderId,
            Long referenceId,
            Integer transDocType) {

        TreasuryProfile profile = getActiveProfile(treasuryProfileId, cid);
        List<Long> transactionIds = getTransactionIds(dtos);
        List<TreasuryTransaction> transactions = getTransactions(transactionIds, cid);
        //Map<Long, TreasuryTransaction> transactionMap = toTransactionMap(transactions);
        Set<Long> forecastIds = getForecastIds(transactions);

        validatePaymentOrder(treasuryProfileId, forecastIds);

        List<TransactionPaymentHistory> histories = createHistories(
                cid,
                uid,
                dtos,
                //transactionMap,
                profile,
                treasuryHeaderId,
                referenceId,
                transDocType);

        // Báo sớm lúc lập/sửa phiếu giải ngân. Không khoá: chốt chặn thật ở updatePaidAmountByHeaderId.
        //contractCreditGuard.assertCanDisburse(cid, uid, profile.getContractId(), disbursementLcy(histories, toTransactionMap(transactions), profile));

        transactionPaymentHistoryRepo.saveAll(histories);

    }

    public void updateTreasuryHistories(
            Long cid,
            String uid,
            List<TreasuryTransactionDTO> dtos,
            Long treasuryProfileId,
            Long treasuryHeaderId,
            Long referenceId,
            Integer transDocType) {

        transactionPaymentHistoryRepo.deleteByTreasuryHeaderIdAndState(treasuryHeaderId, "DRAFT");
        createTreasuryHistories(cid, uid, dtos, treasuryProfileId, treasuryHeaderId, referenceId, transDocType);
    }

    public List<TreasuryTransactionDTO> getTransactionByTreasuryHeaderId(Long treasuryHeaderId, Long cid, String uid) {

        List<TreasuryTransactionDTO> result = new ArrayList<>();

        List<TransactionPaymentHistory> histories = transactionPaymentHistoryRepo
                .findByTreasuryHeaderIdAndCompanyId(treasuryHeaderId, cid);

        for (TransactionPaymentHistory history : histories) {
            TreasuryTransactionDTO transactionDTO = getDetail(cid, uid, history.getTreasuryTransactionId());
            // Set amount from history
            transactionDTO.setPayAmount(history.getAmount());
            result.add(transactionDTO);
        }

        return result;

    }

    /**
     * @param enforceCreditLimit true khi phiếu được DUYỆT — chặn giải ngân vượt hạn mức hợp đồng. Các trạng
     *                           thái khác (vd từ chối) không chặn, để thao tác từ chối phiếu không bị kẹt
     *                           vì chính phiếu vượt hạn mức đó.
     */
    public void updatePaidAmountByHeaderId(Long cid, String uid, Long treasuryHeaderId, TreasuryProfile treasuryProfile,
                                           boolean enforceCreditLimit){

        List<TransactionPaymentHistory> histories = transactionPaymentHistoryRepo
                .findByTreasuryHeaderIdAndCompanyId(treasuryHeaderId, cid);

        // Khoá theo hợp đồng TRƯỚC khi nạp HSV: hai phiếu giải ngân cùng hợp đồng duyệt đồng thời sẽ
        // chạy tuần tự, phiếu sau đọc được số đã giải ngân của phiếu trước (kể cả khi cùng một HSV).
        // Gom đủ tập hợp đồng (trên phiếu + hiện tại của HSV, vì HSV có thể đã đổi hợp đồng sau khi lập
        // phiếu) rồi khoá MỘT lượt theo thứ tự tăng dần — khoá lẻ từng cái dễ chờ vòng tròn (deadlock).
        Set<Long> contractIds = new HashSet<>();
        histories.forEach(h -> contractIds.add(h.getContractId()));
        contractIds.add(profileRepo.findContractIdById(treasuryProfile.getId()));
        contractCreditGuard.lockAll(cid, contractIds);
        // build param phục vụ update tong tien HSV, trang thai Giao dich
        TreasuryProfile profile = getActiveProfile(treasuryProfile.getId(), cid);
        List<Long> transactionIds = getTransactionIdsByPayment(histories);
        List<TreasuryTransaction> transactions = getTransactions(transactionIds, cid);
        Map<Long, TreasuryTransaction> transactionMap = toTransactionMap(transactions);
        // Giải ngân thực tế: kiểm lại hạn mức NGAY trước khi ghi nhận, kể cả HSV đã duyệt — không dựa
        // vào lần kiểm lúc tạo HSV hay lúc lập phiếu.
        if (enforceCreditLimit) {
            //contractCreditGuard.assertCanDisburse(cid, uid, profile.getContractId(), disbursementLcy(histories, transactionMap, profile));
        }
        // update transaction dua vao thong tin payment tu history
        for (TransactionPaymentHistory history : histories) {
            TreasuryTransaction transaction = transactionMap.get(history.getTreasuryTransactionId());
            // Update transaction, update han muc kha dung hop dong
            updateTransactionPayment(transaction, history);
            history.setState("ACTIVE");
            // update Tổng tiền HSV
            updateTreasuryProfile(uid, transaction, profile, history);
        }
        // save db
        transactionRepo.saveAll(transactions);
        transactionPaymentHistoryRepo.saveAll(histories);
        treasuryProfileRepo.save(profile);
        // update du bao neu HSV dung du bao
        if (profile.getUseForecast()){
            Set<Long> forecastIds = getForecastIds(transactions);
            Map<Long, TreasuryForecast> forecastMap = getForecastMap(forecastIds);
            updateForecasts(forecastIds, forecastMap);
            forecastRepo.saveAll(forecastMap.values());
        }
    }

    public String generateCode(Long cid, String uid, Instant date) {
        return supportService.generateCode(
                cid, uid,
                ConstantsAccounting.EntityType.gl_trans_header,
                null, date
        );
    }

    private Long getFiscalYearId(Long cid, String uid, Long periodId) {
        PeriodDTO periodDTO = erpMdModuleService.getPeriod(cid, uid, periodId);
        if (periodDTO == null) {
            throw new BusinessException(errorMessage("period-not-found-with-id", periodId));
        }
        return periodDTO.getFiscalYearId();
    }

    private GlTransHeaderDTO createTreasuryGeneralLedger(
            Long cid,
            String uid,
            TreasuryTransaction transactionHeader,
            List<TreasuryTransactionDetail> treasuryTransactionDetails
    ) {
        if (transactionHeader == null) {
            throw new BusinessException(Constants.ValidationCode.treasury_transaction_header_not_found);
        }

        if (treasuryTransactionDetails == null || treasuryTransactionDetails.isEmpty()) {
            throw new BusinessException(Constants.ValidationCode.treasury_transaction_details_not_found);
        }
        // build request sync GL
        CreateGlTransHeader request = buildCreateGlRequest(cid, transactionHeader, treasuryTransactionDetails);
        // sync GL
        GlTransHeaderDTO glHeaderDTO = glTransHeaderService.createGeneralLedgerV2(cid, uid, request);

        if (Objects.equals(transactionHeader.getCancelStatus(), Constants.CANCEL_STATUS_OPEN)) {
            glTransHeaderRepo.findByCompanyIdAndDocumentNumberAndPeriodIdAndStatus(
                    cid, transactionHeader.getRootDocumentNumber(), transactionHeader.getPeriodId(), Constants.ENTITY_ACTIVE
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

    private CreateGlTransHeader buildCreateGlRequest(
            Long cid,
            TreasuryTransaction header,
            List<TreasuryTransactionDetail> details
    ) {
        CreateGlTransHeader request = new CreateGlTransHeader();

        request.setDocumentNumber(header.getDocumentNumber());
        request.setDocDate(header.getDocDate());
        request.setPostingDate(header.getPostingDate());
        request.setPeriodId(header.getPeriodId());
        request.setPostingType(header.getPostingType());
        request.setSobId(header.getSobId());
        request.setTransactionStage(header.getTreasuryTransactionState());

        request.setDescription(header.getDescription());
        request.setTransactionTypeId(header.getTransactionTypeId());

        request.setCurrencyId(header.getCurrencyId());
        request.setPaymentMethod(header.getPaymentMethod());
        request.setCashflowTypeId(header.getCashflowTypeId());

        request.setFiscalYearId(header.getFiscalYearId());

        request.setExchangeRate(header.getExchangeRate());
        request.setExchangeRateType(header.getExchangeRateType());

        request.setFuncId(header.getId());
        request.setType(header.getType());
        request.setTaxId(header.getTaxId());
        request.setState(header.getState());

        request.setFuncType(Constants.FUNC_TYPE.TREASURY_TRANSACTION.v());
        request.setModuleId(Constants.MODULE_ID.TREASURY.v());

        // Đồng bộ đúng cancelStatus của giao dịch (OPEN nếu đây là giao dịch hủy) sang GL, thay vì luôn
        // hard-code NORMAL như trước - xem giải thích tương tự ở TreasuryHeaderService#buildCreateGlRequest.
        request.setCancelStatus(header.getCancelStatus() == null ? Constants.CANCEL_STATUS_NORMAL : header.getCancelStatus());


        if (Objects.equals(header.getCancelStatus(), Constants.CANCEL_STATUS_OPEN)) {
            GlTransHeader rootGl = glTransHeaderRepo.findByCompanyIdAndDocumentNumberAndPeriodIdAndStatus(
                    cid, header.getRootDocumentNumber(), header.getPeriodId(), Constants.ENTITY_ACTIVE
            ).orElse(new GlTransHeader());
            request.setCancelFromId(rootGl.getId());
        }

        // Load CoElement for build segments
        List<Long> detailIds = details.stream()
                .map(TreasuryTransactionDetail::getId)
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
                .sorted(Comparator.comparing(TreasuryTransactionDetail::getIndexItem, Comparator.nullsLast(Integer::compareTo)))
                .map(detail -> buildGlDetail(cid, detail, coElementMap))
                .toList();

        request.setItems(items);

        return request;
    }
    private GlTransDetailsDTO buildGlDetail(
            Long cid,
            TreasuryTransactionDetail detail,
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

    private void processSegments(
            Long cid,
            String uid,
            List<TreasuryTransactionDetailDTO> detailDTOs,
            List<TreasuryTransactionDetail> detailsSaved
    ) {
        for (int i = 0; i < detailDTOs.size(); i++) {

            TreasuryTransactionDetailDTO item = detailDTOs.get(i);
            TreasuryTransactionDetail detail = detailsSaved.get(i);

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


    private boolean hasSegment(TreasuryTransactionDetailDTO item) {
        return item.getSegments() != null && !item.getSegments().isEmpty();
    }

    private void validateExportInput(MultipartFile file, String jsonData) {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException("treasury-transaction-not-input");
        }
    }

    private TreasuryTransactionReportRequest convertJsonToRequest(String jsonData) {
        TreasuryTransactionReportRequest reportRequest;
        try {
            tools.jackson.databind.ObjectMapper objectMapper = new tools.jackson.databind.ObjectMapper();
            jsonData = jsonData.replace("\n", StringUtils.EMPTY).replace(" ", StringUtils.EMPTY);
            reportRequest = objectMapper.readValue(jsonData, TreasuryTransactionReportRequest.class);
        } catch (Exception e) {
            log.error(e.getMessage());
            throw new BusinessException(Constants.ValidationCode.error_convert_json);
        }

        if (ObjectUtils.isEmpty(reportRequest.getExportType()) || reportRequest.getExportType().equals(StringUtils.EMPTY)) {
            throw new BusinessException(Constants.ValidationCode.common_export_not_found_file);
        }

        return reportRequest;
    }

    private List<TreasuryTransactionReportDTO> getDataReport(TreasuryTransactionReportRequest reportRequest, Long cid){
        reportRequest.normalized();

        if (reportRequest.getFromDate() == null || reportRequest.getToDate() == null) {
            throw new BusinessException(Constants.ValidationCode.treasury_transaction_report_date_range_is_required);
        }

        List<TreasuryTransactionReportDTO> data = transactionRepo.listTransactionReport(
                cid,
                reportRequest.getTreasuryProfileIds().isEmpty() ? List.of(0L) : new ArrayList<>(reportRequest.getTreasuryProfileIds()),

                new ArrayList<>(reportRequest.getTypes()),
                reportRequest.getStates().isEmpty() ? List.of("#") : new ArrayList<>(reportRequest.getStates()),
                StringUtils.isBlank(reportRequest.getSearch()) ? null : reportRequest.getSearch().trim(),
                reportRequest.getFromDate(),
                reportRequest.getToDate()
        );

        for (TreasuryTransactionReportDTO row : data) {
            row.setTypeLabel(Constants.TREASURY_TRANSACTION_TYPE.labelOf(row.getType()));
            row.setStateLabel(Constants.TREASURY_TRANSACTION_STATE.labelOf(row.getState()));
            row.setPaymentPeriod(toPaymentPeriod(row.getPostingDate()));
        }

        return data;
    }

    private void appendBodyRows(
            List<TreasuryTransactionReportDTO> data,
            List<ExcelRow> excelRows
    ) {
        Map<String, Object> styleAlignLeft = createStyleAlignLeft();

        int rowIndex = 1;

        for (TreasuryTransactionReportDTO transaction : data) {
            Map<String, Object> rowData = new LinkedHashMap<>();

            rowData.put("stt", rowIndex++);
            rowData.put("documentNumber", transaction.getDocumentNumber());
            rowData.put("docDate", ExcelUtils.formatDate(transaction.getDocDate()));
            rowData.put("postingDate", ExcelUtils.formatDate(transaction.getPostingDate()));
            rowData.put("treasuryProfileCode", transaction.getTreasuryProfileCode());
            rowData.put("treasuryProfileName", transaction.getTreasuryProfileName());
            rowData.put("typeLabel", transaction.getTypeLabel());
            rowData.put("bank", transaction.getBank());
            rowData.put("bankAccount", transaction.getBankAccount());
            rowData.put("paymentPeriod", transaction.getPaymentPeriod());
            rowData.put("totalDue", transaction.getTotalDue());
            rowData.put("description", transaction.getDescription());
            rowData.put("stateLabel", transaction.getStateLabel());

            ExcelRow excelRow = new ExcelRow();
            excelRow.setStyle(styleAlignLeft);
            excelRow.setData(rowData);

            excelRows.add(excelRow);
        }
    }

    private Map<String, Object> createStyleAlignLeft() {
        return Map.of(
                com.xdp.document.utils.Constants.ALIGN_KEY,
                com.xdp.document.utils.Constants.ALIGN_LEFT_KEY
        );
    }

    private void appendSumRow(List<TreasuryTransactionReportDTO> data, List<ExcelRow> excelRows) {

        BigDecimal totalDue = sum(data, TreasuryTransactionReportDTO::getTotalDue);

        Map<String, Object> sumRow = new LinkedHashMap<>();

        sumRow.put("stt", "Tổng cộng");
        sumRow.put("totalDue", totalDue);

        Map<String, Object> style = Map.of(
                "mergeColumn", 9,
                com.xdp.document.utils.Constants.FONT_STYLE_KEY, List.of("B"),
                com.xdp.document.utils.Constants.ALIGN_KEY, com.xdp.document.utils.Constants.ALIGN_CENTER_KEY
        );

        ExcelRow excelRow = new ExcelRow();
        excelRow.setData(sumRow);
        excelRow.setStyle(Map.of("stt", style));
        excelRows.add(excelRow);
    }

    private BigDecimal sum(List<TreasuryTransactionReportDTO> data, Function<TreasuryTransactionReportDTO, BigDecimal> mapper) {
        return data.stream()
                .map(mapper)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private Map<String, Object> createStyleWidthRow() {
        Map<String, Object> styleWidthRow = new LinkedHashMap<>();
        styleWidthRow.put("stt", 5D);
        styleWidthRow.put("documentNumber", 20D);
        styleWidthRow.put("treasuryProfileCode", 16D);
        styleWidthRow.put("treasuryProfileName", 30D);
        styleWidthRow.put("typeLabel", 12D);
        styleWidthRow.put("bank", 14D);
        styleWidthRow.put("bankAccount", 18D);
        styleWidthRow.put("paymentPeriod", 12D);
        styleWidthRow.put("description", 30D);
        styleWidthRow.put("stateLabel", 16D);
        return styleWidthRow;
    }

    private List<ExcelHeader> renderExcelHeader(Map<String, Object> styleWidthRow) {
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

        addHeader(renderHeaderExcel, "stt", "STT", styleAlignLeft, styleWidthRow);
        addHeader(renderHeaderExcel, "documentNumber", "Số chứng từ", styleAlignLeft, styleWidthRow);
        addHeader(renderHeaderExcel, "docDate", "Ngày chứng từ", styleAlignLeft, styleWidthRow);
        addHeader(renderHeaderExcel, "postingDate", "Ngày hạch toán", styleAlignLeft, styleWidthRow);
        addHeader(renderHeaderExcel, "treasuryProfileCode", "Mã hồ sơ vay/tiền gửi", styleAlignLeft, styleWidthRow);
        addHeader(renderHeaderExcel, "treasuryProfileName", "Tên hồ sơ vay/tiền gửi", styleAlignLeft, styleWidthRow);
        addHeader(renderHeaderExcel, "typeLabel", "Loại giao dịch", styleAlignLeft, styleWidthRow);
        addHeader(renderHeaderExcel, "bank", "Ngân hàng", styleAlignLeft, styleWidthRow);
        addHeader(renderHeaderExcel, "bankAccount", "Tài khoản ngân hàng", styleAlignLeft, styleWidthRow);
        addHeader(renderHeaderExcel, "paymentPeriod", "Kỳ thanh toán", styleAlignLeft, styleWidthRow);
        addHeader(renderHeaderExcel, "totalDue", "Tổng tiền thanh toán", styleWidthAlignRight, styleWidthRow);
        addHeader(renderHeaderExcel, "description", "Diễn giải", styleAlignLeft, styleWidthRow);
        addHeader(renderHeaderExcel, "stateLabel", "Trạng thái", styleAlignLeft, styleWidthRow);

        return ExcelUtils.convertToHeaders(renderHeaderExcel);
    }

    private void addHeader(
            Map<String, ExcelHeaderDTO> headers,
            String key,
            String title,
            Map<String, Object> baseStyle,
            Map<String, Object> styleWidthRow
    ) {
        headers.put(key, new ExcelHeaderDTO(title, createColumnStyle(baseStyle, key, styleWidthRow)));
    }

    private Map<String, Object> createColumnStyle(
            Map<String, Object> baseStyle,
            String key,
            Map<String, Object> styleWidthRow
    ) {
        Map<String, Object> style = new HashMap<>(baseStyle);

        if (styleWidthRow.containsKey(key)) {
            style.put("widthRow", Map.of(key, styleWidthRow.get(key)));
        }

        return style;
    }

    private Map<String, Object> createReportTemplate(TreasuryTransactionReportRequest reportRequest, List<TreasuryTransactionReportDTO> data, Long cid) {
        List<Object[]> resultList = transactionRepo.getCompanyInfo(cid);

        String companyName = "";
        String address = "";

        if (!resultList.isEmpty()) {
            Object[] row = resultList.getFirst();

            companyName = row.length > 0 && row[0] != null
                    ? (String) row[0]
                    : "";

            address = row.length > 1 && row[1] != null
                    ? (String) row[1]
                    : "";
        }

        Instant fromDate = reportRequest.getFromDate();
        Instant toDate = reportRequest.getToDate();

        if (fromDate == null && data != null && !data.isEmpty()) {
            fromDate = data.getFirst().getPostingDate();
        }

        if (toDate == null && data != null && !data.isEmpty()) {
            toDate = data.getLast().getPostingDate();
        }

        Map<String, Object> template = new HashMap<>();

        template.put("reportTitle", "BÁO CÁO GIAO DỊCH VAY/TIỀN GỬI");
        template.put("companyName", companyName.toUpperCase());
        template.put("fromDate", ExcelUtils.formatDate(fromDate));
        template.put("toDate", ExcelUtils.formatDate(toDate));
        template.put("address", address);

        return template;
    }
}
