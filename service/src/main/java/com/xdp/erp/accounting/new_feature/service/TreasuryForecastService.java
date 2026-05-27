package com.xdp.erp.accounting.new_feature.service;

import com.xdp.erp.accounting.new_feature.dto.filter.TreasuryForecastFilter;
import com.xdp.erp.accounting.new_feature.dto.response.TreasuryRepaymentScheduleGenerateResponse;
import com.xdp.erp.accounting.new_feature.model.TreasuryInterest;
import com.xdp.erp.accounting.new_feature.model.TreasuryProfile;
import com.xdp.erp.accounting.new_feature.model.TreasuryForecast;
import com.xdp.erp.accounting.new_feature.repo.TreasuryForecastRepo;
import com.xdp.erp.accounting.new_feature.repo.TreasuryInterestRepo;
import com.xdp.erp.accounting.new_feature.repo.TreasuryProfileRepo;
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

@Service
@RequiredArgsConstructor
@Slf4j
public class TreasuryForecastService {

    private final TreasuryProfileRepo treasuryProfileRepo;
    private final TreasuryInterestRepo treasuryInterestRepo;
    private final TreasuryForecastRepo treasuryForecastRepo;

    public Page<Map<String, Object>> search(TreasuryForecastFilter filter, Pageable pageable) {
        filter.normalize();
        return treasuryForecastRepo.search(filter, pageable);
    }

    @Transactional
    public TreasuryRepaymentScheduleGenerateResponse generate(Long treasuryProfileId) {

        // Lấy hồ sơ vay
        TreasuryProfile profile = treasuryProfileRepo.findById(treasuryProfileId)
                .orElseThrow(() -> new BusinessException("Treasury profile not found"));

        // Lấy cấu hình lãi suất
        List<TreasuryInterest> interests = treasuryInterestRepo
                .findByTreasuryProfileIdOrderByEffectiveDateAsc(treasuryProfileId);

        if (CollectionUtils.isEmpty(interests)) {
            throw new BusinessException("Interest config not found");
        }

        // Xóa forecast cũ nếu generate lại
        treasuryForecastRepo.deleteByTreasuryProfileId(
                treasuryProfileId
        );

        // Generate ngày trả gốc
        List<Instant> principalDates =
                generatePrincipalDates(profile);

        // Generate ngày trả lãi
        List<Instant> interestDates =
                generateInterestDates(profile);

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
            BigDecimal principalDue =
                    isPrincipalPayment
                            ? calculatePrincipalDue(
                            profile,
                            paymentDate,
                            principalDates,
                            remainingPrincipal
                    )
                            : BigDecimal.ZERO;


            // Trả lãi
            BigDecimal interestDue = BigDecimal.ZERO;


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
                            .openingPrincipalBalance(remainingPrincipal)
                            .interestDays(interestDays)
                            .principalDue(principalDue)
                            .interestDue(interestDue)
                            .totalDue(totalDue)
                            .paidAmount(BigDecimal.ZERO)
                            .remainingAmount(totalDue)
                            .state("PENDING")
                            .build();

            forecasts.add(forecast);

            // Sau khi trả gốc mới giảm dư nợ
            remainingPrincipal = remainingPrincipal.subtract(principalDue);
            totalInterest = totalInterest.add(interestDue);
            totalPayment = totalPayment.add(totalDue);
            rowPeriodFrom = rowPeriodTo;
        }

        treasuryForecastRepo.saveAll(forecasts);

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

        BigDecimal totalInterest = BigDecimal.ZERO;

        // Merge toàn bộ break points:
        // - periodFrom
        // - principal payment dates
        // - interest config dates
        // - periodTo
        SortedSet<Instant> breakPoints = new TreeSet<>();
        breakPoints.add(periodFrom);
        breakPoints.add(periodTo);

        // principal repayment dates
        for (Instant principalDate : principalDates) {
            if (principalDate.isAfter(periodFrom) && principalDate.isBefore(periodTo)) {
                breakPoints.add(principalDate);
            }
        }

        // interest repricing dates
        for (TreasuryInterest interest : interests) {
            Instant effectiveDate = interest.getEffectiveDate();
            if (effectiveDate.isAfter(periodFrom) && effectiveDate.isBefore(periodTo)) {
                breakPoints.add(effectiveDate);
            }
        }

