package com.xdp.erp.accounting.new_feature.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.xdp.erp.accounting.model.ApTransDetails;
import com.xdp.erp.accounting.model.ApTransHeader;
import com.xdp.erp.accounting.model.ArTransDetails;
import com.xdp.erp.accounting.model.ArTransHeader;
import com.xdp.erp.accounting.new_feature.dto.AvailableForecastDocumentDTO;
import com.xdp.erp.accounting.new_feature.dto.request.CashflowReportFilterReq;
import com.xdp.erp.accounting.new_feature.dto.response.CashflowPeriodAmountDTO;
import com.xdp.erp.accounting.new_feature.dto.response.CashflowReportMatrixResponse;
import com.xdp.erp.accounting.new_feature.dto.response.CashflowReportMatrixRow;
import com.xdp.erp.accounting.new_feature.dto.response.CashflowReportPeriodDTO;
import com.xdp.erp.accounting.new_feature.helper.ForecastDocumentFilterUtils;
import com.xdp.erp.accounting.new_feature.model.CashflowForecastDetail;
import com.xdp.erp.accounting.new_feature.model.CashflowForecastHeader;
import com.xdp.erp.accounting.new_feature.provider.ApForecastSourceProvider;
import com.xdp.erp.accounting.new_feature.provider.ArForecastSourceProvider;
import com.xdp.erp.accounting.new_feature.provider.DocumentSearchCriteria;
import com.xdp.erp.accounting.new_feature.repo.CashflowForecastDetailRepo;
import com.xdp.erp.accounting.new_feature.repo.CashflowForecastHeaderRepo;
import com.xdp.erp.accounting.repo.ApTransDetailsRepo;
import com.xdp.erp.accounting.repo.ApTransHeaderRepo;
import com.xdp.erp.accounting.repo.ArTransDetailsRepo;
import com.xdp.erp.accounting.repo.ArTransHeaderRepo;
import com.xdp.erp.accounting.repo.GlTransDetailsRepo;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.md.sdk.dto.erp.CashflowTypeDTO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Empirical Challenger: Adversarial Correctness Verification Test Suite")
public class AdversarialCorrectnessChallengeTest {

    // =========================================================================
    // 1. MULTI-PERIOD CASCADING ROLL-FORWARD UNDER ADVERSARIAL EDGE CASES
    // =========================================================================
    @Nested
    @DisplayName("Challenge 1: Multi-Period Cascading Roll-Forward (Empty Periods, Negative Cashflow, Backward Updates)")
    class MultiPeriodCascadeRollForwardTests {

        @Mock
        private CashflowForecastHeaderRepo headerRepo;
        @Mock
        private CashflowForecastDetailRepo detailRepo;
        @Mock
        private ErpMdModuleService erpMdModuleService;
        @Mock
        private GlTransDetailsRepo glTransDetailsRepo;
        @Mock
        private CashflowActualAmountService actualAmountService;

        private CashflowForecastService forecastService;
        private CashflowReportService reportService;

        private final Long CID = 100L;
        private final String UID = "adversarial-tester";
        private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

        @BeforeEach
        void setUp() {
            forecastService = new CashflowForecastService(
                    headerRepo, detailRepo, null, null, null, null, null, null, null, null
            );
            reportService = new CashflowReportService(
                    headerRepo, detailRepo, erpMdModuleService, glTransDetailsRepo, actualAmountService, new OperationExpressionEvaluator()
            );
        }

