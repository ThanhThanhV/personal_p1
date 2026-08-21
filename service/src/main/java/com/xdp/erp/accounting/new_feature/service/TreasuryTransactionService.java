package com.xdp.erp.accounting.new_feature.service;

import com.xdp.erp.accounting.XDPBasePersistModel;
import com.xdp.erp.accounting.dto.TaskCountResponse;
import com.xdp.erp.accounting.new_feature.constant.SequenceCode;
import com.xdp.erp.accounting.new_feature.dto.TreasuryProfileDTO;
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
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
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
    private final TreasuryCalculator calculator;
    private final TreasuryInterestRepo treasuryInterestRepo;
    private final SequenceService sequenceService;
    private final TreasuryProfileRepo treasuryProfileRepo;
    private final WorkflowService workflowService;
    private final TreasuryTransactionDetailRepo treasuryTransactionDetailRepo;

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
        normalizedUpdate(dto, header);
        updateHeader(cid, uid, header, dto);
        updateDetails(cid, uid, details, dto.getTreasuryTransactionDetailDTOS());
        return TreasuryTransaction.toDTO(header);
    }

    @Transactional
    public List<TreasuryTransactionDTO> updateList(Long cid, String uid, List<TreasuryTransactionDTO> dtos,
                                                   Long treasuryProfileId) {

        TreasuryProfile profile = profileRepo.findByIdAndStatus(treasuryProfileId, Constants.ENTITY_ACTIVE)
                .orElseThrow(() -> new BusinessException("Treasury Profile not found"));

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
                    .orElseThrow(() -> new BusinessException("Transaction not found with id: " + dto.getId()));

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

            boolean isPaid = (paidAmount.compareTo(totalDue) >= 0 || paidAmount.compareTo(transaction.getAmount()) >= 0);

            if (isPaid) {
                transaction.setState("PAID");
            }

            // update profile
            updateTreasuryProfile(uid, transaction, profile);
        }

        transactionRepo.saveAll(transactions);

        if (!forecastIds.isEmpty()){
            List<TreasuryTransaction> forecastTransactions = transactionRepo.findByForecastIdIn(forecastIds);

            Map<Long, List<TreasuryTransaction>> transactionsByForecast = forecastTransactions.stream()
                    .filter(t -> t.getForecastId() != null)
                    .collect(Collectors.groupingBy(TreasuryTransaction::getForecastId));

            for (Long forecastId : forecastIds) {
                TreasuryForecast forecast = Optional.ofNullable(forecastMap.get(forecastId))
                        .orElseThrow(() -> new BusinessException("Forecast not found with id: " + forecastId));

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
            String rootType = form.getRootType() != null ? form.getRootType() : "TREASURY_TRANSACTION";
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
        workflowService.startRequest(RequestContext.of(cid, uid), transaction.getId(), entityName, transaction.getType(), Constants.CLASS_NAME.TREASURY_TRANSACTION.v(), variables);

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

        // Convert transaction -> DTO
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
        }

        return result;
    }

    public TreasuryTransactionDTO getDetail(Long cid, String uid, Long id) {
        TreasuryTransaction transaction = getById(id);
        TreasuryTransactionDTO result = TreasuryTransaction.toDTO(transaction);
        List<TreasuryTransactionDetail> details = treasuryTransactionDetailRepo.findByTreasuryTransactionId(id);
        result.setTreasuryTransactionDetailDTOS(TreasuryTransactionDetail.toListDTO(details));
        //normalizedOutput(cid, uid, result, transaction);
        return result;
    }

    public Page<Map<String, Object>> search(TreasuryTransactionFilter filter, Pageable pageable){
        filter.normalize();
        return transactionRepo.search(filter, pageable);
    }

    private void validateUpdateRequest(TreasuryTransactionDTO dto) {

        if (dto == null) {
            throw new BusinessException("Treasury Transaction is required");
        }

        TreasuryProfile profile = profileRepo
                .findByIdAndStatus(dto.getTreasuryProfileId(), Constants.ENTITY_ACTIVE)
                .orElseThrow(() -> new BusinessException("Treasury Profile not found"));
    }

    private void validateCreateRequest(TreasuryTransactionDTO dto) {

        if (dto == null) {
            throw new BusinessException("Treasury Transaction is required");
        }

        if (dto.getPeriodFrom() == null && dto.getPeriodTo() == null && dto.getRefForecastId() == null) {
            throw new BusinessException("Period is required");
        }

        if (Objects.requireNonNull(dto.getPeriodFrom()).isAfter(dto.getPeriodTo())) {
            throw new BusinessException("periodFrom must be before periodTo");
        }

        TreasuryProfile profile = profileRepo
                .findByIdAndStatus(dto.getTreasuryProfileId(), Constants.ENTITY_ACTIVE)
                .orElseThrow(() -> new BusinessException("Treasury Profile not found"));

    }

    private void normalizedCreate(TreasuryTransactionDTO dto) {
        BigDecimal totalDue = BigDecimal.ZERO;
        totalDue = totalDue.add(dto.getPrincipalDue());
        totalDue = totalDue.add(dto.getInterestDue());
        totalDue = totalDue.add(dto.getFeeDue());
        dto.setTotalDue(totalDue);
        dto.setState("PENDING");
        dto.setForecastId(null);
        dto.setTreasuryPaymentId(null);
        dto.setTreasuryTransactionState(Constants.WORKFLOW_STATUS.draft.v());
        dto.setRootType("TREASURY_TRANSACTION");
    }

    private void normalizedUpdate(TreasuryTransactionDTO dto, TreasuryTransaction header) {
        BigDecimal totalDue = BigDecimal.ZERO;
        totalDue = totalDue.add(dto.getPrincipalDue());
        totalDue = totalDue.add(dto.getInterestDue());
        totalDue = totalDue.add(dto.getFeeDue());
        dto.setTotalDue(totalDue);
        dto.setState(header.getState());
        dto.setForecastId(header.getForecastId());
        dto.setTreasuryPaymentId(header.getTreasuryPaymentId());
    }

    private void updateHeader(Long cid, String uid, TreasuryTransaction header, TreasuryTransactionDTO dto) {
        if (!Objects.equals("PENDING", dto.getState())) {
            throw new BusinessException("Invalid state, expected PENDING");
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
                    .orElseThrow(() -> new BusinessException("Treasury transaction detail not found: " + dto.getId()));

            detail.updateFromDTO(cid, uid, dto);
        }

        treasuryTransactionDetailRepo.saveAll(details);
    }

    private void updatePeriod(TreasuryTransaction header, TreasuryTransactionDTO dto) {
        if (dto.getRefForecastId() == null) {
            return;
        }
        TreasuryForecast forecast = forecastRepo.findByIdForUpdate(dto.getRefForecastId())
                .orElseThrow(() -> new BusinessException("Treasury Forecast not found"));
        header.setPeriodFrom(forecast.getPeriodFrom());
        header.setPeriodTo(forecast.getPeriodTo());
    }

    private TreasuryTransaction getById(Long id) {
        TreasuryTransaction transaction = transactionRepo.findByIdAndStatus(id, Constants.ENTITY_ACTIVE);
        if (transaction == null) {
            throw new BusinessException("TreasuryTransaction not found");
        }
        return transaction;
    }

    private List<TreasuryTransactionDetail> getDetailsById(Long id) {
        List<TreasuryTransactionDetail> details = treasuryTransactionDetailRepo.findByTreasuryTransactionId(id);
        if (details.isEmpty()) {
            throw new BusinessException("TreasuryTransactionDetail not found");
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
            BigDecimal totalPrincipalPaidFcy = profile.getTotalPrincipalPaidFcy().add(transaction.getPrincipalDue());
            // Tổng tiền gốc đã trả (bản tệ)
            BigDecimal totalPrincipalPaidLcy = totalPrincipalPaidFcy.multiply(exchangeRate);
            // Số dư nợ gốc còn lại (nguyên tệ)
            BigDecimal remainingPrincipalFcy = profile.getAmount().subtract(transaction.getPrincipalDue());
            // Số dư nợ gốc còn lại (bản tệ)
            BigDecimal remainingPrincipalLcy = remainingPrincipalFcy.multiply(exchangeRate);
            profile.setTotalPrincipalPaidLcy(totalPrincipalPaidLcy);
            profile.setTotalPrincipalPaidFcy(totalPrincipalPaidFcy);
            profile.setRemainingPrincipalLcy(remainingPrincipalLcy);
            profile.setRemainingPrincipalFcy(remainingPrincipalFcy);
        }

        if ("INTEREST".equals(transaction.getType())) {
            // Tổng tiền lãi đã trả (nguyên tệ)
            BigDecimal totalInterestPaidFcy = profile.getTotalInterestPaidFcy().add(transaction.getInterestDue());
            // Tổng tiền lãi đã trả (bản tệ)
            BigDecimal totalInterestPaidLcy = totalInterestPaidFcy.multiply(exchangeRate);
            profile.setTotalInterestPaidLcy(totalInterestPaidLcy);
            profile.setTotalInterestPaidFcy(totalInterestPaidFcy);
        }

        if ("PENALTY".equals(transaction.getType())) {
            // Tổng tiền lãi phạt đã trả (nguyên tệ)
            BigDecimal totalPenaltyInterestPaidFcy = profile.getTotalPenaltyInterestPaidLcy().add(transaction.getFeeDue());
            // Tổng tiền lãi phạt đã trả (bản tệ)
            BigDecimal totalPenaltyInterestPaidLcy = totalPenaltyInterestPaidFcy.multiply(exchangeRate);
            profile.setTotalPenaltyInterestLcy(totalPenaltyInterestPaidLcy);
            profile.setTotalPenaltyInterestFcy(totalPenaltyInterestPaidFcy);
        }

        profile.setUpdateBy(uid);
        profile.setModifiedDate(Instant.now());
    }

    /*private void normalizedOutput(Long cid, String uid, TreasuryTransactionDTO output, TreasuryTransaction transaction){
        forecastRepo.findByStatusAndCompanyIdAndTreasuryProfileIdAndPeriodFromAndPeriodTo(
                        Constants.ENTITY_ACTIVE,
                        cid,
                        output.getTreasuryProfileId(),
                        output.getPeriodFrom(),
                        output.getPeriodTo()
                ).ifPresent(f -> output.setRefForecastId(f.getId()));


        // Normalized feeDue
        TreasuryProfile profile = profileRepo
                .findByIdAndStatus(transaction.getTreasuryProfileId(), Constants.ENTITY_ACTIVE).
                orElseThrow(() -> new BusinessException("Treasury Profile not found"));
        List<TreasuryInterest> interests = treasuryInterestRepo
                .findByTreasuryProfileIdAndStateOrderByEffectiveDateAsc(profile.getId(), "ACTIVE");
        BigDecimal feeDue = calculator
                .calculateOverdueInterest(transaction, Instant.now(), interests, profile.getBaseDays());
        output.setFeeDue(feeDue);
        BigDecimal totalDue = output.getTotalDue().add(feeDue);
        output.setTotalDue(totalDue);

        // Normalized overdueDays
        ZoneId zone = ZoneId.systemDefault();
        LocalDate fromDate = transaction.getPeriodTo().atZone(zone).toLocalDate();
        LocalDate toDate = LocalDate.now();
        long days = ChronoUnit.DAYS.between(fromDate, toDate);
        output.setOverdueDays(days);
        if (days < 0) {
            transaction.setState("OVERDUE");
        }

    }*/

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
                    throw new BusinessException("Please pay installment no " + forecast.getInstallmentNo() + " first");
                }

                break;
            }
        }
    }

}
