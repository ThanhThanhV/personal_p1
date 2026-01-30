package com.xdp.erp.accounting.utils;

import com.xdp.lib.utils.DateUtil;
import org.apache.commons.lang.StringUtils;

import java.text.DateFormat;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;

public class DateTimeUtils extends DateUtil {
    public static final String FORMAT = "yyyy-MM-dd'T'HH:mm:ssZ";
    public static final String FORMAT_2 = "yyyy-MM-dd HH:mm:ss";
    public static final String FORMAT_3 = "yyyy/MM/dd";
    public static final String FORMAT_4 = "dd/MM/yyyy";

    public static Date minDate() {
        try {
            String MIN_DATE = "1000-01-01T00:00:00+0700";
            return DateUtil.toDate(MIN_DATE, FORMAT);
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    public static Date maxDate() {
        try {
            String MAX_DATE = "9999-12-31T00:00:00+0700";

            return DateUtil.toDate(MAX_DATE, FORMAT);
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    public static Date plusDay(Date date, int days) {
        Calendar calendar = Calendar.getInstance();
        calendar.setTime(date);
        calendar.add(Calendar.DATE, days);
        return calendar.getTime();
    }

    public static Date getStartOfDate(Date date) {
        Calendar cal = Calendar.getInstance();
        cal.setTime(date);
        int year = cal.get(Calendar.YEAR);
        int month = cal.get(Calendar.MONTH);
        int day = cal.get(Calendar.DATE);
        cal.set(year, month, day, 0, 0, 0);
        return cal.getTime();
    }

    public static Date getEndOfDate(Date date) {
        Calendar cal = Calendar.getInstance();
        cal.setTime(date);
        int year = cal.get(Calendar.YEAR);
        int month = cal.get(Calendar.MONTH);
        int day = cal.get(Calendar.DATE);
        cal.set(year, month, day, 23, 59, 59);
        return cal.getTime();
    }

    public static Date normalizeFromDate(Date fromDate) {
        if (fromDate == null) {
            return null;
        }
        Calendar cal = Calendar.getInstance();
        cal.setTime(fromDate);
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return cal.getTime();
    }

    /**
     * Exclusive end date
     * Ví dụ: toDate = 2026-01-29
     * return = 2026-01-30 00:00:00.000
     */
    public static Date normalizeToDateExclusive(Date toDate) {
        if (toDate == null) {
            return null;
        }
        Calendar cal = Calendar.getInstance();
        cal.setTime(toDate);
        cal.add(Calendar.DAY_OF_MONTH, 1);
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return cal.getTime();
    }

    public static String convertDateToString(Date date, String pattern) {
        try {
            DateFormat dateFormat = new SimpleDateFormat(pattern);
            if (date == null || StringUtils.isEmpty(pattern)) {
                return null;
            }
            Calendar calendar = Calendar.getInstance();
            calendar.setTime(date);
            return dateFormat.format(calendar.getTime());
        } catch (Exception e) {
            return null;
        }
    }

    public static int convertDateToMonth(Date date, String param) {
        int month = 0;
        if (date != null) {
            Calendar cal = Calendar.getInstance();
            cal.setTime(date);
            SimpleDateFormat monthDate = new SimpleDateFormat(param);
            month = Integer.parseInt(monthDate.format(cal.getTime()));
        }
        return month;
    }

    public static List<Date> parseDate(Date fromDate, Date toDate) {
        List<Date> result = new ArrayList<>();
        if (fromDate.after(toDate)) return result;
        while (fromDate.compareTo(toDate) <= 0) {
            result.add(fromDate);
            fromDate = plusDay(fromDate, 1);
        }
        return result;
    }

    public static Date toDate(String dateStr, String pattern) {
        try {
            SimpleDateFormat dateFormat = new SimpleDateFormat(pattern);
            return dateFormat.parse(dateStr);
        } catch (Exception e) {
            return null;
        }
    }

    public static boolean afterOrEqual(Date date1, Date date2) {
        return !date1.before(date2);
    }

    public static boolean beforeOrEqual(Date date1, Date date2) {
        return !date1.after(date2);
    }

    public static Date addMonth(Date date, int quantity) {
        try {
            Calendar calendar = Calendar.getInstance();
            if (date != null) {
                calendar.setTime(date);
            }
            calendar.add(Calendar.MONTH, quantity);
            return calendar.getTime();
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    public static List<Date> parseDateByMonth(Date fromDate, Date toDate) {
        List<Date> result = new ArrayList<>();
        if (fromDate.after(toDate)) {
            return result;
        }
        while ((fromDate != null ? fromDate.compareTo(toDate) : 0) <= 0) {
            fromDate = getStartOfDate(fromDate);
            String stringDate = formatDate(fromDate, FORMAT_2);
            Date formatDate = toDate(stringDate, FORMAT_2);
            result.add(formatDate);
            fromDate = addMonth(fromDate, 1);
        }
        return result;
    }

    public static Date truncMonth(Date date) {
        Calendar cal = Calendar.getInstance();
        cal.setTime(date);
        cal.setTimeZone(TimeZone.getTimeZone(DEFAULT_ZONE));
        cal.set(Calendar.DATE, 01);
        cal.set(Calendar.MILLISECOND, 000);
        cal.set(Calendar.SECOND, 00);
        cal.set(Calendar.MINUTE, 00);
        cal.set(Calendar.HOUR_OF_DAY, 00);
        return cal.getTime();
    }

    public static Date getLastDayOfMonth(Date date) {
        Calendar cal = Calendar.getInstance();
        cal.setTime(date);
        cal.setTimeZone(TimeZone.getTimeZone(DEFAULT_ZONE));
        cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH));
        cal.set(Calendar.MILLISECOND, 999);
        cal.set(Calendar.SECOND, 59);
        cal.set(Calendar.MINUTE, 59);
        cal.set(Calendar.HOUR_OF_DAY, 23);
        return cal.getTime();
    }

    public static Date convertStringToDate(String dateStr,String DATE_FORMAT) {
        // Khởi tạo SimpleDateFormat với định dạng đã cho
        SimpleDateFormat sdf = new SimpleDateFormat(DATE_FORMAT);
        try {
            // Chuyển đổi chuỗi sang Date
            return sdf.parse(dateStr);
        } catch (ParseException e) {
            // Xử lý ngoại lệ nếu chuỗi không đúng định dạng
            e.printStackTrace();
            return null;
        }
    }

    public static LocalDate convertToLocalDate(Date date) {
        return date.toInstant()
                .atZone(ZoneId.systemDefault())
                .toLocalDate();
    }

    public static int getMonthValueFromDate(Date date) {
        Instant instant = date.toInstant();
        LocalDate localDate = instant.atZone(ZoneId.systemDefault()).toLocalDate();
        return localDate.getMonthValue();
    }

    public static String formatDate(Date date, String pattern) {
        DateFormat dateFormat = new SimpleDateFormat(pattern);
        return dateFormat.format(date);
    }

    public static String getDateTimeNow() {
        DateTimeFormatter dateTimeFormatter = DateTimeFormatter.ofPattern(DateTimeUtils.FORMAT_4);
        return LocalDateTime.now().format(dateTimeFormatter);
    }
}
