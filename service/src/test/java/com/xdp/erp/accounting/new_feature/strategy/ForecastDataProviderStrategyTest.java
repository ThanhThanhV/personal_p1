package com.xdp.erp.accounting.new_feature.strategy;

import com.xdp.erp.accounting.model.ApTransHeader;
import com.xdp.erp.accounting.model.ArTransHeader;
import com.xdp.erp.accounting.new_feature.client.ScmPoShareService;
import com.xdp.erp.accounting.new_feature.client.ScmSoShareService;
import com.xdp.erp.accounting.new_feature.dto.CashflowForecastItemDTO;
import com.xdp.erp.accounting.new_feature.dto.ExternalOrderForecastDto;
import com.xdp.md.sdk.dto.erp.CashflowTypeDTO;
import com.xdp.md.sdk.dto.erp.TransactionTypeDTO;
import com.xdp.md.sdk.enums.ForecastingMethod;
import com.xdp.erp.accounting.repo.ApTransDetailsRepo;
import com.xdp.erp.accounting.repo.ArTransDetailsRepo;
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

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Unit Tests for Forecast Data Provider Strategies")
class ForecastDataProviderStrategyTest {

    @Mock
    private ScmPoShareService scmPoShareService;

    @Mock
    private ScmSoShareService scmSoShareService;

    @Mock
    private ApTransDetailsRepo apTransDetailsRepo;

    @Mock
    private ArTransDetailsRepo arTransDetailsRepo;

    private ApDirectDueDateForecastProvider apProvider;
    private ArDirectDueDateForecastProvider arProvider;

    private Long companyId;
    private String userId;
    private Instant now;
    private Instant startDate;
    private Instant endDate;

    @BeforeEach
    void setUp() {
        companyId = 137L;
        userId = "system";
        now = Instant.now();
        startDate = now.minus(15, ChronoUnit.DAYS);
        endDate = now.plus(15, ChronoUnit.DAYS);

        apProvider = new ApDirectDueDateForecastProvider(scmPoShareService, apTransDetailsRepo);
        arProvider = new ArDirectDueDateForecastProvider(scmSoShareService, arTransDetailsRepo);

        org.mockito.Mockito.lenient().when(scmPoShareService.fetchApprovedPurchaseOrders(any(), any(), any(), any(), anySet()))
                .thenReturn(Collections.emptyList());
        org.mockito.Mockito.lenient().when(scmSoShareService.fetchApprovedSalesOrders(any(), any(), any(), any(), anySet()))
                .thenReturn(Collections.emptyList());
    }

    @Test
    @DisplayName("ApDirectDueDateForecastProvider - Should support AP_DIRECT_DUE_DATE")
    void testApProvider_Supports() {
        assertTrue(apProvider.supports(ForecastingMethod.AP_DIRECT_DUE_DATE));
        assertFalse(apProvider.supports(ForecastingMethod.AR_DIRECT_DUE_DATE));
    }

    @Test
    @DisplayName("ArDirectDueDateForecastProvider - Should support AR_DIRECT_DUE_DATE")
    void testArProvider_Supports() {
        assertTrue(arProvider.supports(ForecastingMethod.AR_DIRECT_DUE_DATE));
        assertFalse(arProvider.supports(ForecastingMethod.AP_DIRECT_DUE_DATE));
    }

