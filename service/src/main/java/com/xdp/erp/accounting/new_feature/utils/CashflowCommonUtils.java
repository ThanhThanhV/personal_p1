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
import lombok.extern.slf4j.Slf4j;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.*;
import java.util.stream.Collectors;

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
        return "OPENING_BALANCE".equals(rowKey)
                || "NET_CASHFLOW".equals(rowKey)
                || "CLOSING_BALANCE".equals(rowKey);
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
}
