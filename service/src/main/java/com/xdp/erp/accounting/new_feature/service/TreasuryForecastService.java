package com.xdp.erp.accounting.new_feature.service;

import com.xdp.erp.accounting.new_feature.dto.InterestParameterDTO;
import com.xdp.erp.accounting.new_feature.dto.TreasuryForecastDTO;
import com.xdp.erp.accounting.new_feature.dto.TreasuryTransactionDTO;
import com.xdp.erp.accounting.new_feature.dto.filter.TreasuryForecastFilter;
import com.xdp.erp.accounting.new_feature.dto.request.TreasuryForecastRequest;
import com.xdp.erp.accounting.new_feature.dto.response.TreasuryForecastPeriodResponse;
import com.xdp.erp.accounting.new_feature.dto.response.TreasuryRepaymentScheduleGenerateResponse;
import com.xdp.erp.accounting.new_feature.model.TreasuryInterest;
import com.xdp.erp.accounting.new_feature.model.TreasuryProfile;
import com.xdp.erp.accounting.new_feature.model.TreasuryForecast;
import com.xdp.erp.accounting.new_feature.model.TreasuryTransaction;
import com.xdp.erp.accounting.new_feature.repo.TreasuryForecastRepo;
import com.xdp.erp.accounting.new_feature.repo.TreasuryInterestRepo;
import com.xdp.erp.accounting.new_feature.repo.TreasuryProfileRepo;
import com.xdp.erp.accounting.new_feature.repo.TreasuryTransactionRepo;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.erp.accounting.utils.DateTimeUtils;
import com.xdp.lib.exceptions.BusinessException;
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

@Service
@RequiredArgsConstructor
@Slf4j
public class TreasuryForecastService {

    private final TreasuryProfileRepo treasuryProfileRepo;
    private final TreasuryInterestRepo treasuryInterestRepo;
    private final TreasuryForecastRepo treasuryForecastRepo;
    private final TreasuryTransactionRepo treasuryTransactionRepo;

    public Page<Map<String, Object>> search(TreasuryForecastFilter filter, Pageable pageable) {
        filter.normalize();
        return treasuryForecastRepo.search(filter, pageable);
    }

    @Transactional
    public List<TreasuryTransactionDTO> createTreasuryTransactions(Long cid, String uid, List<Long> forecastIds) {
        if (CollectionUtils.isEmpty(forecastIds)) {
            throw new BusinessException("Treasury Forecast is empty");
        }

        List<TreasuryTransactionDTO> result = new ArrayList<>();
        for (Long forecastId : forecastIds) {

            TreasuryForecast forecast = treasuryForecastRepo.findByIdForUpdate(forecastId)
                            .orElseThrow(() -> new BusinessException("Treasury forecast not found"));

            if ("PAID".equals(forecast.getState())) {
                throw new BusinessException("Forecast already paid: " + forecastId);
            }

            TreasuryProfile profile = treasuryProfileRepo
                    .findByIdAndStatus(forecast.getTreasuryProfileId(), Constants.STATUS_ACTIVE)
                    .orElseThrow(() -> new BusinessException("Treasury profile not found"));

            TreasuryTransaction transaction = createFromForecastAndProfile(cid, uid, forecast, profile);
            TreasuryTransaction saved = treasuryTransactionRepo.save(transaction);
            //updateTreasuryProfile(uid, transaction, profile);
            result.add(TreasuryTransaction.toDTO(saved));
        }

        return result;
    }

