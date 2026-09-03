package com.xdp.erp.accounting.new_feature.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.erp.accounting.new_feature.dto.InterestCalculationDetailDTO;
import com.xdp.erp.accounting.new_feature.dto.InterestParameterDTO;
import com.xdp.erp.accounting.new_feature.model.TreasuryInterest;
import com.xdp.erp.accounting.new_feature.model.TreasuryProfile;
import com.xdp.erp.accounting.new_feature.model.TreasuryTransaction;
import com.xdp.lib.exceptions.BusinessException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class TreasuryCalculator {

    private final ObjectMapper objectMapper;

    public TreasuryInterest resolveInterestConfig(List<TreasuryInterest> interests, Instant targetDate) {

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

    public BigDecimal calculateOverdueInterest(
                                               BigDecimal principalDue,
                                               BigDecimal interestDue,
                                               BigDecimal penaltyDue,
                                               BigDecimal paidAmount,
                                               Instant periodTo,
                                               Instant calculationDate,
                                               List<TreasuryInterest> interests,
                                               Integer baseDays) {

        if (calculationDate == null || periodTo == null) {
            return BigDecimal.ZERO;
        }

        if (!calculationDate.isAfter(periodTo)) {
            return BigDecimal.ZERO;
        }

        BigDecimal overdueBase = nvl(principalDue)
                        .add(nvl(interestDue))
                        .add(nvl(penaltyDue))
                        .subtract(nvl(paidAmount));

        if (overdueBase.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO;
        }

        BigDecimal totalPenalty = BigDecimal.ZERO;

        SortedSet<Instant> breakPoints = new TreeSet<>();

        breakPoints.add(periodTo);
        breakPoints.add(calculationDate);

        for (TreasuryInterest interest : interests) {

            Instant effectiveDate = interest.getEffectiveDate();

            if (effectiveDate.isAfter(periodTo) && effectiveDate.isBefore(calculationDate)) {
                breakPoints.add(effectiveDate);
            }
        }

        List<Instant> timeline = new ArrayList<>(breakPoints);
        ZoneId zone = ZoneId.systemDefault();

        for (int i = 0; i < timeline.size() - 1; i++) {

            Instant from = timeline.get(i);
            Instant to = timeline.get(i + 1);

            TreasuryInterest config = resolveInterestConfig(interests, from);

            if (config == null || config.getOverdueInterestRate() == null) {
                continue;
            }

            BigDecimal overdueRate = config.getOverdueInterestRate()
                    .divide( BigDecimal.valueOf(100), 10, RoundingMode.HALF_UP );

            LocalDate fromDate = from.atZone(zone).toLocalDate();
            LocalDate toDate = to.atZone(zone).toLocalDate();
            long days = ChronoUnit.DAYS.between(fromDate, toDate);

            BigDecimal penalty = overdueBase
                            .multiply(overdueRate)
                            .multiply(BigDecimal.valueOf(days))
                            .divide(BigDecimal.valueOf(baseDays), 2, RoundingMode.HALF_UP);

            totalPenalty = totalPenalty.add(penalty);
        }

        return totalPenalty;
    }

    private BigDecimal nvl(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    public InterestParameterDTO resolveInterestParameter(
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

            case 1, 6, 4, 3:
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

            case 5:

                BigDecimal multiplier =
                        Optional.ofNullable(
                                        config.getOverdueMultiplier())
                                .orElse(BigDecimal.valueOf(1.5));

                rate = rate.multiply(multiplier);

                builder.rate(rate);

                break;

            default:
                throw new BusinessException(
                        "unsupported-interest-calculation-method");
        }

        return builder.build();
    }

    public BigDecimal calculateOpeningPrincipal(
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

    public BigDecimal calculatePrincipalDue(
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
       /* if (paymentDate.equals(principalDates.getLast())) {
            return remainingPrincipal;
        }*/

        return principalPerInstallment;
    }

    public BigDecimal calculateInterestDue(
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

    private BigDecimal calculateCompoundInterest(
            InterestParameterDTO parameter) {

        int frequency = Optional.ofNullable(parameter.getCompoundFrequency()).orElse(1);

        BigDecimal periodicRate = parameter.getRate()
                .multiply(BigDecimal.valueOf(frequency))
                .divide(BigDecimal.valueOf(parameter.getBaseDays()), 10, RoundingMode.HALF_UP);

        int periods = (int) Math.ceil((double) parameter.getDays() / frequency);

        return parameter.getPrincipal()
                .multiply(BigDecimal.ONE.add(periodicRate).pow(periods).subtract(BigDecimal.ONE))
                .setScale(2, RoundingMode.HALF_UP);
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

    public boolean containsDate(List<Instant> dates, Instant target) {

        ZoneId zoneId = ZoneId.systemDefault();

        LocalDate targetDate =
                target.atZone(zoneId).toLocalDate();

        return dates.stream()
                .map(it -> it.atZone(zoneId).toLocalDate())
                .anyMatch(it -> it.equals(targetDate));
    }

    public String buildInterestCalculationDetail(Instant from, Instant to, List<TreasuryInterest> interests) {
        try {
            SortedSet<Instant> breakPoints = new TreeSet<>();
            breakPoints.add(from);
            breakPoints.add(to);

            for (TreasuryInterest interest : interests) {
                Instant effectiveDate = interest.getEffectiveDate();
                if (effectiveDate.isAfter(from) && effectiveDate.isBefore(to)) {
                    breakPoints.add(effectiveDate);
                }
            }

            List<Instant> timeline = new ArrayList<>(breakPoints);

            List<InterestCalculationDetailDTO> details = new ArrayList<>();

            for (int i = 0; i < timeline.size() - 1; i++) {

                Instant segmentFrom = timeline.get(i);
                Instant segmentTo = timeline.get(i + 1);

                TreasuryInterest config = resolveInterestConfig(interests, segmentFrom);

                if (config == null) {
                    continue;
                }

                details.add(InterestCalculationDetailDTO.builder()
                                .interestId(config.getId())
                                .periodFrom(segmentFrom)
                                .periodTo(segmentTo)
                                .interestDays(
                                        (int) ChronoUnit.DAYS.between(
                                                segmentFrom,
                                                segmentTo))
                                .interestRate(
                                        config.getInterestRate())
                                .interestCalculationMethodId(
                                        config.getInterestCalculationMethod())
                                .build()
                );
            }

            return objectMapper.writeValueAsString(details);

        } catch (Exception ex) {
            throw new BusinessException("cannot-build-interest-calculation-detail");
        }
    }
}