    @Test
    @DisplayName("ApDirectDueDateForecastProvider - Should collect AP invoices and external PO orders")
    void testApProvider_CollectForecastItems() {
        CashflowTypeDTO cfType = CashflowTypeDTO.builder()
                .id(10L)
                .cashflowTypeCode("CHI_HDMH")
                .cashflowTypeName("Chi mua hàng")
                .build();

        TransactionTypeDTO transType = TransactionTypeDTO.builder()
                .id(101L)
                .transactionTypeCode("AP_PO")
                .transactionTypeName("Hóa đơn mua hàng PO")
                .build();

        // Mock AP Invoice
        ApTransHeader apInvoice = new ApTransHeader();
        apInvoice.setId(1001L);
        apInvoice.setDocumentNumber("HD-MUA-001");
        apInvoice.setTransactionTypeId(101L);
        apInvoice.setDueDate(now.plus(5, ChronoUnit.DAYS));
        apInvoice.setCreditAmount(BigDecimal.valueOf(50000000.0));
        apInvoice.setPaymentAmount(BigDecimal.valueOf(10000000.0));
        apInvoice.setReferenceDocument("PO-2026-001");
        apInvoice.setDescription("Hóa đơn mua hàng từ Vinasteel");

        // Mock External PO from SCM
        ExternalOrderForecastDto poOrder = ExternalOrderForecastDto.builder()
                .orderId("9001")
                .orderCode("PO-2026-002")
                .transCode("AP_PO")
                .amount(BigDecimal.valueOf(80000000.0))
                .forecastDate(now.plus(10, ChronoUnit.DAYS))
                .description("Đơn mua hàng chưa xuất hóa đơn")
                .status("APPROVED")
                .build();

        when(scmPoShareService.fetchApprovedPurchaseOrders(eq(companyId), eq(userId), eq(startDate), eq(endDate), anySet()))
                .thenReturn(List.of(poOrder));

        List<CashflowForecastItemDTO> items = apProvider.collectForecastItems(
                companyId, userId, startDate, endDate, cfType, List.of(transType), List.of(apInvoice), Collections.emptyList()
        );

        assertNotNull(items);
        assertEquals(2, items.size());

        // 1. Check item from AP Invoice (Remaining: 50,000,000 - 10,000,000 = 40,000,000)
        CashflowForecastItemDTO itemInv = items.get(0);
        assertEquals("AP", itemInv.getSource());
        assertEquals("HD-MUA-001", itemInv.getDocumentNo());
        assertEquals("PO-2026-001", itemInv.getRefDocumentId());
        assertEquals(0, BigDecimal.valueOf(40000000.0).compareTo(itemInv.getAmount()));
        assertEquals("Hóa đơn mua hàng từ Vinasteel", itemInv.getDescription());

        // 2. Check item from SCM PO
        CashflowForecastItemDTO itemPo = items.get(1);
        assertEquals("PO", itemPo.getSource());
        assertEquals("PO-2026-002", itemPo.getDocumentNo());
        assertEquals(0, BigDecimal.valueOf(80000000.0).compareTo(itemPo.getAmount()));
    }

    @Test
    @DisplayName("ArDirectDueDateForecastProvider - Should collect AR invoices and external SO orders")
    void testArProvider_CollectForecastItems() {
        CashflowTypeDTO cfType = CashflowTypeDTO.builder()
                .id(20L)
                .cashflowTypeCode("THU_BAN_HANG")
                .cashflowTypeName("Thu tiền bán hàng")
                .build();

        TransactionTypeDTO transType = TransactionTypeDTO.builder()
                .id(201L)
                .transactionTypeCode("AR_SO")
                .transactionTypeName("Hóa đơn bán hàng SO")
                .build();

        // Mock AR Invoice
        ArTransHeader arInvoice = new ArTransHeader();
        arInvoice.setId(2001L);
        arInvoice.setDocumentNumber("HD-BAN-001");
        arInvoice.setTransactionTypeId(201L);
        arInvoice.setDueDate(now.plus(3, ChronoUnit.DAYS));
        arInvoice.setDebitAmount(BigDecimal.valueOf(120000000.0));
        arInvoice.setPaymentAmount(BigDecimal.valueOf(20000000.0));
        arInvoice.setReferenceDocument("SO-2026-001");
        arInvoice.setDescription("Hóa đơn bán hàng cho Hòa Phát");

        // Mock External SO from SCM
        ExternalOrderForecastDto soOrder = ExternalOrderForecastDto.builder()
                .orderId("8001")
                .orderCode("SO-2026-002")
                .transCode("AR_SO")
                .amount(BigDecimal.valueOf(250000000.0))
                .forecastDate(now.plus(7, ChronoUnit.DAYS))
                .description("Đơn bán hàng chưa lập hóa đơn")
                .status("APPROVED")
                .build();

        when(scmSoShareService.fetchApprovedSalesOrders(eq(companyId), eq(userId), eq(startDate), eq(endDate), anySet()))
                .thenReturn(List.of(soOrder));

        List<CashflowForecastItemDTO> items = arProvider.collectForecastItems(
                companyId, userId, startDate, endDate, cfType, List.of(transType), Collections.emptyList(), List.of(arInvoice)
        );

        assertNotNull(items);
        assertEquals(2, items.size());

        // 1. Check item from AR Invoice (Remaining: 120,000,000 - 20,000,000 = 100,000,000)
        CashflowForecastItemDTO itemInv = items.get(0);
        assertEquals("AR", itemInv.getSource());
        assertEquals("HD-BAN-001", itemInv.getDocumentNo());
        assertEquals("SO-2026-001", itemInv.getRefDocumentId());
        assertEquals(0, BigDecimal.valueOf(100000000.0).compareTo(itemInv.getAmount()));
        assertEquals("Hóa đơn bán hàng cho Hòa Phát", itemInv.getDescription());

        // 2. Check item from SCM SO
        CashflowForecastItemDTO itemSo = items.get(1);
        assertEquals("SO", itemSo.getSource());
        assertEquals("SO-2026-002", itemSo.getDocumentNo());
        assertEquals(0, BigDecimal.valueOf(250000000.0).compareTo(itemSo.getAmount()));
    }

