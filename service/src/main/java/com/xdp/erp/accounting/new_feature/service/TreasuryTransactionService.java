package com.xdp.erp.accounting.new_feature.service;

import com.xdp.erp.accounting.XDPBasePersistModel;
import com.xdp.erp.accounting.dto.TaskCountResponse;
import com.xdp.erp.accounting.new_feature.constant.SequenceCode;
import com.xdp.erp.accounting.new_feature.dto.TreasuryTransactionDTO;
import com.xdp.erp.accounting.new_feature.dto.TreasuryTransactionDetailDTO;
import com.xdp.erp.accounting.new_feature.dto.filter.TreasuryTransactionFilter;
import com.xdp.erp.accounting.new_feature.dto.request.TreasuryTransactionRequest;
import com.xdp.erp.accounting.new_feature.model.*;
import com.xdp.erp.accounting.new_feature.repo.*;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;

import static com.xdp.erp.accounting.utils.ErrorUtil.errorMessage;
import com.xdp.lib.utils.CompareUtil;
import com.xdp.workflow.sdk.service.WorkflowService;
import io.vertx.core.json.JsonObject;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections.MapUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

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
    private final WorkflowService workflowService;
    private final TreasuryTransactionDetailRepo treasuryTransactionDetailRepo;
    private final TransactionPaymentHistoryRepo transactionPaymentHistoryRepo;

    @Transactional
    public TreasuryTransactionDTO create(Long cid, String uid, TreasuryTransactionDTO dto) {
        validateCreateRequest(dto);
        normalizedCreate(dto);
        TreasuryTransaction transaction = TreasuryTransaction.of(cid, uid, dto);
        updatePeriod(transaction, dto);
        transaction.setCode(sequenceService.nextTreasuryProfileCode(cid, SequenceCode.TREASURY_TRANSACTION));
        TreasuryTransaction saved = transactionRepo.save(transaction);
        List<TreasuryTransactionDetail> details = createDetails(cid, uid, dto.getTreasuryTransactionDetailDTOS(), saved.getId());
        List<TreasuryTransactionDetail> detailsSaved = treasuryTransactionDetailRepo.saveAll(details);
        TreasuryTransactionDTO result = TreasuryTransaction.toDTO(saved);
        result.setTreasuryTransactionDetailDTOS(TreasuryTransactionDetail.toListDTO(detailsSaved));
        return result;
    }

    @Transactional
    public TreasuryTransactionDTO update(Long cid, String uid, TreasuryTransactionDTO dto) {
        validateUpdateRequest(dto);
        TreasuryTransaction header = getById(dto.getId());
        List<TreasuryTransactionDetail> details = getDetailsById(dto.getId());
        updateHeader(cid, uid, header, dto);
        updateDetails(cid, uid, details, dto.getTreasuryTransactionDetailDTOS());
        return TreasuryTransaction.toDTO(header);
    }

    @Transactional
    public List<TreasuryTransactionDTO> updateList(Long cid, String uid, List<TreasuryTransactionDTO> dtos,
                                                   Long treasuryProfileId) {

        List<TransactionPaymentHistory> histories = new ArrayList<>();

        TreasuryProfile profile = profileRepo.findByIdAndStatus(treasuryProfileId, Constants.ENTITY_ACTIVE)
                .orElseThrow(() -> new BusinessException("treasury-profile-not-found"));

        List<Long> transactionIds = dtos.stream().map(TreasuryTransactionDTO::getId).toList();

        List<TreasuryTransaction> transactions = transactionRepo.findByIdInAndCompanyId(transactionIds, cid)
                .orElse(Collections.emptyList());

        Map<Long, TreasuryTransaction> transactionMap = transactions.stream()
                .collect(Collectors.toMap(TreasuryTransaction::getId, Function.identity()));

        Set<Long> forecastIds = transactions.stream()
                .map(TreasuryTransaction::getForecastId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        // Validate period
        validatePaymentOrder(treasuryProfileId, forecastIds);

        Map<Long, TreasuryForecast> forecastMap = forecastRepo
                .findByIdIn(forecastIds)
                .stream()
                .collect(Collectors.toMap(TreasuryForecast::getId, Function.identity()));

        for (TreasuryTransactionDTO dto : dtos) {
            TreasuryTransaction transaction = Optional.ofNullable(transactionMap.get(dto.getId()))
                    .orElseThrow(() -> new BusinessException(errorMessage("transaction-not-found-by-id", dto.getId())));

            if (transaction.getState().equals("PAID")){
                continue;
            }

            BigDecimal currentPaidAmount = Optional.ofNullable(transaction.getPaidAmount()).orElse(BigDecimal.ZERO);
            BigDecimal paymentAmount = Optional.ofNullable(dto.getPaidAmount()).orElse(BigDecimal.ZERO);
            BigDecimal totalDue = Optional.ofNullable(transaction.getTotalDue()).orElse(BigDecimal.ZERO);
            // update transaction
            // transaction.updateFromDTO(cid, uid, dto);
            BigDecimal paidAmount = currentPaidAmount.add(paymentAmount);
            transaction.setPaidAmount(paidAmount);

            boolean isPaid = paidAmount.compareTo(totalDue) >= 0;

            if (isPaid) {
                transaction.setState("PAID");
            }

            //TransactionPaymentHistory history = TransactionPaymentHistory.of(cid, uid, dto);
            //histories.add(history);

            // update profile
            updateTreasuryProfile(uid, transaction, profile);
        }

        transactionRepo.saveAll(transactions);
        //transactionPaymentHistoryRepo.saveAll(histories);

        if (!forecastIds.isEmpty()){
            List<TreasuryTransaction> forecastTransactions = transactionRepo.findByForecastIdIn(forecastIds);

            Map<Long, List<TreasuryTransaction>> transactionsByForecast = forecastTransactions.stream()
                    .filter(t -> t.getForecastId() != null)
                    .collect(Collectors.groupingBy(TreasuryTransaction::getForecastId));

            for (Long forecastId : forecastIds) {
                TreasuryForecast forecast = Optional.ofNullable(forecastMap.get(forecastId))
                        .orElseThrow(() -> new BusinessException(errorMessage("forecast-not-found-by-id", forecastId)));

                List<TreasuryTransaction> txs = transactionsByForecast.getOrDefault(forecastId, Collections.emptyList());

                // Tổng tiền đã trả của toàn bộ transaction thuộc forecast
                BigDecimal paidAmount = txs.stream()
                        .map(TreasuryTransaction::getPaidAmount)
                        .filter(Objects::nonNull)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);

                forecast.setPaidAmount(paidAmount);

                // Số còn phải trả
                BigDecimal totalDue = Optional.ofNullable(forecast.getTotalDue()).orElse(BigDecimal.ZERO);

                forecast.setRemainingAmount(totalDue.subtract(paidAmount).max(BigDecimal.ZERO));

                // Forecast PAID khi toàn bộ transaction đã PAID
                boolean isPaid = !txs.isEmpty() && txs.stream().allMatch(t -> "PAID".equals(t.getState()));

                if (isPaid) {
                    forecast.setState("PAID");
                }
            }
        }

        forecastRepo.saveAll(forecastMap.values());
        treasuryProfileRepo.save(profile);

        return TreasuryTransaction.toListDTO(transactions);
    }

    @Transactional
    public TreasuryTransactionDTO delete(Long cid, String uid, Long id) {
        log.info("delete treasury tran cid={}, uid={}", cid, uid);
        TreasuryTransaction header = getById(id);
        softDelete(uid, header);
        TreasuryTransaction savedHeader = transactionRepo.save(header);
        return TreasuryTransaction.toDTO(savedHeader);
    }

    @Transactional
    public TreasuryTransaction sendRequest(Long cid, Long id, String uid, Integer state,
                                           TreasuryTransactionDTO req, Set<String> include) {
        // ? include TODO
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
        // ? uid TODO
        Long rootId = MapUtils.getLong(payload, "rootId", 0L);
        Long processInstanceId = MapUtils.getLong(payload, "processInstanceId", 0L);
        if (CompareUtil.compare(rootId, 0L) && CompareUtil.compare(processInstanceId, 0L)) {
            throw new BusinessException("invalid-workflow");
        }
        TreasuryTransaction form = transactionRepo
                .findByCompanyIdAndId(cid, rootId)
                .orElseThrow(() -> new EntityNotFoundException(TreasuryTransaction.class, rootId));
        form.setTreasuryTransactionState(state);

    }

    public TaskCountResponse countTask(RequestContext context) {
        return transactionRepo.countTaskSummary(context.getCompanyId(), context.getRequester());
    }

    private void startProcess(Long cid, String uid, TreasuryTransaction transaction, String locale) {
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

        // Normalized states
        if (request.getStates() == null || request.getStates().isEmpty()) {
            request.setStates(List.of("PENDING", "PARTIAL", "OVERDUE"));
        }

        List<TreasuryTransaction> transactions = transactionRepo
                        .findByTreasuryTransactionStateAndTreasuryProfileIdInAndCompanyIdAndStateInOrderByPeriodFromAsc(
                                Constants.WORKFLOW_STATUS.approved.v(),
                                request.getProfileIds(),
                                cid,
                                request.getStates()
                        );

        if (transactions.isEmpty()) {
            return Collections.emptyList();
        }

        return convertToDTO(transactions);
    }

    public List<TreasuryTransactionDTO> getByPaymentIds(Long cid, String uid, TreasuryTransactionRequest request) {

        List<TreasuryTransaction> transactions = transactionRepo.findByPaymentIdIn(request.getPaymentIds());

        if (transactions.isEmpty()) {
            return Collections.emptyList();
        }

        return convertToDTO(transactions);
    }

    List<TreasuryTransactionDTO> convertToDTO(List<TreasuryTransaction> transactions) {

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

            dto.setTreasuryTransactionDetailDTOS(TreasuryTransactionDetail.toListDTO(transactionDetails));
            dto.setWorkflowConfig(getWorkflowConfig(dto.getId()));
        }

        return result;
    }

    public TreasuryTransactionDTO getDetail(Long cid, String uid, Long id) {
        TreasuryTransaction transaction = getById(id);
        TreasuryTransactionDTO result = TreasuryTransaction.toDTO(transaction);
        List<TreasuryTransactionDetail> details = treasuryTransactionDetailRepo.findByTreasuryTransactionId(id);
        result.setTreasuryTransactionDetailDTOS(TreasuryTransactionDetail.toListDTO(details));
        Map<String, Object> workflowConfig = getWorkflowConfig(id);
        result.setWorkflowConfig(workflowConfig);
        return result;
    }

    public Page<Map<String, Object>> search(TreasuryTransactionFilter filter, Pageable pageable){
        filter.normalize();
        return transactionRepo.search(filter, pageable);
    }

    private void validateUpdateRequest(TreasuryTransactionDTO dto) {

        if (dto == null) {
            throw new BusinessException("treasury-transaction-is-required");
        }

        profileRepo.findByIdAndStatus(dto.getTreasuryProfileId(), Constants.ENTITY_ACTIVE)
                .orElseThrow(() -> new BusinessException("Treasury Profile not found"));
    }

    private void validateCreateRequest(TreasuryTransactionDTO dto) {

        if (dto == null) {
            throw new BusinessException("treasury-transaction-is-required");
        }

        if (dto.getPeriodFrom() == null && dto.getPeriodTo() == null && dto.getRefForecastId() == null) {
            throw new BusinessException("period_id_is_null");
        }

        if (Objects.requireNonNull(dto.getPeriodFrom()).isAfter(dto.getPeriodTo())) {
            throw new BusinessException("period-from-must-be-before-period-to");
        }

        if (dto.getType() == null){
            throw new BusinessException("Invalid treasury transaction type");
        }

        profileRepo.findByIdAndStatus(dto.getTreasuryProfileId(), Constants.ENTITY_ACTIVE)
                .orElseThrow(() -> new BusinessException("Treasury Profile not found"));

    }

    private void normalizedCreate(TreasuryTransactionDTO dto) {
        dto.setState("PENDING");
        dto.setForecastId(null);
        dto.setTreasuryPaymentId(null);
        dto.setTreasuryTransactionState(Constants.WORKFLOW_STATUS.draft.v());
        dto.setStatus(Constants.ENTITY_ACTIVE);
        dto.setRootType("TREASURY_TRANSACTION");
    }

    private void updateHeader(Long cid, String uid, TreasuryTransaction header, TreasuryTransactionDTO dto) {
        if (!Objects.equals("PENDING", dto.getState())) {
            throw new BusinessException("invalid-state-expected-pending");
        }
        header.updateFromDTO(cid, uid, dto);
        updatePeriod(header, dto);
        transactionRepo.save(header);
    }

    private void updateDetails(
            Long cid,
            String uid,
            List<TreasuryTransactionDetail> details,
            List<TreasuryTransactionDetailDTO> dtos) {

        Map<Long, TreasuryTransactionDetail> detailMap = details.stream()
                .collect(Collectors.toMap(
                        TreasuryTransactionDetail::getId,
                        Function.identity()
                ));

        for (TreasuryTransactionDetailDTO dto : dtos) {
            TreasuryTransactionDetail detail = Optional.ofNullable(detailMap.get(dto.getId()))
                    .orElseThrow(() -> new BusinessException(errorMessage("treasury-transaction-detail-not-found-by-id", dto.getId())));

            detail.updateFromDTO(cid, uid, dto);
        }

        treasuryTransactionDetailRepo.saveAll(details);
    }

    private void updatePeriod(TreasuryTransaction header, TreasuryTransactionDTO dto) {
        if (dto.getRefForecastId() == null) {
            return;
        }
        TreasuryForecast forecast = forecastRepo.findByIdForUpdate(dto.getRefForecastId())
                .orElseThrow(() -> new BusinessException("forecast-not-found"));
        header.setPeriodFrom(forecast.getPeriodFrom());
        header.setPeriodTo(forecast.getPeriodTo());
    }

    private TreasuryTransaction getById(Long id) {
        TreasuryTransaction transaction = transactionRepo.findByIdAndStatus(id, Constants.ENTITY_ACTIVE);
        if (transaction == null) {
            throw new BusinessException("treasury-transaction-not-found");
        }
        return transaction;
    }

    private List<TreasuryTransactionDetail> getDetailsById(Long id) {
        List<TreasuryTransactionDetail> details = treasuryTransactionDetailRepo.findByTreasuryTransactionId(id);
        if (details.isEmpty()) {
            throw new BusinessException("treasury-transaction-detail-not-found");
        }
        return details;
    }

    private void softDelete(String uid, XDPBasePersistModel<?> entity) {
        entity.setStatus(Constants.ENTITY_INACTIVE);
        entity.setUpdateBy(uid);
        entity.setModifiedDate(Instant.now());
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
                .orElseThrow(() -> new BusinessException("Treasury Profile not found"));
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
            Long treasuryHeaderId) {

        List<TransactionPaymentHistory> histories = new ArrayList<>();

        for (TreasuryTransactionDTO dto : dtos) {

            TreasuryTransaction transaction = Optional.ofNullable(transactionMap.get(dto.getId()))
                            .orElseThrow(() -> new BusinessException("Transaction not found with id: " + dto.getId()));

            if ("PAID".equals(transaction.getState())) {
                continue;
            }
            // Update paid amount
            //updateTransactionPayment(transaction, dto);

            histories.add(TransactionPaymentHistory.of(
                    cid,
                    uid,
                    dto.getId(),
                    treasuryHeaderId,
                    dto.getPaidAmount(),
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

        boolean isPaid = paidAmount.compareTo(totalDue) >= 0;


        if (isPaid) {
            transaction.setState("PAID");
        }
    }

    private void updateForecasts(Set<Long> forecastIds, Map<Long, TreasuryForecast> forecastMap) {

        if (forecastIds.isEmpty()) {
            return;
        }

        List<TreasuryTransaction> forecastTransactions = transactionRepo.findByForecastIdIn(forecastIds);

        Map<Long, List<TreasuryTransaction>> transactionsByForecast =
                forecastTransactions.stream()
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
                .map(TreasuryTransaction::getPaidAmount)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        forecast.setPaidAmount(paidAmount);

        BigDecimal totalDue = Optional.ofNullable(forecast.getTotalDue()).orElse(BigDecimal.ZERO);

        forecast.setRemainingAmount(totalDue.subtract(paidAmount).max(BigDecimal.ZERO));

        boolean isPaid = !transactions.isEmpty() && transactions.stream().allMatch(t -> "PAID".equals(t.getState()));

        if (isPaid) {
            forecast.setState("PAID");
        }
    }

    public void createTreasuryHistories(
            Long cid,
            String uid,
            List<TreasuryTransactionDTO> dtos,
            Long treasuryProfileId,
            Long treasuryHeaderId) {

        TreasuryProfile profile = getActiveProfile(treasuryProfileId);
        List<Long> transactionIds = getTransactionIds(dtos);
        List<TreasuryTransaction> transactions = getTransactions(transactionIds, cid);
        Map<Long, TreasuryTransaction> transactionMap = toTransactionMap(transactions);
        Set<Long> forecastIds = getForecastIds(transactions);

        validatePaymentOrder(treasuryProfileId, forecastIds);

        //Map<Long, TreasuryForecast> forecastMap = getForecastMap(forecastIds);

        List<TransactionPaymentHistory> histories = createHistories(
                cid,
                uid,
                dtos,
                transactionMap,
                profile,
                treasuryHeaderId);

        //transactionRepo.saveAll(transactions);
        transactionPaymentHistoryRepo.saveAll(histories);

        //updateForecasts(forecastIds, forecastMap);

        //forecastRepo.saveAll(forecastMap.values());
        //treasuryProfileRepo.save(profile);

        //return TreasuryTransaction.toListDTO(transactions);
    }

    public void updateTreasuryHistories(
            Long cid,
            String uid,
            List<TreasuryTransactionDTO> dtos,
            Long treasuryProfileId,
            Long treasuryHeaderId) {

        transactionPaymentHistoryRepo.deleteByTreasuryHeaderIdAndState(treasuryHeaderId, "DRAFT");
        createTreasuryHistories(cid, uid, dtos, treasuryProfileId, treasuryHeaderId);
    }

    public List<TreasuryTransactionDTO> getTransactionByTreasuryHeaderId(Long treasuryHeaderId, Long cid, String uid) {

        List<TreasuryTransactionDTO> result = new ArrayList<>();

        List<TransactionPaymentHistory> histories = transactionPaymentHistoryRepo
                .findByTreasuryHeaderIdAndCompanyId(treasuryHeaderId, cid);

        for (TransactionPaymentHistory history : histories) {
            TreasuryTransactionDTO transactionDTO = getDetail(cid, uid, history.getTreasuryTransactionId());
            // Set amount from history
            transactionDTO.setTotalAmount(history.getAmount());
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

}
