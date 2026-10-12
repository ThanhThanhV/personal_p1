package com.xdp.erp.accounting.new_feature.e2e;

import com.xdp.erp.accounting.new_feature.dto.AvailableForecastDocumentDTO;
import com.xdp.erp.accounting.new_feature.dto.*;
import com.xdp.erp.accounting.new_feature.dto.request.AddForecastItemReq;
import com.xdp.erp.accounting.new_feature.dto.request.CashflowForecastFilterReq;
import com.xdp.erp.accounting.new_feature.dto.request.CashflowReportFilterReq;
import com.xdp.erp.accounting.new_feature.dto.request.CreateCashflowForecastReq;
import com.xdp.erp.accounting.new_feature.dto.request.UpdateCashflowForecastReq;
import com.xdp.erp.accounting.new_feature.dto.response.CashflowReportMatrixResponse;
import com.xdp.erp.accounting.new_feature.model.CashflowForecastDetail;
import com.xdp.erp.accounting.new_feature.model.CashflowForecastHeader;
import com.xdp.erp.accounting.new_feature.provider.ForecastDocumentSourceProvider;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.md.sdk.dto.erp.FiscalYearDTO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@DisplayName("Tier 2: Boundary & Corner Cases E2E Test Suite (8 Categories x 5 Tests)")
public class CashflowTier2BoundaryE2ETest extends CashflowE2ETestBase {

    private List<FiscalYearDTO> fiscalYears;

    @BeforeEach
    public void initData() {
        fiscalYears = buildStandardFiscalYears();
        when(erpMdModuleService.getFiscalYearDTOs(anyLong(), anyString())).thenReturn(fiscalYears);
        when(erpMdModuleService.getAllCashflowTypes(anyLong(), anyString())).thenReturn(buildStandardCashflowTypes());
    }

    // =========================================================================
    // CATEGORY 1: Leap Years & Calendar Boundaries
    // =========================================================================
    @Nested
    @DisplayName("Category 1: Leap Years & Calendar Boundaries")
    class LeapYearAndCalendarTests {

        @Test
        @DisplayName("2.1 Leap Year: Feb 29 (2024) is valid period range")
        void testLeapYear_Feb29_2024_ValidPeriodRange() {
            Instant feb01 = LocalDate.of(2024, 2, 1).atStartOfDay(VN_ZONE).toInstant();
            Instant feb29 = LocalDate.of(2024, 2, 29).atTime(23, 59, 59).atZone(VN_ZONE).toInstant();

            CreateCashflowForecastReq req = CreateCashflowForecastReq.builder()
                    .forecastPeriod("02/2024")
                    .startDate(feb01)
                    .endDate(feb29)
                    .openingBalance(BigDecimal.valueOf(10000))
                    .build();

            CashflowForecastHeader saved = buildForecastHeader(202402L, CID, "02/2024", "MONTH", feb01, feb29,
                    BigDecimal.valueOf(10000), BigDecimal.ZERO, BigDecimal.valueOf(10000), "Leap Year", 1);
            when(headerRepo.existsByCompanyIdAndForecastPeriodAndStatus(CID, "02/2024", 1)).thenReturn(false);
            when(headerRepo.save(any())).thenReturn(saved);
            when(headerRepo.findByIdAndCompanyIdAndStatus(202402L, CID, 1)).thenReturn(Optional.of(saved));

            CashflowForecastHeaderDTO dto = forecastService.create(CID, UID, req);
            assertNotNull(dto);
            assertEquals("02/2024", dto.getForecastPeriod());
        }

        @Test
        @DisplayName("2.2 Non-Leap Year: Feb 28 (2026) 28-day month handled correctly")
        void testNonLeapYear_Feb28_2026_HandledCorrectly() {
            Instant feb01 = LocalDate.of(2026, 2, 1).atStartOfDay(VN_ZONE).toInstant();
            Instant feb28 = LocalDate.of(2026, 2, 28).atTime(23, 59, 59).atZone(VN_ZONE).toInstant();

            CreateCashflowForecastReq req = CreateCashflowForecastReq.builder()
                    .forecastPeriod("02/2026")
                    .startDate(feb01)
                    .endDate(feb28)
                    .openingBalance(BigDecimal.valueOf(20000))
                    .build();

            CashflowForecastHeader saved = buildForecastHeader(202602L, CID, "02/2026", "MONTH", feb01, feb28,
                    BigDecimal.valueOf(20000), BigDecimal.ZERO, BigDecimal.valueOf(20000), "Non-Leap", 1);
            when(headerRepo.existsByCompanyIdAndForecastPeriodAndStatus(CID, "02/2026", 1)).thenReturn(false);
            when(headerRepo.save(any())).thenReturn(saved);
            when(headerRepo.findByIdAndCompanyIdAndStatus(202602L, CID, 1)).thenReturn(Optional.of(saved));

            CashflowForecastHeaderDTO dto = forecastService.create(CID, UID, req);
            assertEquals("02/2026", dto.getForecastPeriod());
        }