    @Test
    @DisplayName("ApDirectDueDateForecastProvider - Should only collect AP invoices matching mapped TransactionTypes and ignore unmapped ones")
    void testApProvider_MultipleTransactionTypes_OnlyMatchesSpecificTransType() {
        CashflowTypeDTO cfType = CashflowTypeDTO.builder()
                .id(10L).cashflowTypeCode("CHI_HDMH").cashflowTypeName("Chi mua hàng").build();

        TransactionTypeDTO targetTransType = TransactionTypeDTO.builder()
                .id(101L).transactionTypeCode("AP_MUA_HANG").build();

        // Invoice 1: Matches mapped TransactionType (id=101) -> SHOULD BE COLLECTED
        ApTransHeader matchedInv = new ApTransHeader();
        matchedInv.setId(1001L);
        matchedInv.setDocumentNumber("HD-MUA-MATCHED");
        matchedInv.setTransactionTypeId(101L);
        matchedInv.setDueDate(now.plus(5, ChronoUnit.DAYS));
        matchedInv.setCreditAmount(BigDecimal.valueOf(45000000.0));
        matchedInv.setPaymentAmount(BigDecimal.ZERO);

        // Invoice 2: Belongs to different TransactionType (id=999) -> SHOULD BE IGNORED
        ApTransHeader unmappedInv = new ApTransHeader();
        unmappedInv.setId(1002L);
        unmappedInv.setDocumentNumber("HD-DIEN-OTHER");
        unmappedInv.setTransactionTypeId(999L);
        unmappedInv.setDueDate(now.plus(5, ChronoUnit.DAYS));
        unmappedInv.setCreditAmount(BigDecimal.valueOf(15000000.0));
        unmappedInv.setPaymentAmount(BigDecimal.ZERO);

        List<CashflowForecastItemDTO> items = apProvider.collectForecastItems(
                companyId, userId, startDate, endDate, cfType, List.of(targetTransType), List.of(matchedInv, unmappedInv), Collections.emptyList()
        );

        assertNotNull(items);
        assertEquals(1, items.size());
        assertEquals("HD-MUA-MATCHED", items.get(0).getDocumentNo());
        assertEquals(0, BigDecimal.valueOf(45000000.0).compareTo(items.get(0).getAmount()));
    }

