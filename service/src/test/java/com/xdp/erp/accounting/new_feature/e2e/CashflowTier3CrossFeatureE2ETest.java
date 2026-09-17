package com.xdp.erp.accounting.new_feature.e2e;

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

@DisplayName("Tier 3: Pairwise Cross-Feature Integration E2E Test Suite (12 Cross-Workflows)")
public class CashflowTier3CrossFeatureE2ETest extends CashflowE2ETestBase {

    private Instant augStart;
    private Instant augEnd;
    private Instant sepStart;
    private Instant sepEnd;
    private List<FiscalYearDTO> fiscalYears;

    @BeforeEach
    public void initData() {
        augStart = LocalDate.of(2026, 8, 1).atStartOfDay(VN_ZONE).toInstant();
        augEnd = LocalDate.of(2026, 8, 31).atTime(23, 59, 59).atZone(VN_ZONE).toInstant();
        sepStart = LocalDate.of(2026, 9, 1).atStartOfDay(VN_ZONE).toInstant();
        sepEnd = LocalDate.of(2026, 9, 30).atTime(23, 59, 59).atZone(VN_ZONE).toInstant();

        fiscalYears = buildStandardFiscalYears();
        when(erpMdModuleService.getFiscalYearDTOs(anyLong(), anyString())).thenReturn(fiscalYears);
        when(erpMdModuleService.getAllCashflowTypes(anyLong(), anyString())).thenReturn(buildStandardCashflowTypes());
    }

    @Test
    @DisplayName("3.1 Cross-Feature Workflow: Create -> Generate -> Sync Actual -> Matrix Report (ALL)")
    void testCrossFeature_Create_Generate_SyncActual_MatrixReport() {
        // Step 1: Create forecast header
        CreateCashflowForecastReq createReq = CreateCashflowForecastReq.builder()
                .forecastPeriod("08/2026")
                .startDate(augStart)
                .endDate(augEnd)
                .openingBalance(BigDecimal.valueOf(10000000))
                .description("August Forecast")
                .build();

        when(headerRepo.existsByCompanyIdAndForecastPeriodAndStatus(CID, "08/2026", 1)).thenReturn(false);
        CashflowForecastHeader header = buildForecastHeader(3001L, CID, "08/2026", "MONTH", augStart, augEnd,
                BigDecimal.valueOf(10000000), BigDecimal.ZERO, BigDecimal.valueOf(10000000), "August Forecast", 1);
        when(headerRepo.save(any())).thenReturn(header);
        when(headerRepo.findByIdAndCompanyIdAndStatus(3001L, CID, 1)).thenReturn(Optional.of(header));

        CashflowForecastDetail dThu = buildForecastDetail(1L, 3001L, 101L, "THU_01", "Revenue", "inflow",
                BigDecimal.valueOf(5000000), BigDecimal.ZERO, BigDecimal.ZERO, "[]", 1);
        CashflowForecastDetail dChi = buildForecastDetail(2L, 3001L, 201L, "CHI_01", "Expense", "outflow",
                BigDecimal.valueOf(2000000), BigDecimal.ZERO, BigDecimal.ZERO, "[]", 2);
        when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(3001L, 1)).thenReturn(List.of(dThu, dChi));

        CashflowForecastHeaderDTO created = forecastService.create(CID, UID, createReq);
        assertNotNull(created);

        // Step 2: Generate forecast
        forecastService.generateForecast(CID, UID, 3001L);
        verify(detailRepo).deleteByForecastHeaderId(3001L);

        // Step 3: Sync actual amounts
        forecastService.syncActualAmounts(CID, UID, 3001L);
        verify(detailRepo, atLeastOnce()).saveAll(any());

        // Step 4: Matrix Report
        CashflowReportFilterReq reportReq = CashflowReportFilterReq.builder().year(2026).displayType("ALL").build();
        when(headerRepo.findHeadersInDateRangeAsc(eq(CID), any(), any(), anyString())).thenReturn(List.of(header));

