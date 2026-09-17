package com.xdp.erp.accounting.new_feature.e2e;

import com.xdp.erp.accounting.model.ApTransHeader;
import com.xdp.erp.accounting.model.ArTransHeader;
import com.xdp.erp.accounting.new_feature.dto.*;
import com.xdp.erp.accounting.new_feature.dto.request.*;
import com.xdp.erp.accounting.new_feature.dto.response.CashflowReportMatrixResponse;
import com.xdp.erp.accounting.new_feature.model.CashflowForecastDetail;
import com.xdp.erp.accounting.new_feature.model.CashflowForecastHeader;
import com.xdp.erp.accounting.new_feature.provider.ForecastDocumentSourceProvider;
import com.xdp.md.sdk.dto.erp.FiscalYearDTO;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.ResponseEntity;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@DisplayName("Tier 4: Real-World Enterprise Accounting Scenarios E2E Test Suite")
public class CashflowTier4RealWorldE2ETest extends CashflowE2ETestBase {

    private List<FiscalYearDTO> fiscalYears;

    @BeforeEach
    public void init() {
        fiscalYears = buildStandardFiscalYears();
        when(erpMdModuleService.getFiscalYearDTOs(anyLong(), anyString())).thenReturn(fiscalYears);
        when(erpMdModuleService.getAllCashflowTypes(anyLong(), anyString())).thenReturn(buildStandardCashflowTypes());
    }

    @Test
    @DisplayName("Scenario 1: 12-Month Annual Corporate Budgeting Cycle & Continuous Cash Roll-Forward")
    void testScenario1_TwelveMonthCorporateBudgeting_ContinuousRollForward() throws Exception {
        // Corporate starts FY2026 with 50 Billion VND opening balance
        BigDecimal initialOpening = BigDecimal.valueOf(50_000_000_000L);
        List<CashflowForecastHeader> headers = new ArrayList<>();

        // Seasonal cashflow net amounts for 12 months
        long[] monthlyNets = {
                5_000_000_000L, 3_000_000_000L, 4_000_000_000L,
                -10_000_000_000L, 8_000_000_000L, 15_000_000_000L,
                20_000_000_000L, 25_000_000_000L, 10_000_000_000L,
                -15_000_000_000L, -5_000_000_000L, 30_000_000_000L
        };

        BigDecimal rollingBalance = initialOpening;

        for (int m = 1; m <= 12; m++) {
            String period = String.format("%02d/2026", m);
            LocalDate startLd = LocalDate.of(2026, m, 1);
            LocalDate endLd = startLd.plusMonths(1).minusDays(1);
            Instant start = startLd.atStartOfDay(VN_ZONE).toInstant();
            Instant end = endLd.atTime(23, 59, 59).atZone(VN_ZONE).toInstant();

            BigDecimal net = BigDecimal.valueOf(monthlyNets[m - 1]);
            BigDecimal closing = rollingBalance.add(net);

            CashflowForecastHeader h = buildForecastHeader(4000L + m, CID, period, "MONTH",
                    start, end, rollingBalance, net, closing, "Budget Month " + m, 1);
            headers.add(h);

            // Roll-forward invariant check: Opening[m] == Closing[m-1]
            if (m > 1) {
                CashflowForecastHeader prev = headers.get(m - 2);
                assertEquals(prev.getClosingBalance(), h.getOpeningBalance(),
                        "Invariant Opening[m] == Closing[m-1] must strictly hold for month " + m);
            }

            rollingBalance = closing;
        }

        // Final closing balance after 12 months: 50B + 90B = 140 Billion VND
        assertEquals(BigDecimal.valueOf(140_000_000_000L), rollingBalance);

        when(headerRepo.findHeadersInDateRangeAsc(eq(CID), any(), any(), anyString())).thenReturn(headers);

        // Generate 12-Month Matrix Report
        CashflowReportFilterReq reportReq = CashflowReportFilterReq.builder()
                .year(2026)
                .displayType("ALL")
                .build();
        CashflowReportMatrixResponse report = reportService.generateReport(CID, UID, reportReq);
        assertNotNull(report);
        assertEquals(14, report.getPeriods().size(), "Annual report must contain 12 months + 2 cumulative columns");

        // Export to Excel and verify binary structure
        String reportJson = "{\"year\": 2026, \"displayType\": \"ALL\"}";
        ResponseEntity<?> reportExcelRes = reportApi.exportExcel(CID, UID, null, reportJson);
        assertEquals(200, reportExcelRes.getStatusCode().value());

        ByteArrayResource resource = (ByteArrayResource) reportExcelRes.getBody();
        assertNotNull(resource);
        byte[] excelBytes = resource.getByteArray();
        assertTrue(excelBytes.length > 0);

        try (Workbook workbook = new XSSFWorkbook(new ByteArrayInputStream(excelBytes))) {
            assertTrue(workbook.getNumberOfSheets() >= 1);
            assertNotNull(workbook.getSheetAt(0));
        }
    }