    @Test
    @DisplayName("ApDirectDueDateForecastProvider - Should ignore fully paid invoices where remaining <= 0")
    void testApProvider_FullyPaidInvoice_IsIgnored() {
        CashflowTypeDTO cfType = CashflowTypeDTO.builder().id(10L).build();
        TransactionTypeDTO transType = TransactionTypeDTO.builder().id(101L).build();

        ApTransHeader fullyPaidInv = new ApTransHeader();
        fullyPaidInv.setId(1001L);
        fullyPaidInv.setTransactionTypeId(101L);
        fullyPaidInv.setDueDate(now.plus(2, ChronoUnit.DAYS));
        fullyPaidInv.setCreditAmount(BigDecimal.valueOf(50000000.0));
        fullyPaidInv.setPaymentAmount(BigDecimal.valueOf(50000000.0)); // Remaining = 0

        List<CashflowForecastItemDTO> items = apProvider.collectForecastItems(
                companyId, userId, startDate, endDate, cfType, List.of(transType), List.of(fullyPaidInv), Collections.emptyList()
        );

        assertNotNull(items);
        assertTrue(items.isEmpty(), "Fully paid invoice must be ignored");
    }

    @Test
    @DisplayName("ApDirectDueDateForecastProvider - Should correctly fallback dueDate to postingDate when dueDate is null")
    void testApProvider_FallbackDatePrioritization() {
        CashflowTypeDTO cfType = CashflowTypeDTO.builder().id(10L).build();
        TransactionTypeDTO transType = TransactionTypeDTO.builder().id(101L).build();

        Instant expectedPostingDate = now.plus(4, ChronoUnit.DAYS);

        ApTransHeader invNoDueDate = new ApTransHeader();
        invNoDueDate.setId(1001L);
        invNoDueDate.setTransactionTypeId(101L);
        invNoDueDate.setDueDate(null); // Null dueDate
        invNoDueDate.setPostingDate(expectedPostingDate);
        invNoDueDate.setCreditAmount(BigDecimal.valueOf(20000000.0));
        invNoDueDate.setPaymentAmount(BigDecimal.ZERO);

        List<CashflowForecastItemDTO> items = apProvider.collectForecastItems(
                companyId, userId, startDate, endDate, cfType, List.of(transType), List.of(invNoDueDate), Collections.emptyList()
        );

        assertNotNull(items);
        assertEquals(1, items.size());
        assertEquals(expectedPostingDate, items.get(0).getForecastDate());
    }

    @Test
    @DisplayName("ApDirectDueDateForecastProvider - Should return empty if mappedTransactionTypes is empty")
    void testApProvider_UnmappedCashflowType_ShouldReturnEmpty() {
        CashflowTypeDTO cfType = CashflowTypeDTO.builder().id(10L).build();
        ApTransHeader inv = new ApTransHeader();
        inv.setId(1001L);
        inv.setTransactionTypeId(101L);
        inv.setDueDate(now);
        inv.setCreditAmount(BigDecimal.valueOf(10000000.0));

        List<CashflowForecastItemDTO> items = apProvider.collectForecastItems(
                companyId, userId, startDate, endDate, cfType, Collections.emptyList(), List.of(inv), Collections.emptyList()
        );

        assertNotNull(items);
        assertTrue(items.isEmpty(), "When no transaction types are mapped, provider must return empty");
    }

    @Test
    @DisplayName("ArDirectDueDateForecastProvider - Should return empty if mappedTransactionTypes is empty")
    void testArProvider_UnmappedCashflowType_ShouldReturnEmpty() {
        CashflowTypeDTO cfType = CashflowTypeDTO.builder().id(20L).build();
        ArTransHeader inv = new ArTransHeader();
        inv.setId(2001L);
        inv.setTransactionTypeId(201L);
        inv.setDueDate(now);
        inv.setDebitAmount(BigDecimal.valueOf(10000000.0));

        List<CashflowForecastItemDTO> items = arProvider.collectForecastItems(
                companyId, userId, startDate, endDate, cfType, Collections.emptyList(), Collections.emptyList(), List.of(inv)
        );

        assertNotNull(items);
        assertTrue(items.isEmpty(), "When no transaction types are mapped, provider must return empty");
    }

