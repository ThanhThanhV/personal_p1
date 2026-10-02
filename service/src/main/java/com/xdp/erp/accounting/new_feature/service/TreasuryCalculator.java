package com.xdp.erp.accounting.new_feature.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.erp.accounting.new_feature.dto.InterestCalculationDetailDTO;
import com.xdp.erp.accounting.new_feature.dto.InterestParameterDTO;
import com.xdp.erp.accounting.new_feature.dto.InterestSegmentDTO;
import com.xdp.erp.accounting.new_feature.model.TreasuryInterest;
import com.xdp.erp.accounting.new_feature.model.TreasuryProfile;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.lib.exceptions.BusinessException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections.CollectionUtils;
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
            BigDecimal segmentPrincipal,
            long days,
            Integer baseDays
    ) {

        BigDecimal rate = resolveInterestRate(config);

        return InterestParameterDTO.builder()
                .method(config.getCalcMethodCode())
                .principal(segmentPrincipal)
                .rate(rate)
                .days(days)
                .baseDays(baseDays)
                .referenceRate(config.getReferenceRate())
                .marginRate(config.getMarginRate())
                .dayCountConvention(config.getDayCountConvention())
                .principalBasis(config.getPrincipalBasis())
                .compoundFrequency(config.getCompoundFrequency())
                .build();
    }



    public BigDecimal calculateOpeningPrincipal(
            TreasuryProfile profile,
            List<Instant> principalDates,
            Instant targetDate
    ) {

        BigDecimal remainingPrincipal = profile.getTotalDisbursedAmountFcy();

        for (Instant principalDate : principalDates) {

            // Chỉ giảm những kỳ gốc
            // trước targetDate
            if (principalDate.isBefore(targetDate)) {

                BigDecimal principalDue = calculatePrincipalDue(
                                profile,
                                principalDate,
                                principalDates,
                                remainingPrincipal
                        );

                remainingPrincipal = remainingPrincipal.subtract(principalDue);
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
        // Kiểm tra kỳ hiện tại có phải kỳ trả gốc và còn dư nợ để trả hay không
        if (!principalDates.contains(paymentDate)
                || remainingPrincipal == null
                || remainingPrincipal.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO;
        }

        // Số kỳ trả gốc còn lại, tính từ kỳ hiện tại
        long remainingInstallments = principalDates.stream()
                .filter(date -> !date.isBefore(paymentDate))
                .count();

        // Không còn kỳ trả gốc nào thì không có gốc phải trả
        if (remainingInstallments <= 0) {
            return BigDecimal.ZERO;
        }

        // Nếu là kỳ cuối thì trả toàn bộ dư nợ gốc còn lại
        if (remainingInstallments == 1) {
            return remainingPrincipal;
        }

        // Chia đều dư nợ gốc còn lại cho các kỳ trả gốc còn lại
        return remainingPrincipal.divide(
                BigDecimal.valueOf(remainingInstallments),
                2,
                RoundingMode.HALF_UP
        );
    }

    public BigDecimal calculateInterestDue(
            TreasuryProfile profile,
            Instant periodFrom,
            Instant periodTo,
            List<TreasuryInterest> interests,
            List<Instant> principalDates,
            BigDecimal openingPrincipal,
            Integer baseDays
    ) {

        List<InterestSegmentDTO> segments = buildInterestSegments(
                        profile,
                        periodFrom,
                        periodTo,
                        interests,
                        principalDates,
                        openingPrincipal
                );

        BigDecimal totalInterest = BigDecimal.ZERO;

        for (InterestSegmentDTO segment : segments) {

            InterestParameterDTO parameter = resolveInterestParameter(
                            segment.getInterest(),
                            segment.getPrincipal(),
                            segment.getInterestDays(),
                            baseDays
                    );

            BigDecimal segmentInterest = calculateInterest(parameter);

            totalInterest = totalInterest.add(segmentInterest);
        }

        return totalInterest;
    }

    private List<InterestSegmentDTO> buildInterestSegments(
            TreasuryProfile profile,
            Instant from,
            Instant to,
            List<TreasuryInterest> interests,
            List<Instant> principalDates,
            BigDecimal openingPrincipal
    ) {
        if (!to.isAfter(from)) {
            return Collections.emptyList();
        }

        ZoneId zoneId = ZoneId.systemDefault();

        SortedSet<Instant> breakPoints = new TreeSet<>();
        breakPoints.add(from);
        breakPoints.add(to);

        // 1. Interest effective date
        for (TreasuryInterest interest : interests) {

            if (interest.getEffectiveDate() == null) {
                continue;
            }

            Instant effectiveDate = interest.getEffectiveDate();

            if (effectiveDate.isAfter(from) && effectiveDate.isBefore(to)) {
                breakPoints.add(effectiveDate);
            }
        }

        // 2. Principal payment date
        if (!CollectionUtils.isEmpty(principalDates)) {
            for (Instant principalDate : principalDates) {
                if (principalDate.isAfter(from) && principalDate.isBefore(to)) {
                    breakPoints.add(principalDate);
                }
            }
        }

        List<Instant> timeline = new ArrayList<>(breakPoints);

        List<InterestSegmentDTO> segments = new ArrayList<>();

        BigDecimal currentPrincipal = Optional.ofNullable(openingPrincipal).orElse(BigDecimal.ZERO);

        for (int i = 0; i < timeline.size() - 1; i++) {

            Instant segmentFrom = timeline.get(i);
            Instant segmentTo = timeline.get(i + 1);

            if (!segmentTo.isAfter(segmentFrom)) {
                continue;
            }

            // Interest đang có hiệu lực tại đầu segment
            TreasuryInterest config = resolveInterestConfig(interests, segmentFrom);

            if (config == null) {
                throw new BusinessException("No interest configuration effective at: " + segmentFrom);
            }

            ZoneId zone = zoneId;

            LocalDate segmentFromDate = segmentFrom.atZone(zone).toLocalDate();

            LocalDate segmentToDate = segmentTo.atZone(zone).toLocalDate();

            long interestDays = ChronoUnit.DAYS.between(segmentFromDate, segmentToDate);

            if (currentPrincipal.compareTo(BigDecimal.ZERO) > 0 && interestDays > 0) {

                segments.add(InterestSegmentDTO.builder()
                                .periodFrom(segmentFrom)
                                .periodTo(segmentTo)
                                .interest(config)
                                .interestDays(interestDays)
                                .principal(currentPrincipal)
                                .build()
                );
            }

            /*
             * Principal được trả tại segmentTo.
             *
             * Quan trọng:
             * segmentFrom -> segmentTo tính trên opening principal.
             * Sau ngày trả gốc mới giảm principal cho segment tiếp theo.
             */
            if (containsDate(principalDates, segmentTo) && currentPrincipal.compareTo(BigDecimal.ZERO) > 0) {

                BigDecimal principalDue = calculatePrincipalDue(
                                profile,
                                segmentTo,
                                principalDates,
                                currentPrincipal
                        );

                currentPrincipal = currentPrincipal.subtract(principalDue).max(BigDecimal.ZERO);
            }
        }

        return segments;
    }

    private BigDecimal resolveInterestRate(TreasuryInterest config) {

        String interestType = config.getInterestTypeCode();

        if (interestType == null) {
            throw new BusinessException(Constants.ValidationCode.interest_type_required);
        }

        // Xử lý lãi suất cố định
        if (Constants.INTEREST_TYPE.fixed.v().equals(interestType)) {

            if (config.getInterestRate() == null) {
                throw new BusinessException(Constants.ValidationCode.interest_rate_required);
            }
            // Chuyển lãi suất từ dạng phần trăm sang dạng thập phân
            return config.getInterestRate().movePointLeft(2);
        }

        // Xử lý lãi suất thả nổi
        if (Constants.INTEREST_TYPE.floating.v().equals(interestType)) {

            if (config.getReferenceRate() == null || config.getMarginRate() == null) {

                throw new BusinessException(Constants.ValidationCode.floating_interest_rate_config_required);
            }
            // Cộng lãi suất tham chiếu với biên độ rồi chuyển sang dạng thập phân
            return config.getReferenceRate().add(config.getMarginRate()).movePointLeft(2);
        }

        throw new BusinessException(Constants.ValidationCode.unsupported_interest_type);
    }

    private BigDecimal calculateInterest(
            InterestParameterDTO parameter
    ) {

        String method = parameter.getMethod();

        if (method == null) {
            throw new BusinessException(Constants.ValidationCode.interest_calculation_method_required);
        }

        if (Constants.CAL_INTEREST_METHOD.simple.v().equals(method)) {

            return calculateSimpleInterest(parameter);
        }

        if (Constants.CAL_INTEREST_METHOD.compound.v().equals(method)) {

            return calculateSimpleInterest(parameter);
        }

        throw new BusinessException(Constants.ValidationCode.unsupported_interest_calculation_method);
    }

    private BigDecimal calculateSimpleInterest(InterestParameterDTO parameter) {
        if (parameter.getPrincipal() == null || parameter.getRate() == null
                || parameter.getBaseDays() == null || parameter.getBaseDays() <= 0) {
            return BigDecimal.ZERO;
        }

        return parameter.getPrincipal()
                .multiply(parameter.getRate())
                .multiply(BigDecimal.valueOf(parameter.getDays()))
                .divide(BigDecimal.valueOf(parameter.getBaseDays()), 2, RoundingMode.HALF_UP);
    }

    private BigDecimal calculateCompoundInterest(InterestParameterDTO parameter) {
        if (parameter.getPrincipal() == null || parameter.getRate() == null
                || parameter.getBaseDays() == null || parameter.getBaseDays() <= 0) {
            return BigDecimal.ZERO;
        }

        int compoundDays = Optional.ofNullable(parameter.getCompoundFrequency()).orElse(30);

        if (compoundDays <= 0) {
            throw new BusinessException(Constants.ValidationCode.invalid_compound_frequency);
        }

        BigDecimal ratePerPeriod = parameter.getRate()
                        .multiply(BigDecimal.valueOf(compoundDays))
                        .divide(BigDecimal.valueOf(parameter.getBaseDays()), 10, RoundingMode.HALF_UP);

        int fullPeriods = (int) (parameter.getDays() / compoundDays);

        long remainingDays = parameter.getDays() % compoundDays;

        BigDecimal amount = parameter.getPrincipal().multiply(BigDecimal.ONE.add(ratePerPeriod).pow(fullPeriods));


        BigDecimal interest = amount.subtract(parameter.getPrincipal());


        if (remainingDays > 0) {

            BigDecimal remainingInterest = amount
                            .multiply(parameter.getRate())
                            .multiply(BigDecimal.valueOf(remainingDays))
                            .divide(BigDecimal.valueOf(parameter.getBaseDays()), 10, RoundingMode.HALF_UP);

            interest = interest.add(remainingInterest);
        }

        return interest.setScale(2, RoundingMode.HALF_UP);
    }

    public boolean containsDate(List<Instant> dates, Instant target) {

        ZoneId zoneId = ZoneId.systemDefault();

        LocalDate targetDate =
                target.atZone(zoneId).toLocalDate();

        return dates.stream()
                .map(it -> it.atZone(zoneId).toLocalDate())
                .anyMatch(it -> it.equals(targetDate));
    }

    public String buildInterestCalculationDetail(
            TreasuryProfile profile,
            Instant from,
            Instant to,
            List<TreasuryInterest> interests,
            List<Instant> principalDates,
            BigDecimal openingPrincipal,
            Integer baseDays
    ) {
        try {

            List<InterestSegmentDTO> segments = buildInterestSegments(
                            profile,
                            from,
                            to,
                            interests,
                            principalDates,
                            openingPrincipal
                    );

            List<InterestCalculationDetailDTO> details = new ArrayList<>();

            for (InterestSegmentDTO segment : segments) {

                TreasuryInterest config = segment.getInterest();

                BigDecimal rate = resolveInterestRate(config);

                InterestParameterDTO parameter = resolveInterestParameter(
                                config,
                                segment.getPrincipal(),
                                segment.getInterestDays(),
                                baseDays
                        );

                BigDecimal interestAmount = calculateInterest(parameter);

                details.add(InterestCalculationDetailDTO.builder()
                                .interestId(config.getId())
                                .periodFrom(segment.getPeriodFrom())
                                .periodTo(segment.getPeriodTo())
                                .interestDays((int) segment.getInterestDays())
                                .principal(segment.getPrincipal())
                                .interestRate(rate)
                                .interestAmount(interestAmount)
                                .interestCalculationMethodId(config.getInterestCalculationMethod())
                                .build()
                );
            }

            return objectMapper.writeValueAsString(details);

        } catch (BusinessException ex) {
            throw ex;

        } catch (Exception ex) {
            throw new BusinessException(Constants.ValidationCode
                    .cannot_build_interest_calculation_detail
            );
        }
    }
}
