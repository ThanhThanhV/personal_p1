package com.xdp.erp.accounting.new_feature.service;

import com.xdp.erp.accounting.new_feature.constant.SequenceCode;
import com.xdp.erp.accounting.new_feature.dto.TreasuryForecastDTO;
import com.xdp.erp.accounting.new_feature.dto.TreasuryTransactionDTO;
import com.xdp.erp.accounting.new_feature.dto.filter.TreasuryForecastFilter;
import com.xdp.erp.accounting.new_feature.dto.request.TreasuryForecastRequest;
import com.xdp.erp.accounting.new_feature.dto.response.TreasuryForecastPeriodResponse;
import com.xdp.erp.accounting.new_feature.dto.response.TreasuryRepaymentScheduleGenerateResponse;
import com.xdp.erp.accounting.new_feature.model.*;
import com.xdp.erp.accounting.new_feature.repo.*;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.erp.accounting.utils.CommonDataUtils;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.erp.accounting.utils.DateTimeUtils;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.md.sdk.dto.erp.AccountRefDTO;

import static com.xdp.erp.accounting.utils.ErrorUtil.errorMessage;

import com.xdp.md.sdk.dto.erp.PeriodDTO;
import com.xdp.md.sdk.dto.erp.TransCoaDTO;
import com.xdp.md.sdk.dto.erp.TransactionTypeDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections.CollectionUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
@Slf4j
public class TreasuryForecastService {

    private final TreasuryProfileRepo treasuryProfileRepo;
    private final TreasuryInterestRepo treasuryInterestRepo;
    private final TreasuryForecastRepo treasuryForecastRepo;
    private final TreasuryTransactionRepo treasuryTransactionRepo;
    private final TreasuryTransactionDetailRepo treasuryTransactionDetailRepo;
    private final SequenceService sequenceService;
    private final ErpMdModuleService erpMdModuleService;
    private final TreasuryCalculator calculator;
    private static final String DEFAULT_TRANSACTION_TYPE = "Giao dịch vay";
    private final TreasuryTransactionService treasuryTransactionService;

    public Page<Map<String, Object>> search(TreasuryForecastFilter filter, Pageable pageable) {
        filter.normalize();
        return treasuryForecastRepo.search(filter, pageable);
    }

    @Transactional
    public List<TreasuryTransactionDTO> createTreasuryTransactions(Long cid, String uid, List<Long> forecastIds) {
        if (CollectionUtils.isEmpty(forecastIds)) {
            throw new BusinessException(Constants.ValidationCode.treasury_forecast_empty);
        }

        List<TreasuryTransactionDTO> result = new ArrayList<>();
        for (Long forecastId : forecastIds) {

            TreasuryForecast forecast = treasuryForecastRepo.findByIdForUpdate(forecastId)
                            .orElseThrow(() -> new BusinessException(Constants.ValidationCode.forecast_not_found));

            if (Constants.TREASURY_STATE.paid.v().equals(forecast.getState())) {
                throw new BusinessException(errorMessage("forecast-already-paid", forecastId));
            }

            List<TreasuryTransaction> exists = treasuryTransactionRepo.findByForecastId(forecastId);
            if (!exists.isEmpty()) {
                throw new BusinessException(errorMessage("transaction-already-exists-for-forecast", forecastId));
            }

            TreasuryProfile profile = treasuryProfileRepo
                    .findByIdAndStatus(forecast.getTreasuryProfileId(), Constants.STATUS_ACTIVE)
                    .orElseThrow(() -> new BusinessException(Constants.ValidationCode.treasury_profile_not_found));

            if (!profile.getTreasuryProfileState().equals(Constants.WORKFLOW_STATUS.approved.v())) {
                throw new BusinessException(Constants.ValidationCode.treasury_profile_not_approved);
            }

            List<TreasuryTransactionDTO> transactions = createFromForecastAndProfile(cid, uid, forecast, profile);

            result.addAll(transactions);
        }

        return result;
    }