    @Test
    @DisplayName("ApDirectDueDateForecastProvider - Should filter out invoices and POs outside [startDate, endDate]")
    void testApProvider_OutOfPeriodInvoicesAndPOs_ShouldBeFilteredOut() {
        CashflowTypeDTO cfType = CashflowTypeDTO.builder()
                .id(10L)
                .cashflowTypeCode("CHI_TU_HDMH")
                .cashflowTypeName("Chi từ mua hàng")
                .build();

        TransactionTypeDTO transType = TransactionTypeDTO.builder()
                .id(101L)
                .transactionTypeCode("AP01_PO")
                .transactionTypeName("Hóa đơn mua hàng")
                .build();

        // 1. In-period invoice (dueDate in range)
        ApTransHeader validInvoice = new ApTransHeader();
        validInvoice.setId(1001L);
        validInvoice.setDocumentNumber("HD-IN-PERIOD");
        validInvoice.setTransactionTypeId(101L);
        validInvoice.setDueDate(startDate.plus(5, ChronoUnit.DAYS));
        validInvoice.setCreditAmount(BigDecimal.valueOf(10000000.0));

        // 2. Out-of-period invoice (dueDate in future, e.g. July 2026)
        ApTransHeader futureInvoice = new ApTransHeader();
        futureInvoice.setId(1002L);
        futureInvoice.setDocumentNumber("HD-FUTURE-2026");
        futureInvoice.setTransactionTypeId(101L);
        futureInvoice.setDueDate(endDate.plus(800, ChronoUnit.DAYS));
        futureInvoice.setCreditAmount(BigDecimal.valueOf(20000000.0));

        // 3. Out-of-period PO from SCM
        ExternalOrderForecastDto futurePo = ExternalOrderForecastDto.builder()
                .orderId("PO-FUT-01")
                .orderCode("PO-FUTURE-2026")
                .transCode("AP01_PO")
                .amount(BigDecimal.valueOf(50000000.0))
                .forecastDate(endDate.plus(800, ChronoUnit.DAYS))
                .status("APPROVED")
                .build();

        when(scmPoShareService.fetchApprovedPurchaseOrders(eq(companyId), eq(userId), eq(startDate), eq(endDate), anySet()))
                .thenReturn(List.of(futurePo));

        List<CashflowForecastItemDTO> items = apProvider.collectForecastItems(
                companyId, userId, startDate, endDate, cfType, List.of(transType),
                List.of(validInvoice, futureInvoice), Collections.emptyList()
        );

        assertNotNull(items);
        assertEquals(1, items.size(), "Only in-period items must be returned");
        assertEquals("HD-IN-PERIOD", items.get(0).getDocumentNo());
    }

