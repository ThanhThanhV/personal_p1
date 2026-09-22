package com.xdp.erp.accounting.new_feature.service;

import com.xdp.erp.accounting.model.GlTransDetails;
import com.xdp.erp.accounting.model.GlTransHeader;
import com.xdp.erp.accounting.new_feature.dto.AvailableForecastDocumentDTO;
import com.xdp.erp.accounting.new_feature.dto.CashflowForecastItemDTO;
import com.xdp.erp.accounting.new_feature.provider.DocumentSearchCriteria;
import com.xdp.erp.accounting.new_feature.model.CashflowForecastDetail;
import com.xdp.erp.accounting.new_feature.model.CashflowForecastHeader;
import com.xdp.erp.accounting.new_feature.model.TreasuryPayment;
import com.xdp.erp.accounting.new_feature.provider.GlForecastSourceProvider;
import com.xdp.erp.accounting.new_feature.provider.HistoricalForecastSourceProvider;
import com.xdp.erp.accounting.new_feature.provider.TreasuryForecastSourceProvider;
import com.xdp.erp.accounting.new_feature.repo.CashflowForecastDetailRepo;
import com.xdp.erp.accounting.new_feature.repo.CashflowForecastHeaderRepo;
import com.xdp.erp.accounting.new_feature.repo.TreasuryPaymentRepo;
import com.xdp.erp.accounting.repo.GlTransDetailsRepo;
import com.xdp.erp.accounting.repo.GlTransHeaderRepo;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.md.sdk.enums.ForecastingMethod;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Milestone 2 Adversarial Stress Tests: Logic Fixes, SpEL & Arithmetic Precision")
public class Milestone2LogicAndArithmeticStressTest {

    // =========================================================================
    // 1. OperationExpressionEvaluator Adversarial Arithmetic Tests
    // =========================================================================
    @Nested
    @DisplayName("Task 1: OperationExpressionEvaluator Arithmetic & Precision Stress Tests")
    class EvaluatorArithmeticTests {

        private OperationExpressionEvaluator evaluator;

        @BeforeEach
        void init() {
            evaluator = new OperationExpressionEvaluator();
        }

        @Test
        @DisplayName("Division by zero in SpEL with zero variable never throws unhandled exception or returns infinity")
        void testDivisionByZero_VariableZero() {
            Map<String, BigDecimal> values = new HashMap<>();
            values.put("REV", new BigDecimal("5000000.00"));
            values.put("EXP", BigDecimal.ZERO);

            BigDecimal result = evaluator.evaluate("[REV] / [EXP]", values);
            assertNotNull(result);
            assertEquals(BigDecimal.ZERO, result, "Division by zero variable must return ZERO gracefully");
        }

        @Test
        @DisplayName("Division by zero with explicit 0.0 decimal value")
        void testDivisionByZero_DecimalZero() {
            Map<String, BigDecimal> values = new HashMap<>();
            values.put("A", new BigDecimal("1234567.89"));
            values.put("B", new BigDecimal("0.0000"));

            BigDecimal result = evaluator.evaluate("[A] / [B]", values);
            assertNotNull(result);
            assertEquals(BigDecimal.ZERO, result, "Division by 0.0000 must safely return ZERO");
        }

        @Test
        @DisplayName("Division by literal 0 and 0.0 in formula string")
        void testDivisionByZero_LiteralZero() {
            Map<String, BigDecimal> values = Map.of("REV", new BigDecimal("1000000"));

            BigDecimal res1 = evaluator.evaluate("[REV] / 0", values);
            assertNotNull(res1);
            assertEquals(BigDecimal.ZERO, res1);

            BigDecimal res2 = evaluator.evaluate("[REV] / 0.0", values);
            assertNotNull(res2);
            assertEquals(BigDecimal.ZERO, res2, "Division by literal 0.0 yields Double.POSITIVE_INFINITY caught and returned as ZERO");
        }

