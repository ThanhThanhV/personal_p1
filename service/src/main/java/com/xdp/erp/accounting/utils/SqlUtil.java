package com.xdp.erp.accounting.utils;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Date;

public class SqlUtil {

    public static String processSearchString(String searchString){
        var string = searchString.replaceAll("_" , "\\\\_" );
        return string;
    }

    public static Long toLong(Object value) {
        if (value == null) return null;
        return Long.parseLong(value.toString());
    }

    public static Integer toInteger(Object value) {
        if (value == null) return null;
        return Integer.parseInt(value.toString());
    }

    public static BigDecimal toBigDecimal(Object value) {
        if (value == null) return null;
        if (value instanceof BigDecimal) return (BigDecimal) value;
        return new BigDecimal(value.toString());
    }

    public static Instant toInstant(Object value) {
        if (value == null) return null;
        if (value instanceof Instant) return (Instant) value;
        if (value instanceof Date) return ((Date) value).toInstant();
        return Instant.parse(value.toString());
    }

}