    @Transactional
    public TreasuryRepaymentScheduleGenerateResponse generate(Long cid, String uid, Long treasuryProfileId) {

        // Lấy hồ sơ vay
        TreasuryProfile profile = treasuryProfileRepo.findByIdAndStatus(treasuryProfileId, Constants.STATUS_ACTIVE)
                .orElseThrow(() -> new BusinessException("Treasury profile not found"));

        // Lấy cấu hình lãi suất
        List<TreasuryInterest> interests = treasuryInterestRepo
                .findByTreasuryProfileIdAndStateOrderByEffectiveDateAsc(treasuryProfileId, "ACTIVE");

        if (CollectionUtils.isEmpty(interests)) {
            throw new BusinessException("Interest config not found");
        }

        // Xóa forecast cũ nếu generate lại
        treasuryForecastRepo.deleteByTreasuryProfileId(
                treasuryProfileId
        );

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
        BigDecimal remainingPrincipal = profile.getAmount();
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
            boolean isPrincipalPayment = containsDate(principalDates, paymentDate);
            // Có phải kỳ trả lãi không
            boolean isInterestPayment = containsDate(interestDates, paymentDate);

            // Trả gốc
            BigDecimal principalDue = isPrincipalPayment
                            ? calculatePrincipalDue(
                            profile,
                            paymentDate,
                            principalDates,
                            remainingPrincipal)
                            : BigDecimal.ZERO;

            // Trả lãi
            BigDecimal interestDue = BigDecimal.ZERO;

            // Interest rate
            TreasuryInterest appliedInterest = resolveInterestConfig(interests, paymentDate);

            int interestDays = 0;

            if (isInterestPayment) {
                // Số ngày tính lãi cộng dồn
                interestDays = (int) ChronoUnit.DAYS.between(interestAccrualFrom, paymentDate);

                // Tính lãi
                interestDue = calculateInterestDue(
                                profile,
                                interestAccrualFrom,
                                paymentDate,
                                interests,
                                principalDates,
                                profile.getBaseDays()
                        );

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
                            .interestRate(appliedInterest.getInterestRate())
                            .openingPrincipalBalance(remainingPrincipal)
                            .interestDays(interestDays)
                            .principalDue(principalDue)
                            .interestDue(interestDue)
                            .totalDue(totalDue)
                            .paidAmount(BigDecimal.ZERO)
                            .feeDue(BigDecimal.ZERO)
                            .remainingAmount(totalDue)
                            .state("PENDING")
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

        treasuryForecastRepo.saveAll(forecasts);
        updateProfile(profile, totalInterest);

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

    @Transactional
    public TreasuryRepaymentScheduleGenerateResponse reGenerate(Long cid, String uid, Long treasuryProfileId) {

        TreasuryProfile profile = treasuryProfileRepo.findByIdAndStatus(treasuryProfileId, Constants.ENTITY_ACTIVE)
                .orElseThrow(() -> new BusinessException("Treasury profile not found"));

        List<TreasuryInterest> interests = treasuryInterestRepo
                        .findByTreasuryProfileIdAndStateOrderByEffectiveDateAsc(treasuryProfileId, "ACTIVE");

        if (CollectionUtils.isEmpty(interests)) {
            throw new BusinessException("Interest config not found");
        }

        List<TreasuryForecast> existingForecasts = treasuryForecastRepo
                        .findByTreasuryProfileIdOrderByPaymentDateAsc(treasuryProfileId);

        if (CollectionUtils.isEmpty(existingForecasts)) {
            throw new BusinessException("Forecast not found");
        }

        List<TreasuryForecast> paidForecasts = existingForecasts.stream()
                .filter(f -> "PAID".equals(f.getState()))
                .toList();

        List<TreasuryForecast> pendingForecasts = existingForecasts.stream()
                .filter(f -> "PENDING".equals(f.getState()))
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
                    .regenerated(false)
                    .build();
        }

        // Xóa toàn bộ forecast PENDING
        deletePendingForecast(pendingForecasts);

        // Generate repayment dates
        List<Instant> principalDates = generatePrincipalDates(profile);
        List<Instant> interestDates = generateInterestDates(profile);

        // Merge repayment timeline
        SortedSet<Instant> paymentDates = new TreeSet<>();
        paymentDates.addAll(principalDates);
        paymentDates.addAll(interestDates);

        // Timeline accrual bắt đầu từ periodFrom
        Instant regeneratePeriodFrom = pendingForecasts.getFirst().getPeriodFrom();

        // Payment timeline bắt đầu từ paymentDate
        Instant regeneratePaymentFrom = pendingForecasts.getFirst().getPaymentDate();

        // =====================================================
        // Chỉ generate future payment dates
        // =====================================================
        List<Instant> futurePaymentDates = paymentDates.stream()
                .filter(d -> !d.isBefore(regeneratePaymentFrom))
                .toList();

        // dư nợ còn lại sau toàn bộ PAID forecast
        BigDecimal remainingPrincipal = profile.getAmount();
        for (TreasuryForecast paid : paidForecasts) {
            remainingPrincipal = remainingPrincipal.subtract(paid.getPrincipalDue());
        }

        // InstallmentNo tiếp tục sau forecast PAID cuối cùng
        int installmentNo = paidForecasts.isEmpty()
                ? 1
                : paidForecasts.getLast().getInstallmentNo() + 1;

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

            boolean isPrincipalPayment = containsDate(principalDates, paymentDate);
            boolean isInterestPayment = containsDate(interestDates, paymentDate);

            // Principal due
            BigDecimal principalDue = isPrincipalPayment
                            ? calculatePrincipalDue(
                            profile,
                            paymentDate,
                            principalDates,
                            remainingPrincipal)
                            : BigDecimal.ZERO;

            // Applied interest config
            TreasuryInterest appliedInterest = resolveInterestConfig(interests, paymentDate);

            // Interest due
            BigDecimal interestDue = BigDecimal.ZERO;

            int interestDays = 0;

            if (isInterestPayment) {
                // Accrual days cộng dồn
                interestDays = (int) ChronoUnit.DAYS.between(interestAccrualFrom, paymentDate);

                // Segmented accrual engine
                interestDue = calculateInterestDue(
                                profile,
                                interestAccrualFrom,
                                paymentDate,
                                interests,
                                principalDates,
                                profile.getBaseDays());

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
                            .interestRate(appliedInterest.getInterestRate())
                            .interestDays(interestDays)
                            .principalDue(principalDue)
                            .interestDue(interestDue)
                            .totalDue(totalDue)
                            .paidAmount(BigDecimal.ZERO)
                            .feeDue(BigDecimal.ZERO)
                            .remainingAmount(totalDue)
                            .state("PENDING")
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
        // normalized states
        if (request.getStates() == null || request.getStates().isEmpty()) {
            request.setStates(List.of("PENDING", "PAID"));
        }
        List<TreasuryForecast> forecasts = treasuryForecastRepo
                .findByStatusAndCompanyIdAndTreasuryProfileIdInAndStateIn(
                        Constants.ENTITY_ACTIVE,
                        cid,
                        request.getProfileIds(),
                        request.getStates()
                );

        return forecasts.isEmpty()
                ? Collections.emptyList()
                : TreasuryForecast.toListDTO(forecasts);
    }

    public List<TreasuryForecastPeriodResponse> getPeriodByProfileIds(Long cid, String uid,
                                                                      TreasuryForecastRequest request) {
        // normalized states
        if (request.getStates() == null || request.getStates().isEmpty()) {
            request.setStates(List.of("PENDING", "PAID"));
        }
        List<TreasuryForecast> forecasts = treasuryForecastRepo
                .findByStatusAndCompanyIdAndTreasuryProfileIdInAndStateIn(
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

    private void updateTreasuryProfile(String uid, TreasuryTransaction transaction, TreasuryProfile profile){
        // Tổng tiền gốc đã trả (bản tệ)
        BigDecimal totalPrincipalPaidLcy = profile.getTotalPrincipalPaidLcy().add(transaction.getPrincipalDue());
        // Tổng tiền gốc đã trả (nguyên tệ)
        BigDecimal totalPrincipalPaidFcy = profile.getTotalPrincipalPaidLcy().add(transaction.getPrincipalDue());
        // Số dư nợ gốc còn lại (bản tệ)
        BigDecimal remainingPrincipalLcy = profile.getAmount().subtract(transaction.getPrincipalDue());
        // Số dư nợ gốc còn lại (nguyên tệ)
        BigDecimal remainingPrincipalFcy = profile.getAmount().subtract(transaction.getPrincipalDue());
        // Tổng tiền lãi đã trả (bản tệ)
        BigDecimal totalInterestPaidLcy = profile.getTotalInterestPaidLcy().add(transaction.getInterestDue());
        // Tổng tiền lãi đã trả (nguyên tệ)
        BigDecimal totalInterestPaidFcy = profile.getTotalInterestPaidLcy().add(transaction.getInterestDue());

        profile.setTotalPrincipalPaidLcy(totalPrincipalPaidLcy);
        profile.setTotalPrincipalPaidFcy(totalPrincipalPaidFcy);
        profile.setRemainingPrincipalLcy(remainingPrincipalLcy);
        profile.setRemainingPrincipalFcy(remainingPrincipalFcy);
        profile.setTotalInterestPaidLcy(totalInterestPaidLcy);
        profile.setTotalInterestPaidFcy(totalInterestPaidFcy);
        profile.setUpdateBy(uid);
        profile.setModifiedDate(Instant.now());
        treasuryProfileRepo.save(profile);
    }

    private void updateProfile(TreasuryProfile profile, BigDecimal totalInterest) {
        profile.setTotalInterestLcy(totalInterest);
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
            default -> throw new BusinessException("Unsupported repayment cycle");
        };

        return dateTime.atZone(zoneId).toInstant();
    }

    private BigDecimal calculatePrincipalDue(
            TreasuryProfile profile,
            Instant paymentDate,
            List<Instant> principalDates,
            BigDecimal remainingPrincipal
    ) {

        if (!principalDates.contains(paymentDate)) {
            return BigDecimal.ZERO;
        }

        int totalPrincipalInstallments = principalDates.size();

        BigDecimal principalPerInstallment = profile.getAmount()
                .divide(BigDecimal.valueOf(totalPrincipalInstallments),
                        2,
                        RoundingMode.HALF_UP
                );

        // Last principal payment
        if (paymentDate.equals(principalDates.getLast())) {
            return remainingPrincipal;
        }

        return principalPerInstallment;
    }

    private BigDecimal calculateInterestDue(
            TreasuryProfile profile,
            Instant periodFrom,
            Instant periodTo,
            List<TreasuryInterest> interests,
            List<Instant> principalDates,
            Integer baseDays
    ) {

        ZoneId zoneId = ZoneId.systemDefault();
        BigDecimal totalInterest = BigDecimal.ZERO;

        // những điểm cần phải cắt nhỏ kỳ tính lãi
        SortedSet<Instant> breakPoints = new TreeSet<>();

        breakPoints.add(periodFrom);
        breakPoints.add(periodTo);

        // Split theo ngày trả gốc
        for (Instant principalDate : principalDates) {
            if (principalDate.isAfter(periodFrom) && principalDate.isBefore(periodTo)) {
                breakPoints.add(principalDate);
            }
        }

        // Split theo ngày đổi lãi suất
        for (TreasuryInterest interest : interests) {
            LocalDate fromDate = periodFrom.atZone(zoneId).toLocalDate();
            LocalDate toDate = periodTo.atZone(zoneId).toLocalDate();
            LocalDate effectiveDate = interest.getEffectiveDate().atZone(zoneId).toLocalDate();

            if (effectiveDate.isAfter(fromDate) && effectiveDate.isBefore(toDate)) {
                breakPoints.add(effectiveDate.atStartOfDay(zoneId).toInstant());
            }
        }

        List<Instant> timeline = new ArrayList<>(breakPoints);

        // Dư nợ đầu kỳ accrual
        BigDecimal currentPrincipal = calculateOpeningPrincipal(profile, principalDates, periodFrom);

        // Chạy từng segment accrual
        for (int i = 0; i < timeline.size() - 1; i++) {

            Instant from = timeline.get(i);
            Instant to = timeline.get(i + 1);

            // Skip invalid segment
            if (!to.isAfter(from)) {
                continue;
            }

            // Nếu segment bắt đầu đúng ngày trả gốc thì principal repayment đã có hiệu lực
            BigDecimal segmentPrincipal = currentPrincipal;

            if (containsDate(principalDates, from)) {
                BigDecimal principalDue = calculatePrincipalDue(
                                profile,
                                from,
                                principalDates,
                                currentPrincipal);

                segmentPrincipal = segmentPrincipal.subtract(principalDue);
            }

            // Resolve interest config tại đầu segment
            TreasuryInterest config = resolveInterestConfig(interests, from);

            LocalDate fromDate = from.atZone(zoneId).toLocalDate();
            LocalDate toDate = to.atZone(zoneId).toLocalDate();
            long days = ChronoUnit.DAYS.between(fromDate, toDate);

            InterestParameterDTO parameter = resolveInterestParameter(
                            config,
                            segmentPrincipal,
                            days,
                            baseDays
                    );

            BigDecimal interest = calculateInterest(parameter);

            totalInterest = totalInterest.add(interest);

            // Update current principal cho segment tiếp theo
            currentPrincipal = segmentPrincipal;
        }

        return totalInterest;
    }


    private BigDecimal calculateInterest(InterestParameterDTO parameter) {
         /*FIXED = 1L;
         FLOATING = 2L;
         REDUCING = 3L;
         DAILY_ACCRUAL = 4L;
         OVERDUE = 5L;
         COMPOUND = 6L;*/
        if (parameter.getMethod() == 6L) {
            return calculateCompoundInterest(parameter);
        }

        return calculateLinearInterest(
                parameter.getPrincipal(),
                parameter.getRate(),
                parameter.getDays(),
                parameter.getBaseDays()
        );
    }

    private InterestParameterDTO resolveInterestParameter(
            TreasuryInterest config,
            BigDecimal principal,
            long days,
            Integer baseDays) {

        BigDecimal rate =
                config.getInterestRate()
                        .divide(
                                BigDecimal.valueOf(100),
                                10,
                                RoundingMode.HALF_UP
                        );

        InterestParameterDTO.InterestParameterDTOBuilder builder =
                InterestParameterDTO.builder()
                        .method(config.getInterestCalculationMethod())
                        .principal(principal)
                        .rate(rate)
                        .days(days)
                        .baseDays(baseDays)
                        .referenceRate(config.getReferenceRate())
                        .marginRate(config.getMarginRate())
                        .overdueMultiplier(config.getOverdueMultiplier())
                        .dayCountConvention(config.getDayCountConvention())
                        .principalBasis(config.getPrincipalBasis())
                        .compoundFrequency(config.getCompoundFrequency());

        switch (config.getInterestCalculationMethod().intValue()) {

            case 1:
                break;

            case 2:

                if (config.getReferenceRate() != null
                        && config.getMarginRate() != null) {

                    rate =
                            config.getReferenceRate()
                                    .add(config.getMarginRate())
                                    .divide(
                                            BigDecimal.valueOf(100),
                                            10,
                                            RoundingMode.HALF_UP
                                    );

                    builder.rate(rate);
                }

                break;

            case 3:
                break;

            case 4:
                break;

            case 5:

                BigDecimal multiplier =
                        Optional.ofNullable(
                                        config.getOverdueMultiplier())
                                .orElse(BigDecimal.valueOf(1.5));

                rate = rate.multiply(multiplier);

                builder.rate(rate);

                break;

            case 6:
                break;

            default:
                throw new BusinessException(
                        "Unsupported interest calculation method");
        }

        return builder.build();
    }

    private BigDecimal calculateLinearInterest(
            BigDecimal principal,
            BigDecimal rate,
            long days,
            Integer baseDays) {

        return principal
                .multiply(rate)
                .multiply(BigDecimal.valueOf(days))
                .divide(
                        BigDecimal.valueOf(baseDays),
                        2,
                        RoundingMode.HALF_UP
                );
    }

    private BigDecimal calculateCompoundInterest(
            InterestParameterDTO parameter) {

        Integer frequency = Optional.ofNullable(parameter.getCompoundFrequency()).orElse(1);

        BigDecimal periodicRate = parameter.getRate()
                        .multiply(BigDecimal.valueOf(frequency))
                        .divide(BigDecimal.valueOf(parameter.getBaseDays()), 10, RoundingMode.HALF_UP);

        int periods = (int) Math.ceil((double) parameter.getDays() / frequency);

        return parameter.getPrincipal()
                .multiply(BigDecimal.ONE.add(periodicRate).pow(periods).subtract(BigDecimal.ONE))
                .setScale(2, RoundingMode.HALF_UP);
    }

    private List<Instant> generatePrincipalDates(TreasuryProfile profile) {

        List<Instant> dates = new ArrayList<>();
        Instant current = normalizeDate(profile.getFirstPrincipalPaymentDate());

        int totalInstallments = calculateInstallments(
                        profile.getTerm(),
                        profile.getTermUnit(),
                        profile.getPrincipalRepaymentCycle());

        for (int i = 0; i < totalInstallments; i++) {
            dates.add(current);
            current = normalizeDate(addCycle(current, profile.getPrincipalRepaymentCycle()));
        }

        Instant calculatedMaturityDate = normalizeDate(calculateMaturityDate(
                                profile.getDisbursementDate(),
                                profile.getTerm(),
                                profile.getTermUnit()));

        Instant lastPaymentDate = dates.getLast();

        if (lastPaymentDate.isBefore(calculatedMaturityDate)) {
            dates.add(calculatedMaturityDate);
        }
        return dates;
    }

    private List<Instant> generateInterestDates(TreasuryProfile profile) {

        List<Instant> dates = new ArrayList<>();
        Instant current = normalizeDate(profile.getFirstInterestPaymentDate());

        int totalInstallments = calculateInstallments(
                        profile.getTerm(),
                        profile.getTermUnit(),
                        profile.getInterestRepaymentCycle());

        for (int i = 0; i < totalInstallments; i++) {
            dates.add(current);
            current = normalizeDate(addCycle(current, profile.getInterestRepaymentCycle()));
        }

        Instant calculatedMaturityDate = normalizeDate(calculateMaturityDate(
                                profile.getDisbursementDate(),
                                profile.getTerm(),
                                profile.getTermUnit()));

        Instant lastPaymentDate = dates.getLast();

        if (lastPaymentDate.isBefore(calculatedMaturityDate)) {
            dates.add(calculatedMaturityDate);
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
            throw new BusinessException("Term or repayment cycle is null");
        }

        int totalMonths = switch (termUnit) {
            case "DAY" -> term / 30;
            case "MONTH" -> term;
            case "YEAR" -> term * 12;
            default -> throw new BusinessException("Unsupported term unit");
        };

        if (repaymentCycle <= 0) {
            throw new BusinessException("Invalid repayment cycle");
        }

        int installments = totalMonths / repaymentCycle.intValue();

        if (installments <= 0) {
            throw new BusinessException("Installments must greater than 0");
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
            default -> throw new BusinessException("Unsupported term unit");
        };

        return maturityDate.atStartOfDay(zoneId).toInstant();
    }

    private boolean containsDate(List<Instant> dates, Instant target) {

        ZoneId zoneId = ZoneId.systemDefault();

        LocalDate targetDate =
                target.atZone(zoneId).toLocalDate();

        return dates.stream()
                .map(it -> it.atZone(zoneId).toLocalDate())
                .anyMatch(it -> it.equals(targetDate));
    }

    private TreasuryInterest resolveInterestConfig(List<TreasuryInterest> interests, Instant targetDate) {

        ZoneId zoneId = ZoneId.systemDefault();
        LocalDate target = targetDate.atZone(zoneId).toLocalDate();
        TreasuryInterest result = null;

        for (TreasuryInterest interest : interests) {

            if (!"ACTIVE".equals(interest.getState())) {
                continue;
            }

            LocalDate effectiveDate = interest.getEffectiveDate().atZone(zoneId).toLocalDate();

            if (result == null) {
                result = interest;
            }

            if (!effectiveDate.isAfter(target)) {
                result = interest;
            }
        }

        return result;
    }

    private BigDecimal calculateOpeningPrincipal(
            TreasuryProfile profile,
            List<Instant> principalDates,
            Instant targetDate
    ) {

        BigDecimal remainingPrincipal =
                profile.getAmount();

        for (Instant principalDate : principalDates) {

            // Chỉ giảm những kỳ gốc
            // trước targetDate
            if (principalDate.isBefore(targetDate)) {

                BigDecimal principalDue =
                        calculatePrincipalDue(
                                profile,
                                principalDate,
                                principalDates,
                                remainingPrincipal
                        );

                remainingPrincipal =
                        remainingPrincipal.subtract(
                                principalDue
                        );
            }
        }

        return remainingPrincipal;
    }

    private TreasuryTransaction createFromForecastAndProfile(Long cid, String uid, TreasuryForecast forecast, TreasuryProfile profile) {
        if (profile.getTreasuryType() == null){
            throw new BusinessException("Invalid treasury type of profile");
        }
        TreasuryTransaction transaction = TreasuryTransaction.builder()
                .forecastId(forecast.getId())
                .treasuryProfileId(profile.getId())
                .description(forecast.getDescription())
                .productTypeId(profile.getProductTypeId())
                .currencyId(profile.getCurrencyId())
                .exchangeRateTypeId(profile.getExchangeRateTypeId())
                .exchangeRate(profile.getExchangeRate())
                .treasuryType(profile.getTreasuryType())
                .periodFrom(forecast.getPeriodFrom())
                .periodTo(forecast.getPeriodTo())
                .paymentMethod(profile.getPaymentMethod())
                .profileAmount(profile.getAmount())
                .principalDue(forecast.getPrincipalDue())
                .interestDue(forecast.getInterestDue())
                .totalDue(forecast.getTotalDue())
                .feeDue(forecast.getFeeDue())
                .transactionTypeId(5L) // TODO new transactionType
                .paidAmount(BigDecimal.ZERO) // TODO
                .createBy(uid)
                .companyId(cid)
                .updateBy(uid)
                .state("PENDING")
                .build();

        if (profile.getTreasuryType() == 1){ // treasuryType = 1(cho vay) -> gd thu
                transaction.setCustomerId(profile.getBorrowerId());
                transaction.setBankAccount(profile.getBorrowerBankAccount());
                transaction.setBank(profile.getBorrowerBank());
        }else { // treasuryType = 0(vay) -> gd chi
                transaction.setVendorId(profile.getLenderId());
                transaction.setBankAccount(profile.getLenderBankAccount());
                transaction.setBank(profile.getLenderBank());
        }

        return transaction;
    }

}