        @Test
        @DisplayName("Zero divided by zero (0 / 0) yielding NaN is safely converted to ZERO")
        void testZeroDividedByZero_YieldingNaN() {
            Map<String, BigDecimal> values = new HashMap<>();
            values.put("Z1", BigDecimal.ZERO);
            values.put("Z2", BigDecimal.ZERO);

            BigDecimal res = evaluator.evaluate("[Z1] / [Z2]", values);
            assertNotNull(res);
            assertEquals(BigDecimal.ZERO, res, "0 / 0 yielding NaN must return ZERO");
        }

        @Test
        @DisplayName("Complex nested formula with zero denominator: [A] / ([B] - [C]) where B == C")
        void testComplexNestedFormula_ZeroDenominatorDifference() {
            Map<String, BigDecimal> values = new HashMap<>();
            values.put("A", new BigDecimal("1000000000.00"));
            values.put("B", new BigDecimal("555.55"));
            values.put("C", new BigDecimal("555.55"));

            BigDecimal res = evaluator.evaluate("[A] / ([B] - [C])", values);
            assertNotNull(res);
            assertEquals(BigDecimal.ZERO, res, "Denominator difference 0 must safely return ZERO");
        }

        @Test
        @DisplayName("Deeply nested multi-level formula: ((([A] + [B]) * [C]) - ([D] / [E])) + (([F] * [G]) / ([H] + [I]))")
        void testDeeplyNestedFormula_PrecisionAndEvaluation() {
            Map<String, BigDecimal> values = new HashMap<>();
            values.put("A", new BigDecimal("100.50"));
            values.put("B", new BigDecimal("200.25"));
            values.put("C", new BigDecimal("2.00"));
            values.put("D", new BigDecimal("500.00"));
            values.put("E", new BigDecimal("10.00"));
            values.put("F", new BigDecimal("15.00"));
            values.put("G", new BigDecimal("4.00"));
            values.put("H", new BigDecimal("8.00"));
            values.put("I", new BigDecimal("2.00"));

            // (((100.50 + 200.25) * 2.00) - (500.00 / 10.00)) + ((15.00 * 4.00) / (8.00 + 2.00))
            // = ((300.75 * 2) - 50) + (60 / 10)
            // = (601.50 - 50) + 6
            // = 551.50 + 6 = 557.50
            String formula = "((([A] + [B]) * [C]) - ([D] / [E])) + (([F] * [G]) / ([H] + [I]))";
            BigDecimal res = evaluator.evaluate(formula, values);
            assertNotNull(res);
            assertEquals(new BigDecimal("557.50"), res);
        }

        @Test
        @DisplayName("Ultra-high precision preservation without IEEE-754 double truncation")
        void testHighPrecisionPreservation_NoDoubleTruncation() {
            Map<String, BigDecimal> values = new HashMap<>();
            values.put("LARGE1", new BigDecimal("987654321098765.43"));
            values.put("LARGE2", new BigDecimal("123456789012345.12"));

            BigDecimal res = evaluator.evaluate("[LARGE1] + [LARGE2]", values);
            assertNotNull(res);
            // 987654321098765.43 + 123456789012345.12 = 1111111110111110.55
            assertEquals(new BigDecimal("1111111110111110.55"), res);
        }

        @Test
        @DisplayName("Scale and Half-Up Rounding to exactly 2 decimal places")
        void testScaleAndRounding_HalfUp() {
            Map<String, BigDecimal> values = new HashMap<>();
            values.put("VAL", new BigDecimal("100.555"));

            // 100.555 rounded HALF_UP with scale 2 is 100.56
            BigDecimal res = evaluator.evaluate("[VAL] * 1.0", values);
            assertNotNull(res);
            assertEquals(new BigDecimal("100.56"), res);
            assertEquals(2, res.scale());
        }