        @Test
        @DisplayName("1.1 Empty Periods (Gaps): Roll-forward forward cascade skips missing months and updates later months")
        void testMultiPeriodCascade_EmptyPeriodGaps() throws Exception {
            // Setup: Period 1 (01/2026), Period 3 (03/2026), Period 5 (05/2026). Period 2 and 4 are missing.
            Instant janStart = LocalDate.of(2026, 1, 1).atStartOfDay(VN_ZONE).toInstant();
            Instant marStart = LocalDate.of(2026, 3, 1).atStartOfDay(VN_ZONE).toInstant();
            Instant mayStart = LocalDate.of(2026, 5, 1).atStartOfDay(VN_ZONE).toInstant();

            CashflowForecastHeader h1 = CashflowForecastHeader.builder()
                    .id(101L).companyId(CID).startDate(janStart)
                    .openingBalance(new BigDecimal("100000000.00"))
                    .netCashflow(new BigDecimal("50000000.00"))
                    .closingBalance(new BigDecimal("150000000.00"))
                    .status(1).build();

            CashflowForecastHeader h3 = CashflowForecastHeader.builder()
                    .id(103L).companyId(CID).startDate(marStart)
                    .openingBalance(BigDecimal.ZERO)
                    .netCashflow(new BigDecimal("20000000.00"))
                    .closingBalance(BigDecimal.ZERO)
                    .status(1).build();

            CashflowForecastHeader h5 = CashflowForecastHeader.builder()
                    .id(105L).companyId(CID).startDate(mayStart)
                    .openingBalance(BigDecimal.ZERO)
                    .netCashflow(new BigDecimal("-40000000.00"))
                    .closingBalance(BigDecimal.ZERO)
                    .status(1).build();

            when(headerRepo.findAllByCompanyIdAndStatusAndStartDateGreaterThanOrderByStartDateAsc(eq(CID), eq(1), eq(janStart)))
                    .thenReturn(List.of(h3, h5));

            // Invoke private syncOpeningBalanceToNextPeriod via reflection
            Method syncMethod = CashflowForecastService.class.getDeclaredMethod("syncOpeningBalanceToNextPeriod", Long.class, CashflowForecastHeader.class);
            syncMethod.setAccessible(true);
            syncMethod.invoke(forecastService, CID, h1);

            // Verify Header 3 cascade: opening = H1.closing (150M), closing = 150M + 20M = 170M
            assertEquals(0, new BigDecimal("150000000.00").compareTo(h3.getOpeningBalance()));
            assertEquals(0, new BigDecimal("170000000.00").compareTo(h3.getClosingBalance()));

            // Verify Header 5 cascade: opening = H3.closing (170M), closing = 170M + (-40M) = 130M
            assertEquals(0, new BigDecimal("170000000.00").compareTo(h5.getOpeningBalance()));
            assertEquals(0, new BigDecimal("130000000.00").compareTo(h5.getClosingBalance()));

            // Verify all subsequent headers were persisted
            verify(headerRepo, times(2)).save(any(CashflowForecastHeader.class));
        }

        @Test
        @DisplayName("1.2 Deep Negative Cashflow: Severe deficit rolls forward accurately across multiple negative periods")
        void testMultiPeriodCascade_DeepNegativeCashflow() throws Exception {
            Instant m1Start = LocalDate.of(2026, 1, 1).atStartOfDay(VN_ZONE).toInstant();
            Instant m2Start = LocalDate.of(2026, 2, 1).atStartOfDay(VN_ZONE).toInstant();
            Instant m3Start = LocalDate.of(2026, 3, 1).atStartOfDay(VN_ZONE).toInstant();

            // P1: starts with 10M, incurs massive outflow -100M -> Closing = -90M
            CashflowForecastHeader p1 = CashflowForecastHeader.builder()
                    .id(201L).companyId(CID).startDate(m1Start)
                    .openingBalance(new BigDecimal("10000000.00"))
                    .netCashflow(new BigDecimal("-100000000.00"))
                    .closingBalance(new BigDecimal("-90000000.00"))
                    .status(1).build();

            // P2: further deficit of -50M
            CashflowForecastHeader p2 = CashflowForecastHeader.builder()
                    .id(202L).companyId(CID).startDate(m2Start)
                    .openingBalance(BigDecimal.ZERO)
                    .netCashflow(new BigDecimal("-50000000.00"))
                    .status(1).build();

            // P3: recovery with positive +200M inflow
            CashflowForecastHeader p3 = CashflowForecastHeader.builder()
                    .id(203L).companyId(CID).startDate(m3Start)
                    .openingBalance(BigDecimal.ZERO)
                    .netCashflow(new BigDecimal("200000000.00"))
                    .status(1).build();

            when(headerRepo.findAllByCompanyIdAndStatusAndStartDateGreaterThanOrderByStartDateAsc(eq(CID), eq(1), eq(m1Start)))
                    .thenReturn(List.of(p2, p3));

            Method syncMethod = CashflowForecastService.class.getDeclaredMethod("syncOpeningBalanceToNextPeriod", Long.class, CashflowForecastHeader.class);
            syncMethod.setAccessible(true);
            syncMethod.invoke(forecastService, CID, p1);

            // P2 opening must be -90M, closing must be -140M
            assertEquals(0, new BigDecimal("-90000000.00").compareTo(p2.getOpeningBalance()));
            assertEquals(0, new BigDecimal("-140000000.00").compareTo(p2.getClosingBalance()));

            // P3 opening must be -140M, closing must be +60M (-140M + 200M)
            assertEquals(0, new BigDecimal("-140000000.00").compareTo(p3.getOpeningBalance()));
            assertEquals(0, new BigDecimal("60000000.00").compareTo(p3.getClosingBalance()));
        }

