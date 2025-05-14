package com.xdp.erp.accounting.utils;

import org.springframework.util.ObjectUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;

public class FormatMoney {
    public static Object formatValue(Object value) {
        if (ObjectUtils.isEmpty(value)) {
            return null;
        }
        DecimalFormat df = new DecimalFormat("#,###");
        df.setGroupingUsed(true); // đảm bảo có dấu phẩy ngăn cách

        if (value instanceof BigDecimal) {
            BigDecimal decimal = ((BigDecimal) value).setScale(0, RoundingMode.DOWN);
            if (decimal.compareTo(BigDecimal.ZERO) == 0) {
                return null;
            }
            return df.format(decimal);
        } else if (value instanceof Number) {
            double doubleVal = ((Number) value).doubleValue();
            long longVal = (long) Math.floor(doubleVal);
            if (longVal == 0) {
                return null;
            }
            return df.format(longVal);
        }
        return value;
    }

}
