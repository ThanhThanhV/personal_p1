package com.xdp.erp.accounting.new_feature.service;


import com.xdp.erp.accounting.dto.TaskCountResponse;
import com.xdp.erp.accounting.model.CoElement;
import com.xdp.erp.accounting.model.CoElementDetail;
import com.xdp.erp.accounting.new_feature.constant.SequenceCode;
import com.xdp.erp.accounting.new_feature.dto.TreasuryProfileReportDTO;
import com.xdp.erp.accounting.new_feature.dto.TreasuryTransactionDTO;
import com.xdp.erp.accounting.new_feature.dto.TreasuryTransactionDetailDTO;
import com.xdp.erp.accounting.new_feature.dto.TreasuryTransactionReportDTO;
import com.xdp.erp.accounting.new_feature.dto.filter.TreasuryTransactionFilter;
import com.xdp.erp.accounting.new_feature.dto.request.TreasuryProfileReportRequest;
import com.xdp.erp.accounting.new_feature.dto.request.TreasuryTransactionReportRequest;
import com.xdp.erp.accounting.new_feature.dto.request.TreasuryTransactionRequest;
import com.xdp.erp.accounting.new_feature.model.*;
import com.xdp.erp.accounting.new_feature.repo.*;
import com.xdp.erp.accounting.process.ExcelHeader;
import com.xdp.erp.accounting.process.ExcelRow;
import com.xdp.erp.accounting.repo.CoElementDetailRepo;
import com.xdp.erp.accounting.repo.CoElementRepo;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.erp.accounting.service.GlTransHeaderService;
import com.xdp.erp.accounting.service.SupportService;
import com.xdp.erp.accounting.share.dto.*;
import com.xdp.erp.accounting.utils.CommonDataUtils;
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
import com.xdp.md.sdk.dto.erp.TransactionTypeDTO;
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

    private final TreasuryTransactionRepo transactionRepo;
    private final TreasuryProfileRepo profileRepo;
    private final TreasuryForecastRepo forecastRepo;
    private final SequenceService sequenceService;
    private final TreasuryProfileRepo treasuryProfileRepo;
    private final CoElementRepo coElementRepo;
    private final CoElementDetailRepo coElementDetailRepo;
    private final WorkflowService workflowService;
    private final GlTransHeaderService glTransHeaderService;
    private final SupportService supportService;
    private final ErpMdModuleService erpMdModuleService;
    private final TreasuryTransactionDetailRepo treasuryTransactionDetailRepo;
    private final TransactionPaymentHistoryRepo transactionPaymentHistoryRepo;
    private static final String DEFAULT_TRANSACTION_TYPE = "Giao dịch giải ngân";
    private static final String DEFAULT_TRANSACTION_CODE = "GD_GN";

    @Transactional
    public TreasuryTransactionDTO create(Long cid, String uid, TreasuryTransactionDTO dto) {
        validateCreateRequest(dto);
        normalizedCreate(cid, uid, dto);
        TreasuryTransaction transaction = TreasuryTransaction.of(cid, uid, dto);
        updatePeriod(transaction, dto);
        transaction.setCode(sequenceService.nextTreasuryProfileCode(cid, SequenceCode.TREASURY_TRANSACTION));
        TreasuryTransaction saved = transactionRepo.save(transaction);
        applyPostingType(dto.getTreasuryTransactionDetailDTOS(), saved.getPostingType());
        List<TreasuryTransactionDetail> details = createDetails(cid, uid, dto.getTreasuryTransactionDetailDTOS(), saved.getId());
        List<TreasuryTransactionDetail> detailsSaved = treasuryTransactionDetailRepo.saveAll(details);
        processSegments(cid, uid, dto.getTreasuryTransactionDetailDTOS(), detailsSaved);
        TreasuryTransactionDTO result = TreasuryTransaction.toDTO(saved);
        result.setTreasuryTransactionDetailDTOS(TreasuryTransactionDetail.toListDTO(detailsSaved));
        return result;
    }

    @Transactional
    public TreasuryTransactionDTO update(Long cid, String uid, TreasuryTransactionDTO dto) {
        validateUpdateRequest(dto);
        TreasuryTransaction header = getById(dto.getId());
        updateHeader(cid, uid, header, dto);
        List<TreasuryTransactionDetailDTO> detailDTOs = dto.getTreasuryTransactionDetailDTOS();
        // Xóa dữ liệu segment cũ trước khi xóa detail
        for (TreasuryTransactionDetailDTO item : detailDTOs) {
            if (item.getId() != null) {
                coElementDetailRepo.deleteByTransactionItemId(item.getId());
                coElementRepo.deleteByTransactionItemId(item.getId());
            }
        }
        treasuryTransactionDetailRepo.deleteByTreasuryTransactionId(header.getId());
        applyPostingType(dto.getTreasuryTransactionDetailDTOS(), header.getPostingType());
        List<TreasuryTransactionDetail> details = createDetails(cid, uid, dto.getTreasuryTransactionDetailDTOS(), header.getId());
        List<TreasuryTransactionDetail> detailsSaved = treasuryTransactionDetailRepo.saveAll(details);
        processSegments(cid, uid, detailDTOs, detailsSaved);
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
            String rootType = "TREASURY_TRANSACTION";
            workflowService.cancelRequest(RequestContext.of(cid, uid), form.getId(), "treasury_transaction", rootType);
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
        Long processInstanceId = MapUtils.getLong(payload, "processInstanceId", 0L);
        if (CompareUtil.compare(rootId, 0L) && CompareUtil.compare(processInstanceId, 0L)) {
            throw new BusinessException(Constants.ValidationCode.invalid_workflow);
        }
        TreasuryTransaction form = transactionRepo
                .findByCompanyIdAndId(cid, rootId)
                .orElseThrow(() -> new EntityNotFoundException(TreasuryTransaction.class, rootId));
        form.setTreasuryTransactionState(state);
        List<TreasuryTransactionDetail> details = getDetailsById(form.getId());
        GlTransHeaderDTO syncGl = createTreasuryGeneralLedger(cid, uid, form, details);
        log.info("finish request treasury tran by uid {}", syncGl.getCreateBy());
    }

    public TaskCountResponse countTask(RequestContext context) {
        return transactionRepo.countTaskSummary(context.getCompanyId(), context.getRequester());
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

        List<TreasuryTransaction> transactions = transactionRepo
                        .findByTreasuryTransactionStateAndTreasuryProfileIdInAndCompanyIdAndStateInAndTypeInOrderByPeriodFromAsc(
                                Constants.WORKFLOW_STATUS.approved.v(),
                                request.getProfileIds(),
                                cid,
                                request.getStates(),
                                request.getTypes()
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

        TreasuryTransaction existingDisbursement = transactionRepo
                .findByCompanyIdAndType(cid, Constants.TREASURY_TRANSACTION_TYPE.disbursement.v()).orElse(null);

        if (existingDisbursement == null) {
            TreasuryTransaction transaction = TreasuryTransaction.builder()
                    .sobId(profile.getSobId())
                    .treasuryProfileId(profile.getId())
                    .code(profile.getCode())
                    .cashFlowTypeId(profile.getCashFlowTypeId())
                    .description(profile.getDescription())
                    .currencyId(profile.getCurrencyId())
                    .exchangeRateTypeId(profile.getExchangeRateTypeId())
                    .exchangeRate(profile.getExchangeRate())
                    .exchangeRateType(profile.getExchangeRateType())
                    .exchangeRateId(profile.getExchangeRateId())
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
                    .companyId(cid)
                    .createBy(uid)
                    .build();

            transactionRepo.save(transaction);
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

    private void validateUpdateRequest(TreasuryTransactionDTO dto) {

        if (dto == null) {
            throw new BusinessException(Constants.ValidationCode.treasury_transaction_is_required);
        }

        profileRepo.findByIdAndStatus(dto.getTreasuryProfileId(), Constants.ENTITY_ACTIVE)
                .orElseThrow(() -> new BusinessException(Constants.ValidationCode.treasury_profile_obj_not_found));
    }

    private void validateCreateRequest(TreasuryTransactionDTO dto) {

        if (dto == null) {
            throw new BusinessException(Constants.ValidationCode.treasury_transaction_is_required);
        }

        if (dto.getPeriodFrom() == null && dto.getPeriodTo() == null && dto.getRefForecastId() == null) {
            throw new BusinessException(Constants.ValidationCode.period_id_is_null);
        }

        if (Objects.requireNonNull(dto.getPeriodFrom()).isAfter(dto.getPeriodTo())) {
            throw new BusinessException(Constants.ValidationCode.period_from_must_be_before_period_to);
        }

        if (dto.getType() == null){
            throw new BusinessException(Constants.ValidationCode.invalid_treasury_transaction_type);
        }
    }

    private void normalizedCreate(Long cid, String uid, TreasuryTransactionDTO dto) {
        TreasuryProfile profile = profileRepo.findByIdAndStatus(dto.getTreasuryProfileId(), Constants.ENTITY_ACTIVE)
                .orElseThrow(() -> new BusinessException(Constants.ValidationCode.treasury_profile_obj_not_found));
        dto.setState("PENDING");
        dto.setForecastId(null);
        dto.setTreasuryPaymentId(null);
        dto.setTreasuryTransactionState(Constants.WORKFLOW_STATUS.draft.v());
        dto.setStatus(Constants.ENTITY_ACTIVE);
        dto.setRootType("TREASURY_TRANSACTION");
        dto.setDocumentNumber(generateCode(cid, uid, dto.getPostingDate()));
        dto.setFiscalYearId(getFiscalYearId(cid, uid, dto.getPeriodId()));
        dto.setSobId(dto.getSobId() != null ? dto.getSobId() : profile.getSobId());
        dto.setPostingType(dto.getPostingType() != null ? dto.getPostingType()
                : (profile.getPostingType() != null ? profile.getPostingType() : Constants.TRANSACTION_POSTING_TYPE.common.v()));
        dto.setTaxId(dto.getTaxId() != null ? dto.getTaxId() : profile.getTaxId());
        dto.setExchangeRate(dto.getExchangeRate() != null ? dto.getExchangeRate() : profile.getExchangeRate());
        dto.setExchangeRateId(dto.getExchangeRateId() != null ? dto.getExchangeRateId() : profile.getExchangeRateId());
        dto.setExchangeRateType(dto.getExchangeRateType() != null ? dto.getExchangeRateType() : profile.getExchangeRateType());
        dto.setExchangeRateTypeId(dto.getExchangeRateTypeId() != null ? dto.getExchangeRateTypeId() : profile.getExchangeRateTypeId());
        dto.setPostingDate(dto.getPostingDate() != null ? dto.getPostingDate() : profile.getEffectiveDate());
    }

    private void normalizedDetail(List<TreasuryTransactionDetailDTO> dtos){
        if (!dtos.isEmpty()){
            for (TreasuryTransactionDetailDTO dto : dtos) {
                // Dao amount
                if (dto.getRecordType() == 2){
                    dto.setLocalAmount(dto.getLocalAmount().negate());
                    dto.setBaseAmount(dto.getBaseAmount().negate());
                    dto.setTransactionAmount(dto.getTransactionAmount().negate());
                }
            }
        }
    }

    private void applyPostingType(List<TreasuryTransactionDetailDTO> dtos, Integer postingType) {
        if (dtos == null || dtos.isEmpty()) {
            return;
        }
        for (TreasuryTransactionDetailDTO dto : dtos) {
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

    private void negateAmounts(TreasuryTransactionDetailDTO dto) {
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

    private void updateHeader(Long cid, String uid, TreasuryTransaction header, TreasuryTransactionDTO dto) {
        if (!Objects.equals("PENDING", dto.getState())) {
            throw new BusinessException(Constants.ValidationCode.invalid_state_expected_pending);
        }
        if (dto.getPostingType() == null) {
            // Chứng từ bình thường -> lưu rõ postingType = common (1), không để null
            dto.setPostingType(Constants.TRANSACTION_POSTING_TYPE.common.v());
        }
        header.updateFromDTO(cid, uid, dto);
        header.setFiscalYearId(getFiscalYearId(cid, uid, dto.getPeriodId()));
        updatePeriod(header, dto);
        transactionRepo.save(header);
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

    private void updateTreasuryProfile(String uid, TreasuryTransaction transaction, TreasuryProfile profile){
        BigDecimal exchangeRate = profile.getExchangeRate();

        if ("PRINCIPAL".equals(transaction.getType())) {
            // Tổng tiền gốc đã trả (nguyên tệ)
            BigDecimal totalPrincipalPaidFcy = profile.getTotalPrincipalPaidFcy().add(transaction.getTotalDue());
            // Tổng tiền gốc đã trả (bản tệ)
            BigDecimal totalPrincipalPaidLcy = totalPrincipalPaidFcy.multiply(exchangeRate);
            // Số dư nợ gốc còn lại (nguyên tệ)
            BigDecimal remainingPrincipalFcy = profile.getAmount().subtract(transaction.getTotalDue());
            // Số dư nợ gốc còn lại (bản tệ)
            BigDecimal remainingPrincipalLcy = remainingPrincipalFcy.multiply(exchangeRate);
            profile.setTotalPrincipalPaidLcy(totalPrincipalPaidLcy);
            profile.setTotalPrincipalPaidFcy(totalPrincipalPaidFcy);
            profile.setRemainingPrincipalLcy(remainingPrincipalLcy);
            profile.setRemainingPrincipalFcy(remainingPrincipalFcy);
        }

        if ("INTEREST".equals(transaction.getType())) {
            // Tổng tiền lãi đã trả (nguyên tệ)
            BigDecimal totalInterestPaidFcy = profile.getTotalInterestPaidFcy().add(transaction.getTotalDue());
            // Tổng tiền lãi đã trả (bản tệ)
            BigDecimal totalInterestPaidLcy = totalInterestPaidFcy.multiply(exchangeRate);
            profile.setTotalInterestPaidLcy(totalInterestPaidLcy);
            profile.setTotalInterestPaidFcy(totalInterestPaidFcy);
        }

        if ("PENALTY".equals(transaction.getType())) {
            // Tổng tiền lãi phạt đã trả (nguyên tệ)
            BigDecimal totalPenaltyInterestPaidFcy = profile.getTotalPenaltyInterestPaidLcy().add(transaction.getTotalDue());
            // Tổng tiền lãi phạt đã trả (bản tệ)
            BigDecimal totalPenaltyInterestPaidLcy = totalPenaltyInterestPaidFcy.multiply(exchangeRate);
            profile.setTotalPenaltyInterestLcy(totalPenaltyInterestPaidLcy);
            profile.setTotalPenaltyInterestFcy(totalPenaltyInterestPaidFcy);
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

    private TreasuryProfile getActiveProfile(Long treasuryProfileId) {
        return profileRepo.findByIdAndStatus(treasuryProfileId, Constants.ENTITY_ACTIVE)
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
            Map<Long, TreasuryTransaction> transactionMap,
            TreasuryProfile profile,
            Long treasuryHeaderId,
            Integer transDocType) {

        List<TransactionPaymentHistory> histories = new ArrayList<>();

        for (TreasuryTransactionDTO dto : dtos) {

            TreasuryTransaction transaction = Optional.ofNullable(transactionMap.get(dto.getId()))
                            .orElseThrow(() -> new BusinessException("Transaction not found with id: " + dto.getId()));

            if ("PAID".equals(transaction.getState())) {
                log.info("Transaction already paid for profile: {}", profile.getId());
                continue;
            }
            // Update paid amount
            //updateTransactionPayment(transaction, dto);

            histories.add(TransactionPaymentHistory.of(
                    cid,
                    uid,
                    dto.getId(),
                    treasuryHeaderId,
                    dto.getPayAmount(),
                    transDocType,
                    "DRAFT"));
            // Update amount profile
            //updateTreasuryProfile(uid, transaction, profile);
        }

        return histories;
    }

    private void updateTransactionPayment(TreasuryTransaction transaction, BigDecimal amount) {
        BigDecimal currentPaidAmount = Optional.ofNullable(transaction.getPaidAmount()).orElse(BigDecimal.ZERO);

        BigDecimal paymentAmount = Optional.ofNullable(amount).orElse(BigDecimal.ZERO);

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
                .map(TreasuryTransaction::getPaidAmount)
                .filter(Objects::nonNull)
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
            Integer transDocType) {

        TreasuryProfile profile = getActiveProfile(treasuryProfileId);
        List<Long> transactionIds = getTransactionIds(dtos);
        List<TreasuryTransaction> transactions = getTransactions(transactionIds, cid);
        Map<Long, TreasuryTransaction> transactionMap = toTransactionMap(transactions);
        Set<Long> forecastIds = getForecastIds(transactions);

        validatePaymentOrder(treasuryProfileId, forecastIds);

        List<TransactionPaymentHistory> histories = createHistories(
                cid,
                uid,
                dtos,
                transactionMap,
                profile,
                treasuryHeaderId,
                transDocType);

        transactionPaymentHistoryRepo.saveAll(histories);

    }

    public void updateTreasuryHistories(
            Long cid,
            String uid,
            List<TreasuryTransactionDTO> dtos,
            Long treasuryProfileId,
            Long treasuryHeaderId,
            Integer transDocType) {

        transactionPaymentHistoryRepo.deleteByTreasuryHeaderIdAndState(treasuryHeaderId, "DRAFT");
        createTreasuryHistories(cid, uid, dtos, treasuryProfileId, treasuryHeaderId, transDocType);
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

    public void updatePaidAmountByHeaderId(Long cid, String uid, Long treasuryHeaderId, Long treasuryProfileId){

        List<TransactionPaymentHistory> histories = transactionPaymentHistoryRepo
                .findByTreasuryHeaderIdAndCompanyId(treasuryHeaderId, cid);

        TreasuryProfile profile = getActiveProfile(treasuryProfileId);
        List<Long> transactionIds = getTransactionIdsByPayment(histories);
        List<TreasuryTransaction> transactions = getTransactions(transactionIds, cid);
        Map<Long, TreasuryTransaction> transactionMap = toTransactionMap(transactions);
        Set<Long> forecastIds = getForecastIds(transactions);
        Map<Long, TreasuryForecast> forecastMap = getForecastMap(forecastIds);

        for (TransactionPaymentHistory history : histories) {
            updateTransactionPayment(transactionMap.get(history.getTreasuryTransactionId()), history.getAmount());
            history.setState("ACTIVE");
        }
        // Update transaction
        transactions = transactionRepo.saveAll(transactions);
        // Update histories
        transactionPaymentHistoryRepo.saveAll(histories);
        // update remaining profile
        for (TreasuryTransaction transaction : transactions) {
            updateTreasuryProfile(uid, transaction, profile);
        }
        treasuryProfileRepo.save(profile);
        // update forecasts
        updateForecasts(forecastIds, forecastMap);
        forecastRepo.saveAll(forecastMap.values());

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

        CreateGlTransHeader request = buildCreateGlRequest(cid, transactionHeader, treasuryTransactionDetails);

        return glTransHeaderService.createGeneralLedgerV2(cid, uid, request);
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
        request.setSobId(header.getSobId());
        request.setPostingType(header.getPostingType());
        request.setTransactionStage(header.getTreasuryTransactionState());

        request.setDescription(header.getDescription());

        //request.setTreasuryType(header.getTreasuryType());
        request.setTransactionTypeId(header.getTransactionTypeId());

        request.setCurrencyId(header.getCurrencyId());
        request.setPaymentMethod(header.getPaymentMethod());

        request.setFiscalYearId(header.getFiscalYearId());

        request.setExchangeRateType(header.getExchangeRateType());
        request.setExchangeRate(header.getExchangeRate());
        request.setExchangeRateId(header.getExchangeRateId());

        request.setFuncId(header.getId());

        request.setTaxId(header.getTaxId());

        request.setType(header.getType());
        request.setState(header.getState());

        request.setFuncType(Constants.FUNC_TYPE.TREASURY_TRANSACTION.v());
        request.setModuleId(Constants.MODULE_ID.TREASURY.v());

        request.setCancelStatus(Constants.CANCEL_STATUS_NORMAL);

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
        return transactionRepo.getTreasuryTransactionSummary(reportRequest, cid, Pageable.unpaged()).getContent();
        // enrich data TODO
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
            rowData.put("id", transaction.getId());
            // TODO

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

        BigDecimal total = sum(data, TreasuryTransactionReportDTO::getAmount);

        Map<String, Object> sumRow = new LinkedHashMap<>();

        sumRow.put("stt", "Tổng cộng");
        sumRow.put("total", total);

        Map<String, Object> style = Map.of(
                "mergeColumn", 5,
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
        styleWidthRow.put("id", 40D);
        // TODO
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

        addHeader(renderHeaderExcel, "stt", "index", styleAlignLeft, styleWidthRow);
        addHeader(renderHeaderExcel, "id", "id", styleAlignLeft, styleWidthRow);
        // TODO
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

    private Map<String, Object> createReportTemplate(TreasuryTransactionReportRequest reportRequest, List<TreasuryProfileReportDTO> data, Long cid) {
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
            fromDate = data.getFirst().getDisbursementDate();
        }

        if (toDate == null && data != null && !data.isEmpty()) {
            toDate = data.getLast().getDisbursementDate();
        }

        Map<String, Object> template = new HashMap<>();

        template.put("reportTitle", "Báo cáo giao dich vay Tiền gửi".toUpperCase());
        template.put("companyName", companyName.toUpperCase());
        template.put("fromDate", ExcelUtils.formatDate(fromDate));
        template.put("toDate", ExcelUtils.formatDate(toDate));
        template.put("address", address);

        return template;
    }
}