    @Test
    @DisplayName("ArDirectDueDateForecastProvider - Should filter out invoices and SOs outside [startDate, endDate]")
    void testArProvider_OutOfPeriodInvoicesAndSOs_ShouldBeFilteredOut() {
        CashflowTypeDTO cfType = CashflowTypeDTO.builder()
                .id(20L)
                .cashflowTypeCode("THU_TU_HDKD")
                .cashflowTypeName("Thu từ hoạt động KD")
                .build();

        TransactionTypeDTO transType = TransactionTypeDTO.builder()
                .id(201L)
                .transactionTypeCode("AR01_SO")
                .transactionTypeName("Bán hàng thương mại")
                .build();

        // 1. In-period invoice
        ArTransHeader validInvoice = new ArTransHeader();
        validInvoice.setId(2001L);
        validInvoice.setDocumentNumber("AR-IN-PERIOD");
        validInvoice.setTransactionTypeId(201L);
        validInvoice.setDueDate(startDate.plus(3, ChronoUnit.DAYS));
        validInvoice.setDebitAmount(BigDecimal.valueOf(15000000.0));

        // 2. Out-of-period invoice (e.g. past or future)
        ArTransHeader futureInvoice = new ArTransHeader();
        futureInvoice.setId(2002L);
        futureInvoice.setDocumentNumber("AR-FUTURE-2026");
        futureInvoice.setTransactionTypeId(201L);
        futureInvoice.setDueDate(endDate.plus(800, ChronoUnit.DAYS));
        futureInvoice.setDebitAmount(BigDecimal.valueOf(35000000.0));

        // 3. Out-of-period SO from SCM
        ExternalOrderForecastDto futureSo = ExternalOrderForecastDto.builder()
                .orderId("SO-FUT-01")
                .orderCode("SO-FUTURE-2026")
                .transCode("AR01_SO")
                .amount(BigDecimal.valueOf(60000000.0))
                .forecastDate(endDate.plus(800, ChronoUnit.DAYS))
                .status("APPROVED")
                .build();

        when(scmSoShareService.fetchApprovedSalesOrders(eq(companyId), eq(userId), eq(startDate), eq(endDate), anySet()))
                .thenReturn(List.of(futureSo));

        List<CashflowForecastItemDTO> items = arProvider.collectForecastItems(
                companyId, userId, startDate, endDate, cfType, List.of(transType),
                Collections.emptyList(), List.of(validInvoice, futureInvoice)
        );

        assertNotNull(items);
        assertEquals(1, items.size(), "Only in-period AR items must be returned");
        assertEquals("AR-IN-PERIOD", items.get(0).getDocumentNo());
    }

    @Test
    @DisplayName("ApDirectDueDateForecastProvider - Should use baseLineDate when dueDate is null")
    void testApProvider_NullDueDate_UsesBaseLineDate() {
        CashflowTypeDTO cfType = CashflowTypeDTO.builder()
                .id(10L)
                .cashflowTypeCode("CHI_TU_HDMH")
                .cashflowTypeName("Chi từ mua hàng")
                .build();

        TransactionTypeDTO transType = TransactionTypeDTO.builder()
                .id(101L)
                .transactionTypeCode("AP01_PO")
                .transactionTypeName("Hóa đơn mua hàng")
                .build();

        // Invoice with dueDate = null, but valid in-period baseLineDate
        ApTransHeader invoiceWithBaseLine = new ApTransHeader();
        invoiceWithBaseLine.setId(1005L);
        invoiceWithBaseLine.setDocumentNumber("HD-BASELINE-DATE");
        invoiceWithBaseLine.setTransactionTypeId(101L);
        invoiceWithBaseLine.setDueDate(null);
        invoiceWithBaseLine.setBaseLineDate(startDate.plus(2, ChronoUnit.DAYS));
        invoiceWithBaseLine.setCreditAmount(BigDecimal.valueOf(8000000.0));

        // Invoice with dueDate = null, and out-of-period baseLineDate
        ApTransHeader invoiceWithOutBaseLine = new ApTransHeader();
        invoiceWithOutBaseLine.setId(1006L);
        invoiceWithOutBaseLine.setDocumentNumber("HD-OUT-BASELINE-DATE");
        invoiceWithOutBaseLine.setTransactionTypeId(101L);
        invoiceWithOutBaseLine.setDueDate(null);
        invoiceWithOutBaseLine.setBaseLineDate(endDate.plus(10, ChronoUnit.DAYS));
        invoiceWithOutBaseLine.setCreditAmount(BigDecimal.valueOf(12000000.0));

        List<CashflowForecastItemDTO> items = apProvider.collectForecastItems(
                companyId, userId, startDate, endDate, cfType, List.of(transType),
                List.of(invoiceWithBaseLine, invoiceWithOutBaseLine), Collections.emptyList()
        );

        assertNotNull(items);
        assertEquals(1, items.size(), "Only the invoice with in-period baseLineDate should be included");
        assertEquals("HD-BASELINE-DATE", items.get(0).getDocumentNo());
        assertEquals(invoiceWithBaseLine.getBaseLineDate(), items.get(0).getForecastDate());
    }