        @Test
        @DisplayName("Missing variable in denominator defaults to 0 and evaluates safely to ZERO")
        void testMissingVariableInDenominator() {
            Map<String, BigDecimal> values = Map.of("REV", new BigDecimal("50000"));

            BigDecimal res = evaluator.evaluate("[REV] / [NON_EXISTENT_INDICATOR]", values);
            assertNotNull(res);
            assertEquals(BigDecimal.ZERO, res);
        }

        @Test
        @DisplayName("Formula with leading plus sign and spaces")
        void testLeadingPlusSignAndWhitespace() {
            Map<String, BigDecimal> values = Map.of("A", new BigDecimal("50"), "B", new BigDecimal("25"));

            BigDecimal res = evaluator.evaluate("  + [A] + [B]  ", values);
            assertNotNull(res);
            assertEquals(new BigDecimal("75.00"), res);
        }

        @Test
        @DisplayName("Negative numbers and unary minus operations")
        void testUnaryMinusAndNegativeValues() {
            Map<String, BigDecimal> values = new HashMap<>();
            values.put("INFLOW", new BigDecimal("1000.00"));
            values.put("OUTFLOW", new BigDecimal("1500.00"));

            // [INFLOW] - [OUTFLOW] = -500.00
            BigDecimal res1 = evaluator.evaluate("[INFLOW] - [OUTFLOW]", values);
            assertEquals(new BigDecimal("-500.00"), res1);

            // -([OUTFLOW] - [INFLOW]) = -500.00
            BigDecimal res2 = evaluator.evaluate("([OUTFLOW] - [INFLOW]) * -1", values);
            assertEquals(new BigDecimal("-500.00"), res2);
        }
    }

    // =========================================================================
    // 2. Overdue Filtering in GL and Treasury Providers
    // =========================================================================
    @Nested
    @DisplayName("Task 2A: Overdue Filtering Stress Tests (GL and Treasury Providers)")
    class OverdueFilteringTests {

        @Mock
        private GlTransHeaderRepo glTransHeaderRepo;
        @Mock
        private GlTransDetailsRepo glTransDetailsRepo;
        @Mock
        private ErpMdModuleService erpMdModuleService;
        @Mock
        private TreasuryPaymentRepo treasuryPaymentRepo;

        private GlForecastSourceProvider glProvider;
        private TreasuryForecastSourceProvider treasuryProvider;

        private final Long companyId = 1L;
        private final String uid = "tester";
        private final Instant now = Instant.now();
        private final Instant fromDate = now.plus(5, ChronoUnit.DAYS); // Future fromDate
        private final Instant toDate = now.plus(35, ChronoUnit.DAYS);

        @BeforeEach
        void init() {
            glProvider = new GlForecastSourceProvider(glTransHeaderRepo, glTransDetailsRepo, erpMdModuleService);
            treasuryProvider = new TreasuryForecastSourceProvider(treasuryPaymentRepo);
        }

        @Test
        @DisplayName("GlForecastSourceProvider: includeOverdue=false passes criteria.getFromDate() to repo query")
        void testGlProvider_IncludeOverdueFalse_PassesFromDate() {
            DocumentSearchCriteria criteria = DocumentSearchCriteria.builder()
                    .companyId(companyId)
                    .uid(uid)
                    .fromDate(fromDate)
                    .toDate(toDate)
                    .includeOverdue(false)
                    .build();

            when(glTransHeaderRepo.findApprovedGlTransactionsForForecast(eq(companyId), eq(fromDate), eq(toDate)))
                    .thenReturn(Collections.emptyList());

            List<AvailableForecastDocumentDTO> result = glProvider.fetchDocuments(criteria);
            assertNotNull(result);
            assertTrue(result.isEmpty());

            verify(glTransHeaderRepo).findApprovedGlTransactionsForForecast(companyId, fromDate, toDate);
            verify(glTransHeaderRepo, never()).findApprovedGlTransactionsForForecast(companyId, null, toDate);
        }

