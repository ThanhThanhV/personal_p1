package com.xdp.erp.accounting.new_feature.provider;

import com.xdp.erp.accounting.model.ApTransHeader;
import com.xdp.erp.accounting.model.ArTransDetails;
import com.xdp.erp.accounting.model.ArTransHeader;
import com.xdp.erp.accounting.model.GlTransDetails;
import com.xdp.erp.accounting.model.GlTransHeader;
import com.xdp.erp.accounting.new_feature.client.ScmPoShareService;
import com.xdp.erp.accounting.new_feature.client.ScmSoShareService;
import com.xdp.erp.accounting.new_feature.dto.AvailableForecastDocumentDTO;
import com.xdp.erp.accounting.new_feature.dto.ExternalOrderForecastDto;
import com.xdp.erp.accounting.new_feature.model.CashflowForecastDetail;
import com.xdp.erp.accounting.new_feature.model.CashflowForecastHeader;
import com.xdp.erp.accounting.new_feature.model.TreasuryPayment;
import com.xdp.erp.accounting.new_feature.repo.CashflowForecastDetailRepo;
import com.xdp.erp.accounting.new_feature.repo.CashflowForecastHeaderRepo;
import com.xdp.erp.accounting.new_feature.repo.TreasuryPaymentRepo;
import com.xdp.erp.accounting.repo.ApTransDetailsRepo;
import com.xdp.erp.accounting.repo.ApTransHeaderRepo;
import com.xdp.erp.accounting.repo.ArTransDetailsRepo;
import com.xdp.erp.accounting.repo.ArTransHeaderRepo;
import com.xdp.erp.accounting.repo.GlTransDetailsRepo;
import com.xdp.erp.accounting.repo.GlTransHeaderRepo;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.md.sdk.dto.erp.TransactionTypeDTO;
import com.xdp.md.sdk.enums.ForecastingMethod;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Collections;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Unit Tests for Forecast Document Source Providers and Registry")
class ForecastDocumentSourceProviderTest {

    @Mock
    private ArTransHeaderRepo arTransHeaderRepo;

    @Mock
    private ArTransDetailsRepo arTransDetailsRepo;

    @Mock
    private ApTransHeaderRepo apTransHeaderRepo;

    @Mock
    private ApTransDetailsRepo apTransDetailsRepo;

    @Mock
    private GlTransHeaderRepo glTransHeaderRepo;

    @Mock
    private ScmSoShareService scmSoShareService;

    @Mock
    private ScmPoShareService scmPoShareService;

    @Mock
    private TreasuryPaymentRepo treasuryPaymentRepo;

    @Mock
    private CashflowForecastHeaderRepo cashflowForecastHeaderRepo;

    @Mock
    private CashflowForecastDetailRepo cashflowForecastDetailRepo;

    @Mock
    private GlTransDetailsRepo glTransDetailsRepo;

    @Mock
    private ErpMdModuleService erpMdModuleService;

    private ArForecastSourceProvider arProvider;
    private ApForecastSourceProvider apProvider;
    private SoForecastSourceProvider soProvider;
    private PoForecastSourceProvider poProvider;
    private TreasuryForecastSourceProvider treasuryProvider;
    private HistoricalForecastSourceProvider historicalProvider;
    private GlForecastSourceProvider glProvider;
    private ForecastDocumentSourceRegistry registry;

    private Long companyId;
    private String userId;
    private Instant now;
    private Instant fromDate;
    private Instant toDate;

    @BeforeEach
    void setUp() {
        companyId = 100L;
        userId = "user_test";
        now = Instant.now();
        fromDate = now.minus(10, ChronoUnit.DAYS);
        toDate = now.plus(10, ChronoUnit.DAYS);

        arProvider = new ArForecastSourceProvider(arTransHeaderRepo, arTransDetailsRepo, erpMdModuleService);
        apProvider = new ApForecastSourceProvider(apTransHeaderRepo, apTransDetailsRepo, erpMdModuleService);
        soProvider = new SoForecastSourceProvider(scmSoShareService, arTransHeaderRepo, erpMdModuleService);
        poProvider = new PoForecastSourceProvider(scmPoShareService, apTransHeaderRepo, erpMdModuleService);
        treasuryProvider = new TreasuryForecastSourceProvider(treasuryPaymentRepo);
        historicalProvider = new HistoricalForecastSourceProvider(cashflowForecastHeaderRepo, cashflowForecastDetailRepo, glTransDetailsRepo);
        glProvider = new GlForecastSourceProvider(glTransHeaderRepo, glTransDetailsRepo, erpMdModuleService);

        registry = new ForecastDocumentSourceRegistry(List.of(arProvider, apProvider, soProvider, poProvider, treasuryProvider, historicalProvider, glProvider));
    }

