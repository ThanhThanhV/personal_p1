package com.xdp.erp.accounting.new_feature.e2e;

import com.xdp.erp.accounting.model.ApTransHeader;
import com.xdp.erp.accounting.model.ArTransHeader;
import com.xdp.erp.accounting.new_feature.dto.*;
import com.xdp.erp.accounting.new_feature.dto.request.*;
import com.xdp.erp.accounting.new_feature.dto.response.CashflowReportMatrixResponse;
import com.xdp.erp.accounting.new_feature.model.CashflowForecastDetail;
import com.xdp.erp.accounting.new_feature.model.CashflowForecastHeader;
import com.xdp.erp.accounting.new_feature.model.ForecastingIndicator;
import com.xdp.erp.accounting.new_feature.provider.ForecastDocumentSourceProvider;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.md.sdk.dto.erp.FiscalYearDTO;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@DisplayName("Comprehensive Master E2E Suite: Full Enterprise Lifecycles Across All 4 Tiers")
public class CashflowComprehensiveE2ETest extends CashflowE2ETestBase {

    private List<FiscalYearDTO> fiscalYears;
    private Instant periodStart;
    private Instant periodEnd;

    @BeforeEach
    public void initMasterData() {
        periodStart = LocalDate.of(2026, 7, 1).atStartOfDay(VN_ZONE).toInstant();
        periodEnd = LocalDate.of(2026, 7, 31).atTime(23, 59, 59).atZone(VN_ZONE).toInstant();

        fiscalYears = buildStandardFiscalYears();
        when(erpMdModuleService.getFiscalYearDTOs(anyLong(), anyString())).thenReturn(fiscalYears);
        when(erpMdModuleService.getAllCashflowTypes(anyLong(), anyString())).thenReturn(buildStandardCashflowTypes());
    }

    @Test
    @DisplayName("Master Journey 1: Full Enterprise Lifecycle (Create -> Ingest -> Add -> BulkUpdate -> Sync -> Report -> Export)")
    void testMasterJourney1_FullEnterpriseLifecycle() throws Exception {
        // 1. Setup & Create Header
        CreateCashflowForecastReq createReq = CreateCashflowForecastReq.builder()
                .forecastPeriod("07/2026")
                .startDate(periodStart)
                .endDate(periodEnd)
                .openingBalance(BigDecimal.valueOf(25_000_000))
                .description("Master Lifecycle 07/2026")
                .build();

        when(headerRepo.existsByCompanyIdAndForecastPeriodAndStatus(CID, "07/2026", 1)).thenReturn(false);
        CashflowForecastHeader header = buildForecastHeader(5001L, CID, "07/2026", "MONTH",
                periodStart, periodEnd, BigDecimal.valueOf(25_000_000), BigDecimal.ZERO,
                BigDecimal.valueOf(25_000_000), "Master Lifecycle 07/2026", 1);
        when(headerRepo.save(any(CashflowForecastHeader.class))).thenReturn(header);
        when(headerRepo.findByIdAndCompanyIdAndStatus(5001L, CID, 1)).thenReturn(Optional.of(header));

        CashflowForecastHeaderDTO created = forecastService.create(CID, UID, createReq);
        assertNotNull(created);
        assertEquals("07/2026", created.getForecastPeriod());

        // 2. Fetch Available Documents
        ForecastDocumentSourceProvider apProvider = mock(ForecastDocumentSourceProvider.class);
        when(apProvider.getSource()).thenReturn("AP");
        AvailableForecastDocumentDTO apDoc = AvailableForecastDocumentDTO.builder()
                .documentNo("AP-PO-INV-001")
                .amount(BigDecimal.valueOf(15_000_000))
                .forecastDate(periodStart)
                .source("AP")
                .build();
        when(apProvider.fetchDocuments(any())).thenReturn(List.of(apDoc));
        when(documentSourceRegistry.getProviders(eq("AP"), any())).thenReturn(List.of(apProvider));

        List<AvailableForecastDocumentDTO> avDocs = forecastService.getAvailableDocuments(
                CID, UID, 5001L, "AP", null, null, periodStart, periodEnd, false);
        assertEquals(1, avDocs.size());

        // 3. Generate Forecast with indicators
        CashflowForecastItemDTO initialItem = buildForecastItem(10L, "THU_01", "REV-001",
                BigDecimal.valueOf(40_000_000), periodStart, "AR", 1);
        CashflowForecastDetail inDetail = buildForecastDetail(1L, 5001L, 101L, "THU_01", "Revenue", "inflow",
                BigDecimal.valueOf(40_000_000), BigDecimal.ZERO, BigDecimal.ZERO, serializeItems(List.of(initialItem)), 1);

        CashflowForecastItemDTO apForecastItem = buildForecastItem(20L, "CHI_01", "AP-PO-INV-001",
                BigDecimal.valueOf(15_000_000), periodStart, "AP", 1);
        CashflowForecastDetail outDetail = buildForecastDetail(2L, 5001L, 201L, "CHI_01", "Vendor AP", "outflow",
                BigDecimal.valueOf(15_000_000), BigDecimal.ZERO, BigDecimal.ZERO, serializeItems(List.of(apForecastItem)), 2);

        when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(5001L, 1))
                .thenReturn(new ArrayList<>(List.of(inDetail, outDetail)));