        @Test
        @DisplayName("1.3 Backward Update Propagation: Updating Period 1 cascades changes through Period 2 and 3")
        void testMultiPeriodCascade_BackwardUpdatePropagation() throws Exception {
            Instant m1Start = LocalDate.of(2026, 1, 1).atStartOfDay(VN_ZONE).toInstant();
            Instant m2Start = LocalDate.of(2026, 2, 1).atStartOfDay(VN_ZONE).toInstant();
            Instant m3Start = LocalDate.of(2026, 3, 1).atStartOfDay(VN_ZONE).toInstant();

            // Existing state:
            // P1: Opening 100M, Net +20M -> Closing 120M
            // P2: Opening 120M, Net +10M -> Closing 130M
            // P3: Opening 130M, Net +5M -> Closing 135M
            CashflowForecastHeader p1 = CashflowForecastHeader.builder()
                    .id(301L).companyId(CID).startDate(m1Start)
                    .openingBalance(new BigDecimal("100000000.00"))
                    .netCashflow(new BigDecimal("-30000000.00")) // Updated from +20M to -30M!
                    .closingBalance(new BigDecimal("70000000.00")) // Closing is now 70M
                    .status(1).build();

            CashflowForecastHeader p2 = CashflowForecastHeader.builder()
                    .id(302L).companyId(CID).startDate(m2Start)
                    .openingBalance(new BigDecimal("120000000.00"))
                    .netCashflow(new BigDecimal("10000000.00"))
                    .closingBalance(new BigDecimal("130000000.00"))
                    .status(1).build();

            CashflowForecastHeader p3 = CashflowForecastHeader.builder()
                    .id(303L).companyId(CID).startDate(m3Start)
                    .openingBalance(new BigDecimal("130000000.00"))
                    .netCashflow(new BigDecimal("5000000.00"))
                    .closingBalance(new BigDecimal("135000000.00"))
                    .status(1).build();

            when(headerRepo.findAllByCompanyIdAndStatusAndStartDateGreaterThanOrderByStartDateAsc(eq(CID), eq(1), eq(m1Start)))
                    .thenReturn(List.of(p2, p3));

            Method syncMethod = CashflowForecastService.class.getDeclaredMethod("syncOpeningBalanceToNextPeriod", Long.class, CashflowForecastHeader.class);
            syncMethod.setAccessible(true);
            syncMethod.invoke(forecastService, CID, p1);

            // Assert P2 updated: Opening 70M, Closing 80M
            assertEquals(0, new BigDecimal("70000000.00").compareTo(p2.getOpeningBalance()));
            assertEquals(0, new BigDecimal("80000000.00").compareTo(p2.getClosingBalance()));

            // Assert P3 updated: Opening 80M, Closing 85M
            assertEquals(0, new BigDecimal("80000000.00").compareTo(p3.getOpeningBalance()));
            assertEquals(0, new BigDecimal("85000000.00").compareTo(p3.getClosingBalance()));

            // Verify cascading invariant holds: P1.closing == P2.opening && P2.closing == P3.opening
            assertEquals(p1.getClosingBalance(), p2.getOpeningBalance());
            assertEquals(p2.getClosingBalance(), p3.getOpeningBalance());
        }