    @Test
    @DisplayName("Registry - Should resolve providers by source and nature")
    void testRegistry_ResolveProviders() {
        // All providers when no filter
        List<ForecastDocumentSourceProvider> all = registry.getProviders(null, null);
        assertEquals(7, all.size());

        // Inflow providers: AR, SO, Treasury, Historical (supports both), GL (supports both)
        List<ForecastDocumentSourceProvider> inflows = registry.getProviders(null, "inflow");
        assertEquals(5, inflows.size());
        assertTrue(inflows.contains(arProvider));
        assertTrue(inflows.contains(soProvider));
        assertTrue(inflows.contains(treasuryProvider));
        assertTrue(inflows.contains(historicalProvider));
        assertTrue(inflows.contains(glProvider));

        // Outflow providers: AP, PO, Treasury, Historical (supports both), GL (supports both)
        List<ForecastDocumentSourceProvider> outflows = registry.getProviders(null, "outflow");
        assertEquals(5, outflows.size());
        assertTrue(outflows.contains(apProvider));
        assertTrue(outflows.contains(poProvider));
        assertTrue(outflows.contains(treasuryProvider));
        assertTrue(outflows.contains(historicalProvider));
        assertTrue(outflows.contains(glProvider));

        // Specific source: AR
        List<ForecastDocumentSourceProvider> arOnly = registry.getProviders("AR", null);
        assertEquals(1, arOnly.size());
        assertEquals("AR", arOnly.get(0).getSource());

        // Specific source: GL
        List<ForecastDocumentSourceProvider> glOnly = registry.getProviders("GL", null);
        assertEquals(1, glOnly.size());
        assertEquals("GL", glOnly.get(0).getSource());

        // Specific source: HISTORICAL
        List<ForecastDocumentSourceProvider> histOnly = registry.getProviders("HISTORICAL", null);
        assertEquals(1, histOnly.size());
        assertEquals("HISTORICAL", histOnly.get(0).getSource());

        // Specific source: LOAN / TREASURY aliases
        List<ForecastDocumentSourceProvider> treasury1 = registry.getProviders("LOAN", null);
        assertEquals(1, treasury1.size());
        assertEquals("LOAN", treasury1.get(0).getSource());

        List<ForecastDocumentSourceProvider> treasury2 = registry.getProviders("TREASURY", null);
        assertEquals(1, treasury2.size());

        // Providers for methods
        List<ForecastDocumentSourceProvider> apMethodProviders = registry.getProvidersForMethod(ForecastingMethod.AP_DIRECT_DUE_DATE);
        assertEquals(3, apMethodProviders.size());
        assertTrue(apMethodProviders.contains(apProvider));
        assertTrue(apMethodProviders.contains(poProvider));
        assertTrue(apMethodProviders.contains(glProvider));

        List<ForecastDocumentSourceProvider> arMethodProviders = registry.getProvidersForMethod(ForecastingMethod.AR_DIRECT_DUE_DATE);
        assertEquals(3, arMethodProviders.size());
        assertTrue(arMethodProviders.contains(arProvider));
        assertTrue(arMethodProviders.contains(soProvider));
        assertTrue(arMethodProviders.contains(glProvider));

        List<ForecastDocumentSourceProvider> maProviders = registry.getProvidersForMethod(ForecastingMethod.HISTORICAL_MOVING_AVERAGE);
        assertEquals(1, maProviders.size());
        assertTrue(maProviders.contains(historicalProvider));

        List<ForecastDocumentSourceProvider> yoyProviders = registry.getProvidersForMethod(ForecastingMethod.HISTORICAL_YOY_SAME_PERIOD);
        assertEquals(1, yoyProviders.size());
        assertTrue(yoyProviders.contains(historicalProvider));
    }

    @Test
    @DisplayName("ArForecastSourceProvider - Should filter existing docs, fully paid invoices, and keywords")
    void testArProvider_FetchDocuments() {
        ArTransHeader inv1 = new ArTransHeader();
        inv1.setId(101L);
        inv1.setDocumentNumber("HD-AR-01");
        inv1.setDebitAmount(BigDecimal.valueOf(1000));
        inv1.setPaymentAmount(BigDecimal.valueOf(200)); // remaining: 800
        inv1.setDueDate(now);
        inv1.setDescription("Hóa đơn bán hàng A");

        ArTransHeader invExisting = new ArTransHeader();
        invExisting.setId(102L);
        invExisting.setDocumentNumber("HD-AR-EXISTING");
        invExisting.setDebitAmount(BigDecimal.valueOf(500));
        invExisting.setPaymentAmount(BigDecimal.ZERO);
        invExisting.setDueDate(now);

        ArTransHeader invFullyPaid = new ArTransHeader();
        invFullyPaid.setId(103L);
        invFullyPaid.setDocumentNumber("HD-AR-PAID");
        invFullyPaid.setDebitAmount(BigDecimal.valueOf(300));
        invFullyPaid.setPaymentAmount(BigDecimal.valueOf(300)); // remaining: 0 -> should be excluded
        invFullyPaid.setDueDate(now);

        when(arTransHeaderRepo.findApprovedInvoicesForForecast(eq(companyId), any(), eq(toDate)))
                .thenReturn(List.of(inv1, invExisting, invFullyPaid));

        DocumentSearchCriteria criteria = DocumentSearchCriteria.builder()
                .companyId(companyId)
                .fromDate(fromDate)
                .toDate(toDate)
                .excludedDocNos(Set.of("hd-ar-existing"))
                .excludedRefIds(Set.of())
                .build();

        List<AvailableForecastDocumentDTO> docs = arProvider.fetchDocuments(criteria);
        assertEquals(1, docs.size());
        assertEquals("HD-AR-01", docs.get(0).getDocumentNo());
        assertEquals(new BigDecimal("800"), docs.get(0).getAmount());
        assertEquals("AR", docs.get(0).getSource());
    }