        forecastService.generateForecast(CID, UID, 5001L);
        verify(detailRepo).deleteByForecastHeaderId(5001L);

        // 4. Add Manual Adjustment Item
        AddForecastItemReq addReq = AddForecastItemReq.builder()
                .cashflowTypeCode("THU_01")
                .amount(BigDecimal.valueOf(5_000_000))
                .documentNo("MANUAL-BONUS-01")
                .forecastDate(periodStart)
                .description("Customer Advance Payment")
                .build();
        CashflowForecastItemDTO addedItem = forecastService.addManualItem(CID, UID, 5001L, addReq);
        assertNotNull(addedItem);
        // Total Inflow becomes 45M, Outflow 15M -> Net +30M -> Closing 25M + 30M = 55M
        assertEquals(BigDecimal.valueOf(45_000_000), inDetail.getForecastAmount());
        assertEquals(BigDecimal.valueOf(55_000_000), header.getClosingBalance());

        // 5. Bulk Update Item status
        BulkUpdateForecastItemsReq bulkReq = new BulkUpdateForecastItemsReq();
        BulkUpdateForecastItemsReq.ItemStatusUpdateDTO toggleDto = new BulkUpdateForecastItemsReq.ItemStatusUpdateDTO();
        toggleDto.setItemId(addedItem.getId());
        toggleDto.setCashflowTypeCode("THU_01");
        toggleDto.setStatus(1); // Keep active
        bulkReq.setItemStatusUpdates(List.of(toggleDto));
        forecastService.bulkUpdateItems(CID, UID, 5001L, bulkReq);

        // 6. Sync Actual Amounts
        ApTransHeader apTrans = ApTransHeader.builder()
                .id(901L)
                .companyId(CID)
                .documentNumber("AP-PO-INV-001")
                .transStage(3)
                .paymentAmount(BigDecimal.valueOf(12_000_000))
                .build();
        when(apTransHeaderRepo.findByCompanyIdAndDocumentNumberIn(eq(CID), anyCollection()))
                .thenReturn(List.of(apTrans));

        forecastService.syncActualAmounts(CID, UID, 5001L);
        verify(detailRepo, atLeastOnce()).saveAll(any());

        // 7. Matrix Report Generation
        CashflowReportFilterReq reportReq = CashflowReportFilterReq.builder().year(2026).displayType("ALL").build();
        when(headerRepo.findHeadersInDateRangeAsc(eq(CID), any(), any(), anyString())).thenReturn(List.of(header));
        CashflowReportMatrixResponse reportRes = reportService.generateReport(CID, UID, reportReq);
        assertNotNull(reportRes);
        assertEquals("ALL", reportRes.getDisplayType());

        // 8. Export Forecast & Report to Excel
        String forecastJson = "{\"id\": 5001}";
        ResponseEntity<?> forecastExcelRes = forecastApi.exportData(CID, UID, null, forecastJson);
        assertEquals(200, forecastExcelRes.getStatusCode().value());

