package com.xdp.erp.accounting.utils;

import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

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
}