        @Test
        @DisplayName("GlForecastSourceProvider: includeOverdue=true passes queryFromDate=null to repo query and marks overdue items")
        void testGlProvider_IncludeOverdueTrue_FetchesOverdueAndMarksOverdue() {
            DocumentSearchCriteria criteria = DocumentSearchCriteria.builder()
                    .companyId(companyId)
                    .uid(uid)
                    .fromDate(fromDate)
                    .toDate(toDate)
                    .includeOverdue(true)
                    .build();

            // Overdue transaction: created 10 days ago (prior to today and fromDate)
            Instant overdueDate = now.minus(10, ChronoUnit.DAYS);
            GlTransHeader glOverdue = new GlTransHeader();
            glOverdue.setId(101L);
            glOverdue.setDocumentNumber("GL-OVERDUE-01");
            glOverdue.setTransactionStage(3);
            glOverdue.setCancelStatus(0);
            glOverdue.setDocDate(overdueDate);
            glOverdue.setCurrencyId(2L); // Non-VND
            glOverdue.setExchangeRate(new BigDecimal("25000"));

            GlTransDetails detail = new GlTransDetails();
            detail.setGlTransHeaderId(101L);
            detail.setRecordType(1);
            detail.setLocalAmount(new BigDecimal("50000000"));
            detail.setTransactionAmount(new BigDecimal("2000"));

            when(glTransHeaderRepo.findApprovedGlTransactionsForForecast(eq(companyId), isNull(), eq(toDate)))
                    .thenReturn(List.of(glOverdue));
            when(glTransDetailsRepo.findByCompanyIdAndGlTransHeaderIdInAndStatus(eq(companyId), anyList(), eq(1)))
                    .thenReturn(List.of(detail));

            List<AvailableForecastDocumentDTO> result = glProvider.fetchDocuments(criteria);
            assertEquals(1, result.size());
            AvailableForecastDocumentDTO doc = result.get(0);

            assertTrue(doc.getOverdue(), "Document must be marked as overdue");
            assertEquals(fromDate, doc.getForecastDate(),
                    "Overdue document forecastDate must be rolled forward to fromDate when fromDate > overdueDate");
            assertEquals(2L, doc.getCurrencyId());
            assertEquals(new BigDecimal("25000"), doc.getExchangeRate());
            assertEquals(new BigDecimal("50000000"), doc.getAmount());
        }

        @Test
        @DisplayName("TreasuryForecastSourceProvider: includeOverdue=false passes criteria.getFromDate() to repo query")
        void testTreasuryProvider_IncludeOverdueFalse_PassesFromDate() {
            DocumentSearchCriteria criteria = DocumentSearchCriteria.builder()
                    .companyId(companyId)
                    .uid(uid)
                    .fromDate(fromDate)
                    .toDate(toDate)
                    .includeOverdue(false)
                    .build();

            when(treasuryPaymentRepo.findApprovedPaymentsForForecast(eq(companyId), eq(fromDate), eq(toDate)))
                    .thenReturn(Collections.emptyList());

            List<AvailableForecastDocumentDTO> result = treasuryProvider.fetchDocuments(criteria);
            assertNotNull(result);
            assertTrue(result.isEmpty());

            verify(treasuryPaymentRepo).findApprovedPaymentsForForecast(companyId, fromDate, toDate);
            verify(treasuryPaymentRepo, never()).findApprovedPaymentsForForecast(companyId, null, toDate);
        }