    @Test
    @DisplayName("ArDirectDueDateForecastProvider - Should use baseLineDate when dueDate is null")
    void testArProvider_NullDueDate_UsesBaseLineDate() {
        CashflowTypeDTO cfType = CashflowTypeDTO.builder()
                .id(20L)
                .cashflowTypeCode("THU_TU_HDKD")
                .cashflowTypeName("Thu từ hoạt động KD")
                .build();

        TransactionTypeDTO transType = TransactionTypeDTO.builder()
                .id(201L)
                .transactionTypeCode("AR01_SO")
                .transactionTypeName("Bán hàng thương mại")
                .build();

        // AR invoice with dueDate = null, but valid in-period baseLineDate
        ArTransHeader arWithBaseLine = new ArTransHeader();
        arWithBaseLine.setId(2005L);
        arWithBaseLine.setDocumentNumber("AR-BASELINE-DATE");
        arWithBaseLine.setTransactionTypeId(201L);
        arWithBaseLine.setDueDate(null);
        arWithBaseLine.setBaseLineDate(startDate.plus(4, ChronoUnit.DAYS));
        arWithBaseLine.setDebitAmount(BigDecimal.valueOf(25000000.0));

        List<CashflowForecastItemDTO> items = arProvider.collectForecastItems(
                companyId, userId, startDate, endDate, cfType, List.of(transType),
                Collections.emptyList(), List.of(arWithBaseLine)
        );

        assertNotNull(items);
        assertEquals(1, items.size());
        assertEquals("AR-BASELINE-DATE", items.get(0).getDocumentNo());
        assertEquals(arWithBaseLine.getBaseLineDate(), items.get(0).getForecastDate());
    }

    @Test
    @DisplayName("ApDirectDueDateForecastProvider - PO with null forecastDate should be skipped")
    void testApProvider_NullForecastDateOnPO_ShouldBeSkipped() {
        CashflowTypeDTO cfType = CashflowTypeDTO.builder()
                .id(10L)
                .cashflowTypeCode("CHI_TU_HDMH")
                .cashflowTypeName("Chi từ mua hàng")
                .build();

        TransactionTypeDTO transType = TransactionTypeDTO.builder()
                .id(101L)
                .transactionTypeCode("AP01_PO")
                .transactionTypeName("Hóa đơn mua hàng")
                .build();

        ExternalOrderForecastDto nullDatePo = ExternalOrderForecastDto.builder()
                .orderId("PO-NODATE-01")
                .orderCode("PO-NODATE")
                .transCode("AP01_PO")
                .amount(BigDecimal.valueOf(10000000.0))
                .forecastDate(null)
                .status("APPROVED")
                .build();

        when(scmPoShareService.fetchApprovedPurchaseOrders(eq(companyId), eq(userId), eq(startDate), eq(endDate), anySet()))
                .thenReturn(List.of(nullDatePo));

        List<CashflowForecastItemDTO> items = apProvider.collectForecastItems(
                companyId, userId, startDate, endDate, cfType, List.of(transType),
                Collections.emptyList(), Collections.emptyList()
        );

        assertNotNull(items);
        assertTrue(items.isEmpty(), "PO with null forecastDate must be skipped and not defaulted to startDate");
    }