    @Transactional
    public TreasuryRepaymentScheduleGenerateResponse generate(Long cid, String uid, Long treasuryProfileId) {
        // Validate old forecast
        List<TreasuryForecast> oldForecast = treasuryForecastRepo
                .findByTreasuryProfileIdOrderByPaymentDateAsc(treasuryProfileId);
        if (!CollectionUtils.isEmpty(oldForecast)) {
            throw new BusinessException(Constants.ValidationCode.treasury_profile_forecast_already_exists);
        }

        // Lấy hồ sơ vay
        TreasuryProfile profile = treasuryProfileRepo.findByIdAndStatus(treasuryProfileId, Constants.STATUS_ACTIVE)
                .orElseThrow(() -> new BusinessException(Constants.ValidationCode.treasury_profile_not_found));

        // Lấy cấu hình lãi suất
        List<TreasuryInterest> interests = treasuryInterestRepo
                .findByTreasuryProfileIdAndStateOrderByEffectiveDateAsc(treasuryProfileId, "ACTIVE");

        if (CollectionUtils.isEmpty(interests)) {
            throw new BusinessException(Constants.ValidationCode.interest_config_not_found);
        }

        // Generate ngày trả gốc
        List<Instant> principalDates = generatePrincipalDates(profile);

        // Generate ngày trả lãi
        List<Instant> interestDates = generateInterestDates(profile);

        // Merge toàn bộ payment date để build timeline repayment
        SortedSet<Instant> paymentDates = new TreeSet<>();
        paymentDates.addAll(principalDates);
        paymentDates.addAll(interestDates);

        List<TreasuryForecast> forecasts = new ArrayList<>();

        // Dư nợ gốc còn lại
        BigDecimal totalRemainingPrincipal = profile.getAmount();
        BigDecimal remainingPrincipal = totalRemainingPrincipal;
        BigDecimal totalInterest = BigDecimal.ZERO;
        BigDecimal totalPayment = BigDecimal.ZERO;

        // Row period để build timeline forecast
        Instant rowPeriodFrom = profile.getDisbursementDate();

        // Interest accrual period KHÁC với rowPeriodFrom Chỉ reset khi thực sự thu lãi
        Instant interestAccrualFrom = profile.getDisbursementDate();

        int installmentNo = 1;

        for (Instant paymentDate : paymentDates) {

            // Period của row hiện tại
            Instant rowPeriodTo = paymentDate;
            // Có phải kỳ trả gốc không
            boolean isPrincipalPayment = calculator.containsDate(principalDates, paymentDate);
            // Có phải kỳ trả lãi không
            boolean isInterestPayment = calculator.containsDate(interestDates, paymentDate);

            // Trả gốc
            BigDecimal principalDue = isPrincipalPayment
                            ? calculator.calculatePrincipalDue(
                            profile,
                            paymentDate,
                            principalDates,
                            totalRemainingPrincipal)
                            : BigDecimal.ZERO;

            // Trả lãi
            BigDecimal interestDue = BigDecimal.ZERO;

            // Interest rate
            TreasuryInterest appliedInterest = calculator.resolveInterestConfig(interests, paymentDate);
            int interestDays = 0;
            String interestCalculationDetail = null;

            if (isInterestPayment) {
                Instant accrualFrom = interestAccrualFrom;
                Instant accrualTo = paymentDate;
                // Số ngày tính lãi cộng dồn
                interestDays = (int) ChronoUnit.DAYS.between(interestAccrualFrom, paymentDate);

                // Tính lãi
                interestDue = calculator.calculateInterestDue(
                                profile,
                                interestAccrualFrom,
                                paymentDate,
                                interests,
                                principalDates,
                                profile.getBaseDays()
                        );

                interestCalculationDetail =
                        calculator.buildInterestCalculationDetail(
                                accrualFrom,
                                accrualTo,
                                interests);
                // Reset accrual period vì đã thu lãi
                interestAccrualFrom = paymentDate;
            }


            BigDecimal totalDue = principalDue.add(interestDue);

            // Build forecast row
            TreasuryForecast forecast =
                    TreasuryForecast.builder()
                            .treasuryProfileId(profile.getId())
                            .installmentNo(installmentNo++)
                            .periodFrom(rowPeriodFrom)
                            .periodTo(rowPeriodTo)
                            .effectiveDate(rowPeriodFrom)
                            .paymentDate(paymentDate)
                            .interestCalculationDetail(interestCalculationDetail)
                            .openingPrincipalBalance(remainingPrincipal)
                            .interestDays(interestDays)
                            .principalDue(principalDue)
                            .interestDue(interestDue)
                            .totalDue(totalDue)
                            .paidAmount(BigDecimal.ZERO)
                            .feeDue(BigDecimal.ZERO)
                            .remainingAmount(totalDue)
                            .state(Constants.TREASURY_STATE.pending.v())
                            .companyId(cid)
                            .createBy(uid)
                            .createDate(Instant.now())
                            .build();

            forecasts.add(forecast);

            // Sau khi trả gốc mới giảm dư nợ
            remainingPrincipal = remainingPrincipal.subtract(principalDue);
            totalInterest = totalInterest.add(interestDue);
            totalPayment = totalPayment.add(totalDue);
            rowPeriodFrom = rowPeriodTo;
        }

        forecasts = treasuryForecastRepo.saveAll(forecasts);
        updateProfile(profile, totalInterest);

        return TreasuryRepaymentScheduleGenerateResponse
                .builder()
                .treasuryProfileId(profile.getId())
                .generatedSchedules(forecasts.size())
                .totalPrincipal(profile.getAmount())
                .totalInterest(totalInterest)
                .totalPayment(totalPayment)
                .regenerated(false)
                .build();
    }

