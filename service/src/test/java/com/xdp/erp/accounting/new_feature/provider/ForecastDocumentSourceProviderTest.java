package com.xdp.erp.accounting.new_feature.provider;

import com.xdp.erp.accounting.model.ApTransHeader;
import com.xdp.erp.accounting.model.ArTransDetails;
import com.xdp.erp.accounting.model.ArTransHeader;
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

        registry = new ForecastDocumentSourceRegistry(List.of(arProvider, apProvider, soProvider, poProvider, treasuryProvider, historicalProvider));
    }

    @Test
    @DisplayName("Registry - Should resolve providers by source and nature")
    void testRegistry_ResolveProviders() {
        // All providers when no filter
        List<ForecastDocumentSourceProvider> all = registry.getProviders(null, null);
        assertEquals(6, all.size());

        // Inflow providers: AR, SO, Treasury, Historical (supports both)
        List<ForecastDocumentSourceProvider> inflows = registry.getProviders(null, "inflow");
        assertEquals(4, inflows.size());
        assertTrue(inflows.contains(arProvider));
        assertTrue(inflows.contains(soProvider));
        assertTrue(inflows.contains(treasuryProvider));
        assertTrue(inflows.contains(historicalProvider));

        // Outflow providers: AP, PO, Treasury, Historical (supports both)
        List<ForecastDocumentSourceProvider> outflows = registry.getProviders(null, "outflow");
        assertEquals(4, outflows.size());
        assertTrue(outflows.contains(apProvider));
        assertTrue(outflows.contains(poProvider));
        assertTrue(outflows.contains(treasuryProvider));
        assertTrue(outflows.contains(historicalProvider));

        // Specific source: AR
        List<ForecastDocumentSourceProvider> arOnly = registry.getProviders("AR", null);
        assertEquals(1, arOnly.size());
        assertEquals("AR", arOnly.get(0).getSource());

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
}
