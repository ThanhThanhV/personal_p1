package com.xdp.erp.accounting.utils;

import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class ENumberUtils {
    public static BigDecimal roundUp(int scale, final BigDecimal numb) {
        return numb.setScale(scale, RoundingMode.HALF_UP);
    }
    public static String formatAmount(BigDecimal amount) {
        if (ObjectUtils.isEmpty(amount)) {
            return StringUtils.EMPTY;
        }
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.GERMANY);
        symbols.setGroupingSeparator('.');
        symbols.setDecimalSeparator(',');

        String pattern = "#,##0.##";
        DecimalFormat decimalFormat = new DecimalFormat(pattern, symbols);

        return decimalFormat.format(amount);
    }

    public static BigDecimal sum(List<Long> ids, Map<Long, BigDecimal> map) {
        return ids.stream()
                .map(id -> map.getOrDefault(id, BigDecimal.ZERO))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public static Double percent(BigDecimal part, BigDecimal total) {
        if (total == null || total.compareTo(BigDecimal.ZERO) == 0) return 0.0;
        return part.multiply(BigDecimal.valueOf(100))
                .divide(total, 2, RoundingMode.HALF_UP).doubleValue();
    }

    public static Double diffRate(BigDecimal diff, BigDecimal pre) {
        if (pre == null || pre.compareTo(BigDecimal.ZERO) == 0)
            return diff.compareTo(BigDecimal.ZERO) > 0 ? 100.0 : 0.0;

        return diff.multiply(BigDecimal.valueOf(100))
                .divide(pre, 2, RoundingMode.HALF_UP).doubleValue();
    }
}