    @Transactional
    public TreasuryRepaymentScheduleGenerateResponse reGenerate(Long cid, String uid, Long treasuryProfileId) {

        TreasuryProfile profile = treasuryProfileRepo.findByIdAndStatus(treasuryProfileId, Constants.ENTITY_ACTIVE)
                .orElseThrow(() -> new BusinessException(Constants.ValidationCode.treasury_profile_not_found));

        List<TreasuryInterest> interests = treasuryInterestRepo
                        .findByTreasuryProfileIdAndStateOrderByEffectiveDateAsc(treasuryProfileId, "ACTIVE");

        if (CollectionUtils.isEmpty(interests)) {
            throw new BusinessException(Constants.ValidationCode.interest_config_not_found);
        }

        List<TreasuryForecast> existingForecasts = treasuryForecastRepo
                        .findByTreasuryProfileIdOrderByPaymentDateAsc(treasuryProfileId);

        if (CollectionUtils.isEmpty(existingForecasts)) {
            throw new BusinessException(Constants.ValidationCode.forecast_not_found);
        }

        List<TreasuryForecast> paidForecasts = existingForecasts.stream()
                .filter(f -> Constants.TREASURY_STATE.paid.v().equals(f.getState())
                        || Constants.TREASURY_STATE.partial.v().equals(f.getState()))
                .toList();

        List<TreasuryForecast> pendingForecasts = existingForecasts.stream()
                .filter(f -> Constants.TREASURY_STATE.pending.v().equals(f.getState()))
                .toList();

        // Không còn forecast pending => không regenerate
        if (CollectionUtils.isEmpty(pendingForecasts)) {
            return TreasuryRepaymentScheduleGenerateResponse
                    .builder()
                    .treasuryProfileId(profile.getId())
                    .generatedSchedules(0)
                    .totalPrincipal(profile.getAmount())
                    .totalInterest(BigDecimal.ZERO)
                    .totalPayment(BigDecimal.ZERO)
                    .regenerated(true)
                    .build();
        }

        List<Long> pendingForecastIds = pendingForecasts.stream().map(TreasuryForecast::getId).toList();

        List<TreasuryTransaction> transactions = treasuryTransactionRepo.findByCompanyIdAndForecastIdIn(
                        cid,
                        pendingForecastIds
                );

        Map<Long, List<TreasuryTransaction>> transactionMap = transactions.stream()
                        .filter(t -> t.getForecastId() != null)
                        .collect(Collectors.groupingBy(TreasuryTransaction::getForecastId));

        List<TreasuryForecast> protectedForecasts = pendingForecasts.stream()
                .filter(forecast -> transactionMap.getOrDefault(forecast.getId(), Collections.emptyList())
                        .stream()
                        .anyMatch(t -> Objects.equals(t.getTreasuryTransactionState(),
                                        Constants.WORKFLOW_STATUS.approved.v()))
                ).toList();

        Set<Long> protectedForecastIds = protectedForecasts.stream()
                .map(TreasuryForecast::getId)
                .collect(Collectors.toSet());

        List<TreasuryForecast> forecastsToRegenerate = pendingForecasts.stream()
                .filter(forecast -> !protectedForecastIds.contains(forecast.getId()))
                .toList();

        // Xóa transaction DRAFT, PENDING của forecast sẽ regenerate
        List<TreasuryTransaction> transactionsToDelete = forecastsToRegenerate.stream()
                .flatMap(forecast -> transactionMap
                        .getOrDefault(
                                forecast.getId(),
                                Collections.emptyList()
                        )
                        .stream())
                .toList();

        if (!transactionsToDelete.isEmpty()) {
            treasuryTransactionRepo.deleteAll(transactionsToDelete);
        }

        // Xóa forecast chưa có transaction APPROVED
        deletePendingForecast(forecastsToRegenerate);
        ////

        // Generate repayment dates
        List<Instant> principalDates = generatePrincipalDates(profile);
        List<Instant> interestDates = generateInterestDates(profile);

        // Merge repayment timeline
        SortedSet<Instant> paymentDates = new TreeSet<>();
        paymentDates.addAll(principalDates);
        paymentDates.addAll(interestDates);


        TreasuryForecast lastProtectedForecast =
                Stream.concat(
                                paidForecasts.stream(),
                                protectedForecasts.stream()
                        )
                        .max(Comparator.comparing(TreasuryForecast::getPaymentDate))
                        .orElse(null);

        // Timeline accrual bắt đầu từ periodFrom
        Instant regeneratePeriodFrom =
                lastProtectedForecast != null
                        ? lastProtectedForecast.getPeriodTo()
                        : pendingForecasts.getFirst().getPeriodFrom();

        // Payment timeline bắt đầu từ paymentDate
        Instant regeneratePaymentFrom =
                lastProtectedForecast != null
                        ? lastProtectedForecast.getPaymentDate()
                        : pendingForecasts.getFirst().getPaymentDate();

        // Chỉ generate future payment dates
        List<Instant> futurePaymentDates = paymentDates.stream()
                .filter(d -> lastProtectedForecast == null
                        ? !d.isBefore(regeneratePaymentFrom)
                        : d.isAfter(regeneratePaymentFrom))
                .toList();

        int installmentNo = lastProtectedForecast == null
                ? pendingForecasts.getFirst().getInstallmentNo()
                : lastProtectedForecast.getInstallmentNo() + 1;

        // Tính remainingPrincipal từ toàn bộ principalDue đã PAID/PARTIAL
        BigDecimal deductedPrincipal = paidForecasts.stream()
                .map(TreasuryForecast::getPrincipalDue)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);