    @Test
    @DisplayName("ApForecastSourceProvider - Should filter existing docs, fully paid invoices, and keywords")
    void testApProvider_FetchDocuments() {
        ApTransHeader inv1 = new ApTransHeader();
        inv1.setId(201L);
        inv1.setDocumentNumber("HD-AP-01");
        inv1.setCreditAmount(BigDecimal.valueOf(2000));
        inv1.setPaymentAmount(BigDecimal.valueOf(500)); // remaining: 1500
        inv1.setDueDate(now);
        inv1.setDescription("Hóa đơn mua nguyên vật liệu");

        when(apTransHeaderRepo.findApprovedInvoicesForForecast(eq(companyId), any(), eq(toDate)))
                .thenReturn(List.of(inv1));

        DocumentSearchCriteria criteria = DocumentSearchCriteria.builder()
                .companyId(companyId)
                .fromDate(fromDate)
                .toDate(toDate)
                .excludedDocNos(Set.of())
                .excludedRefIds(Set.of())
                .keyword("nguyên vật liệu")
                .build();

        List<AvailableForecastDocumentDTO> docs = apProvider.fetchDocuments(criteria);
        assertEquals(1, docs.size());
        assertEquals("HD-AP-01", docs.get(0).getDocumentNo());
        assertEquals(new BigDecimal("1500"), docs.get(0).getAmount());
        assertEquals("AP", docs.get(0).getSource());
    }

    @Test
    @DisplayName("SoForecastSourceProvider - Should fetch approved sales orders from SCM")
    void testSoProvider_FetchDocuments() {
        when(arTransHeaderRepo.findApprovedInvoicesForForecast(eq(companyId), any(), eq(toDate)))
                .thenReturn(Collections.emptyList());

        ExternalOrderForecastDto so1 = ExternalOrderForecastDto.builder()
                .orderId("SO-101")
                .orderCode("SO-2026-001")
                .amount(BigDecimal.valueOf(5000))
                .forecastDate(now)
                .description("Đơn hàng bán thiết bị")
                .build();

        when(scmSoShareService.fetchApprovedSalesOrders(eq(companyId), any(), any(), eq(toDate), anySet()))
                .thenReturn(List.of(so1));

        DocumentSearchCriteria criteria = DocumentSearchCriteria.builder()
                .companyId(companyId)
                .uid(userId)
                .fromDate(fromDate)
                .toDate(toDate)
                .excludedDocNos(Set.of())
                .excludedRefIds(Set.of())
                .build();

        List<AvailableForecastDocumentDTO> docs = soProvider.fetchDocuments(criteria);
        assertEquals(1, docs.size());
        assertEquals("SO-2026-001", docs.get(0).getDocumentNo());
        assertEquals("SO-101", docs.get(0).getRefDocumentId());
        assertEquals(new BigDecimal("5000"), docs.get(0).getAmount());
        assertEquals("SO", docs.get(0).getSource());
    }

    @Test
    @DisplayName("PoForecastSourceProvider - Should fetch approved purchase orders from SCM")
    void testPoProvider_FetchDocuments() {
        when(apTransHeaderRepo.findApprovedInvoicesForForecast(eq(companyId), any(), eq(toDate)))
                .thenReturn(Collections.emptyList());

        ExternalOrderForecastDto po1 = ExternalOrderForecastDto.builder()
                .orderId("PO-201")
                .orderCode("PO-2026-001")
                .amount(BigDecimal.valueOf(3000))
                .forecastDate(now)
                .description("Đơn mua linh kiện điện tử")
                .build();

        when(scmPoShareService.fetchApprovedPurchaseOrders(eq(companyId), any(), any(), eq(toDate), anySet()))
                .thenReturn(List.of(po1));

        DocumentSearchCriteria criteria = DocumentSearchCriteria.builder()
                .companyId(companyId)
                .uid(userId)
                .fromDate(fromDate)
                .toDate(toDate)
                .excludedDocNos(Set.of())
                .excludedRefIds(Set.of())
                .build();

        List<AvailableForecastDocumentDTO> docs = poProvider.fetchDocuments(criteria);
        assertEquals(1, docs.size());
        assertEquals("PO-2026-001", docs.get(0).getDocumentNo());
        assertEquals("PO-201", docs.get(0).getRefDocumentId());
        assertEquals(new BigDecimal("3000"), docs.get(0).getAmount());
        assertEquals("PO", docs.get(0).getSource());
    }

    @Test
    @DisplayName("TreasuryForecastSourceProvider - Should filter by nature (1: Inflow, 2: Outflow)")
    void testTreasuryProvider_FetchDocuments() {
        TreasuryPayment payInflow = TreasuryPayment.builder()
                .id(301L)
                .documentNumber("UNC-GIAI-NGAN")
                .treasuryType(1) // Thu / Inflow
                .localAmount(BigDecimal.valueOf(10000))
                .docDate(now)
                .senderName("BIDV")
                .description("Giải ngân vốn lưu động")
                .build();

        TreasuryPayment payOutflow = TreasuryPayment.builder()
                .id(302L)
                .documentNumber("UNC-TRA-NO")
                .treasuryType(2) // Chi / Outflow
                .localAmount(BigDecimal.valueOf(2000))
                .docDate(now)
                .receiverName("Vietcombank")
                .description("Trả gốc và lãi vay")
                .build();

        when(treasuryPaymentRepo.findApprovedPaymentsForForecast(eq(companyId), any(), eq(toDate)))
                .thenReturn(List.of(payInflow, payOutflow));

        // When searching with nature = outflow, should only return payOutflow
        DocumentSearchCriteria criteriaOutflow = DocumentSearchCriteria.builder()
                .companyId(companyId)
                .fromDate(fromDate)
                .toDate(toDate)
                .nature("outflow")
                .excludedDocNos(Set.of())
                .excludedRefIds(Set.of())
                .build();

        List<AvailableForecastDocumentDTO> docs = treasuryProvider.fetchDocuments(criteriaOutflow);
        assertEquals(1, docs.size());
        assertEquals("UNC-TRA-NO", docs.get(0).getDocumentNo());
        assertEquals(new BigDecimal("2000"), docs.get(0).getAmount());
        assertEquals("LOAN_SCHEDULE", docs.get(0).getSource());
    }

