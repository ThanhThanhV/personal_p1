package com.xdp.erp.accounting.new_feature.provider;

import com.xdp.erp.accounting.new_feature.dto.AvailableForecastDocumentDTO;
import com.xdp.erp.accounting.new_feature.model.CashflowForecastDetail;
import com.xdp.erp.accounting.new_feature.model.CashflowForecastHeader;
import com.xdp.erp.accounting.new_feature.repo.CashflowForecastDetailRepo;
import com.xdp.erp.accounting.new_feature.repo.CashflowForecastHeaderRepo;
import com.xdp.erp.accounting.repo.GlTransDetailsRepo;
import com.xdp.md.sdk.enums.ForecastingMethod;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Component
@RequiredArgsConstructor
@Slf4j
public class HistoricalForecastSourceProvider implements ForecastDocumentSourceProvider {

    private final CashflowForecastHeaderRepo headerRepo;
    private final CashflowForecastDetailRepo detailRepo;
    private final GlTransDetailsRepo glTransDetailsRepo;

    @Override
    public String getSource() {
        return "HISTORICAL";
    }

    @Override
    public boolean supportsNature(String nature) {
        // Hỗ trợ cả Inflow và Outflow
        return true;
    }

    @Override
    public List<AvailableForecastDocumentDTO> fetchDocuments(DocumentSearchCriteria criteria) {
        if (criteria == null || criteria.getCompanyId() == null) {
            return Collections.emptyList();
        }

        ForecastingMethod method = criteria.getForecastingMethod();
        if (method == null) {
            method = ForecastingMethod.HISTORICAL_MOVING_AVERAGE;
        }

        Instant baseDate = criteria.getFromDate() != null ? criteria.getFromDate() : Instant.now();

        if (ForecastingMethod.HISTORICAL_YOY_SAME_PERIOD.equals(method)) {
            return calculateYoY(criteria, baseDate);
        } else {
            return calculateMovingAverage(criteria, baseDate);
        }
    }

    /**
     * 1. Phương pháp Trung bình N kỳ gần nhất (HISTORICAL_MOVING_AVERAGE)
     * Forecast(t) = ( Actual(t-1) + ... + Actual(t-N) ) / N
     */
    private List<AvailableForecastDocumentDTO> calculateMovingAverage(DocumentSearchCriteria criteria, Instant baseDate) {
        int n = criteria.getMovingAveragePeriods() != null && criteria.getMovingAveragePeriods() > 0
                ? criteria.getMovingAveragePeriods()
                : 1; // Mặc định là 1 tháng gần nhất

        LocalDate curDate = baseDate.atZone(ZoneId.of("UTC")).toLocalDate();
        BigDecimal totalActual = BigDecimal.ZERO;
        List<String> periodSummaries = new ArrayList<>();

        for (int i = 1; i <= n; i++) {
            LocalDate pStart = curDate.minusMonths(i).withDayOfMonth(1);
            LocalDate pEnd = pStart.withDayOfMonth(pStart.lengthOfMonth());
            Instant pStartInstant = pStart.atStartOfDay(ZoneId.of("UTC")).toInstant();
            Instant pEndInstant = pEnd.atTime(23, 59, 59, 999999999).atZone(ZoneId.of("UTC")).toInstant();

            BigDecimal actual = getActualAmountForPeriod(criteria, pStartInstant, pEndInstant);
            totalActual = totalActual.add(actual);
            periodSummaries.add(String.format("T%02d/%d: %s", pStart.getMonthValue(), pStart.getYear(), actual.toPlainString()));
        }

        BigDecimal averageAmount = totalActual.divide(BigDecimal.valueOf(n), 2, RoundingMode.HALF_UP);

        String docNo = String.format("MA%d-%02d/%d", n, curDate.getMonthValue(), curDate.getYear());
        String description = String.format("Dự báo trung bình %d kỳ gần nhất (%s) -> TB: %s",
                n, String.join(", ", periodSummaries), averageAmount.toPlainString());

        AvailableForecastDocumentDTO dto = AvailableForecastDocumentDTO.builder()
                .refDocumentId("MA-" + n + "-" + curDate.getMonthValue() + "_" + curDate.getYear())
                .documentNo(docNo)
                .source("HISTORICAL")
                .forecastingMethod(ForecastingMethod.HISTORICAL_MOVING_AVERAGE.name())
                .forecastDate(baseDate)
                .amount(averageAmount)
                .description(description)
                .overdue(false)
                .build();

        return List.of(dto);
    }

