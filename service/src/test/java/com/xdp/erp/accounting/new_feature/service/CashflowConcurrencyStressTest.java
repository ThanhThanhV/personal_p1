package com.xdp.erp.accounting.new_feature.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.erp.accounting.new_feature.dto.CashflowForecastHeaderDTO;
import com.xdp.erp.accounting.new_feature.dto.CashflowForecastItemDTO;
import com.xdp.erp.accounting.new_feature.dto.request.BulkUpdateForecastItemsReq;
import com.xdp.erp.accounting.new_feature.model.CashflowForecastDetail;
import com.xdp.erp.accounting.new_feature.model.CashflowForecastHeader;
import com.xdp.erp.accounting.new_feature.model.ForecastingIndicator;
import com.xdp.erp.accounting.new_feature.provider.ForecastDocumentSourceRegistry;
import com.xdp.erp.accounting.new_feature.repo.CashflowForecastDetailRepo;
import com.xdp.erp.accounting.new_feature.repo.CashflowForecastHeaderRepo;
import com.xdp.erp.accounting.new_feature.repo.ForecastingIndicatorRepo;
import com.xdp.erp.accounting.new_feature.strategy.ForecastStrategyRegistry;
import com.xdp.erp.accounting.repo.ApTransHeaderRepo;
import com.xdp.erp.accounting.repo.ArTransHeaderRepo;
import com.xdp.erp.accounting.repo.GlTransDetailsRepo;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.md.sdk.enums.ForecastingMethod;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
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

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Concurrency Stress Tests for CashflowForecastService (Multi-Threaded Safety)")
class CashflowConcurrencyStressTest {

    @Mock
    private CashflowForecastHeaderRepo headerRepo;

    @Mock
    private CashflowForecastDetailRepo detailRepo;

    @Mock
    private ForecastingIndicatorRepo indicatorRepo;

    @Mock
    private ApTransHeaderRepo apTransHeaderRepo;

    @Mock
    private ArTransHeaderRepo arTransHeaderRepo;

    @Mock
    private GlTransDetailsRepo glTransDetailsRepo;

    @Mock
    private com.xdp.erp.accounting.new_feature.repo.TreasuryPaymentRepo treasuryPaymentRepo;

    @Mock
    private ErpMdModuleService erpMdModuleService;

    @Mock
    private ForecastStrategyRegistry strategyRegistry;

    @Mock
    private ForecastDocumentSourceRegistry documentSourceRegistry;

    @Spy
    private OperationExpressionEvaluator operationEvaluator = new OperationExpressionEvaluator();

    @Spy
    private ObjectMapper objectMapper = new ObjectMapper();

    @Mock
    private CashflowActualAmountService actualAmountService;

    @InjectMocks
    private CashflowForecastService cashflowForecastService;

    private ExecutorService threadPool;
    private final Long companyId = 100L;
    private final Long headerId = 555L;
    private Instant now;
    private CashflowForecastHeader sharedHeader;
    private List<CashflowForecastDetail> sharedDetails;
    private List<ForecastingIndicator> sharedIndicators;

    @BeforeEach
    void setUp() {
        objectMapper.registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule());
        threadPool = Executors.newFixedThreadPool(12);
        now = Instant.now();

        sharedHeader = CashflowForecastHeader.builder()
                .id(headerId)
                .companyId(companyId)
                .forecastPeriod("08/2026")
                .periodType("MONTH")
                .startDate(now.minus(15, ChronoUnit.DAYS))
                .endDate(now.plus(15, ChronoUnit.DAYS))
                .openingBalance(new BigDecimal("10000000.00"))
                .netCashflow(new BigDecimal("40000000.00"))
                .closingBalance(new BigDecimal("50000000.00"))
                .status(1)
                .build();

