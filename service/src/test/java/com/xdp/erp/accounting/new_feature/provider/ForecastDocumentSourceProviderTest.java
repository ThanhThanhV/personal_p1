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
import com.xdp.erp.accounting.new_feature.model.TreasuryForecast;
import com.xdp.erp.accounting.new_feature.model.TreasuryPayment;
import com.xdp.erp.accounting.new_feature.model.TreasuryProfile;
import com.xdp.erp.accounting.new_feature.repo.CashflowForecastDetailRepo;
import com.xdp.erp.accounting.new_feature.repo.CashflowForecastHeaderRepo;
import com.xdp.erp.accounting.new_feature.repo.TreasuryForecastRepo;
import com.xdp.erp.accounting.new_feature.repo.TreasuryPaymentRepo;
import com.xdp.erp.accounting.new_feature.repo.TreasuryProfileRepo;
import com.xdp.erp.accounting.repo.ApTransDetailsRepo;
import com.xdp.erp.accounting.repo.ApTransHeaderRepo;
import com.xdp.erp.accounting.repo.ArTransDetailsRepo;
import com.xdp.erp.accounting.repo.ArTransHeaderRepo;
import com.xdp.erp.accounting.repo.GlTransDetailsRepo;
import com.xdp.erp.accounting.repo.GlTransHeaderRepo;
import com.xdp.erp.accounting.service.ErpMdModuleService;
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

    @Mock
    private TreasuryForecastRepo treasuryForecastRepo;

    @Mock
    private TreasuryProfileRepo treasuryProfileRepo;

    private ArForecastSourceProvider arProvider;
    private ApForecastSourceProvider apProvider;
    private SoForecastSourceProvider soProvider;
    private PoForecastSourceProvider poProvider;
    private TreasuryForecastSourceProvider treasuryProvider;
    private LendingForecastSourceProvider lendingProvider;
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
        treasuryProvider = new TreasuryForecastSourceProvider(treasuryPaymentRepo, treasuryForecastRepo, treasuryProfileRepo);
        lendingProvider = new LendingForecastSourceProvider(treasuryPaymentRepo, treasuryForecastRepo, treasuryProfileRepo);
        historicalProvider = new HistoricalForecastSourceProvider(cashflowForecastHeaderRepo, cashflowForecastDetailRepo, glTransDetailsRepo);
        glProvider = new GlForecastSourceProvider(glTransHeaderRepo, glTransDetailsRepo, erpMdModuleService);

        registry = new ForecastDocumentSourceRegistry(List.of(arProvider, apProvider, soProvider, poProvider, treasuryProvider, lendingProvider, historicalProvider, glProvider));
    }

    @Test
    @DisplayName("Registry - Should resolve providers by source and nature")
    void testRegistry_ResolveProviders() {
        // All providers when no filter
        List<ForecastDocumentSourceProvider> all = registry.getProviders(null, null);
        assertEquals(8, all.size());

        // Inflow providers: AR, SO, Treasury LOAN, Lending, Historical (supports both), GL (supports both)
        List<ForecastDocumentSourceProvider> inflows = registry.getProviders(null, "inflow");
        assertEquals(6, inflows.size());
        assertTrue(inflows.contains(arProvider));
        assertTrue(inflows.contains(soProvider));
        assertTrue(inflows.contains(treasuryProvider));
        assertTrue(inflows.contains(lendingProvider));
        assertTrue(inflows.contains(historicalProvider));
        assertTrue(inflows.contains(glProvider));

        // Outflow providers: AP, PO, Treasury LOAN, Lending, Historical (supports both), GL (supports both)
        List<ForecastDocumentSourceProvider> outflows = registry.getProviders(null, "outflow");
        assertEquals(6, outflows.size());
        assertTrue(outflows.contains(apProvider));
        assertTrue(outflows.contains(poProvider));
        assertTrue(outflows.contains(treasuryProvider));
        assertTrue(outflows.contains(lendingProvider));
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

        // Specific source: LOAN / LENDING separation
        List<ForecastDocumentSourceProvider> loanOnly = registry.getProviders("LOAN", null);
        assertEquals(1, loanOnly.size());
        assertEquals("LOAN", loanOnly.get(0).getSource());
        assertTrue(loanOnly.contains(treasuryProvider));
        assertFalse(loanOnly.contains(lendingProvider));

        List<ForecastDocumentSourceProvider> lendingOnly = registry.getProviders("LENDING", null);
        assertEquals(1, lendingOnly.size());
        assertEquals("LENDING", lendingOnly.get(0).getSource());
        assertTrue(lendingOnly.contains(lendingProvider));
        assertFalse(lendingOnly.contains(treasuryProvider));

        List<ForecastDocumentSourceProvider> treasuryAll = registry.getProviders("TREASURY", null);
        assertEquals(2, treasuryAll.size());
        assertTrue(treasuryAll.contains(treasuryProvider));
        assertTrue(treasuryAll.contains(lendingProvider));

        // Providers for methods
        List<ForecastDocumentSourceProvider> loanMethod = registry.getProvidersForMethod(ForecastingMethod.LOAN_AMORTIZATION_SCHEDULE);
        assertEquals(1, loanMethod.size());
        assertTrue(loanMethod.contains(treasuryProvider));

        List<ForecastDocumentSourceProvider> lendingMethod = registry.getProvidersForMethod(ForecastingMethod.LENDING_AMORTIZATION_SCHEDULE);
        assertEquals(1, lendingMethod.size());
        assertTrue(lendingMethod.contains(lendingProvider));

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
    @DisplayName("TreasuryForecastSourceProvider - Should fetch installments from treasury_forecast and join treasury_profile")
    void testTreasuryProvider_FetchFromTreasuryForecast() {
        TreasuryProfile profile = TreasuryProfile.builder()
                .id(801L)
                .code("HSV000011")
                .name("Vay ngắn hạn tiêu dùng cá nhân")
                .treasuryType(0) // 0: Đi vay -> kỳ trả nợ là outflow
                .cashflowTypeId(679981186081280L)
                .build();

        TreasuryForecast tf = TreasuryForecast.builder()
                .id(901L)
                .treasuryProfileId(801L)
                .installmentNo(1)
                .paymentDate(now)
                .principalDue(new BigDecimal("54166666.67"))
                .interestDue(new BigDecimal("8547945.21"))
                .totalDue(new BigDecimal("62714611.88"))
                .remainingAmount(new BigDecimal("62714611.88"))
                .state("PENDING")
                .build();

        when(treasuryForecastRepo.findForecastsForCashflow(eq(companyId), any(), eq(toDate)))
                .thenReturn(List.of(tf));
        when(treasuryProfileRepo.findAllById(eq(Set.of(801L))))
                .thenReturn(List.of(profile));

        DocumentSearchCriteria criteriaOutflow = DocumentSearchCriteria.builder()
                .companyId(companyId)
                .fromDate(fromDate)
                .toDate(toDate)
                .nature("outflow")
                .excludedDocNos(Set.of())
                .excludedRefIds(Set.of())
                .build();

        List<AvailableForecastDocumentDTO> docs = treasuryProvider.fetchDocuments(criteriaOutflow);
        assertFalse(docs.isEmpty());
        AvailableForecastDocumentDTO doc = docs.stream().filter(d -> "901".equals(d.getRefDocumentId())).findFirst().orElse(null);
        assertNotNull(doc);
        assertEquals("HSV000011 - Kỳ 1", doc.getDocumentNo());
        assertEquals(new BigDecimal("62714611.88"), doc.getAmount());
        assertEquals("LOAN_SCHEDULE", doc.getSource());
        assertEquals("LOAN_AMORTIZATION_SCHEDULE", doc.getForecastingMethod());
        assertEquals("Vay ngắn hạn tiêu dùng cá nhân", doc.getPartnerName());
    }

    @Test
    @DisplayName("TreasuryForecastSourceProvider - Should fetch disbursements from treasury_profile")
    void testTreasuryProvider_FetchFromTreasuryProfile_Disbursement() {
        TreasuryProfile profileDisb = TreasuryProfile.builder()
                .id(802L)
                .code("HSV000009")
                .name("Vay vốn lưu động")
                .amount(new BigDecimal("1300000000.00"))
                .disbursementDate(now)
                .treasuryType(0) // 0: Đi vay -> giải ngân là inflow
                .cashflowTypeId(679981186081280L)
                .build();

        when(treasuryProfileRepo.findApprovedDisbursementsForForecast(eq(companyId), any(), eq(toDate)))
                .thenReturn(List.of(profileDisb));

        DocumentSearchCriteria criteriaInflow = DocumentSearchCriteria.builder()
                .companyId(companyId)
                .fromDate(fromDate)
                .toDate(toDate)
                .nature("inflow")
                .excludedDocNos(Set.of())
                .excludedRefIds(Set.of())
                .build();

        List<AvailableForecastDocumentDTO> docs = treasuryProvider.fetchDocuments(criteriaInflow);
        assertFalse(docs.isEmpty());
        AvailableForecastDocumentDTO doc = docs.stream().filter(d -> "DISB_802".equals(d.getRefDocumentId())).findFirst().orElse(null);
        assertNotNull(doc);
        assertEquals("HSV000009 - Giải ngân", doc.getDocumentNo());
        assertEquals(new BigDecimal("1300000000.00"), doc.getAmount());
        assertEquals("LOAN", doc.getSource());
        assertEquals("AR_DIRECT_DUE_DATE", doc.getForecastingMethod());
    }

    @Test
    @DisplayName("LendingForecastSourceProvider - Should fetch installments from treasury_forecast for lending (Cho vay) as inflow")
    void testLendingProvider_FetchFromTreasuryForecast() {
        TreasuryProfile profileLending = TreasuryProfile.builder()
                .id(805L)
                .code("CV000001")
                .name("Cho vay công ty con")
                .treasuryType(1) // 1: Cho vay -> kỳ thu nợ là inflow
                .cashflowTypeId(679981186081280L)
                .build();

        TreasuryForecast tf = TreasuryForecast.builder()
                .id(905L)
                .treasuryProfileId(805L)
                .installmentNo(1)
                .paymentDate(now)
                .principalDue(new BigDecimal("10000000.00"))
                .interestDue(new BigDecimal("1000000.00"))
                .totalDue(new BigDecimal("11000000.00"))
                .remainingAmount(new BigDecimal("11000000.00"))
                .state("PENDING")
                .build();

        when(treasuryForecastRepo.findForecastsForCashflow(eq(companyId), any(), eq(toDate)))
                .thenReturn(List.of(tf));
        when(treasuryProfileRepo.findAllById(eq(Set.of(805L))))
                .thenReturn(List.of(profileLending));

        DocumentSearchCriteria criteriaInflow = DocumentSearchCriteria.builder()
                .companyId(companyId)
                .fromDate(fromDate)
                .toDate(toDate)
                .nature("inflow")
                .excludedDocNos(Set.of())
                .excludedRefIds(Set.of())
                .build();

        List<AvailableForecastDocumentDTO> docs = lendingProvider.fetchDocuments(criteriaInflow);
        assertFalse(docs.isEmpty());
        AvailableForecastDocumentDTO doc = docs.stream().filter(d -> "905".equals(d.getRefDocumentId())).findFirst().orElse(null);
        assertNotNull(doc);
        assertEquals("CV000001 - Kỳ 1", doc.getDocumentNo());
        assertEquals(new BigDecimal("11000000.00"), doc.getAmount());
        assertEquals("LENDING_SCHEDULE", doc.getSource());
        assertEquals("inflow", doc.getNature());
        assertEquals("LENDING_AMORTIZATION_SCHEDULE", doc.getForecastingMethod());
    }

    @Test
    @DisplayName("LendingForecastSourceProvider - Should fetch disbursements from treasury_profile for lending (Cho vay) as outflow")
    void testLendingProvider_FetchFromTreasuryProfile_Disbursement() {
        TreasuryProfile profileDisb = TreasuryProfile.builder()
                .id(806L)
                .code("CV000002")
                .name("Cho vay ngắn hạn đối tác B")
                .amount(new BigDecimal("500000000.00"))
                .disbursementDate(now)
                .treasuryType(1) // 1: Cho vay -> giải ngân là outflow
                .cashflowTypeId(679981186081280L)
                .build();

        when(treasuryProfileRepo.findApprovedDisbursementsForForecast(eq(companyId), any(), eq(toDate)))
                .thenReturn(List.of(profileDisb));

        DocumentSearchCriteria criteriaOutflow = DocumentSearchCriteria.builder()
                .companyId(companyId)
                .fromDate(fromDate)
                .toDate(toDate)
                .nature("outflow")
                .excludedDocNos(Set.of())
                .excludedRefIds(Set.of())
                .build();

        List<AvailableForecastDocumentDTO> docs = lendingProvider.fetchDocuments(criteriaOutflow);
        assertFalse(docs.isEmpty());
        AvailableForecastDocumentDTO doc = docs.stream().filter(d -> "DISB_806".equals(d.getRefDocumentId())).findFirst().orElse(null);
        assertNotNull(doc);
        assertEquals("CV000002 - Giải ngân cho vay", doc.getDocumentNo());
        assertEquals(new BigDecimal("500000000.00"), doc.getAmount());
        assertEquals("LENDING", doc.getSource());
        assertEquals("outflow", doc.getNature());
        assertEquals("AP_DIRECT_DUE_DATE", doc.getForecastingMethod());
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

        when(arTransHeaderRepo.findApprovedInvoicesForForecast(eq(companyId), any(), eq(toDate)))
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
    @DisplayName("HistoricalForecastSourceProvider - Moving Average fallback to GL trans details")
    void testHistoricalProvider_MovingAverage_FallbackToGl() {
        when(cashflowForecastHeaderRepo.findHeadersInDateRange(eq(companyId), any(), any()))
                .thenReturn(Collections.emptyList());
        when(glTransDetailsRepo.sumActualAmountByCashflowType(eq(companyId), any(), any(), any()))
                .thenReturn(BigDecimal.valueOf(1500));

        DocumentSearchCriteria criteria = DocumentSearchCriteria.builder()
                .companyId(companyId)
                .fromDate(now)
                .cashflowTypeId(1L)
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
        glOverdue.setDocDate(fromDate.minus(5, ChronoUnit.DAYS));

        when(glTransHeaderRepo.findApprovedGlTransactionsForForecast(eq(companyId), any(), eq(toDate)))
                .thenReturn(List.of(glOverdue));

        GlTransDetails d = new GlTransDetails();
        d.setGlTransHeaderId(405L);
        d.setRecordType(1);
        d.setLocalAmount(BigDecimal.valueOf(500));

        when(glTransDetailsRepo.findByCompanyIdAndGlTransHeaderIdInAndStatus(eq(companyId), anyList(), eq(1)))
                .thenReturn(List.of(d));

        // When includeOverdue = false (prior period overdue document is excluded)
        DocumentSearchCriteria criteriaNoOverdue = DocumentSearchCriteria.builder()
                .companyId(companyId)
                .fromDate(fromDate)
                .toDate(toDate)
                .cashflowTypeId(10L)
                .includeOverdue(false)
                .build();

        List<AvailableForecastDocumentDTO> docs1 = glProvider.fetchDocuments(criteriaNoOverdue);
        assertTrue(docs1.isEmpty());

        // When includeOverdue = true (prior period overdue document is rolled forward)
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

    @Test
    @DisplayName("ApForecastSourceProvider - Should filter DocType, payment block, clearing, and deduct real-time payments")
    void testApProvider_RealTimePaymentAndDocTypeAndClearingExclusion() {
        // 1. Invalid docType (e.g. 3: Payment order)
        ApTransHeader invDocType3 = new ApTransHeader();
        invDocType3.setId(601L);
        invDocType3.setDocumentNumber("AP-DOCTYPE-3");
        invDocType3.setApDocType(3);
        invDocType3.setTransStage(3);
        invDocType3.setCancelStatus(0);
        invDocType3.setCreditAmount(BigDecimal.valueOf(1000));
        invDocType3.setDueDate(now);

        // 2. Payment block
        ApTransHeader invBlocked = new ApTransHeader();
        invBlocked.setId(602L);
        invBlocked.setDocumentNumber("AP-BLOCKED");
        invBlocked.setApDocType(1);
        invBlocked.setIsPaymentBlock(true);
        invBlocked.setTransStage(3);
        invBlocked.setCancelStatus(0);
        invBlocked.setCreditAmount(BigDecimal.valueOf(2000));
        invBlocked.setDueDate(now);

        // 3. Fully cleared header
        ApTransHeader invClearing = new ApTransHeader();
        invClearing.setId(603L);
        invClearing.setDocumentNumber("AP-CLEARING");
        invClearing.setApDocType(1);
        invClearing.setIsClearing(true);
        invClearing.setTransStage(3);
        invClearing.setCancelStatus(0);
        invClearing.setCreditAmount(BigDecimal.valueOf(3000));
        invClearing.setDueDate(now);

        // 4. All details cleared (clearingStatus = 0)
        ApTransHeader invDetailsCleared = new ApTransHeader();
        invDetailsCleared.setId(604L);
        invDetailsCleared.setDocumentNumber("AP-DETAILS-CLEARED");
        invDetailsCleared.setApDocType(1);
        invDetailsCleared.setTransStage(3);
        invDetailsCleared.setCancelStatus(0);
        invDetailsCleared.setCreditAmount(BigDecimal.valueOf(4000));
        invDetailsCleared.setDueDate(now);

        // 5. Valid approved invoice with real-time linked payment
        ApTransHeader validInv = new ApTransHeader();
        validInv.setId(605L);
        validInv.setDocumentNumber("AP-VALID-INVOICE");
        validInv.setApDocType(1); // vendorInvoice
        validInv.setTransStage(3);
        validInv.setCancelStatus(0);
        validInv.setCreditAmount(BigDecimal.valueOf(10000));
        validInv.setPaymentAmount(BigDecimal.valueOf(2000)); // Header paid: 2000
        validInv.setDueDate(now);
        validInv.setFromCurrencyId(2L);
        validInv.setExchangeRate(BigDecimal.valueOf(25000));

        when(apTransHeaderRepo.findApprovedInvoicesForForecast(eq(companyId), any(), eq(toDate)))
                .thenReturn(List.of(invDocType3, invBlocked, invClearing, invDetailsCleared, validInv));

        // Details for 604 (cleared)
        com.xdp.erp.accounting.model.ApTransDetails d604 = new com.xdp.erp.accounting.model.ApTransDetails();
        d604.setId(704L);
        d604.setApTransHeaderId(604L);
        d604.setClearingStatus(0); // Fully cleared

        // Details for 605 (valid, detail ID 705)
        com.xdp.erp.accounting.model.ApTransDetails d605 = new com.xdp.erp.accounting.model.ApTransDetails();
        d605.setId(705L);
        d605.setApTransHeaderId(605L);
        d605.setClearingStatus(1);
        d605.setLocalAmount(BigDecimal.valueOf(10000));

        when(apTransDetailsRepo.findAllByCompanyIdAndApTransHeaderIdInAndStatus(eq(companyId), anyList(), eq(1)))
                .thenReturn(List.of(d604, d605));

        // Real-time payment vouchers linking to detail 705: 4500 (greater than header paid 2000)
        when(apTransDetailsRepo.sumPaidAmountByReferenceItemIds(eq(companyId), anyCollection()))
                .thenReturn(Collections.singletonList(new Object[]{705L, BigDecimal.valueOf(4500)}));

        DocumentSearchCriteria criteria = DocumentSearchCriteria.builder()
                .companyId(companyId)
                .fromDate(fromDate)
                .toDate(toDate)
                .build();

        List<AvailableForecastDocumentDTO> docs = apProvider.fetchDocuments(criteria);
        assertEquals(1, docs.size());
        AvailableForecastDocumentDTO doc = docs.get(0);
        assertEquals("AP-VALID-INVOICE", doc.getDocumentNo());
        // Remaining amount = 10000 - max(2000, 4500) = 5500
        assertEquals(new BigDecimal("5500"), doc.getAmount());
        assertEquals(new BigDecimal("10000"), doc.getOriginalAmount());
        assertEquals(2L, doc.getCurrencyId());
        assertEquals(BigDecimal.valueOf(25000), doc.getExchangeRate());
    }

    @Test
    @DisplayName("ArForecastSourceProvider - Should handle credit memo negative amounts and real-time receipts")
    void testArProvider_RealTimeReceiptAndCreditMemoAdjustment() {
        // 1. Regular AR Invoice with real-time receipts
        ArTransHeader invNormal = new ArTransHeader();
        invNormal.setId(801L);
        invNormal.setDocumentNumber("AR-NORMAL-01");
        invNormal.setArDocType(1);
        invNormal.setTransStage(3);
        invNormal.setCancelStatus(0);
        invNormal.setDebitAmount(BigDecimal.valueOf(20000));
        invNormal.setPaymentAmount(BigDecimal.ZERO);
        invNormal.setDueDate(now);

        // 2. Credit memo / Adjustment decrease (postingType = 2)
        ArTransHeader invCreditMemo = new ArTransHeader();
        invCreditMemo.setId(802L);
        invCreditMemo.setDocumentNumber("AR-CREDIT-MEMO");
        invCreditMemo.setArDocType(1);
        invCreditMemo.setPostingType(2); // Giảm trừ
        invCreditMemo.setTransStage(3);
        invCreditMemo.setCancelStatus(0);
        invCreditMemo.setDebitAmount(BigDecimal.valueOf(5000));
        invCreditMemo.setDueDate(now);

        when(arTransHeaderRepo.findApprovedInvoicesForForecast(eq(companyId), any(), eq(toDate)))
                .thenReturn(List.of(invNormal, invCreditMemo));

        ArTransDetails d801 = new ArTransDetails();
        d801.setId(901L);
        d801.setArTransHeaderId(801L);
        d801.setLocalAmount(BigDecimal.valueOf(20000));

        ArTransDetails d802 = new ArTransDetails();
        d802.setId(902L);
        d802.setArTransHeaderId(802L);
        d802.setLocalAmount(BigDecimal.valueOf(5000));

        when(arTransDetailsRepo.findAllByCompanyIdAndArTransHeaderIdInAndStatus(eq(companyId), anyList(), eq(1)))
                .thenReturn(List.of(d801, d802));

        // Real-time receipt on 801 of 7000
        when(arTransDetailsRepo.sumPaidAmountByReferenceItemIds(eq(companyId), anyCollection()))
                .thenReturn(Collections.singletonList(new Object[]{901L, BigDecimal.valueOf(7000)}));

        DocumentSearchCriteria criteria = DocumentSearchCriteria.builder()
                .companyId(companyId)
                .fromDate(fromDate)
                .toDate(toDate)
                .build();

        List<AvailableForecastDocumentDTO> docs = arProvider.fetchDocuments(criteria);
        assertEquals(2, docs.size());

        AvailableForecastDocumentDTO docNormal = docs.stream().filter(d -> "AR-NORMAL-01".equals(d.getDocumentNo())).findFirst().orElseThrow();
        assertEquals(new BigDecimal("13000"), docNormal.getAmount()); // 20000 - 7000

        AvailableForecastDocumentDTO docCredit = docs.stream().filter(d -> "AR-CREDIT-MEMO".equals(d.getDocumentNo())).findFirst().orElseThrow();
        assertEquals(new BigDecimal("-5000"), docCredit.getAmount()); // Negative sign for credit memo
    }

    @Test
    @DisplayName("PoForecastSourceProvider - Should retain partially billed PO with remaining unbilled amount")
    void testPoProvider_PartiallyBilledUnbilledAmountTracking() {
        // PO 1: 100M total, partially billed 40M -> Should forecast 60M
        ExternalOrderForecastDto poPartial = ExternalOrderForecastDto.builder()
                .orderId("PO-1001")
                .orderCode("PO-CODE-PARTIAL")
                .amount(BigDecimal.valueOf(100000000))
                .forecastDate(now)
                .description("Đơn hàng nguyên vật liệu A")
                .build();

        // PO 2: 50M total, fully billed 50M -> Should be excluded (amount <= 0)
        ExternalOrderForecastDto poFull = ExternalOrderForecastDto.builder()
                .orderId("PO-1002")
                .orderCode("PO-CODE-FULL")
                .amount(BigDecimal.valueOf(50000000))
                .forecastDate(now)
                .description("Đơn hàng nguyên vật liệu B")
                .build();

        when(scmPoShareService.fetchApprovedPurchaseOrders(eq(companyId), any(), any(), eq(toDate), anySet()))
                .thenReturn(List.of(poPartial, poFull));

        // AP Invoice 1 referencing PO-CODE-PARTIAL for 40M
        ApTransHeader invPartial = new ApTransHeader();
        invPartial.setId(3001L);
        invPartial.setDocumentNumber("AP-FOR-PO-PARTIAL");
        invPartial.setReferenceDocument("PO-CODE-PARTIAL");
        invPartial.setCreditAmount(BigDecimal.valueOf(40000000));

        // AP Invoice 2 referencing PO-1002 for 50M
        ApTransHeader invFull = new ApTransHeader();
        invFull.setId(3002L);
        invFull.setDocumentNumber("AP-FOR-PO-FULL");
        invFull.setPurchaseOrderIds("PO-1002");
        invFull.setCreditAmount(BigDecimal.valueOf(50000000));

        when(apTransHeaderRepo.findApprovedInvoicesForForecast(eq(companyId), any(), eq(toDate)))
                .thenReturn(List.of(invPartial, invFull));

        DocumentSearchCriteria criteria = DocumentSearchCriteria.builder()
                .companyId(companyId)
                .fromDate(fromDate)
                .toDate(toDate)
                .build();

        List<AvailableForecastDocumentDTO> docs = poProvider.fetchDocuments(criteria);
        assertEquals(1, docs.size());
        AvailableForecastDocumentDTO doc = docs.get(0);
        assertEquals("PO-CODE-PARTIAL", doc.getDocumentNo());
        assertEquals("PO-1001", doc.getRefDocumentId());
        // Unbilled = 100M - 40M = 60M
        assertEquals(new BigDecimal("60000000"), doc.getAmount());
        assertEquals(new BigDecimal("100000000"), doc.getOriginalAmount());
    }

    @Test
    @DisplayName("SoForecastSourceProvider - Should retain partially billed SO with remaining unbilled amount")
    void testSoProvider_PartiallyBilledUnbilledAmountTracking() {
        // SO: 80M total, partially billed 30M -> Should forecast remaining 50M
        ExternalOrderForecastDto soPartial = ExternalOrderForecastDto.builder()
                .orderId("SO-2001")
                .orderCode("SO-CODE-PARTIAL")
                .amount(BigDecimal.valueOf(80000000))
                .forecastDate(now)
                .description("Đơn hàng bán máy móc")
                .build();

        when(scmSoShareService.fetchApprovedSalesOrders(eq(companyId), any(), any(), eq(toDate), anySet()))
                .thenReturn(List.of(soPartial));

        // AR Invoice referencing SO-CODE-PARTIAL for 30M
        ArTransHeader invPartial = new ArTransHeader();
        invPartial.setId(4001L);
        invPartial.setDocumentNumber("AR-FOR-SO-PARTIAL");
        invPartial.setReferenceDocument("SO-CODE-PARTIAL");
        invPartial.setDebitAmount(BigDecimal.valueOf(30000000));

        when(arTransHeaderRepo.findApprovedInvoicesForForecast(eq(companyId), any(), eq(toDate)))
                .thenReturn(List.of(invPartial));

        DocumentSearchCriteria criteria = DocumentSearchCriteria.builder()
                .companyId(companyId)
                .fromDate(fromDate)
                .toDate(toDate)
                .build();

        List<AvailableForecastDocumentDTO> docs = soProvider.fetchDocuments(criteria);
        assertEquals(1, docs.size());
        AvailableForecastDocumentDTO doc = docs.get(0);
        assertEquals("SO-CODE-PARTIAL", doc.getDocumentNo());
        // Unbilled = 80M - 30M = 50M
        assertEquals(new BigDecimal("50000000"), doc.getAmount());
        assertEquals(new BigDecimal("80000000"), doc.getOriginalAmount());
    }

    @Test
    @DisplayName("PoForecastSourceProvider - Should bucket overdue PO to fromDate when includeOverdue is true")
    void testPoProvider_OverdueBucketing() {
        Instant pastDate = fromDate.minus(5, ChronoUnit.DAYS); // Before fromDate
        ExternalOrderForecastDto overduePo = ExternalOrderForecastDto.builder()
                .orderId("PO-OVERDUE-01")
                .orderCode("PO-OVERDUE")
                .amount(BigDecimal.valueOf(25000000))
                .forecastDate(pastDate)
                .description("Đơn mua hàng quá hạn")
                .build();

        when(scmPoShareService.fetchApprovedPurchaseOrders(eq(companyId), any(), any(), eq(toDate), anySet()))
                .thenReturn(List.of(overduePo));
        when(apTransHeaderRepo.findApprovedInvoicesForForecast(eq(companyId), any(), eq(toDate)))
                .thenReturn(Collections.emptyList());

        // 1. With includeOverdue = true -> should bucket to fromDate
        DocumentSearchCriteria criteriaInclude = DocumentSearchCriteria.builder()
                .companyId(companyId)
                .fromDate(fromDate)
                .toDate(toDate)
                .includeOverdue(true)
                .build();

        List<AvailableForecastDocumentDTO> docsInclude = poProvider.fetchDocuments(criteriaInclude);
        assertEquals(1, docsInclude.size());
        assertEquals(fromDate, docsInclude.get(0).getForecastDate());
        assertTrue(docsInclude.get(0).getOverdue());

        // 2. With includeOverdue = false -> should exclude
        DocumentSearchCriteria criteriaExclude = DocumentSearchCriteria.builder()
                .companyId(companyId)
                .fromDate(fromDate)
                .toDate(toDate)
                .includeOverdue(false)
                .build();

        List<AvailableForecastDocumentDTO> docsExclude = poProvider.fetchDocuments(criteriaExclude);
        assertEquals(0, docsExclude.size());
    }

    @Test
    @DisplayName("ArForecastSourceProvider - Should filter DocType (2, 3, 4), clearing flag, and deduct real-time receipts")
    void testArProvider_DocTypeExclusionAndClearing() {
        // 1. Invalid docType 2: Down payment / Khách hàng ứng trước
        ArTransHeader invDocType2 = new ArTransHeader();
        invDocType2.setId(701L);
        invDocType2.setDocumentNumber("AR-DOCTYPE-2");
        invDocType2.setArDocType(2);
        invDocType2.setTransStage(3);
        invDocType2.setCancelStatus(0);
        invDocType2.setDebitAmount(BigDecimal.valueOf(1000));
        invDocType2.setDueDate(now);

        // 2. Invalid docType 3: Incoming payment / Phiếu thu nợ
        ArTransHeader invDocType3 = new ArTransHeader();
        invDocType3.setId(702L);
        invDocType3.setDocumentNumber("AR-DOCTYPE-3");
        invDocType3.setArDocType(3);
        invDocType3.setTransStage(3);
        invDocType3.setCancelStatus(0);
        invDocType3.setDebitAmount(BigDecimal.valueOf(2000));
        invDocType3.setDueDate(now);

        // 3. Invalid docType 4: Post with clearing / Bút toán cấn trừ công nợ phi tiền mặt
        ArTransHeader invDocType4 = new ArTransHeader();
        invDocType4.setId(703L);
        invDocType4.setDocumentNumber("AR-DOCTYPE-4");
        invDocType4.setArDocType(4);
        invDocType4.setTransStage(3);
        invDocType4.setCancelStatus(0);
        invDocType4.setDebitAmount(BigDecimal.valueOf(3000));
        invDocType4.setDueDate(now);

        // 4. Fully cleared header (isClearing = true)
        ArTransHeader invClearing = new ArTransHeader();
        invClearing.setId(704L);
        invClearing.setDocumentNumber("AR-CLEARING");
        invClearing.setArDocType(1);
        invClearing.setIsClearing(true);
        invClearing.setTransStage(3);
        invClearing.setCancelStatus(0);
        invClearing.setDebitAmount(BigDecimal.valueOf(4000));
        invClearing.setDueDate(now);

        // 5. All details cleared (clearingStatus = 0)
        ArTransHeader invDetailsCleared = new ArTransHeader();
        invDetailsCleared.setId(705L);
        invDetailsCleared.setDocumentNumber("AR-DETAILS-CLEARED");
        invDetailsCleared.setArDocType(1);
        invDetailsCleared.setTransStage(3);
        invDetailsCleared.setCancelStatus(0);
        invDetailsCleared.setDebitAmount(BigDecimal.valueOf(5000));
        invDetailsCleared.setDueDate(now);

        // 6. Valid approved invoice with real-time linked receipt
        ArTransHeader validInv = new ArTransHeader();
        validInv.setId(706L);
        validInv.setDocumentNumber("AR-VALID-INVOICE");
        validInv.setArDocType(1); // customerInvoice
        validInv.setTransStage(3);
        validInv.setCancelStatus(0);
        validInv.setDebitAmount(BigDecimal.valueOf(20000));
        validInv.setPaymentAmount(BigDecimal.valueOf(3000)); // Header paid: 3000
        validInv.setDueDate(now);
        validInv.setFromCurrencyId(2L);
        validInv.setExchangeRate(BigDecimal.valueOf(25000));

        when(arTransHeaderRepo.findApprovedInvoicesForForecast(eq(companyId), any(), eq(toDate)))
                .thenReturn(List.of(invDocType2, invDocType3, invDocType4, invClearing, invDetailsCleared, validInv));

        // Details for 705 (all cleared)
        ArTransDetails d705 = new ArTransDetails();
        d705.setId(805L);
        d705.setArTransHeaderId(705L);
        d705.setClearingStatus(0); // Fully cleared

        // Details for 706 (valid, detail ID 806)
        ArTransDetails d706 = new ArTransDetails();
        d706.setId(806L);
        d706.setArTransHeaderId(706L);
        d706.setClearingStatus(1);
        d706.setLocalAmount(BigDecimal.valueOf(20000));

        when(arTransDetailsRepo.findAllByCompanyIdAndArTransHeaderIdInAndStatus(eq(companyId), anyList(), eq(1)))
                .thenReturn(List.of(d705, d706));

        // Real-time receipt vouchers linking to detail 806: 8000 (greater than header paid 3000)
        when(arTransDetailsRepo.sumPaidAmountByReferenceItemIds(eq(companyId), anyCollection()))
                .thenReturn(Collections.singletonList(new Object[]{806L, BigDecimal.valueOf(8000)}));

        DocumentSearchCriteria criteria = DocumentSearchCriteria.builder()
                .companyId(companyId)
                .fromDate(fromDate)
                .toDate(toDate)
                .build();

        List<AvailableForecastDocumentDTO> docs = arProvider.fetchDocuments(criteria);
        assertEquals(1, docs.size(), "Only the valid, un-cleared invoice with arDocType=1 should be returned");
        AvailableForecastDocumentDTO doc = docs.get(0);
        assertEquals("AR-VALID-INVOICE", doc.getDocumentNo());
        // Remaining amount = 20000 - max(3000, 8000) = 12000
        assertEquals(new BigDecimal("12000"), doc.getAmount());
        assertEquals(new BigDecimal("20000"), doc.getOriginalAmount());
        assertEquals(2L, doc.getCurrencyId());
        assertEquals(BigDecimal.valueOf(25000), doc.getExchangeRate());
    }

    @Test
    @DisplayName("AP Provider: includePaidInPeriod = true captures cleared invoices in the period with 0 amount")
    void testApProvider_IncludePaidInPeriod_InPeriodClearedInvoice() {
        Long companyId = 1L;
        Instant fromDate = Instant.parse("2026-09-01T00:00:00Z");
        Instant toDate = Instant.parse("2026-09-30T23:59:59Z");
        Instant postingDate = Instant.parse("2026-09-23T12:00:00Z");

        ApTransHeader clearedInv = new ApTransHeader();
        clearedInv.setId(686745985516800L);
        clearedInv.setDocumentNumber("PKT-202609-000029");
        clearedInv.setApDocType(1);
        clearedInv.setTransStage(3);
        clearedInv.setCancelStatus(0);
        clearedInv.setIsPaymentBlock(false);
        clearedInv.setIsClearing(true);
        clearedInv.setCashflowTypeId(686690993303808L);
        clearedInv.setCreditAmount(new BigDecimal("37800000.00"));
        clearedInv.setPaymentAmount(new BigDecimal("37800000.00"));
        clearedInv.setPostingDate(postingDate);

        when(apTransHeaderRepo.findApprovedInvoicesForForecast(eq(companyId), any(), eq(toDate)))
                .thenReturn(List.of(clearedInv));

        // When includePaidInPeriod = false (e.g. available-documents modal) -> strictly excluded
        DocumentSearchCriteria criteriaDefault = DocumentSearchCriteria.builder()
                .companyId(companyId)
                .fromDate(fromDate)
                .toDate(toDate)
                .cashflowTypeId(686690993303808L)
                .includePaidInPeriod(false)
                .build();

        List<AvailableForecastDocumentDTO> defaultDocs = apProvider.fetchDocuments(criteriaDefault);
        assertTrue(defaultDocs.isEmpty(), "Cleared invoice should be excluded when includePaidInPeriod is false");

        // When includePaidInPeriod = true (e.g. generateForecast) -> included with amount = 37,800,000 and originalAmount = 37,800,000
        DocumentSearchCriteria criteriaWithPaid = DocumentSearchCriteria.builder()
                .companyId(companyId)
                .fromDate(fromDate)
                .toDate(toDate)
                .cashflowTypeId(686690993303808L)
                .includePaidInPeriod(true)
                .build();

        List<AvailableForecastDocumentDTO> paidDocs = apProvider.fetchDocuments(criteriaWithPaid);
        assertEquals(1, paidDocs.size(), "Cleared invoice in period should be included when includePaidInPeriod is true");
        AvailableForecastDocumentDTO doc = paidDocs.get(0);
        assertEquals("PKT-202609-000029", doc.getDocumentNo());
        assertEquals(new BigDecimal("37800000.00"), doc.getAmount(), "In-period paid document retains full amount in forecast");
        assertEquals(new BigDecimal("37800000.00"), doc.getOriginalAmount(), "Original amount must be 37,800,000");
    }

    @Test
    @DisplayName("AP Provider: includePaidInPeriod = true does NOT roll forward past period cleared invoices")
    void testApProvider_IncludePaidInPeriod_PriorPeriodClearedInvoice_Excluded() {
        Long companyId = 1L;
        Instant fromDate = Instant.parse("2026-09-01T00:00:00Z");
        Instant toDate = Instant.parse("2026-09-30T23:59:59Z");
        Instant pastDate = Instant.parse("2026-08-15T12:00:00Z");

        ApTransHeader pastClearedInv = new ApTransHeader();
        pastClearedInv.setId(686745985516801L);
        pastClearedInv.setDocumentNumber("PKT-202608-000001");
        pastClearedInv.setApDocType(1);
        pastClearedInv.setTransStage(3);
        pastClearedInv.setCancelStatus(0);
        pastClearedInv.setIsClearing(true);
        pastClearedInv.setCashflowTypeId(686690993303808L);
        pastClearedInv.setCreditAmount(new BigDecimal("20000000.00"));
        pastClearedInv.setPaymentAmount(new BigDecimal("20000000.00"));
        pastClearedInv.setPostingDate(pastDate);

        when(apTransHeaderRepo.findApprovedInvoicesForForecast(eq(companyId), any(), eq(toDate)))
                .thenReturn(List.of(pastClearedInv));

        DocumentSearchCriteria criteriaWithPaidAndOverdue = DocumentSearchCriteria.builder()
                .companyId(companyId)
                .fromDate(fromDate)
                .toDate(toDate)
                .cashflowTypeId(686690993303808L)
                .includeOverdue(true)
                .includePaidInPeriod(true)
                .build();

        List<AvailableForecastDocumentDTO> docs = apProvider.fetchDocuments(criteriaWithPaidAndOverdue);
        assertTrue(docs.isEmpty(), "Past period cleared invoice should be excluded even with includeOverdue and includePaidInPeriod");
    }

    @Test
    @DisplayName("PO Provider: Unassigned PO should only be included in purchase types (e.g. CHI_TU_HDMH) and excluded from unrelated types (e.g. CHI_TIEN_DIEN)")
    void testPoProvider_CashflowTypeFiltering_PreventsUnassignedPoFromSpreadingToAllTypes() {
        when(apTransHeaderRepo.findApprovedInvoicesForForecast(eq(companyId), any(), eq(toDate)))
                .thenReturn(Collections.emptyList());

        ExternalOrderForecastDto poUnassigned = ExternalOrderForecastDto.builder()
                .orderId("PO-501")
                .orderCode("ERP-PO_20260930_00001")
                .amount(new BigDecimal("10000000.00"))
                .forecastDate(now)
                .description("Đơn mua hàng nguyên vật liệu")
                .cashflowTypeId(null) // Chưa được gán loại dòng tiền
                .cashflowTypeCode(null)
                .build();

        when(scmPoShareService.fetchApprovedPurchaseOrders(eq(companyId), any(), any(), eq(toDate), anySet()))
                .thenReturn(List.of(poUnassigned));

        // 1. Khi quét cho loại dòng tiền Chi tiền điện (CHI_TIEN_DIEN): Phải loại trừ PO
        DocumentSearchCriteria criteriaTienDien = DocumentSearchCriteria.builder()
                .companyId(companyId)
                .fromDate(fromDate)
                .toDate(toDate)
                .cashflowTypeId(688430592086272L)
                .cashflowTypeCode("CHI_TIEN_DIEN")
                .build();
        List<AvailableForecastDocumentDTO> docsTienDien = poProvider.fetchDocuments(criteriaTienDien);
        assertTrue(docsTienDien.isEmpty(), "PO chưa gán loại dòng tiền KHÔNG được phép hiển thị trên chỉ tiêu CHI_TIEN_DIEN");

        // 2. Khi quét cho loại dòng tiền Chi tiền gửi (CHI_TIEN_GUI): Phải loại trừ PO
        DocumentSearchCriteria criteriaTienGui = DocumentSearchCriteria.builder()
                .companyId(companyId)
                .fromDate(fromDate)
                .toDate(toDate)
                .cashflowTypeId(681309829987840L)
                .cashflowTypeCode("CHI_TIEN_GUI")
                .build();
        List<AvailableForecastDocumentDTO> docsTienGui = poProvider.fetchDocuments(criteriaTienGui);
        assertTrue(docsTienGui.isEmpty(), "PO chưa gán loại dòng tiền KHÔNG được phép hiển thị trên chỉ tiêu CHI_TIEN_GUI");

        // 3. Khi quét cho loại dòng tiền Chi từ HĐ mua hàng (CHI_TU_HDMH): Phải nhận PO
        DocumentSearchCriteria criteriaMuaHang = DocumentSearchCriteria.builder()
                .companyId(companyId)
                .fromDate(fromDate)
                .toDate(toDate)
                .cashflowTypeId(688430729416960L)
                .cashflowTypeCode("CHI_TU_HDMH")
                .build();
        List<AvailableForecastDocumentDTO> docsMuaHang = poProvider.fetchDocuments(criteriaMuaHang);
        assertEquals(1, docsMuaHang.size(), "PO phải hiển thị trên chỉ tiêu CHI_TU_HDMH");
        assertEquals("ERP-PO_20260930_00001", docsMuaHang.get(0).getDocumentNo());
    }

    @Test
    @DisplayName("SO Provider: Unassigned SO should only be included in sales types (e.g. THU_TU_HDKD) and excluded from unrelated types (e.g. THU_TIEN_GUI)")
    void testSoProvider_CashflowTypeFiltering_PreventsUnassignedSoFromSpreadingToAllTypes() {
        when(arTransHeaderRepo.findApprovedInvoicesForForecast(eq(companyId), any(), eq(toDate)))
                .thenReturn(Collections.emptyList());

        ExternalOrderForecastDto soUnassigned = ExternalOrderForecastDto.builder()
                .orderId("SO-601")
                .orderCode("ERP-SO_20260930_00001")
                .amount(new BigDecimal("20000000.00"))
                .forecastDate(now)
                .description("Đơn bán hàng thành phẩm")
                .cashflowTypeId(null)
                .cashflowTypeCode(null)
                .build();

        when(scmSoShareService.fetchApprovedSalesOrders(eq(companyId), any(), any(), eq(toDate), anySet()))
                .thenReturn(List.of(soUnassigned));

        // 1. Khi quét cho loại dòng tiền Thu tiền gửi (THU_TIEN_GUI): Phải loại trừ SO
        DocumentSearchCriteria criteriaThuTienGui = DocumentSearchCriteria.builder()
                .companyId(companyId)
                .fromDate(fromDate)
                .toDate(toDate)
                .cashflowTypeId(681309983084032L)
                .cashflowTypeCode("THU_TIEN_GUI")
                .build();
        List<AvailableForecastDocumentDTO> docsTienGui = soProvider.fetchDocuments(criteriaThuTienGui);
        assertTrue(docsTienGui.isEmpty(), "SO chưa gán loại dòng tiền KHÔNG được phép hiển thị trên chỉ tiêu THU_TIEN_GUI");

        // 2. Khi quét cho loại dòng tiền Thu từ HĐKD (THU_TU_HDKD): Phải nhận SO
        DocumentSearchCriteria criteriaThuHdkd = DocumentSearchCriteria.builder()
                .companyId(companyId)
                .fromDate(fromDate)
                .toDate(toDate)
                .cashflowTypeId(688430890012928L)
                .cashflowTypeCode("THU_TU_HDKD")
                .build();
        List<AvailableForecastDocumentDTO> docsHdkd = soProvider.fetchDocuments(criteriaThuHdkd);
        assertEquals(1, docsHdkd.size(), "SO phải hiển thị trên chỉ tiêu THU_TU_HDKD");
        assertEquals("ERP-SO_20260930_00001", docsHdkd.get(0).getDocumentNo());
    }
}