        List<Instant> timeline = new ArrayList<>(breakPoints);

        BigDecimal currentPrincipal = profile.getAmount();

        // Reduce principal trước periodFrom
        for (Instant principalDate : principalDates) {
            if (principalDate.isBefore(periodFrom) || principalDate.equals(periodFrom)) {

                BigDecimal principalDue =
                        calculatePrincipalDue(
                                profile,
                                principalDate,
                                principalDates,
                                currentPrincipal
                        );

                currentPrincipal = currentPrincipal.subtract(principalDue);
            }
        }

        // Split accrual
        for (int i = 0; i < timeline.size() - 1; i++) {
            Instant from = timeline.get(i);
            Instant to = timeline.get(i + 1);
            if (!to.isAfter(from)) {
                continue;
            }
            TreasuryInterest config =
                    resolveInterestConfig(
                            interests,
                            from
                    );

            long days = ChronoUnit.DAYS.between(from, to);

            BigDecimal interest = calculateInterest(
                            config.getInterestCalculationMethod(),
                            currentPrincipal,
                            config.getInterestRate(),
                            days,
                            baseDays
                    );

            totalInterest = totalInterest.add(interest);

            // Nếu cuối segment là ngày trả gốc thì giảm principal
            if (containsDate(principalDates, to)) {

                BigDecimal principalDue = calculatePrincipalDue(
                                profile,
                                to,
                                principalDates,
                                currentPrincipal
                        );

                currentPrincipal = currentPrincipal.subtract(principalDue);
            }
        }