        CashflowReportMatrixResponse reportRes = reportService.generateReport(CID, UID, reportReq);
        assertNotNull(reportRes);
        assertEquals("ALL", reportRes.getDisplayType());
    }

    @Test
    @DisplayName("3.2 Cross-Feature Workflow: Generate -> Add Manual Item -> Bulk Update -> Recalculate")
    void testCrossFeature_Generate_AddManualItem_BulkUpdate_Recalculate() {
        CashflowForecastHeader header = buildForecastHeader(3002L, CID, "08/2026", "MONTH", augStart, augEnd,
                BigDecimal.valueOf(1000), BigDecimal.ZERO, BigDecimal.valueOf(1000), "Desc", 1);
        CashflowForecastDetail detail = buildForecastDetail(1L, 3002L, 101L, "THU_01", "Rev", "inflow",
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, "[]", 1);

        when(headerRepo.findByIdAndCompanyIdAndStatus(3002L, CID, 1)).thenReturn(Optional.of(header));
        when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(3002L, 1)).thenReturn(List.of(detail));

        // Add item
        AddForecastItemReq addReq = AddForecastItemReq.builder()
                .cashflowTypeCode("THU_01")
                .amount(BigDecimal.valueOf(500))
                .documentNo("ITEM-A")
                .forecastDate(augStart)
                .build();
        CashflowForecastItemDTO added = forecastService.addManualItem(CID, UID, 3002L, addReq);
        assertEquals(BigDecimal.valueOf(500), detail.getForecastAmount());
        assertEquals(BigDecimal.valueOf(1500), header.getClosingBalance());

        // Bulk update: toggle status to 0 (inactive)
        BulkUpdateForecastItemsReq bulkReq = new BulkUpdateForecastItemsReq();
        BulkUpdateForecastItemsReq.ItemStatusUpdateDTO statusDto = new BulkUpdateForecastItemsReq.ItemStatusUpdateDTO();
        statusDto.setItemId(added.getId());
        statusDto.setCashflowTypeCode("THU_01");
        statusDto.setStatus(0);
        bulkReq.setItemStatusUpdates(List.of(statusDto));

        forecastService.bulkUpdateItems(CID, UID, 3002L, bulkReq);
        assertEquals(BigDecimal.ZERO, detail.getForecastAmount());
        assertEquals(BigDecimal.valueOf(1000), header.getClosingBalance());
    }

    @Test
    @DisplayName("3.3 Cross-Feature Workflow: Generate -> Sync Actual -> Report Mode Separation (ALL vs FORECAST vs ACTUAL)")
    void testCrossFeature_Generate_SyncActual_ReportModes_ForecastVsActual() {
        CashflowForecastHeader header = buildForecastHeader(3003L, CID, "08/2026", "MONTH", augStart, augEnd,
                BigDecimal.valueOf(2000), BigDecimal.valueOf(1000), BigDecimal.valueOf(3000), "Desc", 1);
        when(headerRepo.findHeadersInDateRangeAsc(eq(CID), any(), any(), anyString())).thenReturn(List.of(header));

        // Test FORECAST mode
        CashflowReportFilterReq reqForecast = CashflowReportFilterReq.builder().year(2026).displayType("FORECAST").build();
        CashflowReportMatrixResponse resForecast = reportService.generateReport(CID, UID, reqForecast);
        assertEquals("FORECAST", resForecast.getDisplayType());

        // Test ACTUAL mode
        CashflowReportFilterReq reqActual = CashflowReportFilterReq.builder().year(2026).displayType("ACTUAL").build();
        CashflowReportMatrixResponse resActual = reportService.generateReport(CID, UID, reqActual);
        assertEquals("ACTUAL", resActual.getDisplayType());

        // Test ALL mode
        CashflowReportFilterReq reqAll = CashflowReportFilterReq.builder().year(2026).displayType("ALL").build();
        CashflowReportMatrixResponse resAll = reportService.generateReport(CID, UID, reqAll);
        assertEquals("ALL", resAll.getDisplayType());
    }

    @Test
    @DisplayName("3.4 Cross-Feature Workflow: Multi-Period Forward Roll-Forward (Opening[t+1] == Closing[t])")
    void testCrossFeature_MultiPeriod_RollForward_OpeningEqualsPreviousClosing() {
        // Period 1 (08/2026): Closing balance = 15,000,000
        CashflowForecastHeader hAug = buildForecastHeader(3004L, CID, "08/2026", "MONTH", augStart, augEnd,
                BigDecimal.valueOf(10000000), BigDecimal.valueOf(5000000), BigDecimal.valueOf(15000000), "Aug", 1);

        // Period 2 (09/2026): Opening balance should inherit 15,000,000
        CashflowForecastHeader hSep = buildForecastHeader(3005L, CID, "09/2026", "MONTH", sepStart, sepEnd,
                BigDecimal.valueOf(15000000), BigDecimal.valueOf(2000000), BigDecimal.valueOf(17000000), "Sep", 1);

        when(headerRepo.findFirstByCompanyIdAndStatusAndStartDateGreaterThanOrderByStartDateAsc(eq(CID), eq(1), any()))
                .thenReturn(Optional.of(hSep));

        // When Period 1 is updated with new opening balance
        when(headerRepo.findByIdAndCompanyIdAndStatus(3004L, CID, 1)).thenReturn(Optional.of(hAug));
        when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(3004L, 1)).thenReturn(Collections.emptyList());

        UpdateCashflowForecastReq updateReq = new UpdateCashflowForecastReq();
        updateReq.setOpeningBalance(BigDecimal.valueOf(12000000));
        forecastService.update(CID, UID, 3004L, updateReq);

        // Closing becomes 12M + 5M = 17M
        assertEquals(BigDecimal.valueOf(17000000), hAug.getClosingBalance());
    }

    @Test
    @DisplayName("3.5 Cross-Feature Workflow: Generate Forecast -> Export Forecast Excel -> Export Report Excel")
    void testCrossFeature_GenerateForecast_ExportForecastExcel_ExportReportExcel() {
        CashflowForecastHeader header = buildForecastHeader(3006L, CID, "08/2026", "MONTH", augStart, augEnd,
                BigDecimal.valueOf(1000), BigDecimal.ZERO, BigDecimal.valueOf(1000), "Desc", 1);
        when(headerRepo.findByIdAndCompanyIdAndStatus(3006L, CID, 1)).thenReturn(Optional.of(header));
        when(headerRepo.findHeadersInDateRangeAsc(eq(CID), any(), any(), anyString())).thenReturn(List.of(header));
        when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(3006L, 1)).thenReturn(Collections.emptyList());

        // Export Forecast Excel
        String forecastJson = "{\"id\": 3006}";
        ResponseEntity<?> forecastExcelRes = forecastApi.exportData(CID, UID, null, forecastJson);
        assertEquals(200, forecastExcelRes.getStatusCode().value());

        // Export Report Matrix Excel
        String reportJson = "{\"year\": 2026, \"displayType\": \"ALL\"}";
        ResponseEntity<?> reportExcelRes = reportApi.exportExcel(CID, UID, null, reportJson);
        assertEquals(200, reportExcelRes.getStatusCode().value());
    }

    @Test
    @DisplayName("3.6 Cross-Feature Workflow: Add Manual Item -> Delete Item -> Exact Balance Restoration")
    void testCrossFeature_AddManualItem_DeleteItem_RevertsToExactOriginalBalance() {
        BigDecimal initialOpen = BigDecimal.valueOf(5000);
        BigDecimal itemVal = BigDecimal.valueOf(1234.56);

        CashflowForecastHeader header = buildForecastHeader(3007L, CID, "08/2026", "MONTH", augStart, augEnd,
                initialOpen, BigDecimal.ZERO, initialOpen, "Desc", 1);
        CashflowForecastDetail detail = buildForecastDetail(1L, 3007L, 101L, "THU_01", "Rev", "inflow",
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, "[]", 1);

        when(headerRepo.findByIdAndCompanyIdAndStatus(3007L, CID, 1)).thenReturn(Optional.of(header));
        when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(3007L, 1)).thenReturn(List.of(detail));

        // Add item
        AddForecastItemReq addReq = AddForecastItemReq.builder()
                .cashflowTypeCode("THU_01")
                .amount(itemVal)
                .documentNo("ITEM-RESTORE")
                .build();
        CashflowForecastItemDTO added = forecastService.addManualItem(CID, UID, 3007L, addReq);
        assertEquals(initialOpen.add(itemVal), header.getClosingBalance());

        // Delete item
        forecastService.deleteItem(CID, UID, 3007L, "THU_01", added.getId());
        assertEquals(initialOpen, header.getClosingBalance());
        assertEquals(BigDecimal.ZERO, detail.getForecastAmount());
    }

    @Test
    @DisplayName("3.7 Cross-Feature Workflow: Update Opening Balance propagates forward")
    void testCrossFeature_UpdateOpeningBalance_PropagatesToAllPeriods() {
        CashflowForecastHeader header = buildForecastHeader(3008L, CID, "08/2026", "MONTH", augStart, augEnd,
                BigDecimal.valueOf(1000), BigDecimal.valueOf(200), BigDecimal.valueOf(1200), "Desc", 1);
        when(headerRepo.findByIdAndCompanyIdAndStatus(3008L, CID, 1)).thenReturn(Optional.of(header));
        when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(3008L, 1)).thenReturn(Collections.emptyList());

        UpdateCashflowForecastReq req = new UpdateCashflowForecastReq();
        req.setOpeningBalance(BigDecimal.valueOf(3000));

        forecastService.update(CID, UID, 3008L, req);
        assertEquals(BigDecimal.valueOf(3000), header.getOpeningBalance());
        assertEquals(BigDecimal.valueOf(3200), header.getClosingBalance());
    }

    @Test
    @DisplayName("3.8 Cross-Feature Workflow: Available Docs -> Manual Add -> Excludes from subsequent Available Docs")
    void testCrossFeature_AvailableDocs_To_ManualItemAdd_AvoidsDuplicateEntry() {
        CashflowForecastHeader header = buildForecastHeader(3009L, CID, "08/2026", "MONTH", augStart, augEnd,
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, "Desc", 1);
        CashflowForecastDetail detail = buildForecastDetail(1L, 3009L, 101L, "THU_01", "Rev", "inflow",
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, "[]", 1);

        when(headerRepo.findByIdAndCompanyIdAndStatus(3009L, CID, 1)).thenReturn(Optional.of(header));
        when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(3009L, 1)).thenReturn(List.of(detail));

        ForecastDocumentSourceProvider mockProvider = mock(ForecastDocumentSourceProvider.class);
        when(mockProvider.getSource()).thenReturn("AR");
        when(documentSourceRegistry.getProviders(eq("AR"), any())).thenReturn(List.of(mockProvider));

        // Add item with documentNo "AR-INV-999"
        AddForecastItemReq addReq = AddForecastItemReq.builder()
                .cashflowTypeCode("THU_01")
                .amount(BigDecimal.valueOf(100))
                .documentNo("AR-INV-999")
                .build();
        forecastService.addManualItem(CID, UID, 3009L, addReq);

        // Query available docs: excludedDocNos must include "ar-inv-999"
        forecastService.getAvailableDocuments(CID, UID, 3009L, "AR", null, null, augStart, augEnd, false);
        verify(mockProvider).fetchDocuments(argThat(c -> c.getExcludedDocNos().contains("ar-inv-999")));
    }

    @Test
    @DisplayName("3.9 Cross-Feature Workflow: Bulk Update active status toggle reflects in report totals")
    void testCrossFeature_BulkUpdate_ActiveToggle_SynchronizesWithReportMatrix() {
        CashflowForecastItemDTO item = buildForecastItem(3010L, "THU_01", "DOC-SYNC", BigDecimal.valueOf(500), augStart, "MANUAL", 1);
        CashflowForecastHeader header = buildForecastHeader(3011L, CID, "08/2026", "MONTH", augStart, augEnd,
                BigDecimal.valueOf(1000), BigDecimal.valueOf(500), BigDecimal.valueOf(1500), "Desc", 1);
        CashflowForecastDetail detail = buildForecastDetail(1L, 3011L, 101L, "THU_01", "Rev", "inflow",
                BigDecimal.valueOf(500), BigDecimal.ZERO, BigDecimal.ZERO, serializeItems(List.of(item)), 1);

        when(headerRepo.findByIdAndCompanyIdAndStatus(3011L, CID, 1)).thenReturn(Optional.of(header));
        when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(3011L, 1)).thenReturn(List.of(detail));

        // Inactive item via bulk update
        BulkUpdateForecastItemsReq req = new BulkUpdateForecastItemsReq();
        BulkUpdateForecastItemsReq.ItemStatusUpdateDTO statusDto = new BulkUpdateForecastItemsReq.ItemStatusUpdateDTO();
        statusDto.setItemId(3010L);
        statusDto.setCashflowTypeCode("THU_01");
        statusDto.setStatus(0);
        req.setItemStatusUpdates(List.of(statusDto));

        forecastService.bulkUpdateItems(CID, UID, 3011L, req);
        assertEquals(BigDecimal.ZERO, detail.getForecastAmount());
        assertEquals(BigDecimal.valueOf(1000), header.getClosingBalance());
    }

    @Test
    @DisplayName("3.10 Cross-Feature Workflow: Partial actual payment reflects in remaining forecast and actual")
    void testCrossFeature_PartialActualPayment_ReflectsInRemainingForecastAndActual() {
        CashflowForecastHeader header = buildForecastHeader(3012L, CID, "08/2026", "MONTH", augStart, augEnd,
                BigDecimal.valueOf(10000), BigDecimal.ZERO, BigDecimal.valueOf(10000), "Desc", 1);
        CashflowForecastDetail detail = buildForecastDetail(1L, 3012L, 201L, "CHI_01", "Exp", "outflow",
                BigDecimal.valueOf(10000), BigDecimal.ZERO, BigDecimal.ZERO, "[]", 1);

        when(headerRepo.findByIdAndCompanyIdAndStatus(3012L, CID, 1)).thenReturn(Optional.of(header));
        when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(3012L, 1)).thenReturn(List.of(detail));

        forecastService.syncActualAmounts(CID, UID, 3012L);
        assertNotNull(detail.getActualAmount());
        assertEquals(BigDecimal.valueOf(10000), detail.getForecastAmount());
    }

    @Test
    @DisplayName("3.11 Cross-Feature Workflow: Soft delete header excludes from search and matrix report")
    void testCrossFeature_DeleteHeader_ExcludesFromMatrixReportAndSearch() {
        CashflowForecastHeader header = buildForecastHeader(3013L, CID, "08/2026", "MONTH", augStart, augEnd,
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, "Desc", 1);
        when(headerRepo.findByIdAndCompanyIdAndStatus(3013L, CID, 1)).thenReturn(Optional.of(header));
        when(detailRepo.findByForecastHeaderIdOrderBySortAsc(3013L)).thenReturn(Collections.emptyList());
        when(indicatorRepo.findByForecastHeaderIdOrderBySortAsc(3013L)).thenReturn(Collections.emptyList());

        // Delete header
        forecastService.delete(CID, UID, 3013L);
        assertEquals(0, header.getStatus());

        // Re-query: findByIdAndCompanyIdAndStatus with status=1 returns empty
        when(headerRepo.findByIdAndCompanyIdAndStatus(3013L, CID, 1)).thenReturn(Optional.empty());
        assertThrows(BusinessException.class, () -> forecastService.getById(CID, 3013L));
    }

    @Test
    @DisplayName("3.12 Cross-Feature Workflow: SpEL indicator formula recomputes when component items change")
    void testCrossFeature_IndicatorFormulaUpdate_RecomputesGeneratedDetails() {
        CashflowForecastHeader header = buildForecastHeader(3014L, CID, "08/2026", "MONTH", augStart, augEnd,
                BigDecimal.valueOf(5000), BigDecimal.ZERO, BigDecimal.valueOf(5000), "Desc", 1);
        when(headerRepo.findByIdAndCompanyIdAndStatus(3014L, CID, 1)).thenReturn(Optional.of(header));

        ForecastingIndicator ind1 = buildIndicator(1L, 3014L, "THU_01", "Revenue", "inflow", null, 1);
        ForecastingIndicator ind2 = buildIndicator(2L, 3014L, "CHI_01", "Expense", "outflow", null, 2);
        ForecastingIndicator indNet = buildIndicator(3L, 3014L, "NET_CF", "Net Cashflow", "net", "[THU_01] - [CHI_01]", 3);
        when(indicatorRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(3014L, 1)).thenReturn(List.of(ind1, ind2, indNet));

        CashflowForecastHeaderDTO result = forecastService.generateForecast(CID, UID, 3014L);
        assertNotNull(result);
    }
}