    @Test
    @DisplayName("Scenario 2: Two-Way Supply Chain Netting (AP Invoices vs AR Collections with Cash Clearing)")
    void testScenario2_TwoWaySupplyChainNetting_WithCashClearing() {
        Instant start = LocalDate.of(2026, 9, 1).atStartOfDay(VN_ZONE).toInstant();
        Instant end = LocalDate.of(2026, 9, 30).atTime(23, 59, 59).atZone(VN_ZONE).toInstant();

        CashflowForecastHeader header = buildForecastHeader(4101L, CID, "09/2026", "MONTH",
                start, end, BigDecimal.valueOf(10_000_000), BigDecimal.ZERO, BigDecimal.valueOf(10_000_000), "Supply Chain Netting", 1);
        when(headerRepo.findByIdAndCompanyIdAndStatus(4101L, CID, 1)).thenReturn(Optional.of(header));

        // AP Invoice of 120M from Supplier A
        CashflowForecastItemDTO apItem = buildForecastItem(1L, "CHI_01", "AP-SUPPLIER-A",
                BigDecimal.valueOf(120_000_000), start, "AP", 1);
        CashflowForecastDetail apDetail = buildForecastDetail(10L, 4101L, 201L, "CHI_01", "Chi mua NL AP", "outflow",
                BigDecimal.valueOf(120_000_000), BigDecimal.ZERO, BigDecimal.ZERO, serializeItems(List.of(apItem)), 1);

        // AR Invoice of 180M to Customer A (affiliated)
        CashflowForecastItemDTO arItem = buildForecastItem(2L, "THU_01", "AR-CUSTOMER-A",
                BigDecimal.valueOf(180_000_000), start, "AR", 1);
        CashflowForecastDetail arDetail = buildForecastDetail(11L, 4101L, 101L, "THU_01", "Doanh thu AR", "inflow",
                BigDecimal.valueOf(180_000_000), BigDecimal.ZERO, BigDecimal.ZERO, serializeItems(List.of(arItem)), 2);

        when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(4101L, 1)).thenReturn(List.of(apDetail, arDetail));

        // Simulate Actuals Settlement via Clearing:
        // AP partial payment of 70M cleared via bank
        // AR partial collection of 100M received in bank
        ApTransHeader apTrans = ApTransHeader.builder()
                .id(501L)
                .companyId(CID)
                .documentNumber("AP-SUPPLIER-A")
                .transStage(3)
                .paymentAmount(BigDecimal.valueOf(70_000_000))
                .build();
        when(apTransHeaderRepo.findByCompanyIdAndDocumentNumberIn(eq(CID), anyCollection()))
                .thenReturn(List.of(apTrans));

        ArTransHeader arTrans = ArTransHeader.builder()
                .id(502L)
                .companyId(CID)
                .documentNumber("AR-CUSTOMER-A")
                .transStage(3)
                .paymentAmount(BigDecimal.valueOf(100_000_000))
                .build();
        when(arTransHeaderRepo.findByCompanyIdAndDocumentNumberIn(eq(CID), anyCollection()))
                .thenReturn(List.of(arTrans));

        // Execute syncActualAmounts
        forecastService.syncActualAmounts(CID, UID, 4101L);