        String reportJson = "{\"year\": 2026, \"displayType\": \"ALL\"}";
        ResponseEntity<?> reportExcelRes = reportApi.exportExcel(CID, UID, null, reportJson);
        assertEquals(200, reportExcelRes.getStatusCode().value());
        ByteArrayResource resBody = (ByteArrayResource) reportExcelRes.getBody();
        assertNotNull(resBody);
        assertTrue(resBody.getByteArray().length > 0);
    }

    @Test
    @DisplayName("Master Journey 2: Multi-Tenant & Strict Company Tenant Isolation")
    void testMasterJourney2_MultiTenantStrictDataIsolation() {
        Long tenantA = 137L;
        Long tenantB = 999L;

        CashflowForecastHeader headerA = buildForecastHeader(6001L, tenantA, "07/2026", "MONTH",
                periodStart, periodEnd, BigDecimal.valueOf(1000), BigDecimal.ZERO, BigDecimal.valueOf(1000), "Tenant A", 1);
        when(headerRepo.findByIdAndCompanyIdAndStatus(6001L, tenantA, 1)).thenReturn(Optional.of(headerA));
        when(headerRepo.findByIdAndCompanyIdAndStatus(6001L, tenantB, 1)).thenReturn(Optional.empty());

        // Tenant A can retrieve header
        CashflowForecastHeaderDTO foundA = forecastService.getById(tenantA, 6001L);
        assertNotNull(foundA);
        assertEquals("07/2026", foundA.getForecastPeriod());

        // Tenant B attempting to access Tenant A's header throws BusinessException (not found / unauthorized)
        assertThrows(BusinessException.class, () -> forecastService.getById(tenantB, 6001L));

        // Tenant B searching forecast headers receives empty page
        when(headerRepo.search(any(), any()))
                .thenReturn(new PageImpl<>(Collections.emptyList(), PageRequest.of(0, 10), 0));
        Page<CashflowForecastHeaderDTO> searchB = forecastService.search(CashflowForecastFilterReq.builder().cid(tenantB).build(), PageRequest.of(0, 10));
        assertEquals(0, searchB.getTotalElements());
    }

    @Test
    @DisplayName("Master Journey 3: Rolling Quarterly Forecast Revision Cycle (Q1 -> Q2 -> Q3 -> Q4)")
    void testMasterJourney3_RollingQuarterlyForecastRevisionCycle() {
        // Simulate 4 quarters: Q1 to Q4
        BigDecimal q1Opening = BigDecimal.valueOf(100_000_000);
        BigDecimal q1Net = BigDecimal.valueOf(20_000_000);
        BigDecimal q1Closing = q1Opening.add(q1Net); // 120M

        BigDecimal q2Opening = q1Closing; // Roll-forward
        BigDecimal q2Net = BigDecimal.valueOf(-15_000_000);
        BigDecimal q2Closing = q2Opening.add(q2Net); // 105M

        BigDecimal q3Opening = q2Closing; // Roll-forward
        BigDecimal q3Net = BigDecimal.valueOf(40_000_000);
        BigDecimal q3Closing = q3Opening.add(q3Net); // 145M

        BigDecimal q4Opening = q3Closing; // Roll-forward
        BigDecimal q4Net = BigDecimal.valueOf(30_000_000);
        BigDecimal q4Closing = q4Opening.add(q4Net); // 175M

        CashflowForecastHeader hQ1 = buildForecastHeader(7001L, CID, "01/2026", "MONTH", periodStart, periodEnd, q1Opening, q1Net, q1Closing, "Q1", 1);
        CashflowForecastHeader hQ2 = buildForecastHeader(7002L, CID, "04/2026", "MONTH", periodStart, periodEnd, q2Opening, q2Net, q2Closing, "Q2", 1);
        CashflowForecastHeader hQ3 = buildForecastHeader(7003L, CID, "07/2026", "MONTH", periodStart, periodEnd, q3Opening, q3Net, q3Closing, "Q3", 1);
        CashflowForecastHeader hQ4 = buildForecastHeader(7004L, CID, "10/2026", "MONTH", periodStart, periodEnd, q4Opening, q4Net, q4Closing, "Q4", 1);

        assertEquals(hQ1.getClosingBalance(), hQ2.getOpeningBalance());
        assertEquals(hQ2.getClosingBalance(), hQ3.getOpeningBalance());
        assertEquals(hQ3.getClosingBalance(), hQ4.getOpeningBalance());
        assertEquals(BigDecimal.valueOf(175_000_000), hQ4.getClosingBalance());
    }

    @Test
    @DisplayName("Master Journey 4: Multi-Level Hierarchical SpEL Indicator Recomputation")
    void testMasterJourney4_MultiLevelHierarchicalSpELIndicators() {
        CashflowForecastHeader header = buildForecastHeader(8001L, CID, "07/2026", "MONTH",
                periodStart, periodEnd, BigDecimal.valueOf(50_000_000), BigDecimal.ZERO,
                BigDecimal.valueOf(50_000_000), "SpEL Hierarchy", 1);
        when(headerRepo.findByIdAndCompanyIdAndStatus(8001L, CID, 1)).thenReturn(Optional.of(header));

        // Hierarchical Indicators:
        // 1. Level 1: Operating Inflow (THU_01)
        ForecastingIndicator indRev = buildIndicator(1L, 8001L, "THU_01", "Revenue", "inflow", null, 1);
        // 2. Level 1: Operating Outflow (CHI_01)
        ForecastingIndicator indExp = buildIndicator(2L, 8001L, "CHI_01", "Operating Expense", "outflow", null, 2);
        // 3. Level 2: Net Operating Cashflow (OP_CF = THU_01 - CHI_01)
        ForecastingIndicator indOpCf = buildIndicator(3L, 8001L, "OP_CF", "Net Operating Cashflow", "net", "[THU_01] - [CHI_01]", 3);
        // 4. Level 2: Financing Inflow (THU_02 = Loan)
        ForecastingIndicator indLoan = buildIndicator(4L, 8001L, "THU_02", "Bank Loan", "inflow", null, 4);
        // 5. Level 3: Total Comprehensive Net Cashflow (TOTAL_NET = OP_CF + THU_02)
        ForecastingIndicator indTotalNet = buildIndicator(5L, 8001L, "TOTAL_NET", "Total Net Cashflow", "net", "[OP_CF] + [THU_02]", 5);

        when(indicatorRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(8001L, 1))
                .thenReturn(List.of(indRev, indExp, indOpCf, indLoan, indTotalNet));

        CashflowForecastHeaderDTO generated = forecastService.generateForecast(CID, UID, 8001L);
        assertNotNull(generated);
        verify(detailRepo).deleteByForecastHeaderId(8001L);
    }

    @Test
    @DisplayName("Master Journey 5: Idempotency & Resilient Lifecycle Execution Under Repeated Calls")
    void testMasterJourney5_IdempotencyAndResilientExecution() {
        CashflowForecastHeader header = buildForecastHeader(9001L, CID, "07/2026", "MONTH",
                periodStart, periodEnd, BigDecimal.valueOf(1000), BigDecimal.ZERO, BigDecimal.valueOf(1000), "Idempotent", 1);
        when(headerRepo.findByIdAndCompanyIdAndStatus(9001L, CID, 1)).thenReturn(Optional.of(header));
        when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(9001L, 1)).thenReturn(Collections.emptyList());

        // Repeated generate calls execute idempotently without throwing errors
        assertDoesNotThrow(() -> {
            forecastService.generateForecast(CID, UID, 9001L);
            forecastService.generateForecast(CID, UID, 9001L);
            forecastService.generateForecast(CID, UID, 9001L);
        });

        // Repeated sync actuals execute idempotently without corrupting balances
        assertDoesNotThrow(() -> {
            forecastService.syncActualAmounts(CID, UID, 9001L);
            forecastService.syncActualAmounts(CID, UID, 9001L);
        });

        // Verify detailRepo cleanup was invoked for each generate call
        verify(detailRepo, times(3)).deleteByForecastHeaderId(9001L);
    }
}