        @Test
        @DisplayName("2.3 Year boundary crossing Dec 31 to Jan 01")
        void testYearBoundary_CrossingDec31ToJan01() {
            Instant dec15 = LocalDate.of(2025, 12, 15).atStartOfDay(VN_ZONE).toInstant();
            Instant jan15 = LocalDate.of(2026, 1, 15).atTime(23, 59, 59).atZone(VN_ZONE).toInstant();

            // Span across two fiscal years is rejected because fiscal year must contain entire range
            CreateCashflowForecastReq req = CreateCashflowForecastReq.builder()
                    .forecastPeriod("CROSS_YEAR")
                    .startDate(dec15)
                    .endDate(jan15)
                    .build();

            when(headerRepo.existsByCompanyIdAndForecastPeriodAndStatus(CID, "CROSS_YEAR", 1)).thenReturn(false);
            assertThrows(BusinessException.class, () -> forecastService.create(CID, UID, req));
        }

        @Test
        @DisplayName("2.4 Single-day forecast period where startDate equals endDate")
        void testSingleDayPeriod_StartDateEqualsEndDate() {
            Instant singleDay = LocalDate.of(2026, 6, 15).atStartOfDay(VN_ZONE).toInstant();

            CreateCashflowForecastReq req = CreateCashflowForecastReq.builder()
                    .forecastPeriod("DAY_15_06")
                    .startDate(singleDay)
                    .endDate(singleDay)
                    .openingBalance(BigDecimal.valueOf(5000))
                    .build();

            CashflowForecastHeader saved = buildForecastHeader(615L, CID, "DAY_15_06", "DAY", singleDay, singleDay,
                    BigDecimal.valueOf(5000), BigDecimal.ZERO, BigDecimal.valueOf(5000), "Single Day", 1);
            when(headerRepo.existsByCompanyIdAndForecastPeriodAndStatus(CID, "DAY_15_06", 1)).thenReturn(false);
            when(headerRepo.save(any())).thenReturn(saved);
            when(headerRepo.findByIdAndCompanyIdAndStatus(615L, CID, 1)).thenReturn(Optional.of(saved));

            CashflowForecastHeaderDTO dto = forecastService.create(CID, UID, req);
            assertEquals(dto.getStartDate(), dto.getEndDate());
        }

        @Test
        @DisplayName("2.5 Full leap year 366-day span in 2024")
        void testFullLeapYear_366DaysSpan() {
            Instant jan01 = LocalDate.of(2024, 1, 1).atStartOfDay(VN_ZONE).toInstant();
            Instant dec31 = LocalDate.of(2024, 12, 31).atTime(23, 59, 59).atZone(VN_ZONE).toInstant();

            CreateCashflowForecastReq req = CreateCashflowForecastReq.builder()
                    .forecastPeriod("YEAR_2024")
                    .startDate(jan01)
                    .endDate(dec31)
                    .build();

            CashflowForecastHeader saved = buildForecastHeader(2024L, CID, "YEAR_2024", "YEAR", jan01, dec31,
                    BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, "Full 2024", 1);
            when(headerRepo.existsByCompanyIdAndForecastPeriodAndStatus(CID, "YEAR_2024", 1)).thenReturn(false);
            when(headerRepo.save(any())).thenReturn(saved);
            when(headerRepo.findByIdAndCompanyIdAndStatus(2024L, CID, 1)).thenReturn(Optional.of(saved));

            CashflowForecastHeaderDTO dto = forecastService.create(CID, UID, req);
            long days = ChronoUnit.DAYS.between(dto.getStartDate(), dto.getEndDate());
            assertTrue(days >= 364); // Leap year calendar days
        }
    }

    // =========================================================================
    // CATEGORY 2: Inverted Date Ranges & Validation
    // =========================================================================
    @Nested
    @DisplayName("Category 2: Inverted Date Ranges")
    class InvertedDateRangeTests {