    @Test
    @DisplayName("ArForecastSourceProvider - Should fallback to details when header amounts are null")
    void testArProvider_FallbackToDetails() {
        ArTransHeader inv = new ArTransHeader();
        inv.setId(501L);
        inv.setDocumentNumber("PKT-APRIL-01");
        inv.setDebitAmount(null);
        inv.setCreditAmount(null);
        inv.setPaymentAmount(BigDecimal.ZERO);
        inv.setDueDate(now);

        ArTransDetails d1 = new ArTransDetails();
        d1.setArTransHeaderId(501L);
        d1.setRecordType(1);
        d1.setLocalAmount(BigDecimal.valueOf(1500));

        when(arTransHeaderRepo.findApprovedInvoicesForForecast(eq(companyId), any(), eq(toDate)))
                .thenReturn(List.of(inv));
        when(arTransDetailsRepo.findAllByCompanyIdAndArTransHeaderIdInAndStatus(eq(companyId), eq(List.of(501L)), eq(1)))
                .thenReturn(List.of(d1));

        DocumentSearchCriteria criteria = DocumentSearchCriteria.builder()
                .companyId(companyId)
                .fromDate(fromDate)
                .toDate(toDate)
                .build();

        List<AvailableForecastDocumentDTO> docs = arProvider.fetchDocuments(criteria);
        assertEquals(1, docs.size());
        assertEquals("PKT-APRIL-01", docs.get(0).getDocumentNo());
        assertEquals(new BigDecimal("1500"), docs.get(0).getAmount());
        assertEquals(false, docs.get(0).getOverdue());
    }

    @Test
    @DisplayName("ArForecastSourceProvider - Should include overdue documents and mark overdue = true")
    void testArProvider_OverdueDocuments() {
        Instant pastDueDate = fromDate.plus(2, ChronoUnit.DAYS); // within [fromDate, toDate] but before now

        ArTransHeader overdueInv = new ArTransHeader();
        overdueInv.setId(502L);
        overdueInv.setDocumentNumber("PKT-OVERDUE-01");
        overdueInv.setDebitAmount(BigDecimal.valueOf(2500));
        overdueInv.setPaymentAmount(BigDecimal.ZERO);
        overdueInv.setDueDate(pastDueDate);

        when(arTransHeaderRepo.findApprovedInvoicesForForecast(eq(companyId), eq(fromDate), eq(toDate)))
                .thenReturn(List.of(overdueInv));

        DocumentSearchCriteria criteria = DocumentSearchCriteria.builder()
                .companyId(companyId)
                .fromDate(fromDate)
                .toDate(toDate)
                .includeOverdue(true)
                .build();

        List<AvailableForecastDocumentDTO> docs = arProvider.fetchDocuments(criteria);
        assertEquals(1, docs.size());
        assertEquals("PKT-OVERDUE-01", docs.get(0).getDocumentNo());
        assertTrue(docs.get(0).getOverdue());

        DocumentSearchCriteria criteriaExclude = DocumentSearchCriteria.builder()
                .companyId(companyId)
                .fromDate(fromDate)
                .toDate(toDate)
                .includeOverdue(false)
                .build();

        List<AvailableForecastDocumentDTO> docsExclude = arProvider.fetchDocuments(criteriaExclude);
        assertEquals(0, docsExclude.size());
    }

    @Test
    @DisplayName("ArForecastSourceProvider - Should allow unmapped transaction types when strictTransactionType = false")
    void testArProvider_NonStrictTransactionType() {
        ArTransHeader inv = new ArTransHeader();
        inv.setId(503L);
        inv.setDocumentNumber("PKT-CUSTOM-TRANS");
        inv.setDebitAmount(BigDecimal.valueOf(3000));
        inv.setPaymentAmount(BigDecimal.ZERO);
        inv.setDueDate(now);
        inv.setTransactionTypeId(9999L); // Not in targetTransTypeIds (which only has 10L)

        when(arTransHeaderRepo.findApprovedInvoicesForForecast(eq(companyId), any(), eq(toDate)))
                .thenReturn(List.of(inv));

        DocumentSearchCriteria criteria = DocumentSearchCriteria.builder()
                .companyId(companyId)
                .fromDate(fromDate)
                .toDate(toDate)
                .transactionTypeIds(Set.of(10L))
                .strictTransactionType(false)
                .build();

        List<AvailableForecastDocumentDTO> docs = arProvider.fetchDocuments(criteria);
        assertEquals(1, docs.size());
        assertEquals("PKT-CUSTOM-TRANS", docs.get(0).getDocumentNo());
    }

