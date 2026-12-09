package com.xdp.erp.accounting.new_feature.utils;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.erp.accounting.model.ApTransHeader;
import com.xdp.erp.accounting.model.ArTransHeader;
import com.xdp.erp.accounting.model.GlTransHeader;
import com.xdp.erp.accounting.new_feature.dto.CashflowForecastItemDTO;
import com.xdp.erp.accounting.new_feature.model.CashflowForecastHeader;
import com.xdp.erp.accounting.new_feature.model.TreasuryPayment;
import com.xdp.erp.accounting.utils.DateTimeUtils;
import com.xdp.lib.utils.MessageContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.text.MessageFormat;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.*;
import java.util.stream.Collectors;

import com.xdp.erp.accounting.new_feature.dto.CashBalanceBreakdownDTO;
import com.xdp.erp.accounting.new_feature.model.CashflowForecastHistory;

@Slf4j
public final class CashflowCommonUtils {

    public static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private CashflowCommonUtils() {
    }

    public static List<CashflowForecastItemDTO> parseItemsJson(ObjectMapper objectMapper, String json) {
        if (!StringUtils.hasText(json) || objectMapper == null) {
            return new ArrayList<>();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<CashflowForecastItemDTO>>() {});
        } catch (Exception ex) {
            log.debug("Parse items json error: {}", ex.getMessage());
            return new ArrayList<>();
        }
    }

    public static String writeItemsJson(ObjectMapper objectMapper, List<CashflowForecastItemDTO> items) {
        if (items == null || items.isEmpty() || objectMapper == null) {
            return "[]";
        }
        try {
            return objectMapper.writeValueAsString(items);
        } catch (Exception ex) {
            log.warn("Write items json error: {}", ex.getMessage());
            return "[]";
        }
    }

    public static YearMonth resolveYearMonthFromHeader(CashflowForecastHeader h) {
        if (h == null) {
            return null;
        }
        if (StringUtils.hasText(h.getForecastPeriod())) {
            YearMonth ym = DateTimeUtils.parseYearMonth(h.getForecastPeriod());
            if (ym != null) {
                return ym;
            }
        }
        if (h.getStartDate() != null) {
            LocalDate d = h.getStartDate().atZone(VN_ZONE).toLocalDate();
            return YearMonth.of(d.getYear(), d.getMonthValue());
        }
        return null;
    }

    public static boolean isApprovedAr(ArTransHeader a) {
        return a != null && (a.getStatus() == null || Integer.valueOf(1).equals(a.getStatus()))
                && (a.getTransStage() == null || Integer.valueOf(3).equals(a.getTransStage()))
                && (a.getCancelStatus() == null || Integer.valueOf(0).equals(a.getCancelStatus()));
    }

    public static boolean isApprovedAp(ApTransHeader a) {
        return a != null && (a.getStatus() == null || Integer.valueOf(1).equals(a.getStatus()))
                && (a.getTransStage() == null || Integer.valueOf(3).equals(a.getTransStage()))
                && (a.getCancelStatus() == null || Integer.valueOf(0).equals(a.getCancelStatus()))
                && !Boolean.TRUE.equals(a.getIsPaymentBlock());
    }

    public static boolean isApprovedGl(GlTransHeader g) {
        return g != null && (g.getStatus() == null || Integer.valueOf(1).equals(g.getStatus()))
                && (g.getTransactionStage() == null || Integer.valueOf(3).equals(g.getTransactionStage()))
                && (g.getCancelStatus() == null || Integer.valueOf(0).equals(g.getCancelStatus()));
    }

    public static boolean isApprovedTreasury(TreasuryPayment t) {
        return t != null && (t.getStatus() == null || Integer.valueOf(1).equals(t.getStatus()))
                && (t.getTransactionStage() == null || Integer.valueOf(3).equals(t.getTransactionStage()))
                && (t.getState() == null || (!t.getState().toUpperCase().contains("CANCEL") && !t.getState().toUpperCase().contains("REJECT")));
    }

    public static boolean isApprovedTreasuryProfile(com.xdp.erp.accounting.new_feature.model.TreasuryProfile tp) {
        return tp != null && (tp.getStatus() == null || Integer.valueOf(1).equals(tp.getStatus()))
                && (tp.getTreasuryProfileState() == null || Integer.valueOf(3).equals(tp.getTreasuryProfileState()))
                && (tp.getState() == null || (!tp.getState().toUpperCase().contains("CANCEL") && !tp.getState().toUpperCase().contains("REJECT")));
    }

    public static boolean isApprovedTreasuryForecast(com.xdp.erp.accounting.new_feature.model.TreasuryForecast tf) {
        return tf != null && (tf.getStatus() == null || Integer.valueOf(1).equals(tf.getStatus()))
                && (tf.getState() == null || (!"PAID".equalsIgnoreCase(tf.getState())
                    && !tf.getState().toUpperCase().contains("CANCEL")
                    && !tf.getState().toUpperCase().contains("REJECT")));
    }

    public static boolean isBalanceRow(String rowKey) {
        return rowKey != null && (rowKey.startsWith("OPENING_") || rowKey.startsWith("CLOSING_") || "NET_CASHFLOW".equals(rowKey));
    }

    public static Set<String> parseCsvSources(Collection<String> sources) {
        if (CollectionUtils.isEmpty(sources)) {
            return Collections.emptySet();
        }
        return sources.stream()
                .filter(StringUtils::hasText)
                .flatMap(s -> Arrays.stream(s.split(",")))
                .map(String::trim)
                .map(String::toUpperCase)
                .filter(StringUtils::hasText)
                .filter(s -> !s.contains("OVERDUE"))
                .collect(Collectors.toSet());
    }

    public static String formatPeriodKey(int month, int year) {
        return String.format("M_%02d_%d", month, year);
    }

    /** Tên cột tháng theo ngôn ngữ request (vi/en/lo), VD: "Tháng 05/2026" / "Month 05/2026". */
    public static String formatPeriodName(int month, int year) {
        return localized("cashflow.report.period.month", "Tháng {0}", String.format("%02d/%d", month, year));
    }

    /** Tên cột lũy kế theo ngôn ngữ request, VD: "Lũy kế đến 31/03/2026" / "Accumulated to 31/03/2026". */
    public static String formatCumulativePeriodName(YearMonth prevYm) {
        if (prevYm == null) {
            return localized("cashflow.report.period.cumulative", "Lũy kế");
        }
        String date = String.format("%02d/%02d/%d", prevYm.lengthOfMonth(), prevYm.getMonthValue(), prevYm.getYear());
        return localized("cashflow.report.period.cumulative-to", "Lũy kế đến {0}", date);
    }

    /** Tên cột tổng cộng theo ngôn ngữ request. */
    public static String formatTotalPeriodName() {
        return localized("cashflow.report.period.total", "Tổng cộng");
    }

    /** Text cố định của báo cáo theo ngôn ngữ request; ngoài request/thiếu key thì trả về câu tiếng Việt mặc định. */
    public static String localizedText(String key, String fallback) {
        return localized(key, fallback);
    }

    /**
     * Lấy message theo locale hiện tại (Accept-Language). Tham số truyền dạng chuỗi đã format sẵn
     * để MessageFormat không chèn dấu phân cách hàng nghìn vào năm (2026 -> 2,026).
     * Ngoài request (job, unit test) hoặc thiếu key thì dùng câu tiếng Việt mặc định.
     */
    private static String localized(String key, String fallbackPattern, String... args) {
        try {
            String msg = MessageContext.getMessage(key, args);
            if (StringUtils.hasText(msg) && !key.equals(msg)) {
                return msg;
            }
        } catch (Exception ex) {
            log.debug("Resolve message {} error: {}", key, ex.getMessage());
        }
        return MessageFormat.format(fallbackPattern, (Object[]) args);
    }

    public static YearMonth parseYearMonthSafely(String periodStr) {
        if (!StringUtils.hasText(periodStr)) {
            return null;
        }
        YearMonth ym = DateTimeUtils.parseYearMonth(periodStr.trim());
        if (ym != null) {
            return ym;
        }
        try {
            return YearMonth.parse(periodStr.trim());
        } catch (Exception ignored) {
            return null;
        }
    }

    public static String normalizeDisplayType(String displayType) {
        if (!StringUtils.hasText(displayType)) {
            return "ALL";
        }
        String dt = displayType.trim().toUpperCase();
        if ("DIFF".equals(dt) || "DIFFERENCE".equals(dt)) {
            return "VARIANCE";
        }
        return dt;
    }

    public static BigDecimal firstNonZero(BigDecimal... values) {
        if (values == null) {
            return BigDecimal.ZERO;
        }
        return Arrays.stream(values)
                .filter(v -> v != null && v.signum() != 0)
                .findFirst()
                .orElse(BigDecimal.ZERO);
    }

    public static CashBalanceBreakdownDTO extractActualBalanceBreakdown(Map<String, CashflowForecastHistory> map, String prefix) {
        if (map == null || map.isEmpty()) {
            return CashBalanceBreakdownDTO.builder().build();
        }
        return CashBalanceBreakdownDTO.builder()
                .totalAmount(getActualAmountOrDefault(map.get(prefix + "_BALANCE")))
                .cashAmount(getActualAmountOrDefault(map.get(prefix + "_CASH")))
                .bankAmount(getActualAmountOrDefault(map.get(prefix + "_BANK")))
                .depositAmount(getActualAmountOrDefault(map.get(prefix + "_DEPOSIT")))
                .build();
    }

    private static BigDecimal getActualAmountOrDefault(CashflowForecastHistory h) {
        return h != null && h.getActualAmount() != null ? h.getActualAmount() : BigDecimal.ZERO;
    }

    public record ResolvedDateRange(YearMonth startYm, YearMonth endYm, boolean hasCustomDateRange, int reportYear) {}

    public static ResolvedDateRange resolveDateRange(String fromDate, String toDate, Integer year) {
        int defaultYear = (year != null && year >= 1900) ? year : LocalDate.now(VN_ZONE).getYear();
        YearMonth parsedFrom = parseYearMonthSafely(fromDate);
        YearMonth parsedTo = parseYearMonthSafely(toDate);
        boolean hasCustomDateRange = (parsedFrom != null || parsedTo != null);

        YearMonth startYm;
        YearMonth endYm;
        int reportYear = defaultYear;
        if (hasCustomDateRange) {
            startYm = parsedFrom != null ? parsedFrom : YearMonth.of(reportYear, 1);
            endYm = parsedTo != null ? parsedTo : YearMonth.of(startYm.getYear(), 12);
            if (startYm.isAfter(endYm)) {
                YearMonth temp = startYm;
                startYm = endYm;
                endYm = temp;
            }
            reportYear = startYm.getYear();
        } else {
            startYm = YearMonth.of(reportYear, 1);
            endYm = YearMonth.of(reportYear, 12);
        }
        return new ResolvedDateRange(startYm, endYm, hasCustomDateRange, reportYear);
    }

    public static Instant toMonthStartInstant(YearMonth ym) {
        if (ym == null) {
            return null;
        }
        return ym.atDay(1).atStartOfDay(VN_ZONE).toInstant();
    }

    public static Instant toMonthEndInstant(YearMonth ym) {
        if (ym == null) {
            return null;
        }
        return ym.atEndOfMonth().atTime(23, 59, 59, 999999999).atZone(VN_ZONE).toInstant();
    }

    public static int resolveCurrentMonth(Integer reqCurrentMonth, int reportYear) {
        if (reqCurrentMonth != null && reqCurrentMonth >= 1 && reqCurrentMonth <= 12) {
            return reqCurrentMonth;
        }
        LocalDate today = LocalDate.now(VN_ZONE);
        if (today.getYear() == reportYear) {
            return today.getMonthValue();
        }
        return 6;
    }
}