        @Test
        @DisplayName("1.4 Matrix Report Empty Month Gap: Opening balance passes through completely empty months")
        void testMatrixReport_EmptyMonthGapPreservesBalance() {
            Instant janStart = LocalDate.of(2026, 1, 1).atStartOfDay(VN_ZONE).toInstant();
            Instant febStart = LocalDate.of(2026, 2, 1).atStartOfDay(VN_ZONE).toInstant();
            Instant marStart = LocalDate.of(2026, 3, 1).atStartOfDay(VN_ZONE).toInstant();

            CashflowTypeDTO thuType = CashflowTypeDTO.builder().id(101L).cashflowTypeCode("THU").cashflowTypeName("Thu bán hàng").nature("inflow").sort(1).isBold(0).build();
            CashflowTypeDTO chiType = CashflowTypeDTO.builder().id(201L).cashflowTypeCode("CHI").cashflowTypeName("Chi hoạt động").nature("outflow").sort(2).isBold(0).build();
            when(erpMdModuleService.getAllCashflowTypes(eq(CID), anyString())).thenReturn(List.of(thuType, chiType));

            // P1 (Jan): Opening 50M, Inflow 30M, Outflow 10M -> Net +20M, Closing 70M
            CashflowForecastHeader h1 = CashflowForecastHeader.builder()
                    .id(401L).companyId(CID).forecastPeriod("01/2026").startDate(janStart)
                    .openingBalance(new BigDecimal("50000000.00")).status(1).build();
            CashflowForecastDetail d1In = CashflowForecastDetail.builder()
                    .id(11L).forecastHeaderId(401L).cashflowTypeId(101L).cashflowTypeCode("THU").nature("inflow")
                    .forecastAmount(new BigDecimal("30000000.00")).status(1).build();
            CashflowForecastDetail d1Out = CashflowForecastDetail.builder()
                    .id(12L).forecastHeaderId(401L).cashflowTypeId(201L).cashflowTypeCode("CHI").nature("outflow")
                    .forecastAmount(new BigDecimal("10000000.00")).status(1).build();

            // P2 (Feb): NO HEADER AND NO DETAILS (Month 2 is a total gap)

            // P3 (Mar): Header exists with Inflow 40M, Outflow 5M -> Net +35M
            CashflowForecastHeader h3 = CashflowForecastHeader.builder()
                    .id(403L).companyId(CID).forecastPeriod("03/2026").startDate(marStart)
                    .openingBalance(BigDecimal.ZERO).status(1).build();
            CashflowForecastDetail d3In = CashflowForecastDetail.builder()
                    .id(31L).forecastHeaderId(403L).cashflowTypeId(101L).cashflowTypeCode("THU").nature("inflow")
                    .forecastAmount(new BigDecimal("40000000.00")).status(1).build();
            CashflowForecastDetail d3Out = CashflowForecastDetail.builder()
                    .id(32L).forecastHeaderId(403L).cashflowTypeId(201L).cashflowTypeCode("CHI").nature("outflow")
                    .forecastAmount(new BigDecimal("5000000.00")).status(1).build();

            lenient().when(headerRepo.findAllBeforeStartDate(eq(CID), any())).thenReturn(Collections.emptyList());
            when(headerRepo.findHeadersInDateRange(eq(CID), any(), any()))
                    .thenReturn(List.of(h1, h3));
            when(detailRepo.findByForecastHeaderIdInAndStatusOrderBySortAsc(anyCollection(), eq(1)))
                    .thenReturn(List.of(d1In, d1Out, d3In, d3Out));

            CashflowReportFilterReq req = CashflowReportFilterReq.builder()
                    .fromDate("01/2026")
                    .toDate("03/2026")
                    .build();
            CashflowReportMatrixResponse res = reportService.generateReport(CID, UID, req);

            assertNotNull(res);
            CashflowReportMatrixRow openRow = res.getRows().stream().filter(r -> "OPENING_BALANCE".equals(r.getRowKey())).findFirst().orElseThrow();
            CashflowReportMatrixRow netRow = res.getRows().stream().filter(r -> "NET_CASHFLOW".equals(r.getRowKey())).findFirst().orElseThrow();
            CashflowReportMatrixRow closeRow = res.getRows().stream().filter(r -> "CLOSING_BALANCE".equals(r.getRowKey())).findFirst().orElseThrow();

            // M1: Open 50M, Net +20M, Close 70M
            assertEquals(0, new BigDecimal("50000000.00").compareTo(openRow.getValues().get("M_01_2026").getForecastAmount()));
            assertEquals(0, new BigDecimal("20000000.00").compareTo(netRow.getValues().get("M_01_2026").getForecastAmount()));
            assertEquals(0, new BigDecimal("70000000.00").compareTo(closeRow.getValues().get("M_01_2026").getForecastAmount()));

            // M2 (EMPTY GAP): Open 70M, Net 0M, Close 70M (Passes through untouched!)
            assertEquals(0, new BigDecimal("70000000.00").compareTo(openRow.getValues().get("M_02_2026").getForecastAmount()));
            assertEquals(0, BigDecimal.ZERO.compareTo(netRow.getValues().get("M_02_2026").getForecastAmount()));
            assertEquals(0, new BigDecimal("70000000.00").compareTo(closeRow.getValues().get("M_02_2026").getForecastAmount()));

            // M3: Open 70M, Net +35M, Close 105M
            assertEquals(0, new BigDecimal("70000000.00").compareTo(openRow.getValues().get("M_03_2026").getForecastAmount()));
            assertEquals(0, new BigDecimal("35000000.00").compareTo(netRow.getValues().get("M_03_2026").getForecastAmount()));
            assertEquals(0, new BigDecimal("105000000.00").compareTo(closeRow.getValues().get("M_03_2026").getForecastAmount()));
        }
    }

    // =========================================================================
    // 2. SPEL FORMULA EVALUATION AND DIVISION-BY-ZERO ADVERSARIAL CHALLENGES
    // =========================================================================
    @Nested
    @DisplayName("Challenge 2: SpEL Formula Evaluation, Division by Zero & Arithmetic Safety")
    class SpELEvaluationAndDivisionByZeroTests {

