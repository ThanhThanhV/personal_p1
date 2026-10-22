package com.xdp.erp.accounting.utils;

import com.fasterxml.jackson.databind.JsonNode;
import org.apache.commons.lang3.StringUtils;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

public class DateTimeUtils {

    public static final String FORMAT = "yyyy-MM-dd'T'HH:mm:ssZ";
    public static final String FORMAT_2 = "yyyy-MM-dd HH:mm:ss";
    public static final String FORMAT_3 = "yyyy/MM/dd";
    public static final String FORMAT_4 = "dd/MM/yyyy";

    public static final ZoneId DEFAULT_ZONE = ZoneId.systemDefault();

    public static Instant minDate() {
        return ZonedDateTime.of(
                1000, 1, 1,
                0, 0, 0, 0,
                DEFAULT_ZONE
        ).toInstant();
    }

    public static Instant maxDate() {
        return ZonedDateTime.of(
                9999, 12, 31,
                23, 59, 59, 999_000_000,
                DEFAULT_ZONE
        ).toInstant();
    }

    public static Instant plusDay(Instant instant, int days) {
        if (instant == null) {
            return null;
        }
        return instant.plus(days, ChronoUnit.DAYS);
    }

    public static Instant getStartOfDate(Instant instant) {
        return instant.atZone(DEFAULT_ZONE)
                .toLocalDate()
                .atStartOfDay(DEFAULT_ZONE)
                .toInstant();
    }

    public static Instant getEndOfDate(Instant instant) {
        return instant.atZone(DEFAULT_ZONE)
                .toLocalDate()
                .atTime(LocalTime.MAX)
                .atZone(DEFAULT_ZONE)
                .toInstant();
    }

    public static Instant normalizeFromDate(Instant fromDate) {
        if (fromDate == null) {
            return null;
        }

        return fromDate.atZone(DEFAULT_ZONE)
                .toLocalDate()
                .atStartOfDay(DEFAULT_ZONE)
                .toInstant();
    }

    /**
     * Exclusive end date
     * Ví dụ:
     * toDate = 2026-01-29
     * return = 2026-01-30 00:00:00
     */
    public static Instant normalizeToDateExclusive(Instant toDate) {
        if (toDate == null) {
            return null;
        }

        return toDate.atZone(DEFAULT_ZONE)
                .toLocalDate()
                .atTime(23, 59, 59, 999_000_000)
                .atZone(DEFAULT_ZONE)
                .toInstant();
    }

    public static String convertDateToString(Instant instant, String pattern) {
        if (instant == null || StringUtils.isEmpty(pattern)) {
            return null;
        }

        DateTimeFormatter formatter = DateTimeFormatter.ofPattern(pattern);

        return instant.atZone(DEFAULT_ZONE)
                .format(formatter);
    }

    public static int convertDateToMonth(Instant instant, String pattern) {
        if (instant == null) {
            return 0;
        }

        DateTimeFormatter formatter = DateTimeFormatter.ofPattern(pattern);

        return Integer.parseInt(
                instant.atZone(DEFAULT_ZONE).format(formatter)
        );
    }

    public static List<Instant> parseDate(Instant fromDate, Instant toDate) {
        List<Instant> result = new ArrayList<>();

        if (fromDate.isAfter(toDate)) {
            return result;
        }

        while (!fromDate.isAfter(toDate)) {
            result.add(fromDate);
            fromDate = plusDay(fromDate, 1);
        }

        return result;
    }

    public static Instant toDate(String dateStr, String pattern) {
        try {
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern(pattern);

            LocalDateTime localDateTime =
                    LocalDateTime.parse(dateStr, formatter);

            return localDateTime.atZone(DEFAULT_ZONE).toInstant();

        } catch (Exception e) {
            return null;
        }
    }

    public static boolean afterOrEqual(Instant date1, Instant date2) {
        return !date1.isBefore(date2);
    }

    public static boolean beforeOrEqual(Instant date1, Instant date2) {
        return !date1.isAfter(date2);
    }

    public static Instant addMonths(Instant instant, int quantity) {
        if (instant == null) {
            return null;
        }

        return instant.atZone(DEFAULT_ZONE)
                .plusMonths(quantity)
                .toInstant();
    }

    public static List<Instant> parseDateByMonth(
            Instant fromDate,
            Instant toDate
    ) {

        List<Instant> result = new ArrayList<>();

        if (fromDate.isAfter(toDate)) {
            return result;
        }

        while (!fromDate.isAfter(toDate)) {

            fromDate = getStartOfDate(fromDate);

            result.add(fromDate);

            fromDate = addMonths(fromDate, 1);
        }

        return result;
    }

    public static Instant truncMonth(Instant instant) {

        return instant.atZone(DEFAULT_ZONE)
                .withDayOfMonth(1)
                .toLocalDate()
                .atStartOfDay(DEFAULT_ZONE)
                .toInstant();
    }

    public static Instant getLastDayOfMonth(Instant instant) {

        ZonedDateTime zonedDateTime = instant.atZone(DEFAULT_ZONE);

        return zonedDateTime
                .withDayOfMonth(
                        zonedDateTime.toLocalDate().lengthOfMonth()
                )
                .with(LocalTime.MAX)
                .toInstant();
    }

    public static Instant convertStringToDate(
            String dateStr,
            String dateFormat
    ) {

        try {

            DateTimeFormatter formatter =
                    DateTimeFormatter.ofPattern(dateFormat);

            LocalDate localDate =
                    LocalDate.parse(dateStr, formatter);

            return localDate.atStartOfDay(DEFAULT_ZONE).toInstant();

        } catch (Exception e) {
            return null;
        }
    }