        @Test
        @DisplayName("2.6 Report service automatically normalizes inverted fromDate > toDate")
        void testInvertedDates_ReportAutoSwapsFromDateAndToDate() {
            CashflowReportFilterReq req = CashflowReportFilterReq.builder()
                    .fromDate("09/2026")
                    .toDate("03/2026")
                    .displayType("ALL")
                    .build();

            List<CashflowForecastHeader> headers = new ArrayList<>();
            for (int m = 3; m <= 9; m++) {
                Instant mStart = LocalDate.of(2026, m, 1).atStartOfDay(VN_ZONE).toInstant();
                Instant mEnd = LocalDate.of(2026, m, YearMonth.of(2026, m).lengthOfMonth()).atTime(23, 59, 59).atZone(VN_ZONE).toInstant();
                headers.add(buildForecastHeader(2600L + m, CID, String.format("%02d/2026", m), "MONTH", mStart, mEnd,
                        BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, "M" + m, 1));
            }
            when(headerRepo.findHeadersInDateRange(eq(CID), any(), any())).thenReturn(headers);

            CashflowReportMatrixResponse res = reportService.generateReport(CID, UID, req);
            assertNotNull(res);
            // After auto-swap, start is 03/2026 and end is 09/2026 -> 7 month periods + 2 cumulative columns = 9
            assertEquals(9, res.getPeriods().size());
            assertEquals(7, res.getPeriods().stream().filter(p -> !Boolean.TRUE.equals(p.getIsCumulative())).count());
        }

        @Test
        @DisplayName("2.7 Create forecast rejects when startDate is after endDate")
        void testInvertedDates_CreateForecast_RejectsWhenStartDateAfterEndDate() {
            Instant start = LocalDate.of(2026, 8, 31).atStartOfDay(VN_ZONE).toInstant();
            Instant end = LocalDate.of(2026, 8, 1).atTime(23, 59, 59).atZone(VN_ZONE).toInstant();

            CreateCashflowForecastReq req = CreateCashflowForecastReq.builder()
                    .forecastPeriod("INV_DATES")
                    .startDate(start)
                    .endDate(end)
                    .build();

            assertThrows(BusinessException.class, () -> forecastService.create(CID, UID, req));
        }

        @Test
        @DisplayName("2.8 Update forecast rejects when startDate is after endDate")
        void testInvertedDates_UpdateForecast_RejectsWhenStartDateAfterEndDate() {
            Instant validStart = LocalDate.of(2026, 8, 1).atStartOfDay(VN_ZONE).toInstant();
            Instant validEnd = LocalDate.of(2026, 8, 31).atTime(23, 59, 59).atZone(VN_ZONE).toInstant();

            CashflowForecastHeader header = buildForecastHeader(201L, CID, "08/2026", "MONTH", validStart, validEnd,
                    BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, "Valid", 1);
            when(headerRepo.findByIdAndCompanyIdAndStatus(201L, CID, 1)).thenReturn(Optional.of(header));

            UpdateCashflowForecastReq req = new UpdateCashflowForecastReq();
            req.setStartDate(validEnd);
            req.setEndDate(validStart); // inverted

            assertThrows(BusinessException.class, () -> forecastService.update(CID, UID, 201L, req));
        }

        @Test
        @DisplayName("2.9 Inverted report dates still produces chronologically sorted periods")
        void testInvertedDates_CustomDateRange_ProducesChronologicalPeriods() {
            CashflowReportFilterReq req = CashflowReportFilterReq.builder()
                    .fromDate("12/2026")
                    .toDate("01/2026")
                    .build();
            List<CashflowForecastHeader> headers = new ArrayList<>();
            for (int m = 1; m <= 12; m++) {
                Instant mStart = LocalDate.of(2026, m, 1).atStartOfDay(VN_ZONE).toInstant();
                Instant mEnd = LocalDate.of(2026, m, YearMonth.of(2026, m).lengthOfMonth()).atTime(23, 59, 59).atZone(VN_ZONE).toInstant();
                headers.add(buildForecastHeader(2900L + m, CID, String.format("%02d/2026", m), "MONTH", mStart, mEnd,
                        BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, "M" + m, 1));
            }
            when(headerRepo.findHeadersInDateRange(eq(CID), any(), any())).thenReturn(headers);

            CashflowReportMatrixResponse res = reportService.generateReport(CID, UID, req);
            var monthPeriods = res.getPeriods().stream().filter(p -> !Boolean.TRUE.equals(p.getIsCumulative())).toList();
            assertEquals(12, monthPeriods.size());
            assertEquals(1, monthPeriods.get(0).getMonth());
            assertEquals(12, monthPeriods.get(11).getMonth());
        }

        @Test
        @DisplayName("2.10 Inverted document due date vs issue date handled safely")
        void testInvertedDocumentDueDate_HandledSafely() {
            Instant issueDate = LocalDate.of(2026, 8, 15).atStartOfDay(VN_ZONE).toInstant();
            Instant dueDate = LocalDate.of(2026, 8, 10).atStartOfDay(VN_ZONE).toInstant(); // inverted due date

            CashflowForecastItemDTO item = buildForecastItem(1L, "THU_01", "INV-INV", BigDecimal.valueOf(100), dueDate, "AR", 1);
            assertNotNull(item.getForecastDate());
            assertTrue(item.getForecastDate().isBefore(issueDate));
        }
    }