        return totalInterest;
    }

    private BigDecimal calculateInterest(
            Long method,
            BigDecimal principal,
            BigDecimal annualRate,
            long interestDays,
            Integer baseDays
    ) {

        // =========================
        // Convert annual rate
        // Ví dụ:
        // 12 (%) -> 0.12
        // =========================
        BigDecimal ratePerYear =
                annualRate.divide(
                        BigDecimal.valueOf(100),
                        10,
                        RoundingMode.HALF_UP
                );

        // =========================
        // SIMPLE INTEREST
        // =========================
        //
        // Lãi đơn
        //
        // Công thức:
        //
        // Interest =
        // Principal × Rate × Days / BaseDays
        //
        // Đặc điểm:
        // - Không cộng dồn lãi vào gốc
        // - Thường dùng cho khoản vay ngắn hạn
        // - Principal của từng segment
        //   được truyền từ repayment engine
        //
        // =========================
        if (method == 1L) {

            return calculateSimpleInterest(
                    principal,
                    ratePerYear,
                    interestDays,
                    baseDays
            );
        }

        // =========================
        // REDUCING BALANCE
        // =========================
        //
        // Lãi trên dư nợ giảm dần
        //
        // Công thức segment:
        //
        // Interest =
        // RemainingPrincipal × Rate × Days / BaseDays
        //
        // Đặc điểm:
        // - Sau mỗi lần trả gốc:
        //   principal giảm
        //
        // - Tổng lãi sẽ giảm dần
        //
        // - Principal reduction được xử lý
        //   bên ngoài repayment engine
        //
        // NOTE:
        // Formula giống SIMPLE,
        // nhưng principal khác nhau
        // theo từng repayment segment
        //
        // =========================
        if (method == 2L) {

            return calculateSimpleInterest(
                    principal,
                    ratePerYear,
                    interestDays,
                    baseDays
            );
        }

        // =========================
        // COMPOUND INTEREST
        // =========================
        //
        // Lãi kép
        //
        // Công thức:
        //
        // A = P × (1 + r/n)^n
        //
        // Trong version daily accrual:
        //
        // Interest =
        // Principal × ((1 + dailyRate)^days - 1)
        //
        // Đặc điểm:
        // - Lãi nhập gốc
        // - Ngày sau tính trên:
        //   gốc + lãi tích lũy
        //
        // =========================
        if (method == 3L) {

            BigDecimal dailyRate =
                    ratePerYear.divide(
                            BigDecimal.valueOf(baseDays),
                            10,
                            RoundingMode.HALF_UP
                    );

            return principal.multiply(
                    BigDecimal.ONE
                            .add(dailyRate)
                            .pow((int) interestDays)
                            .subtract(BigDecimal.ONE)
            ).setScale(
                    2,
                    RoundingMode.HALF_UP
            );
        }

        // =========================
        // DAILY ACCRUAL
        // =========================
        //
        // Accrual theo ngày thực tế
        //
        // Formula:
        //
        // Interest =
        // Principal × Rate × ActualDays / BaseDays
        //
        // Đặc điểm:
        // - Tính theo số ngày thực tế
        // - Thường dùng:
        //   ACT/360
        //   ACT/365
        //
        // NOTE:
        // Formula giống SIMPLE,
        // khác nhau ở business meaning
        // và accrual convention
        //
        // =========================
        if (method == 4L) {

            return calculateSimpleInterest(
                    principal,
                    ratePerYear,
                    interestDays,
                    baseDays
            );
        }

        throw new BusinessException(
                "Unsupported interest calculation method"
        );
    }

    /**
     * =========================
     * Shared formula:
     * Interest =
     * Principal × Rate × Days / BaseDays
     * =========================
     */
    private BigDecimal calculateSimpleInterest(
            BigDecimal principal,
            BigDecimal ratePerYear,
            long interestDays,
            Integer baseDays
    ) {

        return principal
                .multiply(ratePerYear)
                .multiply(
                        BigDecimal.valueOf(
                                interestDays
                        )
                )
                .divide(
                        BigDecimal.valueOf(baseDays),
                        2,
                        RoundingMode.HALF_UP
                );
    }

    private List<Instant> generatePrincipalDates(TreasuryProfile profile) {
        List<Instant> dates = new ArrayList<>();
        Instant current = profile.getFirstPrincipalPaymentDate();
        int totalInstallments =
                calculateInstallments(
                        profile.getTerm(),
                        profile.getTermUnit(),
                        profile.getPrincipalRepaymentCycle()
                );
        for (int i = 0; i < totalInstallments; i++) {
            dates.add(current);
            current = addCycle(current, profile.getPrincipalRepaymentCycle());
        }
        Instant calculatedMaturityDate =
                calculateMaturityDate(
                        profile.getDisbursementDate(),
                        profile.getTerm(),
                        profile.getTermUnit()
                );

        Instant lastPaymentDate = dates.getLast();
        if (lastPaymentDate.isBefore(calculatedMaturityDate)) {
            dates.add(calculatedMaturityDate);
        }
        return dates;
    }

    private List<Instant> generateInterestDates(TreasuryProfile profile) {
        List<Instant> dates = new ArrayList<>();
        Instant current = profile.getFirstInterestPaymentDate();
        int totalInstallments =
                calculateInstallments(
                        profile.getTerm(),
                        profile.getTermUnit(),
                        profile.getInterestRepaymentCycle()
                );
        for (int i = 0; i < totalInstallments; i++) {
            dates.add(current);
            current = addCycle(current, profile.getInterestRepaymentCycle());
        }
        Instant calculatedMaturityDate =
                calculateMaturityDate(
                        profile.getDisbursementDate(),
                        profile.getTerm(),
                        profile.getTermUnit()
                );

        Instant lastPaymentDate = dates.getLast();
        if (lastPaymentDate.isBefore(calculatedMaturityDate)) {
            dates.add(calculatedMaturityDate);
        }
        return dates;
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

    private boolean containsDate(
            List<Instant> dates,
            Instant target
    ) {

        ZoneId zoneId = ZoneId.systemDefault();

        LocalDate targetDate =
                target.atZone(zoneId).toLocalDate();

        return dates.stream()
                .map(it -> it.atZone(zoneId).toLocalDate())
                .anyMatch(it -> it.equals(targetDate));
    }

    private TreasuryInterest resolveInterestConfig(
            List<TreasuryInterest> interests,
            Instant targetDate
    ) {

        TreasuryInterest result = null;

        for (TreasuryInterest interest : interests) {

            if (!interest.getEffectiveDate().isAfter(targetDate)) {
                result = interest;
            }
        }

        if (result == null) {
            throw new BusinessException("Interest config not found");
        }

        return result;
    }
}