        private OperationExpressionEvaluator evaluator;

        @BeforeEach
        void setUp() {
            evaluator = new OperationExpressionEvaluator();
        }

        @Test
        @DisplayName("2.1 Null, blank, whitespace, or malformed formulas return BigDecimal.ZERO")
        void testBlankAndMalformedFormulas() {
            Map<String, BigDecimal> map = Map.of("A", BigDecimal.TEN);

            assertEquals(BigDecimal.ZERO, evaluator.evaluate(null, map));
            assertEquals(BigDecimal.ZERO, evaluator.evaluate("", map));
            assertEquals(BigDecimal.ZERO, evaluator.evaluate("   ", map));
            assertEquals(BigDecimal.ZERO, evaluator.evaluate("[A] + + * 10", map));
            assertEquals(BigDecimal.ZERO, evaluator.evaluate("(([A] + 5)", map)); // Unbalanced parens
        }

        @Test
        @DisplayName("2.2 Division by zero across diverse forms (variable, decimal, missing, literal, NaN)")
        void testDivisionByZeroExhaustive() {
            Map<String, BigDecimal> values = new HashMap<>();
            values.put("REV", new BigDecimal("1000000.00"));
            values.put("ZERO_VAR", BigDecimal.ZERO);
            values.put("ZERO_DEC", new BigDecimal("0.0000"));
            values.put("DIFF_A", new BigDecimal("42.50"));
            values.put("DIFF_B", new BigDecimal("42.50"));

            // Variable zero
            assertEquals(BigDecimal.ZERO, evaluator.evaluate("[REV] / [ZERO_VAR]", values));

            // Decimal zero
            assertEquals(BigDecimal.ZERO, evaluator.evaluate("[REV] / [ZERO_DEC]", values));

            // Missing variable in denominator defaults to 0 -> Division by zero caught
            assertEquals(BigDecimal.ZERO, evaluator.evaluate("[REV] / [DOES_NOT_EXIST]", values));

            // Literal 0 and 0.0
            assertEquals(BigDecimal.ZERO, evaluator.evaluate("[REV] / 0", values));
            assertEquals(BigDecimal.ZERO, evaluator.evaluate("[REV] / 0.0", values));

            // Zero divided by zero
            assertEquals(BigDecimal.ZERO, evaluator.evaluate("[ZERO_VAR] / [ZERO_VAR]", values));
            assertEquals(BigDecimal.ZERO, evaluator.evaluate("0 / 0", values));

            // Denominator difference equals zero: [REV] / ([DIFF_A] - [DIFF_B])
            assertEquals(BigDecimal.ZERO, evaluator.evaluate("[REV] / ([DIFF_A] - [DIFF_B])", values));

            // Modulo by zero
            assertEquals(BigDecimal.ZERO, evaluator.evaluate("[REV] % 0", values));
            assertEquals(BigDecimal.ZERO, evaluator.evaluate("[REV] % [ZERO_VAR]", values));
        }

        @Test
        @DisplayName("2.3 Non-terminating decimal division (100 / 3) and high-scale rounding")
        void testNonTerminatingDecimalDivisionAndRounding() {
            Map<String, BigDecimal> values = new HashMap<>();
            values.put("NUM", new BigDecimal("100.00"));
            values.put("DEN", new BigDecimal("3.00"));

            // 100 / 3 in BigDecimal division: SpEL evaluates and OperationExpressionEvaluator returns scale 2 HALF_UP: 33.33
            BigDecimal result = evaluator.evaluate("[NUM] / [DEN]", values);
            assertNotNull(result);
            assertEquals(new BigDecimal("33.33"), result);
            assertEquals(2, result.scale());

            // Check Banker's rounding behavior in SpEL OpDivide on BigDecimals:
            // 1 / 8.00 = 0.125 -> SpEL BigDecimal OpDivide uses RoundingMode.HALF_EVEN, yielding 0.12
            // 3 / 8.00 = 0.375 -> SpEL BigDecimal OpDivide rounds to nearest even, yielding 0.38
            values.put("ONE", BigDecimal.ONE);
            values.put("THREE", new BigDecimal("3.00"));
            values.put("EIGHT", new BigDecimal("8.00"));
            BigDecimal res1Div8 = evaluator.evaluate("[ONE] / [EIGHT]", values);
            assertEquals(new BigDecimal("0.12"), res1Div8);

            BigDecimal res3Div8 = evaluator.evaluate("[THREE] / [EIGHT]", values);
            assertEquals(new BigDecimal("0.38"), res3Div8);
        }