        @Test
        @DisplayName("TreasuryForecastSourceProvider: includeOverdue=true passes null queryFromDate and converts foreign currency")
        void testTreasuryProvider_IncludeOverdueTrue_AndMultiCurrency() {
            DocumentSearchCriteria criteria = DocumentSearchCriteria.builder()
                    .companyId(companyId)
                    .uid(uid)
                    .fromDate(fromDate)
                    .toDate(toDate)
                    .includeOverdue(true)
                    .build();

            Instant overdueDate = now.minus(5, ChronoUnit.DAYS);
            TreasuryPayment tp = new TreasuryPayment();
            tp.setId(201L);
            tp.setDocumentNumber("TP-OVERDUE-01");
            tp.setTransactionStage(3);
            tp.setTreasuryType(2); // Outflow
            tp.setDocDate(overdueDate);
            tp.setCurrencyId(3L); // EUR
            tp.setTransactionAmount(new BigDecimal("1000.00"));
            tp.setLocalAmount(new BigDecimal("27000000.00"));

            when(treasuryPaymentRepo.findApprovedPaymentsForForecast(eq(companyId), isNull(), eq(toDate)))
                    .thenReturn(List.of(tp));

            List<AvailableForecastDocumentDTO> result = treasuryProvider.fetchDocuments(criteria);
            assertEquals(1, result.size());
            AvailableForecastDocumentDTO doc = result.get(0);

            assertTrue(doc.getOverdue(), "Must be marked overdue");
            assertEquals(fromDate, doc.getForecastDate(), "Must roll forward to fromDate");
            assertEquals(3L, doc.getCurrencyId());
            assertEquals(new BigDecimal("1000.00"), doc.getOriginalAmount());
            assertEquals(new BigDecimal("27000000.00"), doc.getAmount());
            // Calculated exchange rate: 27000000 / 1000 = 27000.0000
            assertNotNull(doc.getExchangeRate());
            assertEquals(0, new BigDecimal("27000.0000").compareTo(doc.getExchangeRate()));
        }
    }

    // =========================================================================
    // 3. Historical Provider Calculations With Null Actuals
    // =========================================================================
    @Nested
    @DisplayName("Task 2B: Historical Provider Null Actual Fallback Tests")
    class HistoricalProviderNullActualTests {

        @Mock
        private CashflowForecastHeaderRepo headerRepo;
        @Mock
        private CashflowForecastDetailRepo detailRepo;
        @Mock
        private GlTransDetailsRepo glTransDetailsRepo;

        private HistoricalForecastSourceProvider historicalProvider;
        private final Long companyId = 1L;
        private final Instant now = Instant.now();

        @BeforeEach
        void init() {
            historicalProvider = new HistoricalForecastSourceProvider(headerRepo, detailRepo, glTransDetailsRepo);
        }

        @Test
        @DisplayName("Moving Average falls back to forecastAmount when actualAmount is null")
        void testMovingAverage_NullActual_FallsBackToForecastAmount() {
            CashflowForecastHeader h = CashflowForecastHeader.builder().id(501L).build();
            CashflowForecastDetail d = CashflowForecastDetail.builder()
                    .cashflowTypeId(10L)
                    .actualAmount(null) // Bug fix: was dropping to 0 when actual is null!
                    .forecastAmount(new BigDecimal("45000000.00"))
                    .build();

            when(headerRepo.findHeadersInDateRange(eq(companyId), any(), any()))
                    .thenReturn(List.of(h));
            when(detailRepo.findFirstByForecastHeaderIdAndCashflowTypeIdAndStatus(eq(501L), eq(10L), eq(1)))
                    .thenReturn(Optional.of(d));

            DocumentSearchCriteria criteria = DocumentSearchCriteria.builder()
                    .companyId(companyId)
                    .fromDate(now)
                    .cashflowTypeId(10L)
                    .forecastingMethod(ForecastingMethod.HISTORICAL_MOVING_AVERAGE)
                    .movingAveragePeriods(1)
                    .build();

            List<AvailableForecastDocumentDTO> docs = historicalProvider.fetchDocuments(criteria);
            assertEquals(1, docs.size());
            assertEquals(0, new BigDecimal("45000000.00").compareTo(docs.get(0).getAmount()),
                    "Should fall back to forecastAmount 45,000,000 when actualAmount is null");
        }