        BigDecimal remainingPrincipal = Optional.ofNullable(profile.getAmount())
                .orElse(BigDecimal.ZERO)
                .subtract(deductedPrincipal)
                .max(BigDecimal.ZERO);

        // re calculate principal
        List<Instant> remainingPrincipalDates = futurePaymentDates.stream()
                .filter(date -> calculator.containsDate(principalDates, date))
                .toList();

        BigDecimal principalPerInstallment = remainingPrincipalDates.isEmpty()
                ? BigDecimal.ZERO
                : remainingPrincipal.divide(
                BigDecimal.valueOf(remainingPrincipalDates.size()),
                2,
                RoundingMode.HALF_UP
        );

        BigDecimal totalInterest = BigDecimal.ZERO;

        BigDecimal totalPayment = BigDecimal.ZERO;

        // Timeline row period
        Instant rowPeriodFrom = regeneratePeriodFrom;

        // Interest accrual timeline: reset từ regenerate point
        Instant interestAccrualFrom = regeneratePeriodFrom;

        List<TreasuryForecast> forecasts = new ArrayList<>();

        // Generate future repayment forecasts
        for (Instant paymentDate : futurePaymentDates) {

            Instant rowPeriodTo = paymentDate;

            boolean isPrincipalPayment = calculator.containsDate(principalDates, paymentDate);
            boolean isInterestPayment = calculator.containsDate(interestDates, paymentDate);

            // Principal due
            BigDecimal principalDue = BigDecimal.ZERO;

            if (isPrincipalPayment) {
                if (paymentDate.equals(remainingPrincipalDates.getLast())) {
                    principalDue = remainingPrincipal;
                } else {
                    principalDue = principalPerInstallment;
                }
            }

            // Applied interest config
            TreasuryInterest appliedInterest = calculator.resolveInterestConfig(interests, paymentDate);

            // Interest due
            BigDecimal interestDue = BigDecimal.ZERO;
            int interestDays = 0;
            String interestCalculationDetail = null;

            if (isInterestPayment) {

                Instant accrualFrom = interestAccrualFrom;
                Instant accrualTo = paymentDate;

                interestDays = (int) ChronoUnit.DAYS.between(
                        accrualFrom,
                        accrualTo);

                interestDue = calculator.calculateInterestDue(
                        profile,
                        accrualFrom,
                        accrualTo,
                        interests,
                        principalDates,
                        profile.getBaseDays());

                interestCalculationDetail =
                        calculator.buildInterestCalculationDetail(
                                accrualFrom,
                                accrualTo,
                                interests);

                // Reset accrual timeline
                interestAccrualFrom = paymentDate;
            }

            BigDecimal totalDue = principalDue.add(interestDue);

            // Build forecast row
            TreasuryForecast forecast =
                    TreasuryForecast.builder()
                            .treasuryProfileId(profile.getId())
                            .installmentNo(installmentNo++)
                            .periodFrom(rowPeriodFrom)
                            .periodTo(rowPeriodTo)
                            .effectiveDate(rowPeriodFrom)
                            .paymentDate(paymentDate)
                            .openingPrincipalBalance(remainingPrincipal)
                            .interestCalculationDetail(interestCalculationDetail)
                            .interestDays(interestDays)
                            .principalDue(principalDue)
                            .interestDue(interestDue)
                            .totalDue(totalDue)
                            .paidAmount(BigDecimal.ZERO)
                            .feeDue(BigDecimal.ZERO)
                            .remainingAmount(totalDue)
                            .state(Constants.TREASURY_STATE.pending.v())
                            .companyId(cid)
                            .createBy(uid)
                            .createDate(Instant.now())
                            .build();

            forecasts.add(forecast);

            // Reduce remaining principal sau khi trả gốc
            remainingPrincipal = remainingPrincipal.subtract(principalDue);
            totalInterest = totalInterest.add(interestDue);
            totalPayment = totalPayment.add(totalDue);
            rowPeriodFrom = rowPeriodTo;
        }

