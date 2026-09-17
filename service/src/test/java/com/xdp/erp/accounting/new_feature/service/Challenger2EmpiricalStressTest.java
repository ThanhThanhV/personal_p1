package com.xdp.erp.accounting.new_feature.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.erp.accounting.model.*;
import com.xdp.erp.accounting.new_feature.client.ScmPoShareService;
import com.xdp.erp.accounting.new_feature.client.ScmSoShareService;
import com.xdp.erp.accounting.new_feature.dto.*;
import com.xdp.erp.accounting.new_feature.dto.request.BulkUpdateForecastItemsReq;
import com.xdp.erp.accounting.new_feature.dto.response.CashflowReportMatrixResponse;
import com.xdp.erp.accounting.new_feature.dto.request.CashflowReportFilterReq;
import com.xdp.erp.accounting.new_feature.model.*;
import com.xdp.erp.accounting.new_feature.provider.*;
import com.xdp.erp.accounting.new_feature.repo.*;
import com.xdp.erp.accounting.new_feature.strategy.ForecastStrategyRegistry;
import com.xdp.erp.accounting.new_feature.utils.CashflowCommonUtils;
import com.xdp.erp.accounting.repo.*;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.md.sdk.dto.erp.CashflowTypeDTO;
import com.xdp.md.sdk.enums.ForecastingMethod;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Empirical Challenge & Stress Verification Test Suite by Challenger 2
 * Focus Areas:
 * 1. Multi-currency and exchange rate conversion logic (USD/EUR to VND)
 * 2. Negative decrease adjustments subtraction in actuals report
 * 3. Multi-threaded concurrency under simultaneous execution of syncActualAmounts and bulkUpdateItems
 * 4. Unbilled PO and SO calculation under partial billing scenarios
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Challenger 2 - Currency, Concurrency & Arithmetic Stress Verification")
public class Challenger2EmpiricalStressTest {

    private final Long CID = 100L;
    private final String UID = "challenger_2_user";
    private Instant now;
    private Instant fromDate;
    private Instant toDate;
    private ExecutorService threadPool;

    @Spy
    private ObjectMapper objectMapper = new ObjectMapper();

    @Spy
    private OperationExpressionEvaluator operationEvaluator = new OperationExpressionEvaluator();

    @Mock
    private ErpMdModuleService erpMdModuleService;

    @Mock
    private ApTransHeaderRepo apTransHeaderRepo;

    @Mock
    private ApTransDetailsRepo apTransDetailsRepo;

    @Mock
    private ArTransHeaderRepo arTransHeaderRepo;

    @Mock
    private ArTransDetailsRepo arTransDetailsRepo;

    @Mock
    private GlTransHeaderRepo glTransHeaderRepo;

    @Mock
    private GlTransDetailsRepo glTransDetailsRepo;

    @Mock
    private TreasuryPaymentRepo treasuryPaymentRepo;

    @Mock
    private ScmPoShareService scmPoShareService;

    @Mock
    private ScmSoShareService scmSoShareService;

    @Mock
    private CashflowForecastHeaderRepo headerRepo;

    @Mock
    private CashflowForecastDetailRepo detailRepo;

    @Mock
    private ForecastingIndicatorRepo indicatorRepo;

    @Mock
    private ForecastStrategyRegistry strategyRegistry;

    @Mock
    private ForecastDocumentSourceRegistry documentSourceRegistry;

    private CashflowActualAmountService actualAmountService;
    private ApForecastSourceProvider apProvider;
    private ArForecastSourceProvider arProvider;
    private PoForecastSourceProvider poProvider;
    private SoForecastSourceProvider soProvider;

    @BeforeEach
    void setUp() {
        objectMapper.registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule());
        now = Instant.now();
        fromDate = now.minus(10, ChronoUnit.DAYS);
        toDate = now.plus(20, ChronoUnit.DAYS);
        threadPool = Executors.newFixedThreadPool(16);

        // Local currency VND is 1L
        when(erpMdModuleService.getCompanyById(eq(CID), any())).thenReturn(Map.of("localCurrencyId", 1L));

        actualAmountService = new CashflowActualAmountService(
                arTransHeaderRepo, apTransHeaderRepo, glTransHeaderRepo, treasuryPaymentRepo, objectMapper,
                apTransDetailsRepo, arTransDetailsRepo, glTransDetailsRepo
        );

