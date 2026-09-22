package com.xdp.erp.accounting.utils;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.LongNode;
import com.fasterxml.jackson.databind.node.TextNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Unit Tests for DateTimeUtils")
class DateTimeUtilsTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    @DisplayName("Should return start of today in system timezone")
    void testGetTodayStartInstant() {
        Instant todayDefault = DateTimeUtils.getTodayStartInstant();
        assertNotNull(todayDefault);
        LocalDate expectedToday = LocalDate.now();
        assertEquals(expectedToday.atStartOfDay(DateTimeUtils.DEFAULT_ZONE).toInstant(), todayDefault);
    }

    @Test
    @DisplayName("Should parse Instant from text formats correctly")
    void testParseInstantString() {
        assertNull(DateTimeUtils.parseInstant((String) null));
        assertNull(DateTimeUtils.parseInstant(""));
        assertNull(DateTimeUtils.parseInstant("   "));
        assertNull(DateTimeUtils.parseInstant("#"));

        // ISO instant
        Instant iso = DateTimeUtils.parseInstant("2026-09-16T10:00:00Z");
        assertNotNull(iso);
        assertEquals(Instant.parse("2026-09-16T10:00:00Z"), iso);

        // SCM ISO with timezone offset
        Instant scm = DateTimeUtils.parseInstant("2026-09-16T10:00:00+0700");
        assertNotNull(scm);

        // Standard LocalDate string
        Instant ld = DateTimeUtils.parseInstant("2026-09-16");
        assertNotNull(ld);

        // Slash-formatted LocalDate string (FORMAT_3)
        Instant ldSlash = DateTimeUtils.parseInstant("2026/09/16");
        assertNotNull(ldSlash);
    }

    @Test
    @DisplayName("Should parse Instant from JsonNode (number and text)")
    void testParseInstantJsonNode() {
        assertNull(DateTimeUtils.parseInstant((com.fasterxml.jackson.databind.JsonNode) null));

        long millis = 1758000000000L;
        Instant fromNum = DateTimeUtils.parseInstant(new LongNode(millis));
        assertEquals(Instant.ofEpochMilli(millis), fromNum);

        Instant fromText = DateTimeUtils.parseInstant(new TextNode("2026-09-16T10:00:00Z"));
        assertEquals(Instant.parse("2026-09-16T10:00:00Z"), fromText);
    }

    @Test
    @DisplayName("Should format Instant to SCM RFC-822 string")
    void testFormatScmDateTime() {
        assertNull(DateTimeUtils.formatScmDateTime(null));

        Instant now = Instant.parse("2026-09-16T03:00:00Z");
        String formatted = DateTimeUtils.formatScmDateTime(now);
        assertNotNull(formatted);
        assertTrue(formatted.contains("2026-09-16T10:00:00+0700"));
    }

    @Test
    @DisplayName("Should parse YearMonth MM/yyyy correctly")
    void testParseYearMonth() {
        assertNull(DateTimeUtils.parseYearMonth(null));
        assertNull(DateTimeUtils.parseYearMonth(""));
        assertNull(DateTimeUtils.parseYearMonth("invalid"));
        assertNull(DateTimeUtils.parseYearMonth("13/2026"));

        YearMonth ym = DateTimeUtils.parseYearMonth("09/2026");
        assertNotNull(ym);
        assertEquals(YearMonth.of(2026, 9), ym);
    }
}