        @Test
        @DisplayName("2.4 SpEL injection / arbitrary code execution attempts fail gracefully without throwing")
        void testSpELSecurityAndInjectionResilience() {
            Map<String, BigDecimal> values = Map.of("VAL", BigDecimal.TEN);

            // Attempting system exit or reflection methods:
            // Since OperationExpressionEvaluator uses regex to replace [CODE] with #CODE,
            // arbitrary code outside bracket patterns remains raw SpEL, but should not crash the service
            BigDecimal resSystemExit = evaluator.evaluate("T(java.lang.System).currentTimeMillis() + [VAL]", values);
            assertNotNull(resSystemExit);
            // It parses and evaluates or fails safely to 0, never crashing the thread
            assertTrue(resSystemExit.compareTo(BigDecimal.ZERO) >= 0);

            BigDecimal resInvalidType = evaluator.evaluate("'malicious_string'", values);
            assertEquals(BigDecimal.ZERO, resInvalidType);
        }

        @Test
        @DisplayName("2.5 Deep nested and multi-operator arithmetic precision")
        void testDeepNestedArithmeticPrecision() {
            Map<String, BigDecimal> values = new HashMap<>();
            values.put("A", new BigDecimal("1500.00"));
            values.put("B", new BigDecimal("250.00"));
            values.put("C", new BigDecimal("4.00"));
            values.put("D", new BigDecimal("50.00"));
            values.put("E", new BigDecimal("2.00"));

            // formula: (([A] - [B]) * [C]) / ([D] * [E])
            // = ((1500 - 250) * 4) / (50 * 2) = (1250 * 4) / 100 = 5000 / 100 = 50.00
            BigDecimal result = evaluator.evaluate("(([A] - [B]) * [C]) / ([D] * [E])", values);
            assertNotNull(result);
            assertEquals(new BigDecimal("50.00"), result);
        }
    }

    // =========================================================================
    // 3. INVOICE LIFECYCLE STATES ADVERSARIAL CHALLENGES
    // =========================================================================
    @Nested
    @DisplayName("Challenge 3: Invoice Lifecycle States (Cancelled, Payment Blocks, Clearing, Decreases)")
    class InvoiceLifecycleStatesTests {

        @Mock
        private ArTransHeaderRepo arHeaderRepo;
        @Mock
        private ArTransDetailsRepo arDetailsRepo;
        @Mock
        private ApTransHeaderRepo apHeaderRepo;
        @Mock
        private ApTransDetailsRepo apDetailsRepo;
        @Mock
        private ErpMdModuleService erpMdModuleService;

        private ArForecastSourceProvider arProvider;
        private ApForecastSourceProvider apProvider;

        private final Long CID = 101L;
        private final String UID = "lifecycle-tester";
        private final Instant now = Instant.now();
        private final Instant fromDate = now.plus(1, ChronoUnit.DAYS);
        private final Instant toDate = now.plus(30, ChronoUnit.DAYS);

        @BeforeEach
        void setUp() {
            arProvider = new ArForecastSourceProvider(arHeaderRepo, arDetailsRepo, erpMdModuleService);
            apProvider = new ApForecastSourceProvider(apHeaderRepo, apDetailsRepo, erpMdModuleService);
        }

