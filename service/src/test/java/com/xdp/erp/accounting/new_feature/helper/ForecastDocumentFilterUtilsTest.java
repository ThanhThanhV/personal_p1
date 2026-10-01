package com.xdp.erp.accounting.new_feature.helper;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Unit Tests for ForecastDocumentFilterUtils")
class ForecastDocumentFilterUtilsTest {

    @Test
    @DisplayName("Should check document exclusion correctly")
    void testIsExcluded() {
        assertFalse(ForecastDocumentFilterUtils.isExcluded("DOC-01", "1", null, null));
        assertFalse(ForecastDocumentFilterUtils.isExcluded("DOC-01", "1", Set.of("doc-02"), Set.of("2")));

        assertTrue(ForecastDocumentFilterUtils.isExcluded("DOC-01", "1", Set.of("doc-01"), Set.of("2")));
        assertTrue(ForecastDocumentFilterUtils.isExcluded("DOC-01", "1", Set.of("DOC-01"), Set.of("2")));
        assertTrue(ForecastDocumentFilterUtils.isExcluded("doc-01", "1", Set.of("DOC-01"), Set.of("2")));
        assertTrue(ForecastDocumentFilterUtils.isExcluded("DOC-01", "1", Set.of("doc-02"), Set.of("1")));
    }

    @Test
    @DisplayName("Should check document approval and cancel status")
    void testIsApprovedAndNotCancelled() {
        assertTrue(ForecastDocumentFilterUtils.isApprovedAndNotCancelled(3, 0));
        assertTrue(ForecastDocumentFilterUtils.isApprovedAndNotCancelled(3, null));

        assertFalse(ForecastDocumentFilterUtils.isApprovedAndNotCancelled(1, 0)); // draft
        assertFalse(ForecastDocumentFilterUtils.isApprovedAndNotCancelled(2, 0)); // waiting
        assertFalse(ForecastDocumentFilterUtils.isApprovedAndNotCancelled(3, 1)); // cancelled
        assertTrue(ForecastDocumentFilterUtils.isApprovedAndNotCancelled(null, 0)); // legacy null transStage is allowed
    }

    @Test
    @DisplayName("Should check payment block or clearing")
    void testIsBlockedOrClearing() {
        assertFalse(ForecastDocumentFilterUtils.isBlockedOrClearing(false, false));
        assertFalse(ForecastDocumentFilterUtils.isBlockedOrClearing(null, null));

        assertTrue(ForecastDocumentFilterUtils.isBlockedOrClearing(true, false));
        assertTrue(ForecastDocumentFilterUtils.isBlockedOrClearing(false, true));
        assertTrue(ForecastDocumentFilterUtils.isBlockedOrClearing(true, true));
    }

    @Test
    @DisplayName("Should validate invoice doc type")
    void testIsValidInvoiceDocType() {
        assertTrue(ForecastDocumentFilterUtils.isValidInvoiceDocType(null));
        assertTrue(ForecastDocumentFilterUtils.isValidInvoiceDocType(1));
        assertTrue(ForecastDocumentFilterUtils.isValidInvoiceDocType(5));

        assertFalse(ForecastDocumentFilterUtils.isValidInvoiceDocType(2));
        assertFalse(ForecastDocumentFilterUtils.isValidInvoiceDocType(3));
    }

    @Test
    @DisplayName("Should resolve invoice forecast date cascade")
    void testResolveInvoiceForecastDate() {
        Instant due = Instant.now().plus(10, ChronoUnit.DAYS);
        Instant baseline = Instant.now().plus(5, ChronoUnit.DAYS);
        Instant posting = Instant.now();
        Instant doc = Instant.now().minus(2, ChronoUnit.DAYS);
        Instant create = Instant.now().minus(5, ChronoUnit.DAYS);

        // Due date has highest priority
        assertEquals(due, ForecastDocumentFilterUtils.resolveInvoiceForecastDate(due, baseline, posting, doc, create));
        // Fallback to baseline
        assertEquals(baseline, ForecastDocumentFilterUtils.resolveInvoiceForecastDate(null, baseline, posting, doc, create));
        // Fallback to posting
        assertEquals(posting, ForecastDocumentFilterUtils.resolveInvoiceForecastDate(null, null, posting, doc, create));
        // Fallback to doc
        assertEquals(doc, ForecastDocumentFilterUtils.resolveInvoiceForecastDate(null, null, null, doc, create));
        // Fallback to create
        assertEquals(create, ForecastDocumentFilterUtils.resolveInvoiceForecastDate(null, null, null, null, create));
        // Null when all null
        assertNull(ForecastDocumentFilterUtils.resolveInvoiceForecastDate(null, null, null, null, null));
    }

