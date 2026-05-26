package com.xdp.erp.accounting.new_feature.service;

import com.xdp.erp.accounting.new_feature.dto.filter.TreasuryRepaymentScheduleFilter;
import com.xdp.erp.accounting.new_feature.dto.response.TreasuryRepaymentScheduleGenerateResponse;
import com.xdp.erp.accounting.new_feature.model.TreasuryProfile;
import com.xdp.erp.accounting.new_feature.model.TreasuryRepaymentSchedule;
import com.xdp.erp.accounting.new_feature.repo.TreasuryRepaymentScheduleRepo;
import com.xdp.erp.accounting.new_feature.repo.TreasuryProfileRepo;
import lombok.RequiredArgsConstructor;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class TreasuryRepaymentScheduleService {

    private final TreasuryProfileRepo treasuryProfileRepository;
    private final TreasuryRepaymentScheduleRepo repaymentScheduleRepository;

    public Page<Map<String, Object>> search(TreasuryRepaymentScheduleFilter filter, Pageable pageable){
        filter.normalize();
        return repaymentScheduleRepository.search(filter, pageable);
    }

    @Transactional
    public TreasuryRepaymentScheduleGenerateResponse generate(Long treasuryProfileId) {

        TreasuryProfile profile = treasuryProfileRepository.findById(treasuryProfileId)
                .orElseThrow(() -> new RuntimeException("Treasury profile not found"));

        // Xóa schedule cũ nếu generate lại TODO
        repaymentScheduleRepository.deleteByTreasuryProfileId(treasuryProfileId);

        // build result
        BigDecimal totalInterest = BigDecimal.ZERO;
        BigDecimal totalPayment = BigDecimal.ZERO;

        // Gốc
        BigDecimal principalAmount = profile.getAmount();
        // Lai suat
        BigDecimal annualRate = profile.getInterestRate();
        // baseDays 365/360
        Integer baseDays = profile.getBaseDays();

        // Ngày giai ngân
        Instant disbursementDate = profile.getDisbursementDate();
        // Ngay đao han
        Instant maturityDate = profile.getMaturityDate();

        // Tổng số kỳ
        int totalInstallments = calculateTotalInstallments(profile.getTerm(), profile.getTermUnit());

        // Gốc trả đều mỗi tháng = Gốc/Tổng số kỳ
        BigDecimal principalPerInstallment = principalAmount.divide(
                BigDecimal.valueOf(totalInstallments),
                2,
                RoundingMode.HALF_UP
        );

        List<TreasuryRepaymentSchedule> schedules = new ArrayList<>();

        // Goc con lai
        BigDecimal remainingPrincipal = principalAmount;

        Instant periodFrom = disbursementDate;

        for (int installmentNo = 1; installmentNo <= totalInstallments; installmentNo++) {

            ZoneId zoneId = ZoneId.systemDefault();
            LocalDate fromDate = LocalDateTime.ofInstant(periodFrom, zoneId).toLocalDate();
            LocalDate toDate = fromDate.plusMonths(1);

            Instant periodTo = toDate.atStartOfDay(zoneId).toInstant();

            if (periodTo.isAfter(maturityDate)) {
                periodTo = maturityDate;
            }

            long interestDays = ChronoUnit.DAYS.between(fromDate, toDate);

            // Gôc dau ky
            BigDecimal openingPrincipalBalance = remainingPrincipal;

            // Lãi = Gốc * Lãi suất * Số ngày / base
            BigDecimal interestDue = calculateInterest(openingPrincipalBalance, annualRate, interestDays, baseDays);

            BigDecimal principalDue = principalPerInstallment;

            // Kỳ cuối cùng lấy hết phần còn lại
            if (installmentNo == totalInstallments) {
                principalDue = remainingPrincipal;
            }

            BigDecimal totalDue = principalDue.add(interestDue);

            TreasuryRepaymentSchedule schedule =
                    TreasuryRepaymentSchedule.builder()
                            .treasuryProfileId(profile.getId())
                            .installmentNo(installmentNo) // Kỳ thanh toán
                            .periodFrom(periodFrom) // Ngày bắt đầu kỳ tính lãi
                            .periodTo(periodTo) // Ngày kết thúc kỳ tính lãi
                            .effectiveDate(periodFrom) // Ngày hiệu lực
                            .paymentDate(periodTo) // Ngày thanh toán dự kiến
                            .interestDays((int) interestDays) // Số ngày tính lãi
                            .interestRate(annualRate) // lãi suất
                            .interestBaseDays(baseDays) // 365/360
                            .openingPrincipalBalance(openingPrincipalBalance) // Nợ gốc đầu kỳ
                            .principalDue(principalDue) //Gốc phải thu kỳ này
                            .interestDue(interestDue) // Lãi phải thu kỳ này
                            .totalDue(totalDue) // Tổng phải thu
                            .paidAmount(BigDecimal.ZERO) // Đã thu
                            .remainingAmount(totalDue) // Còn phải thu
                            .state("PENDING")
                            .build();

            schedules.add(schedule);
            totalInterest = totalInterest.add(interestDue);
            totalPayment = totalPayment.add(totalDue);
            remainingPrincipal = remainingPrincipal.subtract(principalDue);
            periodFrom = periodTo;
        }

        repaymentScheduleRepository.saveAll(schedules);

        return TreasuryRepaymentScheduleGenerateResponse.builder()
                .treasuryProfileId(profile.getId())
                .generatedSchedules(schedules.size())
                .totalPrincipal(principalAmount)
                .totalInterest(totalInterest)
                .totalPayment(totalPayment)
                .regenerated(true)
                .build();
    }

    private int calculateTotalInstallments(Integer term, String termUnit) {
        return switch (termUnit) {
            case "DAY" -> term / 30;
            case "MONTH" -> term;
            case "YEAR" -> term * 12;
            default -> throw new RuntimeException(
                    "Unsupported term unit"
            );
        };
    }

    private BigDecimal calculateInterest(
            BigDecimal principal,
            BigDecimal annualRate,
            long interestDays,
            Integer baseDays) {

        BigDecimal ratePerYear = annualRate.divide(BigDecimal.valueOf(100), 10, RoundingMode.HALF_UP);

        return principal
                .multiply(ratePerYear)
                .multiply(BigDecimal.valueOf(interestDays))
                .divide(
                        BigDecimal.valueOf(baseDays),
                        2,
                        RoundingMode.HALF_UP
                );
    }
}