        @Test
        @DisplayName("YoY Same Period falls back to forecastAmount when actualAmount is null")
        void testYoY_NullActual_FallsBackToForecastAmount() {
            CashflowForecastHeader h = CashflowForecastHeader.builder().id(601L).build();
            CashflowForecastDetail d = CashflowForecastDetail.builder()
                    .cashflowTypeCode("REVENUE_SALES")
                    .actualAmount(null)
                    .forecastAmount(new BigDecimal("100000000.00"))
                    .build();

            when(headerRepo.findHeadersInDateRange(eq(companyId), any(), any()))
                    .thenReturn(List.of(h));
            when(detailRepo.findFirstByForecastHeaderIdAndCashflowTypeCodeAndStatus(eq(601L), eq("REVENUE_SALES"), eq(1)))
                    .thenReturn(Optional.of(d));

            DocumentSearchCriteria criteria = DocumentSearchCriteria.builder()
                    .companyId(companyId)
                    .fromDate(now)
                    .cashflowTypeCode("REVENUE_SALES")
                    .forecastingMethod(ForecastingMethod.HISTORICAL_YOY_SAME_PERIOD)
                    .yearOffset(-1)
                    .adjustmentRate(new BigDecimal("0.05")) // +5%
                    .build();

            List<AvailableForecastDocumentDTO> docs = historicalProvider.fetchDocuments(criteria);
            assertEquals(1, docs.size());
            // 100,000,000 * 1.05 = 105,000,000.00
            assertEquals(0, new BigDecimal("105000000.00").compareTo(docs.get(0).getAmount()));
        }

        @Test
        @DisplayName("When both actualAmount and forecastAmount are null, falls back to GL or returns ZERO safely")
        void testBothActualAndForecastNull_FallbackSafe() {
            CashflowForecastHeader h = CashflowForecastHeader.builder().id(701L).build();
            CashflowForecastDetail d = CashflowForecastDetail.builder()
                    .cashflowTypeId(15L)
                    .actualAmount(null)
                    .forecastAmount(null)
                    .build();

            when(headerRepo.findHeadersInDateRange(eq(companyId), any(), any()))
                    .thenReturn(List.of(h));
            when(detailRepo.findFirstByForecastHeaderIdAndCashflowTypeIdAndStatus(eq(701L), eq(15L), eq(1)))
                    .thenReturn(Optional.of(d));
            when(glTransDetailsRepo.sumActualAmountByCashflowType(eq(companyId), any(), any(), any()))
                    .thenReturn(null);

            DocumentSearchCriteria criteria = DocumentSearchCriteria.builder()
                    .companyId(companyId)
                    .fromDate(now)
                    .cashflowTypeId(15L)
                    .forecastingMethod(ForecastingMethod.HISTORICAL_MOVING_AVERAGE)
                    .movingAveragePeriods(1)
                    .build();

            List<AvailableForecastDocumentDTO> docs = historicalProvider.fetchDocuments(criteria);
            assertEquals(1, docs.size());
            assertEquals(0, BigDecimal.ZERO.compareTo(docs.get(0).getAmount()));
        }

        @Test
        @DisplayName("When actualAmount is present, it takes precedence over forecastAmount")
        void testActualTakesPrecedenceOverForecast() {
            CashflowForecastHeader h = CashflowForecastHeader.builder().id(801L).build();
            CashflowForecastDetail d = CashflowForecastDetail.builder()
                    .cashflowTypeId(20L)
                    .actualAmount(new BigDecimal("80000000.00")) // Genuine actual
                    .forecastAmount(new BigDecimal("60000000.00")) // Initial projection
                    .build();

            when(headerRepo.findHeadersInDateRange(eq(companyId), any(), any()))
                    .thenReturn(List.of(h));
            when(detailRepo.findFirstByForecastHeaderIdAndCashflowTypeIdAndStatus(eq(801L), eq(20L), eq(1)))
                    .thenReturn(Optional.of(d));

            DocumentSearchCriteria criteria = DocumentSearchCriteria.builder()
                    .companyId(companyId)
                    .fromDate(now)
                    .cashflowTypeId(20L)
                    .forecastingMethod(ForecastingMethod.HISTORICAL_MOVING_AVERAGE)
                    .movingAveragePeriods(1)
                    .build();

            List<AvailableForecastDocumentDTO> docs = historicalProvider.fetchDocuments(criteria);
            assertEquals(1, docs.size());
            assertEquals(0, new BigDecimal("80000000.00").compareTo(docs.get(0).getAmount()),
                    "Actual amount must take precedence when present");
        }
    }