        CashflowForecastItemDTO inItem = CashflowForecastItemDTO.builder()
                .id(1L)
                .companyId(companyId)
                .forecastHeaderId(headerId)
                .cashflowTypeCode("THU_BANHANG")
                .amount(new BigDecimal("100000000.00"))
                .source("MANUAL")
                .forecastingMethod("MANUAL")
                .documentNo("INV-AR-001")
                .status(1)
                .build();

        CashflowForecastItemDTO outItem = CashflowForecastItemDTO.builder()
                .id(2L)
                .companyId(companyId)
                .forecastHeaderId(headerId)
                .cashflowTypeCode("CHI_NCC")
                .amount(new BigDecimal("60000000.00"))
                .source("MANUAL")
                .forecastingMethod("MANUAL")
                .documentNo("INV-AP-001")
                .status(1)
                .build();

        CashflowForecastDetail detailInflow = CashflowForecastDetail.builder()
                .id(101L)
                .companyId(companyId)
                .forecastHeaderId(headerId)
                .cashflowTypeId(1L)
                .cashflowTypeCode("THU_BANHANG")
                .cashflowTypeName("Thu tiền bán hàng")
                .nature("inflow")
                .forecastingMethod(ForecastingMethod.AR_DIRECT_DUE_DATE)
                .forecastAmount(new BigDecimal("100000000.00"))
                .actualAmount(new BigDecimal("95000000.00"))
                .source(com.xdp.erp.accounting.new_feature.utils.CashflowCommonUtils.writeItemsJson(objectMapper, List.of(inItem)))
                .sort(1)
                .status(1)
                .build();

        CashflowForecastDetail detailOutflow = CashflowForecastDetail.builder()
                .id(102L)
                .companyId(companyId)
                .forecastHeaderId(headerId)
                .cashflowTypeId(2L)
                .cashflowTypeCode("CHI_NCC")
                .cashflowTypeName("Chi trả nhà cung cấp")
                .nature("outflow")
                .forecastingMethod(ForecastingMethod.AP_DIRECT_DUE_DATE)
                .forecastAmount(new BigDecimal("60000000.00"))
                .actualAmount(new BigDecimal("55000000.00"))
                .source(com.xdp.erp.accounting.new_feature.utils.CashflowCommonUtils.writeItemsJson(objectMapper, List.of(outItem)))
                .sort(2)
                .status(1)
                .build();

        sharedDetails = new ArrayList<>(List.of(detailInflow, detailOutflow));

        ForecastingIndicator ind1 = ForecastingIndicator.builder()
                .id(1L)
                .forecastHeaderId(headerId)
                .code("THU_BANHANG")
                .nature("inflow")
                .sort(1)
                .status(1)
                .build();
        ForecastingIndicator ind2 = ForecastingIndicator.builder()
                .id(2L)
                .forecastHeaderId(headerId)
                .code("CHI_NCC")
                .nature("outflow")
                .sort(2)
                .status(1)
                .build();
        sharedIndicators = new ArrayList<>(List.of(ind1, ind2));