    /**
     * 2. Phương pháp Theo cùng kỳ năm trước (HISTORICAL_YOY_SAME_PERIOD)
     * Forecast(t, N) = Actual(t, N + year_offset) * (1 + adjustment_rate)
     */
    private List<AvailableForecastDocumentDTO> calculateYoY(DocumentSearchCriteria criteria, Instant baseDate) {
        int yearOffset = criteria.getYearOffset() != null ? criteria.getYearOffset() : -1;
        if (yearOffset >= 0) {
            yearOffset = -1; // Cho phép số nguyên âm < 0, mặc định -1
        }

        BigDecimal adjustmentRate = criteria.getAdjustmentRate() != null ? criteria.getAdjustmentRate() : BigDecimal.ZERO;

        LocalDate curDate = baseDate.atZone(ZoneId.of("UTC")).toLocalDate();
        LocalDate targetStart = curDate.plusYears(yearOffset).withDayOfMonth(1);
        LocalDate targetEnd = targetStart.withDayOfMonth(targetStart.lengthOfMonth());
        Instant targetStartInstant = targetStart.atStartOfDay(ZoneId.of("UTC")).toInstant();
        Instant targetEndInstant = targetEnd.atTime(23, 59, 59, 999999999).atZone(ZoneId.of("UTC")).toInstant();

        BigDecimal actual = getActualAmountForPeriod(criteria, targetStartInstant, targetEndInstant);
        BigDecimal multiplier = BigDecimal.ONE.add(adjustmentRate);
        BigDecimal forecastAmount = actual.multiply(multiplier).setScale(2, RoundingMode.HALF_UP);

        String docNo = String.format("YOY%d-%02d/%d", yearOffset, curDate.getMonthValue(), curDate.getYear());
        String rateText = adjustmentRate.multiply(BigDecimal.valueOf(100)).stripTrailingZeros().toPlainString() + "%";
        String description = String.format("Dự báo cùng kỳ năm %d (Kỳ %02d/%d: %s, Điều chỉnh: %s) -> Dự báo: %s",
                targetStart.getYear(), targetStart.getMonthValue(), targetStart.getYear(),
                actual.toPlainString(), rateText, forecastAmount.toPlainString());

        AvailableForecastDocumentDTO dto = AvailableForecastDocumentDTO.builder()
                .refDocumentId("YOY-" + targetStart.getMonthValue() + "_" + targetStart.getYear())
                .documentNo(docNo)
                .source("HISTORICAL")
                .forecastingMethod(ForecastingMethod.HISTORICAL_YOY_SAME_PERIOD.name())
                .forecastDate(baseDate)
                .amount(forecastAmount)
                .description(description)
                .overdue(false)
                .build();

        return List.of(dto);
    }

    /**
     * Lấy Actual của 1 kỳ quá khứ
     * - Bước 1: Tìm trong bảng CashflowForecastHeader & CashflowForecastDetail của kỳ đó
     * - Bước 2 (Fallback): Query phát sinh thực tế từ Sổ cái GL (gl_trans_details)
     */
    private BigDecimal getActualAmountForPeriod(DocumentSearchCriteria criteria, Instant periodStart, Instant periodEnd) {
        Long cid = criteria.getCompanyId();

        // 1. Kiểm tra trong dữ liệu Dự báo trước
        Instant searchStart = periodStart.minus(7, ChronoUnit.DAYS);
        Instant searchEnd = periodStart.plus(7, ChronoUnit.DAYS);
        List<CashflowForecastHeader> headers = headerRepo.findHeadersInDateRange(cid, searchStart, searchEnd);

        if (!CollectionUtils.isEmpty(headers)) {
            for (CashflowForecastHeader h : headers) {
                if (criteria.getCashflowTypeId() != null) {
                    Optional<CashflowForecastDetail> detailOpt = detailRepo.findFirstByForecastHeaderIdAndCashflowTypeIdAndStatus(h.getId(), criteria.getCashflowTypeId(), 1);
                    if (detailOpt.isPresent()) {
                        CashflowForecastDetail detail = detailOpt.get();
                        BigDecimal amt = detail.getActualAmount() != null ? detail.getActualAmount() : detail.getForecastAmount();
                        if (amt != null) {
                            return amt;
                        }
                    }
                }
                if (StringUtils.hasText(criteria.getCashflowTypeCode())) {
                    Optional<CashflowForecastDetail> detailOpt = detailRepo.findFirstByForecastHeaderIdAndCashflowTypeCodeAndStatus(h.getId(), criteria.getCashflowTypeCode(), 1);
                    if (detailOpt.isPresent()) {
                        CashflowForecastDetail detail = detailOpt.get();
                        BigDecimal amt = detail.getActualAmount() != null ? detail.getActualAmount() : detail.getForecastAmount();
                        if (amt != null) {
                            return amt;
                        }
                    }
                }
            }
        }

        // 2. Fallback: Query tổng phát sinh thực tế từ Sổ cái GL theo cashflowTypeId
        try {
            BigDecimal glAmount = glTransDetailsRepo.sumActualAmountByCashflowType(cid, criteria.getCashflowTypeId(), periodStart, periodEnd);
            if (glAmount != null) {
                return glAmount;
            }
        } catch (Exception ex) {
            log.warn("Query GL actual amount error for cid={}, [{} - {}]: {}", cid, periodStart, periodEnd, ex.getMessage());
        }

        return BigDecimal.ZERO;
    }
}