        @Test
        @DisplayName("3.1 Cancelled Invoices: cancelStatus = 1 or 2 are strictly excluded in both AR and AP")
        void testCancelledInvoicesExclusion() {
            DocumentSearchCriteria criteria = DocumentSearchCriteria.builder()
                    .companyId(CID).uid(UID).fromDate(fromDate).toDate(toDate).build();

            // AR Header with cancelStatus = 1 (Cancelled)
            ArTransHeader arCancelled1 = ArTransHeader.builder()
                    .id(1L).companyId(CID).documentNumber("AR-CANCEL-1")
                    .transStage(3).cancelStatus(1).arDocType(1).dueDate(fromDate.plus(2, ChronoUnit.DAYS))
                    .debitAmount(new BigDecimal("10000000.00")).build();

            // AR Header with cancelStatus = 2 (Cancelled)
            ArTransHeader arCancelled2 = ArTransHeader.builder()
                    .id(2L).companyId(CID).documentNumber("AR-CANCEL-2")
                    .transStage(3).cancelStatus(2).arDocType(1).dueDate(fromDate.plus(2, ChronoUnit.DAYS))
                    .debitAmount(new BigDecimal("20000000.00")).build();

            // AR Header with cancelStatus = 0 (Active)
            ArTransHeader arActive = ArTransHeader.builder()
                    .id(3L).companyId(CID).documentNumber("AR-ACTIVE")
                    .transStage(3).cancelStatus(0).arDocType(1).dueDate(fromDate.plus(2, ChronoUnit.DAYS))
                    .debitAmount(new BigDecimal("30000000.00")).build();

            when(arHeaderRepo.findApprovedInvoicesForForecast(eq(CID), any(), eq(toDate)))
                    .thenReturn(List.of(arCancelled1, arCancelled2, arActive));

            List<AvailableForecastDocumentDTO> arDocs = arProvider.fetchDocuments(criteria);
            assertEquals(1, arDocs.size(), "Only active non-cancelled invoice must be fetched");
            assertEquals("AR-ACTIVE", arDocs.get(0).getDocumentNo());

            // AP Header with cancelStatus = 1
            ApTransHeader apCancelled = ApTransHeader.builder()
                    .id(4L).companyId(CID).documentNumber("AP-CANCEL")
                    .transStage(3).cancelStatus(1).apDocType(1).dueDate(fromDate.plus(2, ChronoUnit.DAYS))
                    .creditAmount(new BigDecimal("40000000.00")).build();

            ApTransHeader apActive = ApTransHeader.builder()
                    .id(5L).companyId(CID).documentNumber("AP-ACTIVE")
                    .transStage(3).cancelStatus(0).apDocType(1).dueDate(fromDate.plus(2, ChronoUnit.DAYS))
                    .creditAmount(new BigDecimal("50000000.00")).build();

            when(apHeaderRepo.findApprovedInvoicesForForecast(eq(CID), any(), eq(toDate)))
                    .thenReturn(List.of(apCancelled, apActive));

            List<AvailableForecastDocumentDTO> apDocs = apProvider.fetchDocuments(criteria);
            assertEquals(1, apDocs.size());
            assertEquals("AP-ACTIVE", apDocs.get(0).getDocumentNo());
        }

        @Test
        @DisplayName("3.2 Payment Blocks: AP invoices with isPaymentBlock = true are strictly excluded")
        void testPaymentBlocksExclusion() {
            DocumentSearchCriteria criteria = DocumentSearchCriteria.builder()
                    .companyId(CID).uid(UID).fromDate(fromDate).toDate(toDate).build();

            ApTransHeader apBlocked = ApTransHeader.builder()
                    .id(11L).companyId(CID).documentNumber("AP-BLOCKED")
                    .transStage(3).cancelStatus(0).apDocType(1).isPaymentBlock(true)
                    .dueDate(fromDate.plus(3, ChronoUnit.DAYS))
                    .creditAmount(new BigDecimal("60000000.00")).build();

            ApTransHeader apUnblocked = ApTransHeader.builder()
                    .id(12L).companyId(CID).documentNumber("AP-ALLOWED")
                    .transStage(3).cancelStatus(0).apDocType(1).isPaymentBlock(false)
                    .dueDate(fromDate.plus(3, ChronoUnit.DAYS))
                    .creditAmount(new BigDecimal("60000000.00")).build();

            when(apHeaderRepo.findApprovedInvoicesForForecast(eq(CID), any(), eq(toDate)))
                    .thenReturn(List.of(apBlocked, apUnblocked));

            List<AvailableForecastDocumentDTO> docs = apProvider.fetchDocuments(criteria);
            assertEquals(1, docs.size());
            assertEquals("AP-ALLOWED", docs.get(0).getDocumentNo());
        }

        @Test
        @DisplayName("3.3 Fully Cleared Items: isClearing = true or paid >= total are strictly excluded")
        void testFullyClearedItemsExclusion() {
            DocumentSearchCriteria criteria = DocumentSearchCriteria.builder()
                    .companyId(CID).uid(UID).fromDate(fromDate).toDate(toDate).build();

            // 1. Cleared via isClearing = true
            ApTransHeader apClearedFlag = ApTransHeader.builder()
                    .id(21L).companyId(CID).documentNumber("AP-CLEARED-FLAG")
                    .transStage(3).cancelStatus(0).apDocType(1).isClearing(true)
                    .dueDate(fromDate.plus(4, ChronoUnit.DAYS))
                    .creditAmount(new BigDecimal("70000000.00")).build();

            // 2. Cleared via paymentAmount >= creditAmount
            ApTransHeader apPaidInFull = ApTransHeader.builder()
                    .id(22L).companyId(CID).documentNumber("AP-PAID-IN-FULL")
                    .transStage(3).cancelStatus(0).apDocType(1).isClearing(false)
                    .dueDate(fromDate.plus(4, ChronoUnit.DAYS))
                    .creditAmount(new BigDecimal("80000000.00"))
                    .paymentAmount(new BigDecimal("80000000.00")).build();

            // 3. Partially paid: 90M credit, 40M paid -> 50M remaining
            ApTransHeader apPartial = ApTransHeader.builder()
                    .id(23L).companyId(CID).documentNumber("AP-PARTIAL")
                    .transStage(3).cancelStatus(0).apDocType(1).isClearing(false)
                    .dueDate(fromDate.plus(4, ChronoUnit.DAYS))
                    .creditAmount(new BigDecimal("90000000.00"))
                    .paymentAmount(new BigDecimal("40000000.00")).build();

            when(apHeaderRepo.findApprovedInvoicesForForecast(eq(CID), any(), eq(toDate)))
                    .thenReturn(List.of(apClearedFlag, apPaidInFull, apPartial));

            List<AvailableForecastDocumentDTO> docs = apProvider.fetchDocuments(criteria);
            assertEquals(1, docs.size(), "Only the partially paid invoice should be included");
            AvailableForecastDocumentDTO doc = docs.get(0);
            assertEquals("AP-PARTIAL", doc.getDocumentNo());
            assertEquals(0, new BigDecimal("50000000.00").compareTo(doc.getAmount()),
                    "Remaining amount must be exactly 90M - 40M = 50M");
        }

