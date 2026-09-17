package com.xdp.erp.accounting.new_feature.helper;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.BooleanNode;
import com.fasterxml.jackson.databind.node.DecimalNode;
import com.fasterxml.jackson.databind.node.DoubleNode;
import com.fasterxml.jackson.databind.node.LongNode;
import com.fasterxml.jackson.databind.node.MissingNode;
import com.fasterxml.jackson.databind.node.NullNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.databind.node.TextNode;
import com.xdp.erp.accounting.repo.GlTransDetailsRepo;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.erp.accounting.utils.CommonUtils;
import com.xdp.erp.accounting.utils.DateTimeUtils;
import com.xdp.md.sdk.dto.erp.ErpAccountDTO;
import com.xdp.md.sdk.dto.erp.SetOfBookDTO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@DisplayName("Adversarial Empirical Stress Tests for Milestone 2 Helper Classes")
class HelperAdversarialStressTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    // =========================================================================
    // 1. DateTimeUtils Stress Testing
    // =========================================================================
    @Nested
    @DisplayName("DateTimeUtils Adversarial Stress Tests")
    class DateTimeUtilsStressTests {

        @Test
        @DisplayName("Malformed, blank, and malicious string inputs to parseInstant")
        void testParseInstant_MalformedAndAdversarialStrings() {
            assertNull(DateTimeUtils.parseInstant((String) null));
            assertNull(DateTimeUtils.parseInstant(""));
            assertNull(DateTimeUtils.parseInstant("   \t\r\n  "));
            assertNull(DateTimeUtils.parseInstant("#"));
            assertNull(DateTimeUtils.parseInstant("not-a-date"));
            assertNull(DateTimeUtils.parseInstant("2026.09.16")); // dot format unsupported
            assertNull(DateTimeUtils.parseInstant("2026-13-45")); // invalid month/day
            assertNull(DateTimeUtils.parseInstant("2026-99-99"));
            assertNull(DateTimeUtils.parseInstant("null"));
            assertNull(DateTimeUtils.parseInstant("undefined"));
            assertNull(DateTimeUtils.parseInstant("NaN"));
            assertNull(DateTimeUtils.parseInstant("Infinity"));
            assertNull(DateTimeUtils.parseInstant("<script>alert(1)</script>"));
            assertNull(DateTimeUtils.parseInstant("'; DROP TABLE trans; --"));

            // 2024 is a leap year -> should parse successfully with DEFAULT_ZONE
            Instant leapDay = DateTimeUtils.parseInstant("2024-02-29");
            assertNotNull(leapDay);
            assertEquals(LocalDate.of(2024, 2, 29).atStartOfDay(DateTimeUtils.DEFAULT_ZONE).toInstant(), leapDay);
        }

        @Test
        @DisplayName("Empirical Verification: getTodayStartInstant uses system default date")
        void testGetTodayStartInstant_SystemZone() {
            Instant todayDefault = DateTimeUtils.getTodayStartInstant();
            assertNotNull(todayDefault);
            assertEquals(LocalDate.now().atStartOfDay(DateTimeUtils.DEFAULT_ZONE).toInstant(), todayDefault);
        }

        @Test
        @DisplayName("JsonNode parseInstant boundary and type mismatches")
        void testParseInstant_JsonNodeAdversarial() {
            assertNull(DateTimeUtils.parseInstant((com.fasterxml.jackson.databind.JsonNode) null));
            assertNull(DateTimeUtils.parseInstant(NullNode.getInstance()));
            assertNull(DateTimeUtils.parseInstant(MissingNode.getInstance()));
            assertNull(DateTimeUtils.parseInstant(BooleanNode.TRUE));
            assertNull(DateTimeUtils.parseInstant(objectMapper.createObjectNode()));
            assertNull(DateTimeUtils.parseInstant(objectMapper.createArrayNode()));

            // Zero or negative epoch millis should yield null (uninitialized timestamps in ERP)
            assertNull(DateTimeUtils.parseInstant(new LongNode(0L)));
            assertNull(DateTimeUtils.parseInstant(new LongNode(-1000L)));

            // Positive epoch millis
            long epochMillis = 1758000000000L;
            Instant parsedFromLong = DateTimeUtils.parseInstant(new LongNode(epochMillis));
            assertEquals(Instant.ofEpochMilli(epochMillis), parsedFromLong);

            // TextNode with ISO date
            Instant parsedFromText = DateTimeUtils.parseInstant(new TextNode("2026-09-16T12:30:00Z"));
            assertEquals(Instant.parse("2026-09-16T12:30:00Z"), parsedFromText);

            // TextNode with empty/invalid string
            assertNull(DateTimeUtils.parseInstant(new TextNode("")));
            assertNull(DateTimeUtils.parseInstant(new TextNode("garbage_date")));
        }

        @Test
        @DisplayName("JsonNode parseBigDecimal extreme numbers, non-numbers and precision bounds")
        void testParseBigDecimal_EdgeCases() {
            assertNull(CommonUtils.parseBigDecimal(null));
            assertNull(CommonUtils.parseBigDecimal(NullNode.getInstance()));
            assertNull(CommonUtils.parseBigDecimal(MissingNode.getInstance()));
            assertNull(CommonUtils.parseBigDecimal(BooleanNode.TRUE));
            assertNull(CommonUtils.parseBigDecimal(objectMapper.createObjectNode()));

            // Extreme 30-digit financial precision number
            String largeAmountStr = "999999999999999999999999999.99";
            BigDecimal parsedLarge = CommonUtils.parseBigDecimal(new TextNode(largeAmountStr));
            assertNotNull(parsedLarge);
            assertEquals(new BigDecimal(largeAmountStr), parsedLarge);

            // Scientific notation
            BigDecimal sci1 = CommonUtils.parseBigDecimal(new TextNode("1.25E+6"));
            assertNotNull(sci1);
            assertEquals(0, new BigDecimal("1250000").compareTo(sci1));

            // Negative financial amount
            BigDecimal neg = CommonUtils.parseBigDecimal(new TextNode("-5000000.50"));
            assertNotNull(neg);
            assertEquals(0, new BigDecimal("-5000000.50").compareTo(neg));

            // Text with spaces
            BigDecimal spaced = CommonUtils.parseBigDecimal(new TextNode("  100000.00  "));
            assertNotNull(spaced);
            assertEquals(0, new BigDecimal("100000.00").compareTo(spaced));

            // Invalid text strings
            assertNull(CommonUtils.parseBigDecimal(new TextNode("   ")));
            assertNull(CommonUtils.parseBigDecimal(new TextNode("invalid_amount")));
        }

        @Test
        @DisplayName("Safely return null on NaN and Infinity DoubleNodes")
        void testParseBigDecimal_NanAndInfinityNodes() {
            DoubleNode nanNode = new DoubleNode(Double.NaN);
            assertNull(CommonUtils.parseBigDecimal(nanNode),
                    "Fixed: parseBigDecimal safely returns null on DoubleNode(NaN)");

            DoubleNode infNode = new DoubleNode(Double.POSITIVE_INFINITY);
            assertNull(CommonUtils.parseBigDecimal(infNode),
                    "Fixed: parseBigDecimal safely returns null on DoubleNode(Infinity)");
        }

        @Test
        @DisplayName("formatScmDateTime null and valid instants in VN timezone")
        void testFormatScmDateTime_Bounds() {
            assertNull(DateTimeUtils.formatScmDateTime(null));

            Instant modernInstant = Instant.parse("2026-09-16T03:00:00Z");
            String formatted = DateTimeUtils.formatScmDateTime(modernInstant);
            assertNotNull(formatted);
            assertEquals("2026-09-16T10:00:00+0700", formatted);
        }
    }

    // =========================================================================
    // 2. ForecastDocumentFilterUtils Stress Testing
    // =========================================================================
    @Nested
    @DisplayName("ForecastDocumentFilterUtils Adversarial Stress Tests")
    class DocumentFilterUtilsStressTests {

        @Test
        @DisplayName("Document exclusion check with nulls, empty sets, and mixed cases")
        void testIsExcluded_AdversarialCases() {
            // Nulls and empties
            assertFalse(ForecastDocumentFilterUtils.isExcluded(null, null, null, null));
            assertFalse(ForecastDocumentFilterUtils.isExcluded("DOC-1", "REF-1", Collections.emptyList(), Collections.emptyList()));

            // Matching docNo in lowercase
            assertTrue(ForecastDocumentFilterUtils.isExcluded("INV-100", null, Set.of("inv-100"), null));
            // Matching docNo with extra whitespace
            assertTrue(ForecastDocumentFilterUtils.isExcluded("  INV-100  ", null, Set.of("inv-100"), null));

            // Matching refId with original and lowercase cases
            assertTrue(ForecastDocumentFilterUtils.isExcluded(null, "REF-ABC", null, Set.of("REF-ABC")));
            assertTrue(ForecastDocumentFilterUtils.isExcluded(null, "ref-abc", null, Set.of("ref-abc")));
            assertTrue(ForecastDocumentFilterUtils.isExcluded(null, "  REF-ABC  ", null, Set.of("ref-abc")));
        }

        @Test
        @DisplayName("Verify isExcluded matches exact uppercase, lowercase, and mixed cases")
        void testIsExcluded_CaseAsymmetryFinding() {
            // refId matches uppercase set entry when refId is uppercase:
            assertTrue(ForecastDocumentFilterUtils.isExcluded(null, "REF-100", null, Set.of("REF-100")));

            // docNo with exact uppercase match now succeeds:
            boolean docNoMatched = ForecastDocumentFilterUtils.isExcluded("INV-100", null, Set.of("INV-100"), null);
            assertTrue(docNoMatched,
                    "Fixed: isExcluded matches exact uppercase excludedDocNos");

            // docNo with lowercase needle and uppercase set:
            assertTrue(ForecastDocumentFilterUtils.isExcluded("inv-100", null, Set.of("INV-100"), null));

            // docNo with uppercase needle and lowercase set:
            assertTrue(ForecastDocumentFilterUtils.isExcluded("INV-100", null, Set.of("inv-100"), null));
        }

        @Test
        @DisplayName("Approval and cancellation filtering across all transaction stages")
        void testIsApprovedAndNotCancelled_AllStages() {
            // Approved and not cancelled -> ALLOW
            assertTrue(ForecastDocumentFilterUtils.isApprovedAndNotCancelled(3, 0));
            assertTrue(ForecastDocumentFilterUtils.isApprovedAndNotCancelled(3, null)); // null cancelStatus treated as not cancelled

            // Cancelled invoices (cancelStatus != 0) -> REJECT
            assertFalse(ForecastDocumentFilterUtils.isApprovedAndNotCancelled(3, 1)); // cancelled
            assertFalse(ForecastDocumentFilterUtils.isApprovedAndNotCancelled(3, 2)); // any non-zero cancel status
            assertFalse(ForecastDocumentFilterUtils.isApprovedAndNotCancelled(null, 1)); // legacy cancelled

            // Non-approved stages (transStage != 3) -> REJECT
            assertFalse(ForecastDocumentFilterUtils.isApprovedAndNotCancelled(1, 0)); // Draft
            assertFalse(ForecastDocumentFilterUtils.isApprovedAndNotCancelled(2, 0)); // In review
            assertFalse(ForecastDocumentFilterUtils.isApprovedAndNotCancelled(4, 0)); // Rejected
            assertFalse(ForecastDocumentFilterUtils.isApprovedAndNotCancelled(99, 0)); // Unknown

            // Legacy null stage with not-cancelled -> ALLOW
            assertTrue(ForecastDocumentFilterUtils.isApprovedAndNotCancelled(null, 0));
        }

        @Test
        @DisplayName("Payment block and clearing flag permutations")
        void testIsBlockedOrClearing_AllPermutations() {
            // Neither blocked nor clearing -> eligible (returns false)
            assertFalse(ForecastDocumentFilterUtils.isBlockedOrClearing(false, false));
            assertFalse(ForecastDocumentFilterUtils.isBlockedOrClearing(null, null));
            assertFalse(ForecastDocumentFilterUtils.isBlockedOrClearing(false, null));
            assertFalse(ForecastDocumentFilterUtils.isBlockedOrClearing(null, false));

            // Payment blocked -> ineligible (returns true)
            assertTrue(ForecastDocumentFilterUtils.isBlockedOrClearing(true, false));
            assertTrue(ForecastDocumentFilterUtils.isBlockedOrClearing(true, null));

            // In clearing -> ineligible (returns true)
            assertTrue(ForecastDocumentFilterUtils.isBlockedOrClearing(false, true));
            assertTrue(ForecastDocumentFilterUtils.isBlockedOrClearing(null, true));

            // Both blocked and clearing -> ineligible (returns true)
            assertTrue(ForecastDocumentFilterUtils.isBlockedOrClearing(true, true));
        }

        @Test
        @DisplayName("Valid invoice doc types (1: standard, 5: PO/DO, null: legacy)")
        void testIsValidInvoiceDocType_Permutations() {
            assertTrue(ForecastDocumentFilterUtils.isValidInvoiceDocType(null));
            assertTrue(ForecastDocumentFilterUtils.isValidInvoiceDocType(1));
            assertTrue(ForecastDocumentFilterUtils.isValidInvoiceDocType(5));

            assertFalse(ForecastDocumentFilterUtils.isValidInvoiceDocType(0));
            assertFalse(ForecastDocumentFilterUtils.isValidInvoiceDocType(2));
            assertFalse(ForecastDocumentFilterUtils.isValidInvoiceDocType(3));
            assertFalse(ForecastDocumentFilterUtils.isValidInvoiceDocType(4));
            assertFalse(ForecastDocumentFilterUtils.isValidInvoiceDocType(-1));
        }

        @Test
        @DisplayName("Forecast date fallback cascade strict priority order")
        void testResolveInvoiceForecastDate_StrictPriority() {
            Instant due = Instant.parse("2026-09-20T00:00:00Z");
            Instant baseline = Instant.parse("2026-09-18T00:00:00Z");
            Instant posting = Instant.parse("2026-09-15T00:00:00Z");
            Instant doc = Instant.parse("2026-09-10T00:00:00Z");
            Instant create = Instant.parse("2026-09-01T00:00:00Z");

            // 1. Due date present -> due date wins over all others
            assertEquals(due, ForecastDocumentFilterUtils.resolveInvoiceForecastDate(due, baseline, posting, doc, create));

            // 2. Due date null -> baseline wins
            assertEquals(baseline, ForecastDocumentFilterUtils.resolveInvoiceForecastDate(null, baseline, posting, doc, create));

            // 3. Due & baseline null -> posting wins
            assertEquals(posting, ForecastDocumentFilterUtils.resolveInvoiceForecastDate(null, null, posting, doc, create));

            // 4. Due, baseline, posting null -> doc wins
            assertEquals(doc, ForecastDocumentFilterUtils.resolveInvoiceForecastDate(null, null, null, doc, create));

            // 5. Due, baseline, posting, doc null -> create wins
            assertEquals(create, ForecastDocumentFilterUtils.resolveInvoiceForecastDate(null, null, null, null, create));

            // 6. All null -> returns null
            assertNull(ForecastDocumentFilterUtils.resolveInvoiceForecastDate(null, null, null, null, null));
        }

        @Test
        @DisplayName("Date evaluation with overdue roll-forward and inverted date ranges")
        void testEvaluateForecastDate_AdversarialScenarios() {
            Instant today = Instant.parse("2026-09-16T00:00:00Z");
            Instant fromDate = Instant.parse("2026-09-01T00:00:00Z");
            Instant toDate = Instant.parse("2026-09-30T00:00:00Z");

            // Null raw date
            ForecastDocumentFilterUtils.DateEvaluationResult nullRes =
                    ForecastDocumentFilterUtils.evaluateForecastDate(null, fromDate, toDate, true, today);
            assertNotNull(nullRes);
            assertNull(nullRes.getEffectiveDate());
            assertFalse(nullRes.isOverdue());

            // Normal in-range date
            Instant inRange = Instant.parse("2026-09-18T00:00:00Z");
            ForecastDocumentFilterUtils.DateEvaluationResult inRangeRes =
                    ForecastDocumentFilterUtils.evaluateForecastDate(inRange, fromDate, toDate, false, today);
            assertNotNull(inRangeRes);
            assertEquals(inRange, inRangeRes.getEffectiveDate());
            assertFalse(inRangeRes.isOverdue());

            // Exactly at todayStart (boundary) -> NOT overdue
            ForecastDocumentFilterUtils.DateEvaluationResult atTodayRes =
                    ForecastDocumentFilterUtils.evaluateForecastDate(today, fromDate, toDate, false, today);
            assertNotNull(atTodayRes);
            assertFalse(atTodayRes.isOverdue());

            // Overdue date with includeOverdue = false -> EXCLUDED (returns null)
            Instant overdueDate = Instant.parse("2026-08-10T00:00:00Z");
            assertNull(ForecastDocumentFilterUtils.evaluateForecastDate(overdueDate, fromDate, toDate, false, today));

            // Overdue date with includeOverdue = true, before fromDate -> ROLLED FORWARD to fromDate
            ForecastDocumentFilterUtils.DateEvaluationResult rolledRes =
                    ForecastDocumentFilterUtils.evaluateForecastDate(overdueDate, fromDate, toDate, true, today);
            assertNotNull(rolledRes);
            assertEquals(fromDate, rolledRes.getEffectiveDate());
            assertTrue(rolledRes.isOverdue());

            // Overdue date with includeOverdue = true, but fDate is between fromDate and todayStart -> remains fDate
            Instant overdueAfterFrom = Instant.parse("2026-09-05T00:00:00Z");
            ForecastDocumentFilterUtils.DateEvaluationResult overdueBetween =
                    ForecastDocumentFilterUtils.evaluateForecastDate(overdueAfterFrom, fromDate, toDate, true, today);
            assertNotNull(overdueBetween);
            assertEquals(overdueAfterFrom, overdueBetween.getEffectiveDate());
            assertTrue(overdueBetween.isOverdue());

            // Date after toDate -> EXCLUDED
            Instant afterTo = Instant.parse("2026-10-01T00:00:00Z");
            assertNull(ForecastDocumentFilterUtils.evaluateForecastDate(afterTo, fromDate, toDate, true, today));

            // Inverted date range (fromDate > toDate) -> EXCLUDED safely
            Instant invFrom = Instant.parse("2026-09-30T00:00:00Z");
            Instant invTo = Instant.parse("2026-09-01T00:00:00Z");
            assertNull(ForecastDocumentFilterUtils.evaluateForecastDate(inRange, invFrom, invTo, true, today));

            // Non-overdue future date before fromDate (e.g. forecast next month Oct, doc due Sept 25, today Sept 16) -> EXCLUDED
            Instant nextMonthFrom = Instant.parse("2026-10-01T00:00:00Z");
            Instant nextMonthTo = Instant.parse("2026-10-31T00:00:00Z");
            Instant futureBeforeFrom = Instant.parse("2026-09-25T00:00:00Z");
            assertNull(ForecastDocumentFilterUtils.evaluateForecastDate(futureBeforeFrom, nextMonthFrom, nextMonthTo, true, today),
                    "Non-overdue document before fromDate must be excluded and not rolled forward");
        }

        @Test
        @DisplayName("Remaining amount calculation: partial pro-ration, overpayment, unpaid")
        void testCalculateRemainingAmount_AdversarialScenarios() {
            // Unpaid invoice: total = 1000, paid = 0 -> remaining = 1000
            assertEquals(BigDecimal.valueOf(1000),
                    ForecastDocumentFilterUtils.calculateRemainingAmount(BigDecimal.valueOf(1000), BigDecimal.ZERO, null));

            // Fully paid invoice: total = 1000, paid = 1000 -> remaining = 0
            assertEquals(BigDecimal.ZERO,
                    ForecastDocumentFilterUtils.calculateRemainingAmount(BigDecimal.valueOf(1000), BigDecimal.valueOf(1000), null));

            // Overpaid invoice: total = 1000, paid = 1200 -> remaining = -200
            assertEquals(BigDecimal.valueOf(-200),
                    ForecastDocumentFilterUtils.calculateRemainingAmount(BigDecimal.valueOf(1000), BigDecimal.valueOf(1200), null));

            // Partial matching with pro-ration:
            // total = 3000, paid = 1000, matchedDetail = 1500
            // proratedPaid = 1000 * 1500 / 3000 = 500 -> remaining = 1500 - 500 = 1000
            BigDecimal partial = ForecastDocumentFilterUtils.calculateRemainingAmount(
                    BigDecimal.valueOf(3000), BigDecimal.valueOf(1000), BigDecimal.valueOf(1500));
            assertEquals(0, new BigDecimal("1000.00").compareTo(partial));

            // Partial matching with fractional division rounding:
            // total = 3000, paid = 1000, matchedDetail = 1000
            // proratedPaid = 1000 * 1000 / 3000 = 333.33 -> remaining = 1000 - 333.33 = 666.67
            BigDecimal fractional = ForecastDocumentFilterUtils.calculateRemainingAmount(
                    BigDecimal.valueOf(3000), BigDecimal.valueOf(1000), BigDecimal.valueOf(1000));
            assertEquals(0, new BigDecimal("666.67").compareTo(fractional));

            // Defensive null inputs
            assertEquals(BigDecimal.ZERO, ForecastDocumentFilterUtils.calculateRemainingAmount(null, null, null));
        }

        @Test
        @DisplayName("Adjustment decrease logic: fully paid, negative amounts, decrease adjustments")
        void testApplyAdjustmentDecrease_AdversarialScenarios() {
            // Null remaining -> returns null
            assertNull(ForecastDocumentFilterUtils.applyAdjustmentDecrease(null, 1));
            assertNull(ForecastDocumentFilterUtils.applyAdjustmentDecrease(null, 2));

            // Standard invoice (postingType = 1):
            // Positive amount -> kept as positive
            assertEquals(new BigDecimal("500000"),
                    ForecastDocumentFilterUtils.applyAdjustmentDecrease(new BigDecimal("500000"), 1));

            // Fully paid invoice (remaining == 0) -> EXCLUDED (returns null)
            assertNull(ForecastDocumentFilterUtils.applyAdjustmentDecrease(BigDecimal.ZERO, 1));

            // Negative amount for standard invoice (overpaid or negative balance) -> EXCLUDED (returns null)
            assertNull(ForecastDocumentFilterUtils.applyAdjustmentDecrease(new BigDecimal("-100000"), 1));

            // Decrease adjustment invoices (postingType = 2: invert, postingType = 3: negative):
            // Positive input is negated to decrease forecast cash balance
            assertEquals(new BigDecimal("-250000"),
                    ForecastDocumentFilterUtils.applyAdjustmentDecrease(new BigDecimal("250000"), 2));
            assertEquals(new BigDecimal("-250000"),
                    ForecastDocumentFilterUtils.applyAdjustmentDecrease(new BigDecimal("250000"), 3));

            // Already negative input remains negative (not double-negated into positive)
            assertEquals(new BigDecimal("-150000"),
                    ForecastDocumentFilterUtils.applyAdjustmentDecrease(new BigDecimal("-150000"), 2));

            // Zero input for decrease adjustment returns zero
            assertEquals(BigDecimal.ZERO,
                    ForecastDocumentFilterUtils.applyAdjustmentDecrease(BigDecimal.ZERO, 2));

            // Legacy / Null postingType treated as standard invoice
            assertEquals(new BigDecimal("1000"),
                    ForecastDocumentFilterUtils.applyAdjustmentDecrease(new BigDecimal("1000"), null));
            assertNull(ForecastDocumentFilterUtils.applyAdjustmentDecrease(BigDecimal.ZERO, null));
            assertNull(ForecastDocumentFilterUtils.applyAdjustmentDecrease(new BigDecimal("-100"), null));
        }

        @Test
        @DisplayName("Keyword matching with Vietnamese accents and case-insensitivity")
        void testMatchesKeyword_AdversarialCases() {
            // Blank / null keyword matches everything
            assertTrue(ForecastDocumentFilterUtils.matchesKeyword(null, "INV-001", "Desc", "Partner"));
            assertTrue(ForecastDocumentFilterUtils.matchesKeyword("", "INV-001", "Desc", "Partner"));
            assertTrue(ForecastDocumentFilterUtils.matchesKeyword("   ", "INV-001", "Desc", "Partner"));

            // DocNo match (case-insensitive)
            assertTrue(ForecastDocumentFilterUtils.matchesKeyword("inv", "INV-2026-001", null, null));
            assertTrue(ForecastDocumentFilterUtils.matchesKeyword("2026", "INV-2026-001", null, null));

            // Description match with Vietnamese diacritics
            assertTrue(ForecastDocumentFilterUtils.matchesKeyword("hóa đơn", null, "Thanh toán hóa đơn tháng 9", null));
            assertTrue(ForecastDocumentFilterUtils.matchesKeyword("dịch vụ", null, "Chi phí dịch vụ CNTT", null));

            // Partner match
            assertTrue(ForecastDocumentFilterUtils.matchesKeyword("vinamilk", null, null, "Công ty Cổ phần Sữa Vinamilk"));

            // No match
            assertFalse(ForecastDocumentFilterUtils.matchesKeyword("fpt", "INV-001", "Chi phí", "Vinamilk"));
        }
    }

    // =========================================================================
    // 3. ForecastOrderFilterUtils Stress Testing
    // =========================================================================
    @Nested
    @DisplayName("ForecastOrderFilterUtils Adversarial Stress Tests")
    class OrderFilterUtilsStressTests {

        @Test
        @DisplayName("Order status validation: cancelled, rejected, draft, and active")
        void testIsOrderActiveAndApproved_AllStatuses() {
            assertTrue(ForecastOrderFilterUtils.isOrderActiveAndApproved(null));
            assertTrue(ForecastOrderFilterUtils.isOrderActiveAndApproved("APPROVED"));
            assertTrue(ForecastOrderFilterUtils.isOrderActiveAndApproved("COMPLETED"));
            assertTrue(ForecastOrderFilterUtils.isOrderActiveAndApproved("IN_PROGRESS"));
            assertTrue(ForecastOrderFilterUtils.isOrderActiveAndApproved("DELIVERED"));

            // Inactive statuses (case-insensitive and trimmed)
            assertFalse(ForecastOrderFilterUtils.isOrderActiveAndApproved("CANCELLED"));
            assertFalse(ForecastOrderFilterUtils.isOrderActiveAndApproved("cancelled"));
            assertFalse(ForecastOrderFilterUtils.isOrderActiveAndApproved("  Cancelled  "));
            assertFalse(ForecastOrderFilterUtils.isOrderActiveAndApproved("REJECTED"));
            assertFalse(ForecastOrderFilterUtils.isOrderActiveAndApproved("rejected"));
            assertFalse(ForecastOrderFilterUtils.isOrderActiveAndApproved("DRAFT"));
            assertFalse(ForecastOrderFilterUtils.isOrderActiveAndApproved("draft"));
        }

        @Test
        @DisplayName("Order keys extraction with whitespace, tabs, and mixed delimiters")
        void testExtractOrderKeys_ComplexDelimiters() {
            String refDoc = "PO-REF-2026";
            String orderIds = "PO-001, PO-002; PO-003 \t PO-004\nPO-005,  PO-001  ";

            Set<String> keys = ForecastOrderFilterUtils.extractOrderKeys(refDoc, orderIds);
            assertNotNull(keys);
            assertEquals(6, keys.size()); // PO-REF-2026, PO-001, PO-002, PO-003, PO-004, PO-005 (deduplicated PO-001)
            assertTrue(keys.contains("PO-REF-2026"));
            assertTrue(keys.contains("PO-001"));
            assertTrue(keys.contains("PO-002"));
            assertTrue(keys.contains("PO-003"));
            assertTrue(keys.contains("PO-004"));
            assertTrue(keys.contains("PO-005"));

            // Null and empty strings
            assertTrue(ForecastOrderFilterUtils.extractOrderKeys(null, null).isEmpty());
            assertTrue(ForecastOrderFilterUtils.extractOrderKeys("", "   ").isEmpty());
        }

        @Test
        @DisplayName("Invoice indexing: multiple matches, multi-key invoices, and empty collections")
        void testIndexInvoicesByOrderKey_Scenarios() {
            // Empty / null invoices
            assertTrue(ForecastOrderFilterUtils.indexInvoicesByOrderKey(null, x -> null, x -> null).isEmpty());
            assertTrue(ForecastOrderFilterUtils.indexInvoicesByOrderKey(Collections.emptyList(), x -> null, x -> null).isEmpty());

            // Setup mock invoice objects
            Map<String, String> inv1 = Map.of("ref", "ORD-1", "ids", "ID-A, ID-B");
            Map<String, String> inv2 = Map.of("ref", "ORD-1", "ids", "ID-C");
            Map<String, String> inv3 = Map.of("ref", "ORD-2", "ids", "ID-B");

            Map<String, Set<Map<String, String>>> index = ForecastOrderFilterUtils.indexInvoicesByOrderKey(
                    List.of(inv1, inv2, inv3),
                    m -> m.get("ref"),
                    m -> m.get("ids")
            );

            // ORD-1 has 2 invoices (inv1, inv2)
            assertEquals(2, index.get("ORD-1").size());
            // ID-B has 2 invoices (inv1, inv3)
            assertEquals(2, index.get("ID-B").size());
            // ORD-2 has 1 invoice (inv3)
            assertEquals(1, index.get("ORD-2").size());
            // ID-A has 1 invoice (inv1)
            assertEquals(1, index.get("ID-A").size());
        }

        @Test
        @DisplayName("Billed amount calculation: multiple invoices, decrease adjustments, and null amounts")
        void testCalculateBilledAmount_Scenarios() {
            // 1. Orders with no invoices -> billedAmount = 0
            assertEquals(BigDecimal.ZERO,
                    ForecastOrderFilterUtils.calculateBilledAmount(null, x -> BigDecimal.TEN, x -> 1));
            assertEquals(BigDecimal.ZERO,
                    ForecastOrderFilterUtils.calculateBilledAmount(Collections.emptyList(), x -> BigDecimal.TEN, x -> 1));

            // 2. Multiple matched invoices with a mix of standard and decrease adjustment
            // Invoice A: Standard = 10,000,000 (postingType = 1)
            // Invoice B: Standard = 5,000,000 (postingType = 1)
            // Invoice C: Decrease = 2,000,000 (postingType = 2)
            // Invoice D: Decrease = 1,000,000 (postingType = 3)
            // Invoice E: Null amount (should be safely skipped)
            List<Map<String, Object>> invoices = List.of(
                    Map.of("amount", new BigDecimal("10000000"), "postingType", 1),
                    Map.of("amount", new BigDecimal("5000000"), "postingType", 1),
                    Map.of("amount", new BigDecimal("2000000"), "postingType", 2),
                    Map.of("amount", new BigDecimal("1000000"), "postingType", 3),
                    new HashMap<String, Object>() {{
                        put("amount", null);
                        put("postingType", 1);
                    }}
            );

            BigDecimal billed = ForecastOrderFilterUtils.calculateBilledAmount(
                    invoices,
                    m -> (BigDecimal) m.get("amount"),
                    m -> (Integer) m.get("postingType")
            );

            // Expected billed = 10,000,000 + 5,000,000 - 2,000,000 - 1,000,000 = 12,000,000
            assertEquals(new BigDecimal("12000000"), billed);
        }

        @Test
        @DisplayName("Unbilled amount calculation: no invoices, partially billed, fully billed, overbilled")
        void testCalculateUnbilledAmount_AdversarialScenarios() {
            BigDecimal orderAmount = new BigDecimal("10000000");

            // Scenario A: Order with NO invoices (billed = 0 or null) -> returns full order amount
            BigDecimal unbilledNoInv = ForecastOrderFilterUtils.calculateUnbilledAmount(orderAmount, BigDecimal.ZERO);
            assertEquals(orderAmount, unbilledNoInv);
            BigDecimal unbilledNullBilled = ForecastOrderFilterUtils.calculateUnbilledAmount(orderAmount, null);
            assertEquals(orderAmount, unbilledNullBilled);

            // Scenario B: Partially billed order (billed = 4,000,000) -> returns 6,000,000
            BigDecimal unbilledPartial = ForecastOrderFilterUtils.calculateUnbilledAmount(orderAmount, new BigDecimal("4000000"));
            assertEquals(new BigDecimal("6000000"), unbilledPartial);

            // Scenario C: Fully billed order (billed = 10,000,000) -> returns null (excluded from forecast)
            assertNull(ForecastOrderFilterUtils.calculateUnbilledAmount(orderAmount, orderAmount));

            // Scenario D: Over-billed order (billed = 12,000,000) -> returns null (excluded)
            assertNull(ForecastOrderFilterUtils.calculateUnbilledAmount(orderAmount, new BigDecimal("12000000")));

            // Scenario E: Order amount zero or negative -> returns null
            assertNull(ForecastOrderFilterUtils.calculateUnbilledAmount(BigDecimal.ZERO, BigDecimal.ZERO));
            assertNull(ForecastOrderFilterUtils.calculateUnbilledAmount(new BigDecimal("-5000000"), BigDecimal.ZERO));
            assertNull(ForecastOrderFilterUtils.calculateUnbilledAmount(null, BigDecimal.valueOf(100)));
        }
    }

    // =========================================================================
    // 4. CashflowBalanceResolver Stress Testing
    // =========================================================================
    @Nested
    @ExtendWith(MockitoExtension.class)
    @DisplayName("CashflowBalanceResolver Adversarial Stress Tests")
    class CashflowBalanceResolverStressTests {

        @Mock
        private ErpMdModuleService erpMdModuleService;

        @Mock
        private GlTransDetailsRepo glTransDetailsRepo;

        @Test
        @DisplayName("Missing company, null date, null services return ZERO gracefully")
        void testResolveActualCashBalance_NullAndMissingInputs() {
            CashflowBalanceResolver resolver = new CashflowBalanceResolver(erpMdModuleService, glTransDetailsRepo);

            // Null cid
            assertEquals(BigDecimal.ZERO, resolver.resolveActualCashBalance(null, "user1", Instant.now()));

            // Null asOfDate
            assertEquals(BigDecimal.ZERO, resolver.resolveActualCashBalance(137L, "user1", null));

            // Null services
            CashflowBalanceResolver nullServicesResolver = new CashflowBalanceResolver(null, null);
            assertEquals(BigDecimal.ZERO, nullServicesResolver.resolveActualCashBalance(137L, "user1", Instant.now()));
        }

        @Test
        @DisplayName("Missing company in MD service (empty SOBs, null SOBs, or exception)")
        void testResolveActualCashBalance_MissingCompanyInMdService() {
            CashflowBalanceResolver resolver = new CashflowBalanceResolver(erpMdModuleService, glTransDetailsRepo);
            Long cid = 99999L;
            Instant asOfDate = Instant.now();

            // 1. MD service returns empty SOB list for non-existent company
            when(erpMdModuleService.getSetOfBookDTOs(cid, "system")).thenReturn(Collections.emptyList());
            assertEquals(BigDecimal.ZERO, resolver.resolveActualCashBalance(cid, "system", asOfDate));

            // 2. MD service returns null
            when(erpMdModuleService.getSetOfBookDTOs(cid, "system")).thenReturn(null);
            assertEquals(BigDecimal.ZERO, resolver.resolveActualCashBalance(cid, "system", asOfDate));

            // 3. MD service throws FeignException / Timeout / Connection refused
            when(erpMdModuleService.getSetOfBookDTOs(cid, "system")).thenThrow(new RuntimeException("Connection timed out to MD"));
            assertEquals(BigDecimal.ZERO, resolver.resolveActualCashBalance(cid, "system", asOfDate));
        }

        @Test
        @DisplayName("Accounts filtering resilience: 111, 112, 128, accountType 1 vs non-cash accounts")
        void testResolveActualCashBalance_CashAccountFiltering() {
            CashflowBalanceResolver resolver = new CashflowBalanceResolver(erpMdModuleService, glTransDetailsRepo);
            Long cid = 137L;
            String uid = "system";
            Instant asOfDate = Instant.now();

            SetOfBookDTO sob = new SetOfBookDTO();
            sob.setId(10L);
            when(erpMdModuleService.getSetOfBookDTOs(cid, uid)).thenReturn(List.of(sob));

            // Account 1: Cash on hand (1111)
            ErpAccountDTO accCash = new ErpAccountDTO();
            accCash.setId(1001L);
            accCash.setAccountCode("1111");

            // Account 2: Bank deposit (1121)
            ErpAccountDTO accBank = new ErpAccountDTO();
            accBank.setId(1002L);
            accBank.setAccountCode("1121");

            // Account 3: Short term deposit (1281)
            ErpAccountDTO accDeposit = new ErpAccountDTO();
            accDeposit.setId(1003L);
            accDeposit.setAccountCode("1281");

            // Account 4: Money account marked by accountType = 1
            ErpAccountDTO accMoneyType = new ErpAccountDTO();
            accMoneyType.setId(1004L);
            accMoneyType.setAccountCode("1131");
            accMoneyType.setAccountType(1);

            // Account 5: Non-cash account (Receivables 131)
            ErpAccountDTO accAr = new ErpAccountDTO();
            accAr.setId(2001L);
            accAr.setAccountCode("1311");
            accAr.setAccountType(2);

            // Account 6: Account with null code and null type (adversarial boundary check)
            ErpAccountDTO accNulls = new ErpAccountDTO();
            accNulls.setId(2002L);

            when(erpMdModuleService.listAccountBySobId(cid, uid, 10L))
                    .thenReturn(List.of(accCash, accBank, accDeposit, accMoneyType, accAr, accNulls));

            // Verify only 1001, 1002, 1003, 1004 are passed to calculateActualCashBalance
            when(glTransDetailsRepo.calculateActualCashBalance(eq(cid),
                    argThat(ids -> ids.size() == 4
                            && ids.containsAll(List.of(1001L, 1002L, 1003L, 1004L))
                            && !ids.contains(2001L)
                            && !ids.contains(2002L)),
                    eq(asOfDate)))
                    .thenReturn(new BigDecimal("750000000.00"));

            BigDecimal balance = resolver.resolveActualCashBalance(cid, uid, asOfDate);
            assertEquals(new BigDecimal("750000000.00"), balance);
        }

        @Test
        @DisplayName("Overdraft (negative balance) and database exception resilience")
        void testResolveActualCashBalance_NegativeBalanceAndRepoException() {
            CashflowBalanceResolver resolver = new CashflowBalanceResolver(erpMdModuleService, glTransDetailsRepo);
            Long cid = 137L;
            String uid = "system";
            Instant asOfDate = Instant.now();

            SetOfBookDTO sob = new SetOfBookDTO();
            sob.setId(10L);
            when(erpMdModuleService.getSetOfBookDTOs(cid, uid)).thenReturn(List.of(sob));

            ErpAccountDTO accBank = new ErpAccountDTO();
            accBank.setId(1002L);
            accBank.setAccountCode("1121");
            when(erpMdModuleService.listAccountBySobId(cid, uid, 10L)).thenReturn(List.of(accBank));

            // Bank account is in overdraft: -20,000,000 -> Should return negative balance
            when(glTransDetailsRepo.calculateActualCashBalance(eq(cid), anyList(), eq(asOfDate)))
                    .thenReturn(new BigDecimal("-20000000.00"));

            BigDecimal overdraftBalance = resolver.resolveActualCashBalance(cid, uid, asOfDate);
            assertEquals(new BigDecimal("-20000000.00"), overdraftBalance);

            // Database failure / deadlock / connection loss -> Should return ZERO without throwing
            when(glTransDetailsRepo.calculateActualCashBalance(eq(cid), anyList(), eq(asOfDate)))
                    .thenThrow(new RuntimeException("Deadlock found when trying to get lock"));

            BigDecimal fallbackBalance = resolver.resolveActualCashBalance(cid, uid, asOfDate);
            assertEquals(BigDecimal.ZERO, fallbackBalance);
        }
    }
}