    @Test
    @DisplayName("HistoricalForecastSourceProvider - Moving Average (N=3) from previous forecast details")
    void testHistoricalProvider_MovingAverage_FromPreviousDetails() {
        CashflowForecastHeader h1 = CashflowForecastHeader.builder().id(801L).build();
        CashflowForecastDetail d1 = CashflowForecastDetail.builder().forecastAmount(BigDecimal.valueOf(300)).build();

        when(cashflowForecastHeaderRepo.findHeadersInDateRange(eq(companyId), any(), any()))
                .thenReturn(List.of(h1));
        when(cashflowForecastDetailRepo.findFirstByForecastHeaderIdAndCashflowTypeIdAndStatus(eq(801L), eq(1L), eq(1)))
                .thenReturn(java.util.Optional.of(d1));

        DocumentSearchCriteria criteria = DocumentSearchCriteria.builder()
                .companyId(companyId)
                .fromDate(now)
                .cashflowTypeId(1L)
                .forecastingMethod(ForecastingMethod.HISTORICAL_MOVING_AVERAGE)
                .movingAveragePeriods(3)
                .build();

        List<AvailableForecastDocumentDTO> docs = historicalProvider.fetchDocuments(criteria);
        assertEquals(1, docs.size());
        assertEquals("HISTORICAL", docs.get(0).getSource());
        assertEquals(ForecastingMethod.HISTORICAL_MOVING_AVERAGE.name(), docs.get(0).getForecastingMethod());
        assertEquals(0, new BigDecimal("300.00").compareTo(docs.get(0).getAmount()));
    }

    @Test
    @DisplayName("HistoricalForecastSourceProvider - Moving Average fallback to GL trans details")
    void testHistoricalProvider_MovingAverage_FallbackToGl() {
        when(cashflowForecastHeaderRepo.findHeadersInDateRange(eq(companyId), any(), any()))
                .thenReturn(Collections.emptyList());
        when(glTransDetailsRepo.sumActualAmountByTransactionTypes(eq(companyId), any(), any(), any()))
                .thenReturn(BigDecimal.valueOf(1500));

        DocumentSearchCriteria criteria = DocumentSearchCriteria.builder()
                .companyId(companyId)
                .fromDate(now)
                .cashflowTypeId(1L)
                .transactionTypeIds(Set.of(101L))
                .forecastingMethod(ForecastingMethod.HISTORICAL_MOVING_AVERAGE)
                .movingAveragePeriods(1)
                .build();

        List<AvailableForecastDocumentDTO> docs = historicalProvider.fetchDocuments(criteria);
        assertEquals(1, docs.size());
        assertEquals(0, new BigDecimal("1500.00").compareTo(docs.get(0).getAmount()));
    }

    @Test
    @DisplayName("HistoricalForecastSourceProvider - YoY Same Period with adjustment rate")
    void testHistoricalProvider_YoY_WithAdjustmentRate() {
        CashflowForecastHeader hPrevYear = CashflowForecastHeader.builder().id(901L).build();
        CashflowForecastDetail dPrevYear = CashflowForecastDetail.builder().forecastAmount(BigDecimal.valueOf(2000)).build();

        when(cashflowForecastHeaderRepo.findHeadersInDateRange(eq(companyId), any(), any()))
                .thenReturn(List.of(hPrevYear));
        when(cashflowForecastDetailRepo.findFirstByForecastHeaderIdAndCashflowTypeIdAndStatus(eq(901L), eq(1L), eq(1)))
                .thenReturn(java.util.Optional.of(dPrevYear));

        DocumentSearchCriteria criteria = DocumentSearchCriteria.builder()
                .companyId(companyId)
                .fromDate(now)
                .cashflowTypeId(1L)
                .forecastingMethod(ForecastingMethod.HISTORICAL_YOY_SAME_PERIOD)
                .yearOffset(-1)
                .adjustmentRate(new BigDecimal("0.10")) // +10%
                .build();

        List<AvailableForecastDocumentDTO> docs = historicalProvider.fetchDocuments(criteria);
        assertEquals(1, docs.size());
        assertEquals("HISTORICAL", docs.get(0).getSource());
        assertEquals(ForecastingMethod.HISTORICAL_YOY_SAME_PERIOD.name(), docs.get(0).getForecastingMethod());
        // 2000 * 1.10 = 2200.00
        assertEquals(0, new BigDecimal("2200.00").compareTo(docs.get(0).getAmount()));
    }

    @Test
    @DisplayName("ArForecastSourceProvider - Should filter by cashflowTypeId at header and detail level")
    void testArProvider_FilterByCashflowTypeId() {
        ArTransHeader invHeader = new ArTransHeader();
        invHeader.setId(201L);
        invHeader.setDocumentNumber("HD-CF-01");
        invHeader.setCashflowTypeId(10L);
        invHeader.setDebitAmount(BigDecimal.valueOf(1000));
        invHeader.setPaymentAmount(BigDecimal.ZERO);
        invHeader.setDueDate(now);

        ArTransHeader invDetail = new ArTransHeader();
        invDetail.setId(202L);
        invDetail.setDocumentNumber("HD-CF-02");
        invDetail.setDebitAmount(BigDecimal.valueOf(1000));
        invDetail.setPaymentAmount(BigDecimal.ZERO);
        invDetail.setDueDate(now);

        ArTransHeader invMismatch = new ArTransHeader();
        invMismatch.setId(203L);
        invMismatch.setDocumentNumber("HD-CF-03");
        invMismatch.setCashflowTypeId(99L);
        invMismatch.setDebitAmount(BigDecimal.valueOf(500));
        invMismatch.setPaymentAmount(BigDecimal.ZERO);
        invMismatch.setDueDate(now);

        when(arTransHeaderRepo.findApprovedInvoicesForForecast(eq(companyId), any(), eq(toDate)))
                .thenReturn(List.of(invHeader, invDetail, invMismatch));

        ArTransDetails d1 = new ArTransDetails();
        d1.setArTransHeaderId(202L);
        d1.setCashflowTypeId(10L);
        d1.setRecordType(1);
        d1.setLocalAmount(BigDecimal.valueOf(400));

        ArTransDetails d2 = new ArTransDetails();
        d2.setArTransHeaderId(202L);
        d2.setCashflowTypeId(20L);
        d2.setRecordType(1);
        d2.setLocalAmount(BigDecimal.valueOf(600));

        when(arTransDetailsRepo.findAllByCompanyIdAndArTransHeaderIdInAndStatus(eq(companyId), anyList(), eq(1)))
                .thenReturn(List.of(d1, d2));

        DocumentSearchCriteria criteria = DocumentSearchCriteria.builder()
                .companyId(companyId)
                .fromDate(fromDate)
                .toDate(toDate)
                .cashflowTypeId(10L)
                .build();

        List<AvailableForecastDocumentDTO> docs = arProvider.fetchDocuments(criteria);
        assertEquals(2, docs.size());

        AvailableForecastDocumentDTO doc1 = docs.stream().filter(d -> "HD-CF-01".equals(d.getDocumentNo())).findFirst().orElse(null);
        assertNotNull(doc1);
        assertEquals(0, BigDecimal.valueOf(1000).compareTo(doc1.getAmount()));

        AvailableForecastDocumentDTO doc2 = docs.stream().filter(d -> "HD-CF-02".equals(d.getDocumentNo())).findFirst().orElse(null);
        assertNotNull(doc2);
        // Only matching detail line of 400 is returned
        assertEquals(0, BigDecimal.valueOf(400).compareTo(doc2.getAmount()));
    }