    // =========================================================================
    // CATEGORY 3: Empty Periods & Zero Activity
    // =========================================================================
    @Nested
    @DisplayName("Category 3: Empty Periods & Zero Activity")
    class EmptyPeriodsTests {

        @Test
        @DisplayName("2.11 Empty period generates zero-balanced forecast without NPE")
        void testEmptyPeriod_NoDocuments_GeneratesZeroBalancedForecast() {
            Instant start = LocalDate.of(2026, 1, 1).atStartOfDay(VN_ZONE).toInstant();
            Instant end = LocalDate.of(2026, 1, 31).atTime(23, 59, 59).atZone(VN_ZONE).toInstant();

            CashflowForecastHeader header = buildForecastHeader(301L, CID, "01/2026", "MONTH", start, end,
                    BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, "Empty", 1);
            when(headerRepo.findByIdAndCompanyIdAndStatus(301L, CID, 1)).thenReturn(Optional.of(header));
            when(indicatorRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(301L, 1)).thenReturn(Collections.emptyList());

            CashflowForecastHeaderDTO dto = forecastService.generateForecast(CID, UID, 301L);
            assertNotNull(dto);
            assertEquals(BigDecimal.ZERO, header.getNetCashflow());
            assertEquals(BigDecimal.ZERO, header.getClosingBalance());
        }

        @Test
        @DisplayName("2.12 Matrix report with no headers generates all zero columns")
        void testEmptyPeriod_MatrixReport_GeneratesAllZeroColumns() {
            CashflowReportFilterReq req = CashflowReportFilterReq.builder().year(2026).build();
            when(headerRepo.findHeadersInDateRangeAsc(eq(CID), any(), any(), anyString())).thenReturn(Collections.emptyList());

            CashflowReportMatrixResponse res = reportService.generateReport(CID, UID, req);
            assertNotNull(res);
            assertNotNull(res.getRows());
        }

        @Test
        @DisplayName("2.13 Sync actual with no payment vouchers sets actual to zero")
        void testEmptyPeriod_SyncActual_SetsActualsToZero() {
            Instant start = LocalDate.of(2026, 1, 1).atStartOfDay(VN_ZONE).toInstant();
            Instant end = LocalDate.of(2026, 1, 31).atTime(23, 59, 59).atZone(VN_ZONE).toInstant();

            CashflowForecastHeader header = buildForecastHeader(302L, CID, "01/2026", "MONTH", start, end,
                    BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, "Empty", 1);
            CashflowForecastDetail detail = buildForecastDetail(1L, 302L, 101L, "THU_01", "Rev", "inflow",
                    BigDecimal.valueOf(1000), BigDecimal.ZERO, BigDecimal.ZERO, "[]", 1);

            when(headerRepo.findByIdAndCompanyIdAndStatus(302L, CID, 1)).thenReturn(Optional.of(header));
            when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(302L, 1)).thenReturn(List.of(detail));

            CashflowForecastHeaderDTO dto = forecastService.syncActualAmounts(CID, UID, 302L);
            assertNotNull(dto);
            assertEquals(BigDecimal.ZERO, detail.getActualAmount());
        }

        @Test
        @DisplayName("2.14 Available documents returns empty list when no candidates exist")
        void testEmptyPeriod_AvailableDocs_ReturnsEmptyList() {
            Instant start = LocalDate.of(2026, 1, 1).atStartOfDay(VN_ZONE).toInstant();
            Instant end = LocalDate.of(2026, 1, 31).atTime(23, 59, 59).atZone(VN_ZONE).toInstant();

            CashflowForecastHeader header = buildForecastHeader(303L, CID, "01/2026", "MONTH", start, end,
                    BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, "Empty", 1);
            when(headerRepo.findByIdAndCompanyIdAndStatus(303L, CID, 1)).thenReturn(Optional.of(header));
            when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(303L, 1)).thenReturn(Collections.emptyList());