    // =========================================================================
    // 4. Multi-Currency Item Summing Logic Tests
    // =========================================================================
    @Nested
    @DisplayName("Task 2C: Multi-Currency Item Summing Precision Tests")
    class MultiCurrencySummingTests {

        @Test
        @DisplayName("Items with null amount but originalAmount and exchangeRate are converted before summing")
        void testMultiCurrencyConversionInItemSumming() throws Exception {
            CashflowForecastService service = new CashflowForecastService(
                    null, null, null, null, null, null, null, null, null, null
            );

            // Reflection to access private calculateDetailSum method
            Method calculateDetailSumMethod = CashflowForecastService.class.getDeclaredMethod("calculateDetailSum", List.class);
            calculateDetailSumMethod.setAccessible(true);

            // Item 1: VND item with amount already computed
            CashflowForecastItemDTO itemVnd = CashflowForecastItemDTO.builder()
                    .amount(new BigDecimal("10000000.00"))
                    .originalAmount(new BigDecimal("10000000.00"))
                    .exchangeRate(BigDecimal.ONE)
                    .currencyId(1L)
                    .status(1)
                    .build();

            // Item 2: USD item with null amount, 2000 USD @ 25,000 VND
            CashflowForecastItemDTO itemUsd = CashflowForecastItemDTO.builder()
                    .amount(null) // null amount requires conversion!
                    .originalAmount(new BigDecimal("2000.00"))
                    .exchangeRate(new BigDecimal("25000.00"))
                    .currencyId(2L)
                    .status(1)
                    .build();

            // Item 3: EUR item with null amount, 500 EUR @ 27,500 VND
            CashflowForecastItemDTO itemEur = CashflowForecastItemDTO.builder()
                    .amount(null)
                    .originalAmount(new BigDecimal("500.00"))
                    .exchangeRate(new BigDecimal("27500.00"))
                    .currencyId(3L)
                    .status(1)
                    .build();

            // Item 4: Deleted item (status = 0) should NOT be summed
            CashflowForecastItemDTO itemDeleted = CashflowForecastItemDTO.builder()
                    .amount(new BigDecimal("99999999.00"))
                    .status(0)
                    .build();

            // Expected sum:
            // 10,000,000 + (2000 * 25000 = 50,000,000) + (500 * 27500 = 13,750,000)
            // = 73,750,000.00
            List<CashflowForecastItemDTO> items = List.of(itemVnd, itemUsd, itemEur, itemDeleted);

            BigDecimal sumResult = (BigDecimal) calculateDetailSumMethod.invoke(service, items);
            assertNotNull(sumResult);
            assertEquals(0, new BigDecimal("73750000.00").compareTo(sumResult),
                    "Foreign currency items must be properly converted using exchangeRate and summed");
        }

        @Test
        @DisplayName("Item with all amounts null is handled safely without NullPointerException")
        void testItemWithAllAmountsNull() throws Exception {
            CashflowForecastService service = new CashflowForecastService(
                    null, null, null, null, null, null, null, null, null, null
            );

            Method calculateDetailSumMethod = CashflowForecastService.class.getDeclaredMethod("calculateDetailSum", List.class);
            calculateDetailSumMethod.setAccessible(true);

            CashflowForecastItemDTO itemNull = CashflowForecastItemDTO.builder()
                    .amount(null)
                    .originalAmount(null)
                    .exchangeRate(null)
                    .status(1)
                    .build();

            BigDecimal sumResult = (BigDecimal) calculateDetailSumMethod.invoke(service, List.of(itemNull));
            assertNotNull(sumResult);
            assertEquals(BigDecimal.ZERO, sumResult);
        }
    }
}