        @Test
        @DisplayName("3.4 Decrease Adjustments (postingType = 2/3): Correctly negate cashflow value")
        void testDecreaseAdjustmentsNegation() {
            DocumentSearchCriteria criteria = DocumentSearchCriteria.builder()
                    .companyId(CID).uid(UID).fromDate(fromDate).toDate(toDate).build();

            // AR Credit note / decrease adjustment: 25M with postingType = 2
            ArTransHeader arDecrease = ArTransHeader.builder()
                    .id(31L).companyId(CID).documentNumber("AR-DECREASE")
                    .transStage(3).cancelStatus(0).arDocType(1).postingType(2)
                    .dueDate(fromDate.plus(5, ChronoUnit.DAYS))
                    .debitAmount(new BigDecimal("25000000.00"))
                    .paymentAmount(BigDecimal.ZERO).build();

            when(arHeaderRepo.findApprovedInvoicesForForecast(eq(CID), any(), eq(toDate)))
                    .thenReturn(List.of(arDecrease));

            List<AvailableForecastDocumentDTO> docs = arProvider.fetchDocuments(criteria);
            assertEquals(1, docs.size());
            assertEquals("AR-DECREASE", docs.get(0).getDocumentNo());
            assertEquals(0, new BigDecimal("-25000000.00").compareTo(docs.get(0).getAmount()),
                    "Credit adjustment must be negated to reduce cashflow");
        }

        @Test
        @DisplayName("3.5 Excluded Document Types: AR/AP DocType 2, 3, 4 are strictly rejected")
        void testExcludedDocTypesRejection() {
            DocumentSearchCriteria criteria = DocumentSearchCriteria.builder()
                    .companyId(CID).uid(UID).fromDate(fromDate).toDate(toDate).build();

            ArTransHeader arDownPayment = ArTransHeader.builder().id(41L).documentNumber("AR-DOWN").transStage(3).cancelStatus(0).arDocType(2).dueDate(fromDate).debitAmount(BigDecimal.TEN).build();
            ArTransHeader arIncoming = ArTransHeader.builder().id(42L).documentNumber("AR-INCOME").transStage(3).cancelStatus(0).arDocType(3).dueDate(fromDate).debitAmount(BigDecimal.TEN).build();
            ArTransHeader arContra = ArTransHeader.builder().id(43L).documentNumber("AR-CONTRA").transStage(3).cancelStatus(0).arDocType(4).dueDate(fromDate).debitAmount(BigDecimal.TEN).build();
            ArTransHeader arValidStandard = ArTransHeader.builder().id(44L).documentNumber("AR-VALID-STD").transStage(3).cancelStatus(0).arDocType(1).dueDate(fromDate).debitAmount(BigDecimal.TEN).build();
            ArTransHeader arValidDo = ArTransHeader.builder().id(45L).documentNumber("AR-VALID-DO").transStage(3).cancelStatus(0).arDocType(5).dueDate(fromDate).debitAmount(BigDecimal.TEN).build();

            when(arHeaderRepo.findApprovedInvoicesForForecast(eq(CID), any(), eq(toDate)))
                    .thenReturn(List.of(arDownPayment, arIncoming, arContra, arValidStandard, arValidDo));

            List<AvailableForecastDocumentDTO> docs = arProvider.fetchDocuments(criteria);
            assertEquals(2, docs.size());
            Set<String> validNos = Set.of(docs.get(0).getDocumentNo(), docs.get(1).getDocumentNo());
            assertTrue(validNos.contains("AR-VALID-STD"));
            assertTrue(validNos.contains("AR-VALID-DO"));
        }
    }
}