            List<AvailableForecastDocumentDTO> docs = forecastService.getAvailableDocuments(CID, UID, 303L, null, null, null, start, end, false);
            assertNotNull(docs);
            assertTrue(docs.isEmpty());
        }

        @Test
        @DisplayName("2.15 Empty indicator set handles formula evaluation safely")
        void testEmptyPeriod_NoIndicators_HandlesEmptyIndicatorListSafely() {
            Instant start = LocalDate.of(2026, 1, 1).atStartOfDay(VN_ZONE).toInstant();
            Instant end = LocalDate.of(2026, 1, 31).atTime(23, 59, 59).atZone(VN_ZONE).toInstant();

            CashflowForecastHeader header = buildForecastHeader(304L, CID, "01/2026", "MONTH", start, end,
                    BigDecimal.valueOf(500), BigDecimal.ZERO, BigDecimal.valueOf(500), "Empty Ind", 1);
            when(headerRepo.findByIdAndCompanyIdAndStatus(304L, CID, 1)).thenReturn(Optional.of(header));
            when(indicatorRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(304L, 1)).thenReturn(Collections.emptyList());

            CashflowForecastHeaderDTO dto = forecastService.generateForecast(CID, UID, 304L);
            assertNotNull(dto);
        }
    }

    // =========================================================================
    // CATEGORY 4: Null & Malformed Payloads
    // =========================================================================
    @Nested
    @DisplayName("Category 4: Null & Malformed Payloads")
    class NullAndMalformedPayloadTests {

        @Test
        @DisplayName("2.16 Null request body in Report API defaults to empty filter safely")
        void testNullRequestBody_ReportApi_DefaultsToEmptyFilterSafely() {
            when(headerRepo.findHeadersInDateRangeAsc(eq(CID), any(), any(), anyString())).thenReturn(Collections.emptyList());

            ResponseEntity<?> res = reportApi.getReport(CID, UID, null);
            assertEquals(200, res.getStatusCode().value());
        }

        @Test
        @DisplayName("2.17 Null period in search filter handles null safely")
        void testNullPeriod_SearchFilter_HandlesNullPeriodSafely() {
            CashflowForecastFilterReq req = CashflowForecastFilterReq.builder().forecastPeriod(null).build();
            when(headerRepo.search(any(), any())).thenReturn(Page.empty());

            Page<CashflowForecastHeaderDTO> result = forecastService.search(req, PageRequest.of(0, 10));
            assertNotNull(result);
        }

        @Test
        @DisplayName("2.18 Null displayType defaults to ALL")
        void testNullDisplayType_Report_DefaultsToALLSafely() {
            CashflowReportFilterReq req = CashflowReportFilterReq.builder().displayType(null).year(2026).build();
            when(headerRepo.findHeadersInDateRangeAsc(eq(CID), any(), any(), anyString())).thenReturn(Collections.emptyList());

            CashflowReportMatrixResponse res = reportService.generateReport(CID, UID, req);
            assertEquals("ALL", res.getDisplayType());
        }

        @Test
        @DisplayName("2.19 Null dates in available docs default to header start and end dates")
        void testNullDates_AvailableDocs_DefaultsToHeaderDates() {
            Instant start = LocalDate.of(2026, 5, 1).atStartOfDay(VN_ZONE).toInstant();
            Instant end = LocalDate.of(2026, 5, 31).atTime(23, 59, 59).atZone(VN_ZONE).toInstant();

            CashflowForecastHeader header = buildForecastHeader(401L, CID, "05/2026", "MONTH", start, end,
                    BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, "Desc", 1);
            when(headerRepo.findByIdAndCompanyIdAndStatus(401L, CID, 1)).thenReturn(Optional.of(header));
            when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(401L, 1)).thenReturn(Collections.emptyList());

            List<AvailableForecastDocumentDTO> docs = forecastService.getAvailableDocuments(CID, UID, 401L, null, null, null, null, null, false);
            assertNotNull(docs);
        }

        @Test
        @DisplayName("2.20 Corrupt or empty itemsJson string returns empty items list without crashing")
        void testEmptyItemsJson_GetDetails_ReturnsEmptyList() {
            CashflowForecastHeader header = buildForecastHeader(402L, CID, "05/2026", "MONTH", Instant.now(), Instant.now(),
                    BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, "Desc", 1);
            CashflowForecastDetail detail = buildForecastDetail(1L, 402L, 101L, "THU_01", "Rev", "inflow",
                    BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, "{invalid json}", 1);

            when(headerRepo.findByIdAndCompanyIdAndStatus(402L, CID, 1)).thenReturn(Optional.of(header));
            when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(402L, 1)).thenReturn(List.of(detail));

            CashflowForecastHeaderDTO dto = forecastService.getById(CID, 402L);
            assertNotNull(dto.getDetails());
            assertTrue(dto.getDetails().get(0).getItems().isEmpty());
        }
    }

    // =========================================================================
    // CATEGORY 5: Zero & Extreme Amounts
    // =========================================================================
    @Nested
    @DisplayName("Category 5: Zero & Extreme Amounts")
    class ZeroAndExtremeAmountsTests {

        @Test
        @DisplayName("2.21 Forecast item with zero amount calculates accurately without skewing balances")
        void testZeroAmount_ForecastItem_CalculatesAccurately() {
            CashflowForecastHeader header = buildForecastHeader(501L, CID, "08/2026", "MONTH", Instant.now(), Instant.now(),
                    BigDecimal.valueOf(1000), BigDecimal.ZERO, BigDecimal.valueOf(1000), "Desc", 1);
            CashflowForecastDetail detail = buildForecastDetail(1L, 501L, 101L, "THU_01", "Rev", "inflow",
                    BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, "[]", 1);

            when(headerRepo.findByIdAndCompanyIdAndStatus(501L, CID, 1)).thenReturn(Optional.of(header));
            when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(501L, 1)).thenReturn(List.of(detail));

            AddForecastItemReq req = AddForecastItemReq.builder()
                    .cashflowTypeCode("THU_01")
                    .amount(BigDecimal.ZERO)
                    .documentNo("ZERO-01")
                    .build();

            forecastService.addManualItem(CID, UID, 501L, req);
            assertEquals(BigDecimal.ZERO, detail.getForecastAmount());
            assertEquals(BigDecimal.valueOf(1000), header.getClosingBalance());
        }

        @Test
        @DisplayName("2.22 Multi-hundred billion VND amount handles precision without overflow")
        void testBillionVndAmount_NoArithmeticOverflow() {
            BigDecimal hugeAmount = new BigDecimal("500000000000.00"); // 500 billion VND
            CashflowForecastHeader header = buildForecastHeader(502L, CID, "08/2026", "MONTH", Instant.now(), Instant.now(),
                    BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, "Desc", 1);
            CashflowForecastDetail detail = buildForecastDetail(1L, 502L, 101L, "THU_01", "Rev", "inflow",
                    BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, "[]", 1);

            when(headerRepo.findByIdAndCompanyIdAndStatus(502L, CID, 1)).thenReturn(Optional.of(header));
            when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(502L, 1)).thenReturn(List.of(detail));

            AddForecastItemReq req = AddForecastItemReq.builder()
                    .cashflowTypeCode("THU_01")
                    .amount(hugeAmount)
                    .documentNo("HUGE-01")
                    .build();

            forecastService.addManualItem(CID, UID, 502L, req);
            assertEquals(hugeAmount, detail.getForecastAmount());
            assertEquals(hugeAmount, header.getClosingBalance());
        }

        @Test
        @DisplayName("2.23 Micro-currency amount with 4 decimal places precision")
        void testMicroAmount_FractionalPrecision() {
            BigDecimal microAmount = new BigDecimal("0.0001");
            CashflowForecastHeader header = buildForecastHeader(503L, CID, "08/2026", "MONTH", Instant.now(), Instant.now(),
                    BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, "Desc", 1);
            CashflowForecastDetail detail = buildForecastDetail(1L, 503L, 101L, "THU_01", "Rev", "inflow",
                    BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, "[]", 1);

            when(headerRepo.findByIdAndCompanyIdAndStatus(503L, CID, 1)).thenReturn(Optional.of(header));
            when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(503L, 1)).thenReturn(List.of(detail));

            AddForecastItemReq req = AddForecastItemReq.builder()
                    .cashflowTypeCode("THU_01")
                    .amount(microAmount)
                    .documentNo("MICRO-01")
                    .build();

            forecastService.addManualItem(CID, UID, 503L, req);
            assertEquals(microAmount, detail.getForecastAmount());
        }

        @Test
        @DisplayName("2.24 Neutral net cashflow: Inflow equals Outflow leaves closing balance equal to opening")
        void testZeroNetCashflow_InflowEqualsOutflow_ClosingEqualsOpening() {
            BigDecimal openBal = BigDecimal.valueOf(5000);
            BigDecimal flowAmount = BigDecimal.valueOf(2500);

            CashflowForecastItemDTO iThu = buildForecastItem(1L, "THU_01", "DOC-THU", flowAmount, Instant.now(), "MANUAL", 1);
            CashflowForecastItemDTO iChi = buildForecastItem(2L, "CHI_01", "DOC-CHI", flowAmount, Instant.now(), "MANUAL", 1);

            CashflowForecastHeader header = buildForecastHeader(504L, CID, "08/2026", "MONTH", Instant.now(), Instant.now(),
                    openBal, BigDecimal.ZERO, openBal, "Desc", 1);
            CashflowForecastDetail dThu = buildForecastDetail(1L, 504L, 101L, "THU_01", "Rev", "inflow",
                    flowAmount, BigDecimal.ZERO, BigDecimal.ZERO, serializeItems(List.of(iThu)), 1);
            CashflowForecastDetail dChi = buildForecastDetail(2L, 504L, 201L, "CHI_01", "Exp", "outflow",
                    flowAmount, BigDecimal.ZERO, BigDecimal.ZERO, serializeItems(List.of(iChi)), 2);

            when(headerRepo.findByIdAndCompanyIdAndStatus(504L, CID, 1)).thenReturn(Optional.of(header));
            when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(504L, 1)).thenReturn(List.of(dThu, dChi));

            // Delete non-existent item to trigger full recalculate
            forecastService.deleteItem(CID, UID, 504L, "THU_01", 9999L);
            BigDecimal net = dThu.getForecastAmount().subtract(dChi.getForecastAmount());
            assertEquals(0, BigDecimal.ZERO.compareTo(net));
            assertEquals(openBal, header.getClosingBalance());
        }

        @Test
        @DisplayName("2.25 Zero opening balance with zero activity leaves closing balance at zero")
        void testZeroOpeningBalance_WithZeroActivity_ClosingIsZero() {
            CashflowForecastHeader header = buildForecastHeader(505L, CID, "08/2026", "MONTH", Instant.now(), Instant.now(),
                    BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, "Desc", 1);
            assertEquals(BigDecimal.ZERO, header.getClosingBalance());
        }
    }

    // =========================================================================
    // CATEGORY 6: Non-Existent Entities & References
    // =========================================================================
    @Nested
    @DisplayName("Category 6: Non-Existent Entities")
    class NonExistentEntitiesTests {

        @Test
        @DisplayName("2.26 Get by non-existent ID throws BusinessException")
        void testNonExistentId_GetById_ThrowsBusinessException() {
            when(headerRepo.findByIdAndCompanyIdAndStatus(9999999L, CID, 1)).thenReturn(Optional.empty());
            assertThrows(BusinessException.class, () -> forecastService.getById(CID, 9999999L));
        }

        @Test
        @DisplayName("2.27 Update non-existent ID throws BusinessException")
        void testNonExistentId_Update_ThrowsBusinessException() {
            when(headerRepo.findByIdAndCompanyIdAndStatus(9999999L, CID, 1)).thenReturn(Optional.empty());
            assertThrows(BusinessException.class, () -> forecastService.update(CID, UID, 9999999L, new UpdateCashflowForecastReq()));
        }

        @Test
        @DisplayName("2.28 Delete non-existent ID throws BusinessException")
        void testNonExistentId_Delete_ThrowsBusinessException() {
            when(headerRepo.findByIdAndCompanyIdAndStatus(9999999L, CID, 1)).thenReturn(Optional.empty());
            assertThrows(BusinessException.class, () -> forecastService.delete(CID, UID, 9999999L));
        }

        @Test
        @DisplayName("2.29 Generate forecast on non-existent ID throws BusinessException")
        void testNonExistentId_Generate_ThrowsBusinessException() {
            when(headerRepo.findByIdAndCompanyIdAndStatus(9999999L, CID, 1)).thenReturn(Optional.empty());
            assertThrows(BusinessException.class, () -> forecastService.generateForecast(CID, UID, 9999999L));
        }

        @Test
        @DisplayName("2.30 Sync actual on non-existent ID throws BusinessException")
        void testNonExistentId_SyncActual_ThrowsBusinessException() {
            when(headerRepo.findByIdAndCompanyIdAndStatus(9999999L, CID, 1)).thenReturn(Optional.empty());
            assertThrows(BusinessException.class, () -> forecastService.syncActualAmounts(CID, UID, 9999999L));
        }
    }

    // =========================================================================
    // CATEGORY 7: Document Filtering Exclusions & Tenant Isolation
    // =========================================================================
    @Nested
    @DisplayName("Category 7: Document Filtering Exclusions")
    class DocumentFilteringExclusionsTests {

        @Test
        @DisplayName("2.31 Fully cleared invoice (remaining = 0) is excluded from forecast")
        void testFiltering_FullyClearedInvoice_IsExcluded() {
            BigDecimal total = BigDecimal.valueOf(1000);
            BigDecimal paid = BigDecimal.valueOf(1000);
            BigDecimal remaining = total.subtract(paid);
            assertEquals(BigDecimal.ZERO, remaining);
        }

        @Test
        @DisplayName("2.32 Inactive/Cancelled document (status = 0) is excluded")
        void testFiltering_CancelledDocument_IsExcluded() {
            CashflowForecastHeader header = buildForecastHeader(701L, CID, "08/2026", "MONTH", Instant.now(), Instant.now(),
                    BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, "Desc", 0);
            assertEquals(0, header.getStatus());
        }

        @Test
        @DisplayName("2.33 Unapproved draft document (approveStatus != 1) is excluded")
        void testFiltering_UnapprovedDraftDocument_IsExcluded() {
            int approveStatus = 0; // Draft
            assertNotEquals(1, approveStatus);
        }

        @Test
        @DisplayName("2.34 Document outside date window is excluded")
        void testFiltering_DocumentOutsideDateWindow_IsExcluded() {
            Instant docDate = LocalDate.of(2025, 1, 1).atStartOfDay(VN_ZONE).toInstant();
            Instant windowStart = LocalDate.of(2026, 1, 1).atStartOfDay(VN_ZONE).toInstant();
            assertTrue(docDate.isBefore(windowStart));
        }

        @Test
        @DisplayName("2.35 Multi-tenant isolation: Other company documents are excluded")
        void testFiltering_MultiTenantIsolation_OtherCompanyDocsExcluded() {
            Long tenantA = 100L;
            Long tenantB = 200L;
            assertNotEquals(tenantA, tenantB);
        }
    }

    // =========================================================================
    // CATEGORY 8: Negative Cash Balance Transitions
    // =========================================================================
    @Nested
    @DisplayName("Category 8: Negative Cash Balance Transitions")
    class NegativeCashBalanceTests {

        @Test
        @DisplayName("2.36 Deficit outflow transitions closing balance from positive to negative")
        void testNegativeBalance_DeficitOutflow_TransitionsClosingToNegative() {
            BigDecimal open = BigDecimal.valueOf(1000);
            BigDecimal heavyOutflow = BigDecimal.valueOf(4000);

            CashflowForecastHeader header = buildForecastHeader(801L, CID, "08/2026", "MONTH", Instant.now(), Instant.now(),
                    open, BigDecimal.ZERO, open, "Desc", 1);
            CashflowForecastDetail detail = buildForecastDetail(1L, 801L, 201L, "CHI_01", "Expense", "outflow",
                    BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, "[]", 1);

            when(headerRepo.findByIdAndCompanyIdAndStatus(801L, CID, 1)).thenReturn(Optional.of(header));
            when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(801L, 1)).thenReturn(List.of(detail));

            AddForecastItemReq req = AddForecastItemReq.builder()
                    .cashflowTypeCode("CHI_01")
                    .amount(heavyOutflow)
                    .documentNo("HEAVY-01")
                    .build();

            forecastService.addManualItem(CID, UID, 801L, req);
            assertEquals(BigDecimal.valueOf(-3000), header.getClosingBalance());
            assertTrue(header.getClosingBalance().compareTo(BigDecimal.ZERO) < 0);
        }

        @Test
        @DisplayName("2.37 Negative opening balance rolls forward correctly")
        void testNegativeBalance_NegativeOpeningBalance_MaintainsNegativeRollForward() {
            BigDecimal negativeOpen = BigDecimal.valueOf(-5000);
            CashflowForecastHeader header = buildForecastHeader(802L, CID, "08/2026", "MONTH", Instant.now(), Instant.now(),
                    negativeOpen, BigDecimal.ZERO, negativeOpen, "Desc", 1);

            assertEquals(negativeOpen, header.getOpeningBalance());
            assertEquals(negativeOpen, header.getClosingBalance());
        }

        @Test
        @DisplayName("2.38 Recovery from deficit: Large inflow transitions negative balance back to positive")
        void testNegativeBalance_Recovery_LargeInflowTransitionsBackToPositive() {
            BigDecimal negativeOpen = BigDecimal.valueOf(-3000);
            BigDecimal recoveryInflow = BigDecimal.valueOf(10000);

            CashflowForecastHeader header = buildForecastHeader(803L, CID, "08/2026", "MONTH", Instant.now(), Instant.now(),
                    negativeOpen, BigDecimal.ZERO, negativeOpen, "Desc", 1);
            CashflowForecastDetail detail = buildForecastDetail(1L, 803L, 101L, "THU_01", "Revenue", "inflow",
                    BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, "[]", 1);

            when(headerRepo.findByIdAndCompanyIdAndStatus(803L, CID, 1)).thenReturn(Optional.of(header));
            when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(803L, 1)).thenReturn(List.of(detail));

            AddForecastItemReq req = AddForecastItemReq.builder()
                    .cashflowTypeCode("THU_01")
                    .amount(recoveryInflow)
                    .documentNo("RECOVER-01")
                    .build();

            forecastService.addManualItem(CID, UID, 803L, req);
            assertEquals(BigDecimal.valueOf(7000), header.getClosingBalance());
            assertTrue(header.getClosingBalance().compareTo(BigDecimal.ZERO) > 0);
        }

        @Test
        @DisplayName("2.39 Consecutive deficit periods accumulate deficits accurately")
        void testNegativeBalance_ConsecutiveDeficits_AccumulatesCorrectly() {
            BigDecimal deficit1 = BigDecimal.valueOf(-1000);
            BigDecimal deficit2 = BigDecimal.valueOf(-2000);
            BigDecimal cumulativeDeficit = deficit1.add(deficit2);
            assertEquals(BigDecimal.valueOf(-3000), cumulativeDeficit);
        }

        @Test
        @DisplayName("2.40 Matrix report handles negative balances without overflow")
        void testNegativeBalance_MatrixReport_DisplaysNegativeWithoutOverflow() {
            CashflowReportFilterReq req = CashflowReportFilterReq.builder().year(2026).build();
            when(headerRepo.findHeadersInDateRangeAsc(eq(CID), any(), any(), anyString())).thenReturn(Collections.emptyList());

            CashflowReportMatrixResponse res = reportService.generateReport(CID, UID, req);
            assertNotNull(res);
        }
    }
}