    @Test
    @DisplayName("ArForecastSourceProvider - Exclude invoice when cashflowTypeId does not match")
    void testArProvider_ExcludeWhenCashflowTypeMismatch() {
        ArTransHeader invMismatch = new ArTransHeader();
        invMismatch.setId(204L);
        invMismatch.setDocumentNumber("HD-OTHER-CF-01");
        invMismatch.setCashflowTypeId(99L);
        invMismatch.setDebitAmount(BigDecimal.valueOf(700));
        invMismatch.setPaymentAmount(BigDecimal.ZERO);
        invMismatch.setDueDate(now);

        when(arTransHeaderRepo.findApprovedInvoicesForForecast(eq(companyId), any(), eq(toDate)))
                .thenReturn(List.of(invMismatch));
        when(arTransDetailsRepo.findAllByCompanyIdAndArTransHeaderIdInAndStatus(eq(companyId), anyList(), eq(1)))
                .thenReturn(Collections.emptyList());

        DocumentSearchCriteria criteria = DocumentSearchCriteria.builder()
                .companyId(companyId)
                .fromDate(fromDate)
                .toDate(toDate)
                .cashflowTypeId(10L)
                .build();

        List<AvailableForecastDocumentDTO> docs = arProvider.fetchDocuments(criteria);
        assertTrue(docs.isEmpty());
    }

    @Test
    @DisplayName("ApForecastSourceProvider - Should filter by cashflowTypeId at header and detail level")
    void testApProvider_FilterByCashflowTypeId() {
        ApTransHeader invHeader = new ApTransHeader();
        invHeader.setId(301L);
        invHeader.setDocumentNumber("HD-AP-CF-01");
        invHeader.setCashflowTypeId(20L);
        invHeader.setCreditAmount(BigDecimal.valueOf(2000));
        invHeader.setPaymentAmount(BigDecimal.ZERO);
        invHeader.setDueDate(now);

        ApTransHeader invDetail = new ApTransHeader();
        invDetail.setId(302L);
        invDetail.setDocumentNumber("HD-AP-CF-02");
        invDetail.setCreditAmount(BigDecimal.valueOf(1500));
        invDetail.setPaymentAmount(BigDecimal.ZERO);
        invDetail.setDueDate(now);

        when(apTransHeaderRepo.findApprovedInvoicesForForecast(eq(companyId), any(), eq(toDate)))
                .thenReturn(List.of(invHeader, invDetail));

        com.xdp.erp.accounting.model.ApTransDetails d1 = new com.xdp.erp.accounting.model.ApTransDetails();
        d1.setApTransHeaderId(302L);
        d1.setCashflowTypeId(20L);
        d1.setRecordType(2);
        d1.setLocalAmount(BigDecimal.valueOf(500));

        com.xdp.erp.accounting.model.ApTransDetails d2 = new com.xdp.erp.accounting.model.ApTransDetails();
        d2.setApTransHeaderId(302L);
        d2.setCashflowTypeId(30L);
        d2.setRecordType(2);
        d2.setLocalAmount(BigDecimal.valueOf(1000));

        when(apTransDetailsRepo.findAllByCompanyIdAndApTransHeaderIdInAndStatus(eq(companyId), anyList(), eq(1)))
                .thenReturn(List.of(d1, d2));

        DocumentSearchCriteria criteria = DocumentSearchCriteria.builder()
                .companyId(companyId)
                .fromDate(fromDate)
                .toDate(toDate)
                .cashflowTypeId(20L)
                .build();

        List<AvailableForecastDocumentDTO> docs = apProvider.fetchDocuments(criteria);
        assertEquals(2, docs.size());

        AvailableForecastDocumentDTO doc1 = docs.stream().filter(d -> "HD-AP-CF-01".equals(d.getDocumentNo())).findFirst().orElse(null);
        assertNotNull(doc1);
        assertEquals(0, BigDecimal.valueOf(2000).compareTo(doc1.getAmount()));

        AvailableForecastDocumentDTO doc2 = docs.stream().filter(d -> "HD-AP-CF-02".equals(d.getDocumentNo())).findFirst().orElse(null);
        assertNotNull(doc2);
        assertEquals(0, BigDecimal.valueOf(500).compareTo(doc2.getAmount()));
    }