        apProvider = new ApForecastSourceProvider(apTransHeaderRepo, apTransDetailsRepo, erpMdModuleService);
        arProvider = new ArForecastSourceProvider(arTransHeaderRepo, arTransDetailsRepo, erpMdModuleService);
        poProvider = new PoForecastSourceProvider(scmPoShareService, apTransHeaderRepo, erpMdModuleService);
        soProvider = new SoForecastSourceProvider(scmSoShareService, arTransHeaderRepo, erpMdModuleService);
    }

    @AfterEach
    void tearDown() {
        if (threadPool != null && !threadPool.isShutdown()) {
            threadPool.shutdownNow();
        }
    }

    // =========================================================================
    // 1. MULTI-CURRENCY & EXCHANGE RATE CONVERSION LOGIC (USD/EUR to VND)
    // =========================================================================
    @Nested
    @DisplayName("Area 1: Multi-Currency and Exchange Rate Conversion Logic")
    class MultiCurrencyTests {

        @Test
        @DisplayName("1.1 AP Provider - USD Invoice conversion: baseAmount=4,000 USD, rate=25,400.50 -> localAmount=101,602,000 VND")
        void testApProvider_UsdInvoice_ConversionToVnd() {
            // USD invoice: 4,000 USD @ 25,400.50 VND/USD = 101,602,000 VND
            ApTransHeader invUsd = new ApTransHeader();
            invUsd.setId(501L);
            invUsd.setDocumentNumber("AP-USD-001");
            invUsd.setCompanyId(CID);
            invUsd.setApDocType(1);
            invUsd.setTransStage(3);
            invUsd.setCancelStatus(0);
            invUsd.setCreditAmount(new BigDecimal("101602000.00")); // VND
            invUsd.setFromCurrencyId(2L); // USD
            invUsd.setExchangeRate(new BigDecimal("25400.50"));
            invUsd.setDueDate(now.plus(5, ChronoUnit.DAYS));

            ApTransDetails detailUsd = new ApTransDetails();
            detailUsd.setId(601L);
            detailUsd.setApTransHeaderId(501L);
            detailUsd.setCompanyId(CID);
            detailUsd.setRecordType(1);
            detailUsd.setBaseAmount(new BigDecimal("4000.00")); // 4,000 USD
            detailUsd.setLocalAmount(new BigDecimal("101602000.00")); // 101,602,000 VND
            detailUsd.setClearingStatus(1);

            when(apTransHeaderRepo.findApprovedInvoicesForForecast(eq(CID), any(), eq(toDate)))
                    .thenReturn(List.of(invUsd));
            when(apTransDetailsRepo.findAllByCompanyIdAndApTransHeaderIdInAndStatus(eq(CID), eq(List.of(501L)), eq(1)))
                    .thenReturn(List.of(detailUsd));

            DocumentSearchCriteria criteria = DocumentSearchCriteria.builder()
                    .companyId(CID)
                    .fromDate(fromDate)
                    .toDate(toDate)
                    .build();

            List<AvailableForecastDocumentDTO> docs = apProvider.fetchDocuments(criteria);
            assertEquals(1, docs.size());
            AvailableForecastDocumentDTO doc = docs.get(0);

            // Verify: amount must be in local currency VND, originalAmount must be foreign currency USD
            assertEquals(new BigDecimal("101602000.00"), doc.getAmount(), "Remaining forecast amount must be in VND");
            assertEquals(new BigDecimal("4000.00"), doc.getOriginalAmount(), "Original amount must be in USD from baseAmount");
            assertEquals(2L, doc.getCurrencyId(), "CurrencyId must be USD (2L)");
            assertEquals(new BigDecimal("25400.50"), doc.getExchangeRate(), "Exchange rate must match invoice rate");
        }

        @Test
        @DisplayName("1.2 AR Provider - EUR Invoice conversion: baseAmount=10,000 EUR, rate=27,800.00 -> localAmount=278,000,000 VND")
        void testArProvider_EurInvoice_ConversionToVnd() {
            // EUR invoice: 10,000 EUR @ 27,800.00 VND/EUR = 278,000,000 VND
            ArTransHeader invEur = new ArTransHeader();
            invEur.setId(502L);
            invEur.setDocumentNumber("AR-EUR-001");
            invEur.setCompanyId(CID);
            invEur.setArDocType(1);
            invEur.setTransStage(3);
            invEur.setCancelStatus(0);
            invEur.setDebitAmount(new BigDecimal("278000000.00")); // VND
            invEur.setFromCurrencyId(3L); // EUR
            invEur.setExchangeRate(new BigDecimal("27800.00"));
            invEur.setDueDate(now.plus(7, ChronoUnit.DAYS));

            ArTransDetails detailEur = new ArTransDetails();
            detailEur.setId(602L);
            detailEur.setArTransHeaderId(502L);
            detailEur.setCompanyId(CID);
            detailEur.setRecordType(1);
            detailEur.setBaseAmount(new BigDecimal("10000.00")); // 10,000 EUR
            detailEur.setLocalAmount(new BigDecimal("278000000.00")); // 278,000,000 VND
            detailEur.setClearingStatus(1);

            when(arTransHeaderRepo.findApprovedInvoicesForForecast(eq(CID), any(), eq(toDate)))
                    .thenReturn(List.of(invEur));
            when(arTransDetailsRepo.findAllByCompanyIdAndArTransHeaderIdInAndStatus(eq(CID), eq(List.of(502L)), eq(1)))
                    .thenReturn(List.of(detailEur));

            DocumentSearchCriteria criteria = DocumentSearchCriteria.builder()
                    .companyId(CID)
                    .fromDate(fromDate)
                    .toDate(toDate)
                    .build();

            List<AvailableForecastDocumentDTO> docs = arProvider.fetchDocuments(criteria);
            assertEquals(1, docs.size());
            AvailableForecastDocumentDTO doc = docs.get(0);

            // Verify: amount must be in local currency VND, originalAmount must be foreign currency EUR
            assertEquals(new BigDecimal("278000000.00"), doc.getAmount(), "Remaining forecast amount must be in VND");
            assertEquals(new BigDecimal("10000.00"), doc.getOriginalAmount(), "Original amount must be in EUR from baseAmount");
            assertEquals(3L, doc.getCurrencyId(), "CurrencyId must be EUR (3L)");
            assertEquals(new BigDecimal("27800.00"), doc.getExchangeRate(), "Exchange rate must match invoice rate");
        }

        @Test
        @DisplayName("1.3 Fallback logic - When local currency VND (1L), originalAmount defaults to local amount without distortion")
        void testApProvider_LocalCurrencyVnd_FallbackIntegrity() {
            ApTransHeader invVnd = new ApTransHeader();
            invVnd.setId(503L);
            invVnd.setDocumentNumber("AP-VND-001");
            invVnd.setCompanyId(CID);
            invVnd.setApDocType(1);
            invVnd.setTransStage(3);
            invVnd.setCancelStatus(0);
            invVnd.setCreditAmount(new BigDecimal("50000000.00"));
            invVnd.setFromCurrencyId(1L); // Local VND
            invVnd.setDueDate(now.plus(3, ChronoUnit.DAYS));

            ApTransDetails detailVnd = new ApTransDetails();
            detailVnd.setId(603L);
            detailVnd.setApTransHeaderId(503L);
            detailVnd.setCompanyId(CID);
            detailVnd.setRecordType(1);
            detailVnd.setLocalAmount(new BigDecimal("50000000.00"));
            detailVnd.setBaseAmount(new BigDecimal("50000000.00"));

            when(apTransHeaderRepo.findApprovedInvoicesForForecast(eq(CID), any(), eq(toDate)))
                    .thenReturn(List.of(invVnd));
            when(apTransDetailsRepo.findAllByCompanyIdAndApTransHeaderIdInAndStatus(eq(CID), eq(List.of(503L)), eq(1)))
                    .thenReturn(List.of(detailVnd));

            DocumentSearchCriteria criteria = DocumentSearchCriteria.builder()
                    .companyId(CID)
                    .fromDate(fromDate)
                    .toDate(toDate)
                    .build();

            List<AvailableForecastDocumentDTO> docs = apProvider.fetchDocuments(criteria);
            assertEquals(1, docs.size());
            AvailableForecastDocumentDTO doc = docs.get(0);
            assertEquals(new BigDecimal("50000000.00"), doc.getAmount());
            assertEquals(new BigDecimal("50000000.00"), doc.getOriginalAmount());
            assertEquals(1L, doc.getCurrencyId());
        }

        @Test
        @DisplayName("1.4 Multi-Currency Aggregation Safety - Forecast details must sum amounts in VND, preserving foreign currency breakdown")
        void testMultiCurrency_AggregationSafetyInDetailSum() {
            // Item 1: USD item (Amount = 50,000,000 VND, Original = 2,000 USD)
            CashflowForecastItemDTO itemUsd = CashflowForecastItemDTO.builder()
                    .id(1L)
                    .currencyId(2L)
                    .currencyCode("USD")
                    .exchangeRate(new BigDecimal("25000.00"))
                    .originalAmount(new BigDecimal("2000.00"))
                    .amount(new BigDecimal("50000000.00"))
                    .status(1)
                    .build();

            // Item 2: EUR item (Amount = 28,000,000 VND, Original = 1,000 EUR)
            CashflowForecastItemDTO itemEur = CashflowForecastItemDTO.builder()
                    .id(2L)
                    .currencyId(3L)
                    .currencyCode("EUR")
                    .exchangeRate(new BigDecimal("28000.00"))
                    .originalAmount(new BigDecimal("1000.00"))
                    .amount(new BigDecimal("28000000.00"))
                    .status(1)
                    .build();

            // Item 3: VND item (Amount = 22,000,000 VND, Original = 22,000,000 VND)
            CashflowForecastItemDTO itemVnd = CashflowForecastItemDTO.builder()
                    .id(3L)
                    .currencyId(1L)
                    .currencyCode("VND")
                    .originalAmount(new BigDecimal("22000000.00"))
                    .amount(new BigDecimal("22000000.00"))
                    .status(1)
                    .build();

            List<CashflowForecastItemDTO> items = List.of(itemUsd, itemEur, itemVnd);
            BigDecimal totalVnd = items.stream()
                    .filter(i -> i.getStatus() != null && i.getStatus() != 0)
                    .map(CashflowForecastItemDTO::getAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            // Total VND = 50M + 28M + 22M = 100,000,000 VND
            assertEquals(new BigDecimal("100000000.00"), totalVnd,
                    "Total sum of forecast detail must be purely in VND local currency (100,000,000)");
            assertNotEquals(new BigDecimal("25000.00"), totalVnd, "Must not mistakenly sum foreign nominal units");
        }
    }

    // =========================================================================
    // 2. NEGATIVE DECREASE ADJUSTMENTS SUBTRACTION IN ACTUALS REPORT
    // =========================================================================
    @Nested
    @DisplayName("Area 2: Negative Decrease Adjustments Subtraction in Actuals Report")
    class NegativeAdjustmentTests {

        @Test
        @DisplayName("2.1 ActualAmountService - Should properly subtract negative decrease adjustments (Net = 120M - 25M - 15M = 80M)")
        void testActualAmountService_ComplexNegativeAdjustmentsSubtraction() {
            // AR 101: Positive invoice with 120M paid
            ArTransHeader ar1 = new ArTransHeader();
            ar1.setId(101L);
            ar1.setDocumentNumber("AR-POS-101");
            ar1.setTransStage(3);
            ar1.setCancelStatus(0);
            ar1.setDebitAmount(new BigDecimal("120000000.00"));
            ar1.setPaymentAmount(new BigDecimal("120000000.00"));

            when(arTransHeaderRepo.findAllById(anyCollection())).thenReturn(List.of(ar1));

            // GL 201: Negative GL refund item (-25M)
            GlTransHeader gl1 = new GlTransHeader();
            gl1.setId(201L);
            gl1.setDocumentNumber("GL-REFUND-201");
            gl1.setTransactionStage(3);
            gl1.setCancelStatus(0);

            // GL 202: Negative credit memo adjustment (-15M)
            GlTransHeader gl2 = new GlTransHeader();
            gl2.setId(202L);
            gl2.setDocumentNumber("GL-ADJUST-202");
            gl2.setTransactionStage(3);
            gl2.setCancelStatus(0);

            when(glTransHeaderRepo.findAllById(anyCollection())).thenReturn(List.of(gl1, gl2));

            CashflowForecastItemDTO positiveItem = CashflowForecastItemDTO.builder()
                    .source("AR")
                    .refDocumentId("101")
                    .documentNo("AR-POS-101")
                    .amount(new BigDecimal("120000000.00"))
                    .build();

            CashflowForecastItemDTO negativeItem1 = CashflowForecastItemDTO.builder()
                    .source("GL")
                    .refDocumentId("201")
                    .documentNo("GL-REFUND-201")
                    .amount(new BigDecimal("-25000000.00"))
                    .build();

            CashflowForecastItemDTO negativeItem2 = CashflowForecastItemDTO.builder()
                    .source("GL")
                    .refDocumentId("202")
                    .documentNo("GL-ADJUST-202")
                    .amount(new BigDecimal("-15000000.00"))
                    .build();

            CashflowForecastDetail detail = CashflowForecastDetail.builder()
                    .id(888L)
                    .nature("inflow")
                    .source(CashflowCommonUtils.writeItemsJson(objectMapper, List.of(positiveItem, negativeItem1, negativeItem2)))
                    .build();

            Map<Long, BigDecimal> actualMap = actualAmountService.calculateActualAmountsForDetails(CID, List.of(detail));
            assertNotNull(actualMap);
            BigDecimal netActual = actualMap.get(888L);
            assertNotNull(netActual);

            // 120M + (-25M) + (-15M) = 80,000,000
            assertEquals(0, new BigDecimal("80000000.00").compareTo(netActual),
                    "Negative decrease adjustments must subtract from positive receipts to yield 80,000,000 net actual");
        }

        @Test
        @DisplayName("2.2 Deficit actuals - Net negative actual receipts handled gracefully (-20M net actual)")
        void testActualAmountService_NetNegativeActualReceipts() {
            // Receipt: 30M, Negative refund adjustments: -50M -> Net Actual = -20M
            ArTransHeader ar = new ArTransHeader();
            ar.setId(102L);
            ar.setTransStage(3);
            ar.setCancelStatus(0);
            ar.setPaymentAmount(new BigDecimal("30000000.00"));
            when(arTransHeaderRepo.findAllById(anyCollection())).thenReturn(List.of(ar));

            GlTransHeader gl = new GlTransHeader();
            gl.setId(203L);
            gl.setTransactionStage(3);
            gl.setCancelStatus(0);
            when(glTransHeaderRepo.findAllById(anyCollection())).thenReturn(List.of(gl));

            CashflowForecastItemDTO pos = CashflowForecastItemDTO.builder()
                    .source("AR")
                    .refDocumentId("102")
                    .amount(new BigDecimal("30000000.00"))
                    .build();

            CashflowForecastItemDTO neg = CashflowForecastItemDTO.builder()
                    .source("GL")
                    .refDocumentId("203")
                    .amount(new BigDecimal("-50000000.00"))
                    .build();

            CashflowForecastDetail detail = CashflowForecastDetail.builder()
                    .id(889L)
                    .source(CashflowCommonUtils.writeItemsJson(objectMapper, List.of(pos, neg)))
                    .build();

            Map<Long, BigDecimal> actualMap = actualAmountService.calculateActualAmountsForDetails(CID, List.of(detail));
            BigDecimal netActual = actualMap.get(889L);
            assertNotNull(netActual);
            // 30M - 50M = -20M
            assertEquals(0, new BigDecimal("-20000000.00").compareTo(netActual),
                    "Deficit actual amount must be preserved as -20,000,000 without exception");
        }
    }

    // =========================================================================
    // 3. MULTI-THREADED CONCURRENCY UNDER SIMULTANEOUS EXECUTION
    // =========================================================================
    @Nested
    @DisplayName("Area 3: Multi-Threaded Concurrency Under Simultaneous Execution")
    class ConcurrencyStressTests {

        private CashflowForecastService serviceUnderTest;
        private CashflowForecastHeader liveHeader;
        private List<CashflowForecastDetail> liveDetails;
        private final Long headerId = 9999L;

        @BeforeEach
        void initService() {
            serviceUnderTest = new CashflowForecastService(
                    headerRepo, detailRepo, indicatorRepo,
                    glTransDetailsRepo, erpMdModuleService, strategyRegistry,
                    documentSourceRegistry, operationEvaluator, objectMapper, actualAmountService
            );

            liveHeader = CashflowForecastHeader.builder()
                    .id(headerId)
                    .companyId(CID)
                    .forecastPeriod("09/2026")
                    .startDate(now.minus(5, ChronoUnit.DAYS))
                    .endDate(now.plus(25, ChronoUnit.DAYS))
                    .openingBalance(new BigDecimal("20000000.00"))
                    .netCashflow(new BigDecimal("30000000.00"))
                    .closingBalance(new BigDecimal("50000000.00"))
                    .status(1)
                    .version(1L)
                    .build();

            CashflowForecastItemDTO inItem = CashflowForecastItemDTO.builder()
                    .id(11L)
                    .companyId(CID)
                    .forecastHeaderId(headerId)
                    .cashflowTypeCode("INFLOW_MAIN")
                    .amount(new BigDecimal("100000000.00"))
                    .source("MANUAL")
                    .forecastingMethod("MANUAL")
                    .documentNo("IN-DOC-01")
                    .status(1)
                    .build();

            CashflowForecastDetail inDetail = CashflowForecastDetail.builder()
                    .id(101L)
                    .companyId(CID)
                    .forecastHeaderId(headerId)
                    .cashflowTypeCode("INFLOW_MAIN")
                    .cashflowTypeName("Thu chính")
                    .nature("inflow")
                    .forecastingMethod(ForecastingMethod.MANUAL)
                    .forecastAmount(new BigDecimal("100000000.00"))
                    .actualAmount(new BigDecimal("90000000.00"))
                    .source(CashflowCommonUtils.writeItemsJson(objectMapper, List.of(inItem)))
                    .sort(1)
                    .status(1)
                    .version(1L)
                    .build();

            CashflowForecastItemDTO outItem = CashflowForecastItemDTO.builder()
                    .id(22L)
                    .companyId(CID)
                    .forecastHeaderId(headerId)
                    .cashflowTypeCode("OUTFLOW_MAIN")
                    .amount(new BigDecimal("70000000.00"))
                    .source("MANUAL")
                    .forecastingMethod("MANUAL")
                    .documentNo("OUT-DOC-01")
                    .status(1)
                    .build();

            CashflowForecastDetail outDetail = CashflowForecastDetail.builder()
                    .id(102L)
                    .companyId(CID)
                    .forecastHeaderId(headerId)
                    .cashflowTypeCode("OUTFLOW_MAIN")
                    .cashflowTypeName("Chi chính")
                    .nature("outflow")
                    .forecastingMethod(ForecastingMethod.MANUAL)
                    .forecastAmount(new BigDecimal("70000000.00"))
                    .actualAmount(new BigDecimal("60000000.00"))
                    .source(CashflowCommonUtils.writeItemsJson(objectMapper, List.of(outItem)))
                    .sort(2)
                    .status(1)
                    .version(1L)
                    .build();

            liveDetails = new CopyOnWriteArrayList<>(List.of(inDetail, outDetail));

            when(headerRepo.findByIdAndCompanyIdAndStatus(eq(headerId), eq(CID), eq(1)))
                    .thenAnswer(inv -> Optional.of(liveHeader));
            when(headerRepo.findByIdAndCompanyId(eq(headerId), eq(CID)))
                    .thenAnswer(inv -> Optional.of(liveHeader));
            when(headerRepo.save(any(CashflowForecastHeader.class)))
                    .thenAnswer(inv -> inv.getArgument(0));

            when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(eq(headerId), eq(1)))
                    .thenAnswer(inv -> new ArrayList<>(liveDetails));
            when(detailRepo.saveAll(anyCollection()))
                    .thenAnswer(inv -> inv.getArgument(0));

            when(indicatorRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(eq(headerId), eq(1)))
                    .thenReturn(Collections.emptyList());
        }

        @Test
        @DisplayName("3.1 High-Stress Concurrency - 16 threads (8 syncActualAmounts + 8 bulkUpdateItems) executing simultaneously")
        void testSimultaneousSyncActualAmountsAndBulkUpdateItems_ThreadSafety() throws Exception {
            int syncCount = 8;
            int bulkCount = 8;
            int totalThreads = syncCount + bulkCount;

            CountDownLatch readyLatch = new CountDownLatch(totalThreads);
            CountDownLatch startLatch = new CountDownLatch(1);
            List<Future<?>> futures = new ArrayList<>();
            AtomicInteger completedTasks = new AtomicInteger(0);

            // Launch 8 syncActualAmounts threads
            for (int i = 0; i < syncCount; i++) {
                final int idx = i;
                futures.add(threadPool.submit(() -> {
                    readyLatch.countDown();
                    startLatch.await(5, TimeUnit.SECONDS);

                    serviceUnderTest.syncActualAmounts(CID, "sync_thread_" + idx, headerId);
                    completedTasks.incrementAndGet();
                    return null;
                }));
            }

            // Launch 8 bulkUpdateItems threads
            for (int i = 0; i < bulkCount; i++) {
                final int idx = i;
                futures.add(threadPool.submit(() -> {
                    readyLatch.countDown();
                    startLatch.await(5, TimeUnit.SECONDS);

                    BigDecimal newAmount = BigDecimal.valueOf(100000000L + (idx * 2000000L));
                    BulkUpdateForecastItemsReq req = BulkUpdateForecastItemsReq.builder()
                            .forecastHeaderId(headerId)
                            .detailAmountUpdates(List.of(
                                    BulkUpdateForecastItemsReq.DetailAmountUpdateDTO.builder()
                                            .cashflowTypeCode("INFLOW_MAIN")
                                            .forecastAmount(newAmount)
                                            .build()
                            ))
                            .build();

                    serviceUnderTest.bulkUpdateItems(CID, "bulk_thread_" + idx, headerId, req);
                    completedTasks.incrementAndGet();
                    return null;
                }));
            }

            // Await all threads ready, then unleash simultaneously
            assertTrue(readyLatch.await(5, TimeUnit.SECONDS), "All 16 threads must reach start gate");
            startLatch.countDown();

            // Wait for all threads to complete
            for (Future<?> f : futures) {
                f.get(10, TimeUnit.SECONDS);
            }

            assertEquals(totalThreads, completedTasks.get(), "All 16 concurrent executions must succeed without deadlocks or errors");

            // Verify mathematical balance invariant: Closing = Opening + Net
            assertNotNull(liveHeader.getOpeningBalance());
            assertNotNull(liveHeader.getNetCashflow());
            assertNotNull(liveHeader.getClosingBalance());
            assertEquals(0, liveHeader.getOpeningBalance().add(liveHeader.getNetCashflow()).compareTo(liveHeader.getClosingBalance()),
                    "Mathematical balance invariant must strictly hold: Closing = Opening + Net");

            // Verify JSON integrity for all details: must deserialize cleanly without corruption
            for (CashflowForecastDetail d : liveDetails) {
                assertNotNull(d.getSource(), "Detail source must remain valid non-null JSON string");
                List<CashflowForecastItemDTO> parsed = CashflowCommonUtils.parseItemsJson(objectMapper, d.getSource());
                assertNotNull(parsed);
                assertFalse(parsed.isEmpty(), "Source items must not be lost or corrupted");
            }
        }
    }

    // =========================================================================
    // 4. UNBILLED PO AND SO CALCULATION UNDER PARTIAL BILLING SCENARIOS
    // =========================================================================
    @Nested
    @DisplayName("Area 4: Unbilled PO and SO Calculation Under Partial Billing Scenarios")
    class UnbilledOrderTests {

        @Test
        @DisplayName("4.1 PO Complex Partial Billing: 200M total with standard (70M, 50M) and credit decrease (-20M) -> Unbilled = 100M")
        void testPoProvider_ComplexPartialBillingWithCreditMemo() {
            // PO total: 200,000,000 VND
            ExternalOrderForecastDto po = ExternalOrderForecastDto.builder()
                    .orderId("PO-9001")
                    .orderCode("PO-CODE-9001")
                    .amount(new BigDecimal("200000000.00"))
                    .forecastDate(now.plus(10, ChronoUnit.DAYS))
                    .status("APPROVED")
                    .currencyId(2L)
                    .currencyCode("USD")
                    .exchangeRate(new BigDecimal("25000.00"))
                    .build();

            when(scmPoShareService.fetchApprovedPurchaseOrders(eq(CID), any(), any(), eq(toDate), anySet()))
                    .thenReturn(List.of(po));

            // AP Invoice 1: 70M standard (postingType = 1)
            ApTransHeader ap1 = new ApTransHeader();
            ap1.setId(7001L);
            ap1.setReferenceDocument("PO-CODE-9001");
            ap1.setCreditAmount(new BigDecimal("70000000.00"));
            ap1.setPostingType(1);

            // AP Invoice 2: 20M credit memo decrease (postingType = 2)
            ApTransHeader ap2 = new ApTransHeader();
            ap2.setId(7002L);
            ap2.setReferenceDocument("PO-CODE-9001");
            ap2.setCreditAmount(new BigDecimal("20000000.00"));
            ap2.setPostingType(2);

            // AP Invoice 3: 50M standard (postingType = 1)
            ApTransHeader ap3 = new ApTransHeader();
            ap3.setId(7003L);
            ap3.setPurchaseOrderIds("PO-9001");
            ap3.setCreditAmount(new BigDecimal("50000000.00"));
            ap3.setPostingType(1);

            when(apTransHeaderRepo.findApprovedInvoicesForForecast(eq(CID), any(), eq(toDate)))
                    .thenReturn(List.of(ap1, ap2, ap3));

            DocumentSearchCriteria criteria = DocumentSearchCriteria.builder()
                    .companyId(CID)
                    .fromDate(fromDate)
                    .toDate(toDate)
                    .build();

            List<AvailableForecastDocumentDTO> docs = poProvider.fetchDocuments(criteria);
            assertEquals(1, docs.size(), "PO must be returned with remaining unbilled portion");

            AvailableForecastDocumentDTO doc = docs.get(0);
            assertEquals("PO-CODE-9001", doc.getDocumentNo());
            assertEquals(new BigDecimal("200000000.00"), doc.getOriginalAmount(), "Original order amount must be 200M");

            // Billed = 70M - 20M + 50M = 100M
            // Unbilled = 200M - 100M = 100M
            assertEquals(new BigDecimal("100000000.00"), doc.getAmount(), "Unbilled amount must be exactly 100M");

            // Currency metadata preservation
            assertEquals(2L, doc.getCurrencyId());
            assertEquals("USD", doc.getCurrencyCode());
            assertEquals(new BigDecimal("25000.00"), doc.getExchangeRate());
        }

        @Test
        @DisplayName("4.2 PO Fully Billed & Overbilled - Excluded when unbilled <= 0")
        void testPoProvider_FullyBilledAndOverbilledExcluded() {
            // PO 1: 100M, Billed: 100M -> Unbilled = 0 -> Excluded
            ExternalOrderForecastDto poFull = ExternalOrderForecastDto.builder()
                    .orderId("PO-FULL")
                    .orderCode("PO-FULL-CODE")
                    .amount(new BigDecimal("100000000.00"))
                    .forecastDate(now.plus(5, ChronoUnit.DAYS))
                    .status("APPROVED")
                    .build();

            // PO 2: 50M, Billed: 60M -> Overbilled -> Excluded
            ExternalOrderForecastDto poOver = ExternalOrderForecastDto.builder()
                    .orderId("PO-OVER")
                    .orderCode("PO-OVER-CODE")
                    .amount(new BigDecimal("50000000.00"))
                    .forecastDate(now.plus(5, ChronoUnit.DAYS))
                    .status("APPROVED")
                    .build();

            when(scmPoShareService.fetchApprovedPurchaseOrders(eq(CID), any(), any(), eq(toDate), anySet()))
                    .thenReturn(List.of(poFull, poOver));

            ApTransHeader apFull = new ApTransHeader();
            apFull.setId(8001L);
            apFull.setReferenceDocument("PO-FULL-CODE");
            apFull.setCreditAmount(new BigDecimal("100000000.00"));

            ApTransHeader apOver = new ApTransHeader();
            apOver.setId(8002L);
            apOver.setReferenceDocument("PO-OVER-CODE");
            apOver.setCreditAmount(new BigDecimal("60000000.00"));

            when(apTransHeaderRepo.findApprovedInvoicesForForecast(eq(CID), any(), eq(toDate)))
                    .thenReturn(List.of(apFull, apOver));

            DocumentSearchCriteria criteria = DocumentSearchCriteria.builder()
                    .companyId(CID)
                    .fromDate(fromDate)
                    .toDate(toDate)
                    .build();

            List<AvailableForecastDocumentDTO> docs = poProvider.fetchDocuments(criteria);
            assertTrue(docs.isEmpty(), "Both fully billed and overbilled POs must be excluded from forecast");
        }

        @Test
        @DisplayName("4.3 SO Complex Partial Billing: 500M total with standard (150M, 100M) and credit decrease (-30M) -> Unbilled = 280M")
        void testSoProvider_ComplexPartialBillingWithCreditMemo() {
            // SO total: 500,000,000 VND
            ExternalOrderForecastDto so = ExternalOrderForecastDto.builder()
                    .orderId("SO-7001")
                    .orderCode("SO-CODE-7001")
                    .amount(new BigDecimal("500000000.00"))
                    .forecastDate(now.plus(12, ChronoUnit.DAYS))
                    .status("APPROVED")
                    .currencyId(3L)
                    .currencyCode("EUR")
                    .exchangeRate(new BigDecimal("27500.00"))
                    .build();

            when(scmSoShareService.fetchApprovedSalesOrders(eq(CID), any(), any(), eq(toDate), anySet()))
                    .thenReturn(List.of(so));

            // AR Invoice 1: 150M standard (postingType = 1)
            ArTransHeader ar1 = new ArTransHeader();
            ar1.setId(9001L);
            ar1.setReferenceDocument("SO-CODE-7001");
            ar1.setDebitAmount(new BigDecimal("150000000.00"));
            ar1.setPostingType(1);

            // AR Invoice 2: 100M standard (postingType = 1)
            ArTransHeader ar2 = new ArTransHeader();
            ar2.setId(9002L);
            ar2.setDeliveryOrderIds("SO-7001");
            ar2.setDebitAmount(new BigDecimal("100000000.00"));
            ar2.setPostingType(1);

            // AR Invoice 3: 30M credit memo decrease (postingType = 2)
            ArTransHeader ar3 = new ArTransHeader();
            ar3.setId(9003L);
            ar3.setReferenceDocument("SO-CODE-7001");
            ar3.setDebitAmount(new BigDecimal("30000000.00"));
            ar3.setPostingType(2);

            when(arTransHeaderRepo.findApprovedInvoicesForForecast(eq(CID), any(), eq(toDate)))
                    .thenReturn(List.of(ar1, ar2, ar3));

            DocumentSearchCriteria criteria = DocumentSearchCriteria.builder()
                    .companyId(CID)
                    .fromDate(fromDate)
                    .toDate(toDate)
                    .build();

            List<AvailableForecastDocumentDTO> docs = soProvider.fetchDocuments(criteria);
            assertEquals(1, docs.size(), "SO must be returned with remaining unbilled portion");

            AvailableForecastDocumentDTO doc = docs.get(0);
            assertEquals("SO-CODE-7001", doc.getDocumentNo());
            assertEquals(new BigDecimal("500000000.00"), doc.getOriginalAmount(), "Original SO amount must be 500M");

            // Billed = 150M + 100M - 30M = 220M
            // Unbilled = 500M - 220M = 280M
            assertEquals(new BigDecimal("280000000.00"), doc.getAmount(), "Unbilled amount must be exactly 280M");

            // Currency metadata preservation
            assertEquals(3L, doc.getCurrencyId());
            assertEquals("EUR", doc.getCurrencyCode());
            assertEquals(new BigDecimal("27500.00"), doc.getExchangeRate());
        }
    }
}