    @Test
    @DisplayName("ApDirectDueDateForecastProvider - Should dynamically match PO by transCode for different tenant configurations")
    void testApProvider_DynamicTransCodeMatching_DifferentTenantCode() {
        // Tenant with custom cashflow code CHI_NVL (not CHI_TU_HDMH)
        CashflowTypeDTO cfType = CashflowTypeDTO.builder()
                .id(99L)
                .cashflowTypeCode("CHI_NVL")
                .cashflowTypeName("Chi mua nguyên vật liệu")
                .build();

        TransactionTypeDTO transTypeMaterial = TransactionTypeDTO.builder()
                .id(888L)
                .transactionTypeCode("PO_MATERIAL")
                .transactionTypeName("Mua NVL")
                .build();

        ExternalOrderForecastDto matchedPo = ExternalOrderForecastDto.builder()
                .orderId("PO-MAT-01")
                .orderCode("PO-NVL-2026")
                .transCode("PO_MATERIAL")
                .amount(BigDecimal.valueOf(30000000.0))
                .forecastDate(startDate.plus(3, ChronoUnit.DAYS))
                .status("APPROVED")
                .build();

        ExternalOrderForecastDto unmatchedPo = ExternalOrderForecastDto.builder()
                .orderId("PO-ASSET-01")
                .orderCode("PO-TSCD-2026")
                .transCode("PO_ASSET")
                .amount(BigDecimal.valueOf(70000000.0))
                .forecastDate(startDate.plus(3, ChronoUnit.DAYS))
                .status("APPROVED")
                .build();

        when(scmPoShareService.fetchApprovedPurchaseOrders(eq(companyId), eq(userId), eq(startDate), eq(endDate), anySet()))
                .thenReturn(List.of(matchedPo, unmatchedPo));

        List<CashflowForecastItemDTO> items = apProvider.collectForecastItems(
                companyId, userId, startDate, endDate, cfType, List.of(transTypeMaterial),
                Collections.emptyList(), Collections.emptyList()
        );

        assertNotNull(items);
        assertEquals(1, items.size(), "Only PO with matching transCode should be collected");
        assertEquals("PO-NVL-2026", items.get(0).getDocumentNo());
        assertEquals(888L, items.get(0).getTransactionTypeId());
        assertEquals("PO_MATERIAL", items.get(0).getTransactionTypeCode());
        assertEquals(0, BigDecimal.valueOf(30000000.0).compareTo(items.get(0).getAmount()));
    }

    @Test
    @DisplayName("ArDirectDueDateForecastProvider - Should dynamically match SO by transCode for different tenant configurations")
    void testArProvider_DynamicTransCodeMatching_DifferentTenantCode() {
        // Tenant with custom cashflow code THU_XK (not THU_TU_HDKD)
        CashflowTypeDTO cfType = CashflowTypeDTO.builder()
                .id(77L)
                .cashflowTypeCode("THU_XK")
                .cashflowTypeName("Thu tiền xuất khẩu")
                .build();

        TransactionTypeDTO transTypeExport = TransactionTypeDTO.builder()
                .id(777L)
                .transactionTypeCode("SO_EXPORT")
                .transactionTypeName("Xuất khẩu")
                .build();

        ExternalOrderForecastDto matchedSo = ExternalOrderForecastDto.builder()
                .orderId("SO-EXP-01")
                .orderCode("SO-XK-2026")
                .transCode("SO_EXPORT")
                .amount(BigDecimal.valueOf(80000000.0))
                .forecastDate(startDate.plus(4, ChronoUnit.DAYS))
                .status("APPROVED")
                .build();

        ExternalOrderForecastDto unmatchedSo = ExternalOrderForecastDto.builder()
                .orderId("SO-DOM-01")
                .orderCode("SO-ND-2026")
                .transCode("SO_DOMESTIC")
                .amount(BigDecimal.valueOf(50000000.0))
                .forecastDate(startDate.plus(4, ChronoUnit.DAYS))
                .status("APPROVED")
                .build();

        when(scmSoShareService.fetchApprovedSalesOrders(eq(companyId), eq(userId), eq(startDate), eq(endDate), anySet()))
                .thenReturn(List.of(matchedSo, unmatchedSo));

        List<CashflowForecastItemDTO> items = arProvider.collectForecastItems(
                companyId, userId, startDate, endDate, cfType, List.of(transTypeExport),
                Collections.emptyList(), Collections.emptyList()
        );

        assertNotNull(items);
        assertEquals(1, items.size(), "Only SO with matching transCode should be collected");
        assertEquals("SO-XK-2026", items.get(0).getDocumentNo());
        assertEquals(777L, items.get(0).getTransactionTypeId());
        assertEquals("SO_EXPORT", items.get(0).getTransactionTypeCode());
        assertEquals(0, BigDecimal.valueOf(80000000.0).compareTo(items.get(0).getAmount()));
    }
}