    @Test
    @DisplayName("GlForecastSourceProvider - Should fetch documents, filter by cashflowTypeId and exclude AR/AP modules")
    void testGlProvider_FetchDocuments_FilterByCashflowTypeId_ExcludeArAp() {
        GlTransHeader gl1 = new GlTransHeader();
        gl1.setId(401L);
        gl1.setDocumentNumber("GL-CF-01");
        gl1.setCashflowTypeId(10L);
        gl1.setModuleId(1L); // General GL
        gl1.setDocDate(now);
        gl1.setDescription("Hạch toán tổng hợp 01");

        GlTransHeader gl2 = new GlTransHeader();
        gl2.setId(402L);
        gl2.setDocumentNumber("GL-CF-02");
        gl2.setModuleId(1L);
        gl2.setDocDate(now);
        gl2.setDescription("Hạch toán chi tiết 02");

        GlTransHeader glArMirror = new GlTransHeader();
        glArMirror.setId(403L);
        glArMirror.setDocumentNumber("GL-AR-MIRROR");
        glArMirror.setCashflowTypeId(10L);
        glArMirror.setModuleId(2L); // AR module -> should be excluded
        glArMirror.setDocDate(now);

        GlTransHeader glApMirror = new GlTransHeader();
        glApMirror.setId(404L);
        glApMirror.setDocumentNumber("GL-AP-MIRROR");
        glApMirror.setCashflowTypeId(10L);
        glApMirror.setModuleId(5L); // AP module -> should be excluded
        glApMirror.setDocDate(now);

        when(glTransHeaderRepo.findApprovedGlTransactionsForForecast(eq(companyId), any(), eq(toDate)))
                .thenReturn(List.of(gl1, gl2, glArMirror, glApMirror));

        GlTransDetails dGl1 = new GlTransDetails();
        dGl1.setGlTransHeaderId(401L);
        dGl1.setRecordType(1);
        dGl1.setLocalAmount(BigDecimal.valueOf(1200));

        GlTransDetails dGl2_1 = new GlTransDetails();
        dGl2_1.setGlTransHeaderId(402L);
        dGl2_1.setCashflowTypeId(10L);
        dGl2_1.setRecordType(1);
        dGl2_1.setLocalAmount(BigDecimal.valueOf(450));

        GlTransDetails dGl2_2 = new GlTransDetails();
        dGl2_2.setGlTransHeaderId(402L);
        dGl2_2.setCashflowTypeId(99L);
        dGl2_2.setRecordType(1);
        dGl2_2.setLocalAmount(BigDecimal.valueOf(800));

        when(glTransDetailsRepo.findByCompanyIdAndGlTransHeaderIdInAndStatus(eq(companyId), anyList(), eq(1)))
                .thenReturn(List.of(dGl1, dGl2_1, dGl2_2));

        DocumentSearchCriteria criteria = DocumentSearchCriteria.builder()
                .companyId(companyId)
                .fromDate(fromDate)
                .toDate(toDate)
                .cashflowTypeId(10L)
                .build();

        List<AvailableForecastDocumentDTO> docs = glProvider.fetchDocuments(criteria);
        assertEquals(2, docs.size());

        AvailableForecastDocumentDTO res1 = docs.stream().filter(d -> "GL-CF-01".equals(d.getDocumentNo())).findFirst().orElse(null);
        assertNotNull(res1);
        assertEquals("GL", res1.getSource());
        assertEquals(0, BigDecimal.valueOf(1200).compareTo(res1.getAmount()));

        AvailableForecastDocumentDTO res2 = docs.stream().filter(d -> "GL-CF-02".equals(d.getDocumentNo())).findFirst().orElse(null);
        assertNotNull(res2);
        assertEquals(0, BigDecimal.valueOf(450).compareTo(res2.getAmount()));
    }

    @Test
    @DisplayName("GlForecastSourceProvider - Overdue documents filtering")
    void testGlProvider_OverdueFiltering() {
        GlTransHeader glOverdue = new GlTransHeader();
        glOverdue.setId(405L);
        glOverdue.setDocumentNumber("GL-OVERDUE");
        glOverdue.setCashflowTypeId(10L);
        glOverdue.setModuleId(1L);
        glOverdue.setDocDate(now.minus(5, ChronoUnit.DAYS));

        when(glTransHeaderRepo.findApprovedGlTransactionsForForecast(eq(companyId), any(), eq(toDate)))
                .thenReturn(List.of(glOverdue));

        GlTransDetails d = new GlTransDetails();
        d.setGlTransHeaderId(405L);
        d.setRecordType(1);
        d.setLocalAmount(BigDecimal.valueOf(500));

        when(glTransDetailsRepo.findByCompanyIdAndGlTransHeaderIdInAndStatus(eq(companyId), anyList(), eq(1)))
                .thenReturn(List.of(d));

        // When includeOverdue = false
        DocumentSearchCriteria criteriaNoOverdue = DocumentSearchCriteria.builder()
                .companyId(companyId)
                .fromDate(fromDate)
                .toDate(toDate)
                .cashflowTypeId(10L)
                .includeOverdue(false)
                .build();

        List<AvailableForecastDocumentDTO> docs1 = glProvider.fetchDocuments(criteriaNoOverdue);
        assertTrue(docs1.isEmpty());

        // When includeOverdue = true
        DocumentSearchCriteria criteriaWithOverdue = DocumentSearchCriteria.builder()
                .companyId(companyId)
                .fromDate(fromDate)
                .toDate(toDate)
                .cashflowTypeId(10L)
                .includeOverdue(true)
                .build();

        List<AvailableForecastDocumentDTO> docs2 = glProvider.fetchDocuments(criteriaWithOverdue);
        assertEquals(1, docs2.size());
        assertTrue(docs2.get(0).getOverdue());
    }