        // Thread-safe repository mock answers
        when(headerRepo.findByIdAndCompanyIdAndStatus(eq(headerId), eq(companyId), eq(1)))
                .thenAnswer(inv -> Optional.of(sharedHeader));
        when(headerRepo.findByIdAndCompanyId(eq(headerId), eq(companyId)))
                .thenAnswer(inv -> Optional.of(sharedHeader));
        when(headerRepo.save(any(CashflowForecastHeader.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(eq(headerId), eq(1)))
                .thenAnswer(inv -> new ArrayList<>(sharedDetails));
        when(detailRepo.saveAll(anyCollection()))
                .thenAnswer(inv -> inv.getArgument(0));

        when(indicatorRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(eq(headerId), eq(1)))
                .thenAnswer(inv -> new ArrayList<>(sharedIndicators));

        // Mock actual amount calculation: updates actual amount safely
        doAnswer(inv -> {
            List<CashflowForecastDetail> targetDetails = inv.getArgument(1);
            for (CashflowForecastDetail d : targetDetails) {
                if ("inflow".equalsIgnoreCase(d.getNature())) {
                    d.setActualAmount(new BigDecimal("95000000.00"));
                } else if ("outflow".equalsIgnoreCase(d.getNature())) {
                    d.setActualAmount(new BigDecimal("55000000.00"));
                }
            }
            return null;
        }).when(actualAmountService).calculateActualAmountsForDetails(eq(companyId), anyList());
    }

    @AfterEach
    void tearDown() {
        if (threadPool != null && !threadPool.isShutdown()) {
            threadPool.shutdownNow();
        }
    }

    @Test
    @DisplayName("Concurrency Stress - 8 concurrent threads executing syncActualAmounts simultaneously")
    void testConcurrentSyncActualAmounts_ThreadSafety() throws Exception {
        int threadCount = 8;
        CountDownLatch readyLatch = new CountDownLatch(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);
        List<Future<CashflowForecastHeaderDTO>> futures = new ArrayList<>();
        AtomicInteger successCount = new AtomicInteger(0);

        for (int i = 0; i < threadCount; i++) {
            final int threadIdx = i;
            futures.add(threadPool.submit(() -> {
                readyLatch.countDown();
                // Await simultaneous trigger
                startLatch.await(5, TimeUnit.SECONDS);

                String threadUser = "stress_user_" + threadIdx;
                CashflowForecastHeaderDTO result = cashflowForecastService.syncActualAmounts(companyId, threadUser, headerId);
                if (result != null && result.getId().equals(headerId)) {
                    successCount.incrementAndGet();
                }
                return result;
            }));
        }

        // Wait until all threads are ready, then fire
        assertTrue(readyLatch.await(5, TimeUnit.SECONDS), "All 8 threads must reach the starting gate");
        startLatch.countDown();

        for (Future<CashflowForecastHeaderDTO> f : futures) {
            CashflowForecastHeaderDTO res = f.get(10, TimeUnit.SECONDS);
            assertNotNull(res, "Result must not be null in concurrent execution");
            assertEquals(headerId, res.getId());
        }

        assertEquals(threadCount, successCount.get(), "All 8 concurrent syncActualAmounts must succeed");
        // Verify actualAmountService was safely called multiple times concurrently without deadlock
        verify(actualAmountService, atLeast(threadCount)).calculateActualAmountsForDetails(eq(companyId), anyList());
        // Verify mathematical integrity of header
        assertEquals(0, new BigDecimal("40000000.00").compareTo(sharedHeader.getNetCashflow()));
        assertEquals(0, new BigDecimal("50000000.00").compareTo(sharedHeader.getClosingBalance()));
    }

    @Test
    @DisplayName("Concurrency Stress - 8 concurrent threads executing bulkUpdateItems with distinct amounts")
    void testConcurrentBulkUpdateItems_ThreadSafety() throws Exception {
        int threadCount = 8;
        CountDownLatch readyLatch = new CountDownLatch(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);
        List<Future<Boolean>> futures = new ArrayList<>();

        for (int i = 0; i < threadCount; i++) {
            final int threadIdx = i;
            futures.add(threadPool.submit(() -> {
                readyLatch.countDown();
                startLatch.await(5, TimeUnit.SECONDS);

                String threadUser = "bulk_user_" + threadIdx;
                BigDecimal updatedAmount = BigDecimal.valueOf(100000000L + (threadIdx * 1000000L));

                BulkUpdateForecastItemsReq req = BulkUpdateForecastItemsReq.builder()
                        .forecastHeaderId(headerId)
                        .detailAmountUpdates(List.of(
                                BulkUpdateForecastItemsReq.DetailAmountUpdateDTO.builder()
                                        .cashflowTypeCode("THU_BANHANG")
                                        .forecastAmount(updatedAmount)
                                        .build()
                        ))
                        .build();

                cashflowForecastService.bulkUpdateItems(companyId, threadUser, headerId, req);
                return true;
            }));
        }

        assertTrue(readyLatch.await(5, TimeUnit.SECONDS), "All 8 threads must reach starting gate");
        startLatch.countDown();

        for (Future<Boolean> f : futures) {
            assertTrue(f.get(10, TimeUnit.SECONDS), "Concurrent bulkUpdateItems task must complete successfully");
        }

        // Verify that JSON parsing and re-serialization in details remained intact
        for (CashflowForecastDetail detail : sharedDetails) {
            assertNotNull(detail.getSource(), "Detail source JSON must not be null");
            List<CashflowForecastItemDTO> items = com.xdp.erp.accounting.new_feature.utils.CashflowCommonUtils
                    .parseItemsJson(objectMapper, detail.getSource());
            assertNotNull(items);
            assertFalse(items.isEmpty(), "Source items must not be corrupted or empty");
        }

        // Verify save occurred for each thread execution
        verify(headerRepo, atLeast(threadCount)).save(any(CashflowForecastHeader.class));
    }

    @Test
    @DisplayName("Concurrency Stress - Mixed 10 concurrent threads (5 syncActualAmounts + 5 bulkUpdateItems)")
    void testMixedConcurrentSyncAndBulkUpdate_Stress() throws Exception {
        int syncThreads = 5;
        int bulkThreads = 5;
        int totalThreads = syncThreads + bulkThreads;

        CountDownLatch readyLatch = new CountDownLatch(totalThreads);
        CountDownLatch startLatch = new CountDownLatch(1);
        List<Future<?>> futures = new ArrayList<>();
        AtomicInteger completedTasks = new AtomicInteger(0);

        // 5 Sync Threads
        for (int i = 0; i < syncThreads; i++) {
            final int idx = i;
            futures.add(threadPool.submit(() -> {
                readyLatch.countDown();
                startLatch.await(5, TimeUnit.SECONDS);
                cashflowForecastService.syncActualAmounts(companyId, "sync_worker_" + idx, headerId);
                completedTasks.incrementAndGet();
                return null;
            }));
        }

        // 5 Bulk Update Threads
        for (int i = 0; i < bulkThreads; i++) {
            final int idx = i;
            futures.add(threadPool.submit(() -> {
                readyLatch.countDown();
                startLatch.await(5, TimeUnit.SECONDS);

                BulkUpdateForecastItemsReq req = BulkUpdateForecastItemsReq.builder()
                        .forecastHeaderId(headerId)
                        .detailAmountUpdates(List.of(
                                BulkUpdateForecastItemsReq.DetailAmountUpdateDTO.builder()
                                        .cashflowTypeCode("CHI_NCC")
                                        .forecastAmount(BigDecimal.valueOf(60000000L + (idx * 500000L)))
                                        .build()
                        ))
                        .build();

                cashflowForecastService.bulkUpdateItems(companyId, "bulk_worker_" + idx, headerId, req);
                completedTasks.incrementAndGet();
                return null;
            }));
        }

        assertTrue(readyLatch.await(5, TimeUnit.SECONDS), "All 10 mixed threads must be ready");
        startLatch.countDown();

        for (Future<?> f : futures) {
            f.get(10, TimeUnit.SECONDS);
        }

        assertEquals(totalThreads, completedTasks.get(), "All 10 mixed concurrent tasks must complete without deadlock");

        // Verify final header state is intact
        assertNotNull(sharedHeader.getNetCashflow(), "Net cashflow must be populated");
        assertNotNull(sharedHeader.getClosingBalance(), "Closing balance must be populated");
        assertEquals(0, sharedHeader.getOpeningBalance().add(sharedHeader.getNetCashflow())
                .compareTo(sharedHeader.getClosingBalance()),
                "Closing balance must strictly satisfy Closing = Opening + Net invariant");
    }
}