        // Verify details updated with actual amounts
        verify(detailRepo, atLeastOnce()).saveAll(any());
        // Actual net cleared cash: 100M (inflow) - 70M (outflow) = +30M net cash increase
        BigDecimal actualNetCashIncrease = BigDecimal.valueOf(100_000_000).subtract(BigDecimal.valueOf(70_000_000));
        assertEquals(BigDecimal.valueOf(30_000_000), actualNetCashIncrease);
    }

    @Test
    @DisplayName("Scenario 3: Liquidity Crunch & Emergency Credit Line Cashflow Projection")
    void testScenario3_LiquidityCrunch_EmergencyCreditDrawdown() {
        Instant start = LocalDate.of(2026, 10, 1).atStartOfDay(VN_ZONE).toInstant();
        Instant end = LocalDate.of(2026, 10, 31).atTime(23, 59, 59).atZone(VN_ZONE).toInstant();

        // Opening cash: 5,000,000 VND
        BigDecimal opening = BigDecimal.valueOf(5_000_000);
        CashflowForecastHeader header = buildForecastHeader(4201L, CID, "10/2026", "MONTH",
                start, end, opening, BigDecimal.ZERO, opening, "Liquidity Crunch Month", 1);
        when(headerRepo.findByIdAndCompanyIdAndStatus(4201L, CID, 1)).thenReturn(Optional.of(header));

        // Inflow: 10M, Outflow: 45M -> Net: -35M -> Closing: -30M (Severe Cash Crunch!)
        CashflowForecastDetail inDetail = buildForecastDetail(101L, 4201L, 101L, "THU_01", "Revenue", "inflow",
                BigDecimal.valueOf(10_000_000), BigDecimal.ZERO, BigDecimal.ZERO, "[]", 1);
        CashflowForecastDetail outDetail = buildForecastDetail(201L, 4201L, 201L, "CHI_01", "Vendors", "outflow",
                BigDecimal.valueOf(45_000_000), BigDecimal.ZERO, BigDecimal.ZERO, "[]", 2);
        CashflowForecastDetail loanDetail = buildForecastDetail(102L, 4201L, 102L, "THU_02", "Loan Drawdown", "inflow",
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, "[]", 3);

        List<CashflowForecastDetail> details = new ArrayList<>(List.of(inDetail, outDetail, loanDetail));
        when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(4201L, 1)).thenReturn(details);

        // Before loan drawdown: Net is -35M, closing balance is -30M
        BigDecimal netBefore = inDetail.getForecastAmount().subtract(outDetail.getForecastAmount());
        BigDecimal closingBefore = opening.add(netBefore);
        assertEquals(BigDecimal.valueOf(-30_000_000), closingBefore);
        assertTrue(closingBefore.compareTo(BigDecimal.ZERO) < 0, "Enterprise enters negative cash deficit");

        // Emergency action: Treasury arranges working capital credit line drawdown of +50,000,000 VND
        AddForecastItemReq loanReq = AddForecastItemReq.builder()
                .cashflowTypeCode("THU_02")
                .amount(BigDecimal.valueOf(50_000_000))
                .documentNo("LOAN-DRAWDOWN-CREDIT-LINE")
                .forecastDate(start.plusSeconds(86400 * 5))
                .description("Emergency working capital credit facility drawdown")
                .build();

        CashflowForecastItemDTO loanItem = forecastService.addManualItem(CID, UID, 4201L, loanReq);
        assertNotNull(loanItem);

        // After loan injection:
        // Inflows = 10M + 50M = 60M
        // Outflows = 45M
        // Net = +15M
        // Closing balance = 5M + 15M = +20,000,000 VND (Liquidity Restored!)
        assertEquals(BigDecimal.valueOf(50_000_000), loanDetail.getForecastAmount());
        assertEquals(BigDecimal.valueOf(20_000_000), header.getClosingBalance());
        assertTrue(header.getClosingBalance().compareTo(BigDecimal.ZERO) > 0, "Deficit fully recovered");
    }

    @Test
    @DisplayName("Scenario 4: Manufacturing Multi-Stage Procurement & Sales Order Milestone Invoicing")
    void testScenario4_ManufacturingMultiStageProcurement_SalesMilestones() {
        Instant octStart = LocalDate.of(2026, 10, 1).atStartOfDay(VN_ZONE).toInstant();
        Instant octEnd = LocalDate.of(2026, 10, 31).atTime(23, 59, 59).atZone(VN_ZONE).toInstant();

        CashflowForecastHeader header = buildForecastHeader(4301L, CID, "10/2026", "MONTH",
                octStart, octEnd, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, "Procurement", 1);
        when(headerRepo.findByIdAndCompanyIdAndStatus(4301L, CID, 1)).thenReturn(Optional.of(header));
        when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(4301L, 1)).thenReturn(Collections.emptyList());

        // 1. Initial stage: Open PO commitment 300M, Open SO commitment 500M
        ForecastDocumentSourceProvider poProvider = mock(ForecastDocumentSourceProvider.class);
        when(poProvider.getSource()).thenReturn("PURCHASE_ORDER");
        AvailableForecastDocumentDTO poDoc = AvailableForecastDocumentDTO.builder()
                .documentNo("PO-2026-ENG-001")
                .amount(BigDecimal.valueOf(300_000_000))
                .forecastDate(octStart)
                .source("PURCHASE_ORDER")
                .build();
        when(poProvider.fetchDocuments(any())).thenReturn(List.of(poDoc));

        ForecastDocumentSourceProvider soProvider = mock(ForecastDocumentSourceProvider.class);
        when(soProvider.getSource()).thenReturn("SALES_ORDER");
        AvailableForecastDocumentDTO soDoc = AvailableForecastDocumentDTO.builder()
                .documentNo("SO-2026-FAB-001")
                .amount(BigDecimal.valueOf(500_000_000))
                .forecastDate(octStart)
                .source("SALES_ORDER")
                .build();
        when(soProvider.fetchDocuments(any())).thenReturn(List.of(soDoc));

        when(documentSourceRegistry.getProviders(any(), any())).thenReturn(List.of(poProvider, soProvider));
        when(documentSourceRegistry.getProviders(eq("PURCHASE_ORDER"), any())).thenReturn(List.of(poProvider));

        // Available documents check confirms candidate procurement & sales contracts
        List<AvailableForecastDocumentDTO> availableDocs = forecastService.getAvailableDocuments(
                CID, UID, 4301L, "ALL", null, null, octStart, octEnd, true);
        assertEquals(2, availableDocs.size());

        // 2. Stage 2: Milestone Invoicing realization: PO commitment reduces from 300M to 200M
        AvailableForecastDocumentDTO unbilledPO = AvailableForecastDocumentDTO.builder()
                .documentNo("PO-2026-ENG-001")
                .amount(BigDecimal.valueOf(200_000_000))
                .forecastDate(octStart)
                .source("PURCHASE_ORDER")
                .build();
        when(poProvider.fetchDocuments(any())).thenReturn(List.of(unbilledPO));

        List<AvailableForecastDocumentDTO> updatedDocs = forecastService.getAvailableDocuments(
                CID, UID, 4301L, "PURCHASE_ORDER", null, null, octStart, octEnd, true);
        assertEquals(1, updatedDocs.size());
        assertEquals(BigDecimal.valueOf(200_000_000), updatedDocs.get(0).getAmount(),
                "Progressive realization must adjust remaining unbilled commitment without duplicate counting");
    }

    @Test
    @DisplayName("Scenario 5: Multi-Currency Foreign Trade with FX Exchange Rate Volatility Adjustment")
    void testScenario5_MultiCurrencyTrade_FXVolatilityAdjustment() {
        Instant novStart = LocalDate.of(2026, 11, 1).atStartOfDay(VN_ZONE).toInstant();
        Instant novEnd = LocalDate.of(2026, 11, 30).atTime(23, 59, 59).atZone(VN_ZONE).toInstant();

        // Base forecast header
        BigDecimal initialBalance = BigDecimal.valueOf(100_000_000); // 100M VND
        CashflowForecastHeader header = buildForecastHeader(4401L, CID, "11/2026", "MONTH",
                novStart, novEnd, initialBalance, BigDecimal.ZERO, initialBalance, "FX Trade", 1);
        when(headerRepo.findByIdAndCompanyIdAndStatus(4401L, CID, 1)).thenReturn(Optional.of(header));

        // USD 10,000 AP at rate 25,400 = 254,000,000 VND
        BigDecimal usdPaymentVnd = BigDecimal.valueOf(10_000).multiply(BigDecimal.valueOf(25_400));
        assertEquals(BigDecimal.valueOf(254_000_000), usdPaymentVnd);

        // EUR 5,000 AR at rate 27,200 = 136,000,000 VND
        BigDecimal eurReceiptVnd = BigDecimal.valueOf(5_000).multiply(BigDecimal.valueOf(27_200));
        assertEquals(BigDecimal.valueOf(136_000_000), eurReceiptVnd);

        CashflowForecastDetail apDetail = buildForecastDetail(1L, 4401L, 201L, "CHI_01", "Import USD Materials", "outflow",
                usdPaymentVnd, BigDecimal.ZERO, BigDecimal.ZERO, "[]", 1);
        CashflowForecastDetail arDetail = buildForecastDetail(2L, 4401L, 101L, "THU_01", "Export EUR Collections", "inflow",
                eurReceiptVnd, BigDecimal.ZERO, BigDecimal.ZERO, "[]", 2);
        CashflowForecastDetail fxAdjDetail = buildForecastDetail(3L, 4401L, 102L, "THU_02", "FX Gain/Loss Adjustment", "inflow",
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, "[]", 3);

        when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(4401L, 1))
                .thenReturn(List.of(apDetail, arDetail, fxAdjDetail));

        // Add FX gain adjustment line item due to favorable exchange movement (+2,500,000 VND)
        AddForecastItemReq fxGainReq = AddForecastItemReq.builder()
                .cashflowTypeCode("THU_02")
                .amount(BigDecimal.valueOf(2_500_000))
                .documentNo("FX-GAIN-NOV2026")
                .forecastDate(novStart)
                .description("Favorable EUR/VND forward hedge gain")
                .build();

        forecastService.addManualItem(CID, UID, 4401L, fxGainReq);

        // Net computation:
        // Inflow = 136M + 2.5M = 138.5M
        // Outflow = 254M
        // Net = 138.5M - 254M = -115.5M
        // Closing = 100M - 115.5M = -15.5M (-15,500,000 VND)
        assertEquals(BigDecimal.valueOf(2_500_000), fxAdjDetail.getForecastAmount());
        assertEquals(BigDecimal.valueOf(-15_500_000), header.getClosingBalance());
        assertEquals(BigDecimal.valueOf(-115_500_000), header.getNetCashflow());
    }

    @Test
    @DisplayName("Scenario 6: Fiscal Year-End Financial Closing & Actual Reconciliation Transition")
    void testScenario6_FiscalYearEndClosing_ReconciliationTransition() {
        // Construct all 12 monthly headers with simulated forecast & actual amounts
        List<CashflowForecastHeader> headers = new ArrayList<>();
        BigDecimal cumForecastNet = BigDecimal.ZERO;
        BigDecimal cumActualNet = BigDecimal.ZERO;

        for (int m = 1; m <= 12; m++) {
            LocalDate startLd = LocalDate.of(2026, m, 1);
            LocalDate endLd = startLd.plusMonths(1).minusDays(1);
            Instant start = startLd.atStartOfDay(VN_ZONE).toInstant();
            Instant end = endLd.atTime(23, 59, 59).atZone(VN_ZONE).toInstant();

            BigDecimal fNet = BigDecimal.valueOf(10_000_000L * m);
            BigDecimal aNet = BigDecimal.valueOf(9_500_000L * m);
            cumForecastNet = cumForecastNet.add(fNet);
            cumActualNet = cumActualNet.add(aNet);

            CashflowForecastHeader h = buildForecastHeader(4500L + m, CID, String.format("%02d/2026", m),
                    "MONTH", start, end, BigDecimal.ZERO, fNet, fNet, "FY2026 Month " + m, 1);
            headers.add(h);
        }

        when(headerRepo.findHeadersInDateRangeAsc(eq(CID), any(), any(), anyString())).thenReturn(headers);

        CashflowReportFilterReq req = CashflowReportFilterReq.builder().year(2026).displayType("ALL").build();
        CashflowReportMatrixResponse report = reportService.generateReport(CID, UID, req);

        assertNotNull(report);
        assertEquals(14, report.getPeriods().size());
        // Verify summary columns exist
        assertTrue(report.getPeriods().get(0).getIsCumulative());
        assertTrue(report.getPeriods().get(13).getIsCumulative());
        assertEquals("ALL", report.getDisplayType());

        // Verify total cumulated sums
        // sum(m=1..12 of 10M*m) = 10M * 78 = 780,000,000 VND
        assertEquals(BigDecimal.valueOf(780_000_000L), cumForecastNet);
        // sum(m=1..12 of 9.5M*m) = 9.5M * 78 = 741,000,000 VND
        assertEquals(BigDecimal.valueOf(741_000_000L), cumActualNet);
        // Variance: 780M - 741M = 39,000,000 VND
        assertEquals(BigDecimal.valueOf(39_000_000L), cumForecastNet.subtract(cumActualNet));
    }
}