    @Test
    @DisplayName("Should exclude unapproved or cancelled documents across providers")
    void testShouldExcludeUnapprovedDocuments() {
        // AR: transStage != 3 should be excluded
        ArTransHeader arDraft = new ArTransHeader();
        arDraft.setId(111L);
        arDraft.setDocumentNumber("AR-DRAFT");
        arDraft.setTransStage(1);
        arDraft.setDebitAmount(BigDecimal.valueOf(100));

        ArTransHeader arApproved = new ArTransHeader();
        arApproved.setId(112L);
        arApproved.setDocumentNumber("AR-APPROVED");
        arApproved.setTransStage(3);
        arApproved.setDebitAmount(BigDecimal.valueOf(100));

        when(arTransHeaderRepo.findApprovedInvoicesForForecast(eq(companyId), any(), eq(toDate)))
                .thenReturn(List.of(arDraft, arApproved));

        List<AvailableForecastDocumentDTO> arDocs = arProvider.fetchDocuments(
                DocumentSearchCriteria.builder().companyId(companyId).fromDate(fromDate).toDate(toDate).build()
        );
        assertEquals(1, arDocs.size());
        assertEquals("AR-APPROVED", arDocs.get(0).getDocumentNo());

        // AP: transStage != 3 should be excluded
        ApTransHeader apWaiting = new ApTransHeader();
        apWaiting.setId(211L);
        apWaiting.setDocumentNumber("AP-WAITING");
        apWaiting.setTransStage(2);
        apWaiting.setCreditAmount(BigDecimal.valueOf(200));

        ApTransHeader apApproved = new ApTransHeader();
        apApproved.setId(212L);
        apApproved.setDocumentNumber("AP-APPROVED");
        apApproved.setTransStage(3);
        apApproved.setCreditAmount(BigDecimal.valueOf(200));

        when(apTransHeaderRepo.findApprovedInvoicesForForecast(eq(companyId), any(), eq(toDate)))
                .thenReturn(List.of(apWaiting, apApproved));

        List<AvailableForecastDocumentDTO> apDocs = apProvider.fetchDocuments(
                DocumentSearchCriteria.builder().companyId(companyId).fromDate(fromDate).toDate(toDate).build()
        );
        assertEquals(1, apDocs.size());
        assertEquals("AP-APPROVED", apDocs.get(0).getDocumentNo());

        // GL: transactionStage != 3 or cancelStatus != 0 should be excluded
        GlTransHeader glDraft = new GlTransHeader();
        glDraft.setId(411L);
        glDraft.setDocumentNumber("GL-DRAFT");
        glDraft.setTransactionStage(1);
        glDraft.setDocDate(now);

        GlTransHeader glApproved = new GlTransHeader();
        glApproved.setId(412L);
        glApproved.setDocumentNumber("GL-APPROVED");
        glApproved.setTransactionStage(3);
        glApproved.setDocDate(now);

        GlTransHeader glCancelled = new GlTransHeader();
        glCancelled.setId(413L);
        glCancelled.setDocumentNumber("GL-CANCELLED");
        glCancelled.setTransactionStage(3);
        glCancelled.setCancelStatus(2);
        glCancelled.setDocDate(now);

        when(glTransHeaderRepo.findApprovedGlTransactionsForForecast(eq(companyId), any(), eq(toDate)))
                .thenReturn(List.of(glDraft, glApproved, glCancelled));

        GlTransDetails dApproved = new GlTransDetails();
        dApproved.setGlTransHeaderId(412L);
        dApproved.setRecordType(1);
        dApproved.setLocalAmount(BigDecimal.valueOf(100));

        when(glTransDetailsRepo.findByCompanyIdAndGlTransHeaderIdInAndStatus(eq(companyId), anyList(), eq(1)))
                .thenReturn(List.of(dApproved));

        List<AvailableForecastDocumentDTO> glDocs = glProvider.fetchDocuments(
                DocumentSearchCriteria.builder().companyId(companyId).fromDate(fromDate).toDate(toDate).build()
        );
        assertEquals(1, glDocs.size());
        assertEquals("GL-APPROVED", glDocs.get(0).getDocumentNo());

        // Treasury: transactionStage != 3 should be excluded
        TreasuryPayment tpDraft = new TreasuryPayment();
        tpDraft.setId(511L);
        tpDraft.setDocumentNumber("TP-DRAFT");
        tpDraft.setTransactionStage(2);
        tpDraft.setDocDate(now);
        tpDraft.setTransactionAmount(BigDecimal.valueOf(300));

        TreasuryPayment tpApproved = new TreasuryPayment();
        tpApproved.setId(512L);
        tpApproved.setDocumentNumber("TP-APPROVED");
        tpApproved.setTransactionStage(3);
        tpApproved.setDocDate(now);
        tpApproved.setTransactionAmount(BigDecimal.valueOf(300));

        when(treasuryPaymentRepo.findApprovedPaymentsForForecast(eq(companyId), any(), eq(toDate)))
                .thenReturn(List.of(tpDraft, tpApproved));

        List<AvailableForecastDocumentDTO> tpDocs = treasuryProvider.fetchDocuments(
                DocumentSearchCriteria.builder().companyId(companyId).fromDate(fromDate).toDate(toDate).build()
        );
        assertEquals(1, tpDocs.size());
        assertEquals("TP-APPROVED", tpDocs.get(0).getDocumentNo());
    }
}