    public static LocalDate convertToLocalDate(Instant instant) {

        return instant.atZone(DEFAULT_ZONE)
                .toLocalDate();
    }

    public static int getMonthValueFromDate(Instant instant) {

        return instant.atZone(DEFAULT_ZONE)
                .getMonthValue();
    }

    public static String formatDate(Instant instant, String pattern) {

        DateTimeFormatter formatter =
                DateTimeFormatter.ofPattern(pattern);

        return instant.atZone(DEFAULT_ZONE)
                .format(formatter);
    }

    public static String getDateTimeNow() {

        DateTimeFormatter formatter =
                DateTimeFormatter.ofPattern(FORMAT_4);

        return LocalDateTime.now().format(formatter);
    }

    /** Múi giờ từ header tz của FE (vd Asia/Bangkok); trống hoặc sai định dạng thì dùng múi giờ server. */
    public static ZoneId resolveZone(String tz) {
        if (tz == null || tz.isBlank()) {
            return DEFAULT_ZONE;
        }
        try {
            return ZoneId.of(tz.trim());
        } catch (DateTimeException e) {
            return DEFAULT_ZONE;
        }
    }

    /** Ngày dạng yyyy/MM/dd -> đầu ngày theo múi giờ zone. */
    public static Instant convertStringToInstant(String date, ZoneId zone) {
        if (date != null && !date.isBlank()) {
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern(FORMAT_3);
            return LocalDate.parse(date, formatter)
                    .atStartOfDay(zone == null ? DEFAULT_ZONE : zone)
                    .toInstant();
        }
        return null;
    }

    public static Instant convertStringToInstant(String date) {
        if (date != null && !date.isBlank()) {
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern(FORMAT_3);
            return LocalDate.parse(date, formatter)
                    .atStartOfDay(DEFAULT_ZONE)
                    .toInstant();
        }
        return null;
    }

    public static Instant toEndOfDayInstant(String dateStr, String pattern, ZoneId zoneId) {
        if (dateStr == null || dateStr.isBlank()) {
            return null;
        }

        DateTimeFormatter formatter = DateTimeFormatter.ofPattern(pattern);

        return LocalDate.parse(dateStr, formatter)
                .atTime(LocalTime.MAX)
                .atZone(zoneId)
                .toInstant();
    }

    public static Instant parseInstant(String dateStr) {
        if (StringUtils.isBlank(dateStr)) {
            return null;
        }
        try {
            return Instant.parse(dateStr);
        } catch (Exception e1) {
            try {
                DateTimeFormatter formatter = DateTimeFormatter.ofPattern(FORMAT);
                return ZonedDateTime.parse(dateStr, formatter).toInstant();
            } catch (Exception e2) {
                try {
                    DateTimeFormatter formatter2 = DateTimeFormatter.ofPattern("yyyy-MM-dd");
                    return LocalDate.parse(dateStr, formatter2).atStartOfDay(DEFAULT_ZONE).toInstant();
                } catch (Exception e3) {
                    try {
                        DateTimeFormatter formatter3 = DateTimeFormatter.ofPattern(FORMAT_3);
                        return LocalDate.parse(dateStr, formatter3).atStartOfDay(DEFAULT_ZONE).toInstant();
                    } catch (Exception e4) {
                        return null;
                    }
                }
            }
        }
    }

    public static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    public static final DateTimeFormatter SCM_DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssZ")
            .withZone(VN_ZONE);
    public static final DateTimeFormatter STANDARD_DATETIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
            .withZone(VN_ZONE);

    public static String formatScmDateTime(Instant instant) {
        if (instant == null) {
            return null;
        }
        return SCM_DATE_FORMATTER.format(instant);
    }

    public static Instant getTodayStartInstant() {
        return LocalDate.now().atStartOfDay(DEFAULT_ZONE).toInstant();
    }

    public static Instant parseInstant(JsonNode node) {
        if (node == null || node.isNull()) {
            return null;
        }
        if (node.isNumber()) {
            long val = node.asLong();
            return val > 0 ? Instant.ofEpochMilli(val) : null;
        }
        if (node.isTextual()) {
            String text = node.asText();
            if (StringUtils.isBlank(text) || "#".equals(text.trim())) {
                return null;
            }
            String clean = text.trim();
            Instant parsed = parseInstant(clean);
            if (parsed != null) {
                return parsed;
            }
            try {
                return SCM_DATE_FORMATTER.parse(clean, Instant::from);
            } catch (Exception ignored) {}
            try {
                return OffsetDateTime.parse(clean).toInstant();
            } catch (Exception ignored) {}
            try {
                return Instant.ofEpochMilli(Long.parseLong(clean));
            } catch (Exception ignored) {}
            try {
                return LocalDateTime.parse(clean, STANDARD_DATETIME_FORMATTER).atZone(VN_ZONE).toInstant();
            } catch (Exception ignored) {}
            try {
                return LocalDate.parse(clean).atStartOfDay(VN_ZONE).toInstant();
            } catch (Exception ignored) {}
            return null;
        }
        return null;
    }

    public static YearMonth parseYearMonth(String str) {
        if (str == null || str.isBlank()) {
            return null;
        }
        String[] parts = str.trim().split("/");
        if (parts.length == 2) {
            try {
                int m = Integer.parseInt(parts[0].replaceAll("[^0-9]", ""));
                int y = Integer.parseInt(parts[1].replaceAll("[^0-9]", ""));
                if (m >= 1 && m <= 12 && y >= 1900 && y <= 3000) {
                    return YearMonth.of(y, m);
                }
            } catch (Exception ignored) {}
        }
        return null;
    }

}