    @Test
    @DisplayName("Should evaluate forecast date with overdue and roll-forward")
    void testEvaluateForecastDate() {
        Instant today = Instant.parse("2026-09-16T00:00:00Z");
        Instant fromDate = Instant.parse("2026-09-01T00:00:00Z");
        Instant toDate = Instant.parse("2026-09-30T00:00:00Z");

        // Null raw date -> return effectiveDate null, overdue false
        ForecastDocumentFilterUtils.DateEvaluationResult nullResult =
                ForecastDocumentFilterUtils.evaluateForecastDate(null, fromDate, toDate, true, today);
        assertNotNull(nullResult);
        assertNull(nullResult.getEffectiveDate());
        assertFalse(nullResult.isOverdue());

        // In-range, not overdue
        Instant normalDate = Instant.parse("2026-09-20T00:00:00Z");
        ForecastDocumentFilterUtils.DateEvaluationResult normalResult =
                ForecastDocumentFilterUtils.evaluateForecastDate(normalDate, fromDate, toDate, false, today);
        assertNotNull(normalResult);
        assertEquals(normalDate, normalResult.getEffectiveDate());
        assertFalse(normalResult.isOverdue());

        // In-range, overdue (due date < today but within [fromDate, toDate]) -> retained directly with overdue = true even when includeOverdue = false
        Instant inRangeOverdueDate = Instant.parse("2026-09-10T00:00:00Z");
        ForecastDocumentFilterUtils.DateEvaluationResult inRangeOverdueResult =
                ForecastDocumentFilterUtils.evaluateForecastDate(inRangeOverdueDate, fromDate, toDate, false, today);
        assertNotNull(inRangeOverdueResult);
        assertEquals(inRangeOverdueDate, inRangeOverdueResult.getEffectiveDate());
        assertTrue(inRangeOverdueResult.isOverdue());

        // Overdue date before fromDate, includeOverdue = false -> excluded (null)
        Instant overdueDate = Instant.parse("2026-08-15T00:00:00Z");
        assertNull(ForecastDocumentFilterUtils.evaluateForecastDate(overdueDate, fromDate, toDate, false, today));

        // Overdue date, includeOverdue = true -> roll forward to fromDate
        ForecastDocumentFilterUtils.DateEvaluationResult overdueRolled =
                ForecastDocumentFilterUtils.evaluateForecastDate(overdueDate, fromDate, toDate, true, today);
        assertNotNull(overdueRolled);
        assertEquals(fromDate, overdueRolled.getEffectiveDate());
        assertTrue(overdueRolled.isOverdue());

        // After toDate -> excluded
        Instant futureDate = Instant.parse("2026-10-15T00:00:00Z");
        assertNull(ForecastDocumentFilterUtils.evaluateForecastDate(futureDate, fromDate, toDate, true, today));

        // Non-overdue date before fromDate -> excluded (null)
        Instant nonOverdueBeforeFromDate = Instant.parse("2026-09-10T00:00:00Z");
        Instant futureFromDate = Instant.parse("2026-09-15T00:00:00Z");
        Instant futureToDate = Instant.parse("2026-09-30T00:00:00Z");
        Instant pastToday = Instant.parse("2026-09-01T00:00:00Z");
        assertNull(ForecastDocumentFilterUtils.evaluateForecastDate(nonOverdueBeforeFromDate, futureFromDate, futureToDate, true, pastToday));
    }

    @Test
    @DisplayName("Should calculate remaining amount with partial pro-ration")
    void testCalculateRemainingAmount() {
        BigDecimal total = BigDecimal.valueOf(1000);
        BigDecimal paid = BigDecimal.valueOf(400);

        // Full match (no matchedDetailAmount)
        assertEquals(BigDecimal.valueOf(600), ForecastDocumentFilterUtils.calculateRemainingAmount(total, paid, BigDecimal.ZERO));

        // Partial match (matchedDetailAmount = 500 out of 1000)
        // Pro-rated paid = 400 * 500 / 1000 = 200 -> remaining = 500 - 200 = 300
        BigDecimal partial = ForecastDocumentFilterUtils.calculateRemainingAmount(total, paid, BigDecimal.valueOf(500));
        assertEquals(0, new BigDecimal("300.00").compareTo(partial));

        // When paid = 0, remaining equals matchedDetailAmount
        assertEquals(BigDecimal.valueOf(500), ForecastDocumentFilterUtils.calculateRemainingAmount(BigDecimal.valueOf(1000), BigDecimal.ZERO, BigDecimal.valueOf(500)));
    }

    @Test
    @DisplayName("Should apply adjustment decrease and negative amounts")
    void testApplyAdjustmentDecrease() {
        // Standard invoice (postingType = 1): positive kept, <= 0 returns null
        assertEquals(BigDecimal.valueOf(100), ForecastDocumentFilterUtils.applyAdjustmentDecrease(BigDecimal.valueOf(100), 1));
        assertNull(ForecastDocumentFilterUtils.applyAdjustmentDecrease(BigDecimal.ZERO, 1));
        assertNull(ForecastDocumentFilterUtils.applyAdjustmentDecrease(BigDecimal.valueOf(-50), 1));

        // Adjustment decrease (postingType = 2 or 3): positive is negated, negative kept negative
        assertEquals(BigDecimal.valueOf(-100), ForecastDocumentFilterUtils.applyAdjustmentDecrease(BigDecimal.valueOf(100), 2));
        assertEquals(BigDecimal.valueOf(-100), ForecastDocumentFilterUtils.applyAdjustmentDecrease(BigDecimal.valueOf(100), 3));
        assertEquals(BigDecimal.valueOf(-50), ForecastDocumentFilterUtils.applyAdjustmentDecrease(BigDecimal.valueOf(-50), 2));
    }

    @Test
    @DisplayName("Should match keyword across documentNo, description, and code")
    void testMatchesKeyword() {
        assertTrue(ForecastDocumentFilterUtils.matchesKeyword(null, "DOC", "DESC", "CODE"));
        assertTrue(ForecastDocumentFilterUtils.matchesKeyword("", "DOC", "DESC", "CODE"));

        assertTrue(ForecastDocumentFilterUtils.matchesKeyword("inv", "INV-001", "Payment", "CODE"));
        assertTrue(ForecastDocumentFilterUtils.matchesKeyword("pay", "INV-001", "Payment", "CODE"));
        assertTrue(ForecastDocumentFilterUtils.matchesKeyword("cod", "INV-001", "Payment", "CODE"));

        assertFalse(ForecastDocumentFilterUtils.matchesKeyword("notFound", "INV-001", "Payment", "CODE"));
    }
}