        treasuryForecastRepo.saveAll(forecasts);

        BigDecimal totalPaid = paidForecasts.stream()
                .map(TreasuryForecast::getInterestDue)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalInterestDueAfter = totalPaid.add(totalInterest);

        updateProfile(profile, totalInterestDueAfter);
        //createTransactionAfterGenerate(cid, uid, forecasts, profile);

        return TreasuryRepaymentScheduleGenerateResponse
                .builder()
                .treasuryProfileId(profile.getId())
                .generatedSchedules(forecasts.size())
                .totalPrincipal(profile.getAmount())
                .totalInterest(totalInterest)
                .totalPayment(totalPayment)
                .regenerated(true)
                .build();
    }

    public List<TreasuryForecastDTO> getByProfileIds(Long cid, String uid,
                                                     TreasuryForecastRequest request) {
        List<TreasuryForecastDTO> result = new ArrayList<>();

        // normalized states
        if (request.getStates() == null || request.getStates().isEmpty()) {
            request.setStates(List.of(Constants.TREASURY_STATE.pending.v(),
                    Constants.TREASURY_STATE.paid.v(),
                    Constants.TREASURY_STATE.overdue.v(),
                    Constants.TREASURY_STATE.partial.v()));
        }
        List<TreasuryForecast> forecasts = treasuryForecastRepo
                .findByStatusAndCompanyIdAndTreasuryProfileIdInAndStateInOrderByPeriodFromAsc(
                        Constants.ENTITY_ACTIVE,
                        cid,
                        request.getProfileIds(),
                        request.getStates()
                );

        if (forecasts.isEmpty()){
            return result;
        }

        return TreasuryForecast.toListDTO(forecasts);

    }


    public List<TreasuryForecastPeriodResponse> getPeriodByProfileIds(Long cid, String uid,
                                                                      TreasuryForecastRequest request) {
        // normalized states
        if (request.getStates() == null || request.getStates().isEmpty()) {
            request.setStates(List.of(Constants.TREASURY_STATE.pending.v(),
                    Constants.TREASURY_STATE.paid.v(),
                    Constants.TREASURY_STATE.overdue.v(),
                    Constants.TREASURY_STATE.cancelled.v(),
                    Constants.TREASURY_STATE.partial.v()));
        }
        List<TreasuryForecast> forecasts = treasuryForecastRepo
                .findByStatusAndCompanyIdAndTreasuryProfileIdInAndStateInOrderByPeriodFromAsc(
                        Constants.ENTITY_ACTIVE,
                        cid,
                        request.getProfileIds(),
                        request.getStates()
                );
        if (forecasts.isEmpty()) {
            return Collections.emptyList();
        }

        Map<Long, AtomicInteger> periodCounter = new HashMap<>();

        forecasts.sort(
                Comparator.comparing(TreasuryForecast::getTreasuryProfileId)
                        .thenComparing(TreasuryForecast::getPeriodFrom)
        );

        return forecasts.stream()
                .map(item -> {
                    int periodNo = periodCounter
                            .computeIfAbsent(
                                    item.getTreasuryProfileId(),
                                    k -> new AtomicInteger(0))
                            .incrementAndGet();

                    return TreasuryForecastPeriodResponse.builder()
                            .refForecastId(item.getId())
                            .periodFrom(item.getPeriodFrom())
                            .periodTo(item.getPeriodTo())
                            .periodName(String.format(
                                    "Kỳ %d (%s - %s)",
                                    periodNo,
                                    DateTimeUtils.formatDate(item.getPeriodFrom(), "dd/MM/yyyy"),
                                    DateTimeUtils.formatDate(item.getPeriodTo(), "dd/MM/yyyy")
                            )).build();
                }).toList();
    }

    private void updateProfile(TreasuryProfile profile, BigDecimal totalInterest) {
        profile.setTotalInterestLcy(totalInterest.multiply(profile.getExchangeRate()));
        profile.setTotalInterestFcy(totalInterest);
        treasuryProfileRepo.save(profile);
    }

    private void deletePendingForecast(List<TreasuryForecast> forecasts) {
        if (forecasts == null || forecasts.isEmpty()) {
            return;
        }

        List<Long> forecastIds = forecasts.stream()
                .map(TreasuryForecast::getId)
                .toList();

        // Delete transaction pending
        treasuryTransactionRepo.deleteByForecastIdIn(forecastIds);
        treasuryForecastRepo.deleteAll(forecasts);
    }

    private Instant addCycle(Instant instant, Long cycle) {

        ZoneId zoneId = ZoneId.systemDefault();
        LocalDateTime dateTime = LocalDateTime.ofInstant(instant, zoneId);

        dateTime = switch (cycle.intValue()) {
            // Monthly
            case 1 -> dateTime.plusMonths(1);
            // Quarterly
            case 3 -> dateTime.plusMonths(3);
            // Semi annual
            case 6 -> dateTime.plusMonths(6);
            // Yearly
            case 12 -> dateTime.plusYears(1);
            default -> throw new BusinessException(Constants.ValidationCode.unsupported_repayment_cycle);
        };

        return dateTime.atZone(zoneId).toInstant();
    }

    private List<Instant> generatePrincipalDates(TreasuryProfile profile) {

        List<Instant> dates = new ArrayList<>();

        Instant current = normalizeDate(profile.getFirstPrincipalPaymentDate());

        Instant maturityDate = normalizeDate(calculateMaturityDate(
                profile.getDisbursementDate(),
                profile.getTerm(),
                profile.getTermUnit()
        ));

        while (!current.isAfter(maturityDate)) {
            dates.add(current);

            current = normalizeDate(addCycle(current, profile.getPrincipalRepaymentCycle()));
        }

        return dates;
    }

    private List<Instant> generateInterestDates(TreasuryProfile profile) {

        List<Instant> dates = new ArrayList<>();

        Instant current = normalizeDate(profile.getFirstInterestPaymentDate());

        Instant maturityDate = normalizeDate(calculateMaturityDate(
                profile.getDisbursementDate(),
                profile.getTerm(),
                profile.getTermUnit()
        ));

        while (!current.isAfter(maturityDate)) {
            dates.add(current);

            current = normalizeDate(addCycle(current, profile.getInterestRepaymentCycle()));
        }

        return dates;
    }

    private Instant normalizeDate(Instant instant) {
        return instant.atZone(ZoneId.systemDefault())
                .toLocalDate()
                .atStartOfDay(ZoneId.systemDefault())
                .toInstant();
    }

    private int calculateInstallments(Integer term, String termUnit, Long repaymentCycle) {
        if (term == null || repaymentCycle == null) {
            throw new BusinessException(Constants.ValidationCode.term_or_repayment_cycle_is_null);
        }

        int totalMonths = switch (termUnit) {
            case "DAY" -> term / 30;
            case "MONTH" -> term;
            case "YEAR" -> term * 12;
            default -> throw new BusinessException(Constants.ValidationCode.unsupported_term_unit);
        };

        if (repaymentCycle <= 0) {
            throw new BusinessException(Constants.ValidationCode.invalid_repayment_cycle);
        }

        int installments = totalMonths / repaymentCycle.intValue();

        if (installments <= 0) {
            throw new BusinessException(Constants.ValidationCode.installments_must_be_greater_than_zero);
        }

        return installments;
    }

    private Instant calculateMaturityDate(Instant disbursementDate, Integer term, String termUnit) {
        ZoneId zoneId = ZoneId.systemDefault();
        LocalDate localDate = disbursementDate.atZone(zoneId).toLocalDate();
        LocalDate maturityDate = switch (termUnit) {
            case "DAY" -> localDate.plusDays(term);
            case "MONTH" -> localDate.plusMonths(term);
            case "YEAR" -> localDate.plusYears(term);
            default -> throw new BusinessException(Constants.ValidationCode.unsupported_term_unit);
        };

        return maturityDate.atStartOfDay(zoneId).toInstant();
    }

    private List<TreasuryTransactionDTO> createFromForecastAndProfile(
            Long cid,
            String uid,
            TreasuryForecast forecast,
            TreasuryProfile profile
    ) {
        if (profile.getTreasuryType() == null) {
            throw new BusinessException(Constants.ValidationCode.invalid_treasury_type_of_profile);
        }

        List<TreasuryTransactionDTO> result = new ArrayList<>();

        // Create transaction header
        TreasuryTransaction principal = createTransactionByType(cid, uid, forecast, profile, Constants.TREASURY_TRANSACTION_TYPE.principal.v());
        TreasuryTransaction interest = createTransactionByType(cid, uid, forecast, profile, Constants.TREASURY_TRANSACTION_TYPE.interest.v());

        boolean hasPrincipal = principal.getTotalDue() != null && principal.getTotalDue().compareTo(BigDecimal.ZERO) > 0;
        boolean hasInterest = interest.getTotalDue() != null && interest.getTotalDue().compareTo(BigDecimal.ZERO) > 0;

        // Save transaction header
        if (hasPrincipal) {
            principal = treasuryTransactionRepo.save(principal);
        }

        if (hasInterest) {
            interest = treasuryTransactionRepo.save(interest);
        }

        // Create transaction detail
        if (hasPrincipal) {
            List<TreasuryTransactionDetail> principalDetails = createTreasuryDetail(principal);
            principalDetails = treasuryTransactionDetailRepo.saveAll(principalDetails);
            TreasuryTransactionDTO principalDTO = TreasuryTransaction.toDTO(principal);
            principalDTO.setTreasuryTransactionDetailDTOS(TreasuryTransactionDetail.toListDTO(principalDetails));
            result.add(principalDTO);
        }

        if (hasInterest) {
            List<TreasuryTransactionDetail> interestDetails = createTreasuryDetail(interest);
            interestDetails = treasuryTransactionDetailRepo.saveAll(interestDetails);
            TreasuryTransactionDTO interestDTO = TreasuryTransaction.toDTO(interest);
            interestDTO.setTreasuryTransactionDetailDTOS(TreasuryTransactionDetail.toListDTO(interestDetails));
            result.add(interestDTO);
        }

        return result;
    }

    private List<TreasuryTransactionDetail> createTreasuryDetail(TreasuryTransaction header){

        TreasuryProfile profile = treasuryProfileRepo.findByIdAndStatus(header.getTreasuryProfileId(), Constants.STATUS_ACTIVE)
                .orElseThrow(() -> new BusinessException(Constants.ValidationCode.profile_not_found));

        List<TransCoaDTO> transCoaDTOS = erpMdModuleService
                .getTransCoaById(profile.getCompanyId(), profile.getCreateBy(), header.getTransactionTypeId());

        if (transCoaDTOS == null || transCoaDTOS.isEmpty()) {
            throw new BusinessException(Constants.ValidationCode.transaction_coa_not_found);
        }

        List<AccountRefDTO> items = transCoaDTOS.getFirst().getItems();

        if (items == null || items.isEmpty()) {
            throw new BusinessException(Constants.ValidationCode.account_references_not_found);
        }

        Long defaultCreditAccountId = items.stream()
                .filter(item -> Objects.equals(item.getAccountRefType(), 2))
                .map(AccountRefDTO::getRefAccountId)
                .filter(Objects::nonNull)
                .findFirst()
                .orElse(null);

        Long defaultDebitAccountId = items.stream()
                .filter(item -> Objects.equals(item.getAccountRefType(), 1))
                .map(AccountRefDTO::getRefAccountId)
                .filter(Objects::nonNull)
                .findFirst()
                .orElse(null);


        List<TreasuryTransactionDetail> saved = new ArrayList<>();
        // No
        TreasuryTransactionDetail credit = new TreasuryTransactionDetail();
        credit.setTreasuryTransactionId(header.getId());
        credit.setIsTax(header.getTaxId() != null);
        credit.setTaxId(header.getTaxId());
        credit.setRecordType(1);
        credit.setLocalAmount(header.getTotalDue());
        credit.setTransactionAmount(header.getTotalDue());
        credit.setBaseAmount(header.getTotalDue());
        credit.setAccountId(defaultDebitAccountId);
        credit.setDescription(header.getDescription());
        saved.add(credit);
        // Co
        TreasuryTransactionDetail debit = new TreasuryTransactionDetail();
        debit.setTreasuryTransactionId(header.getId());
        debit.setIsTax(header.getTaxId() != null);
        debit.setTaxId(header.getTaxId());
        debit.setRecordType(2);
        debit.setLocalAmount(header.getTotalDue().negate());
        debit.setTransactionAmount(header.getTotalDue().negate());
        debit.setBaseAmount(header.getTotalDue().negate());
        debit.setAccountId(defaultCreditAccountId);
        debit.setDescription(header.getDescription());
        saved.add(debit);

        return saved;
    }

    private TreasuryTransaction createTransactionByType(Long cid,
                                                        String uid,
                                                        TreasuryForecast forecast,
                                                        TreasuryProfile profile, String type){

        TreasuryTransaction transaction = TreasuryTransaction.builder()
                .forecastId(forecast.getId())
                .treasuryProfileId(profile.getId())
                .description(forecast.getDescription())
                .productTypeId(profile.getProductTypeId())
                .cashFlowTypeId(profile.getCashFlowTypeId())
                .currencyId(profile.getCurrencyId())

                .exchangeRateType(profile.getExchangeRateType())
                .exchangeRate(profile.getExchangeRate())
                .exchangeRateId(profile.getExchangeRateId())
                .exchangeRateTypeId(profile.getExchangeRateTypeId())

                .treasuryType(profile.getTreasuryType())
                .periodFrom(forecast.getPeriodFrom())
                .periodTo(forecast.getPeriodTo())
                .paymentMethod(profile.getPaymentMethod())
                .profileAmount(profile.getAmount())
                .sobId(profile.getSobId())
                .postingType(profile.getPostingType())
                .postingDate(Instant.now())
                .docDate(Instant.now())

                .treasuryTransactionState(Constants.WORKFLOW_STATUS.draft.v())
                .paidAmount(BigDecimal.ZERO)
                .type(type)
                .rootType("TREASURY_TRANSACTION")
                .createBy(uid)
                .companyId(profile.getCompanyId())
                .updateBy(uid)
                .build();

        Map<Long, TransactionTypeDTO> transactionTypeDTOByMap = CommonDataUtils.getTransactionTypeDTOByMap(cid, uid);
        TransactionTypeDTO loanType = transactionTypeDTOByMap.values().stream()
                .filter(typeDTO ->
                        DEFAULT_TRANSACTION_TYPE.equals(typeDTO.getName())
                                || DEFAULT_TRANSACTION_TYPE.equals(typeDTO.getTransactionTypeName())
                )
                .findFirst()
                .orElseThrow(() -> new BusinessException(errorMessage("transaction-type-default-not-found", DEFAULT_TRANSACTION_TYPE)));
        transaction.setTransactionTypeId(loanType.getId());

        PeriodDTO period = erpMdModuleService.getPeriodByDate(cid, uid, transaction.getPostingDate());
        if(period == null){ throw new BusinessException(Constants.ValidationCode.period_default_not_found);}
        transaction.setPeriodId(period.getId());
        transaction.setFiscalYearId(period.getFiscalYearId());
        transaction.setCode(sequenceService.nextTreasuryProfileCode(profile.getCompanyId(), SequenceCode.TREASURY_TRANSACTION));
        transaction.setDocumentNumber(treasuryTransactionService.generateCode(cid, uid, transaction.getPostingDate()));
        transaction.setPostingType(Constants.TRANSACTION_POSTING_TYPE.common.v());
        if (Constants.TREASURY_TRANSACTION_TYPE.principal.v().equals(type)) {
            transaction.setTotalDue(forecast.getPrincipalDue());
        }else if (Constants.TREASURY_TRANSACTION_TYPE.interest.v().equals(type)) {
            transaction.setTotalDue(forecast.getInterestDue());
        }

        if (profile.getTreasuryType() == 1){ // treasuryType = 1(cho vay) -> gd thu
            transaction.setCustomerId(profile.getBorrowerId());
            transaction.setBankAccount(profile.getBorrowerBankAccount());
            transaction.setBank(profile.getBorrowerBank());
        }else { // treasuryType = 0(vay) -> gd chi
            transaction.setVendorId(profile.getLenderId());
            transaction.setBankAccount(profile.getLenderBankAccount());
            transaction.setBank(profile.getLenderBank());
        }

        ZoneId zone = ZoneId.systemDefault();
        LocalDate today = LocalDate.now(zone);
        LocalDate periodToDate = transaction.getPeriodTo().atZone(zone).toLocalDate();

        if (periodToDate.isBefore(today)) {
            transaction.setState(Constants.TREASURY_STATE.overdue.v());
        }else {
            transaction.setState(Constants.TREASURY_STATE.pending.v());
        }

        return transaction;
    }

}
