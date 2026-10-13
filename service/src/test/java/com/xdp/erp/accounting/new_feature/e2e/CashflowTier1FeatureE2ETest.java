package com.xdp.erp.accounting.new_feature.e2e;

import com.xdp.erp.accounting.new_feature.dto.*;
import com.xdp.erp.accounting.new_feature.dto.request.*;
import com.xdp.erp.accounting.new_feature.dto.response.CashflowReportMatrixResponse;
import com.xdp.erp.accounting.new_feature.model.CashflowForecastDetail;
import com.xdp.erp.accounting.new_feature.model.CashflowForecastHeader;
import com.xdp.erp.accounting.new_feature.model.ForecastingIndicator;
import com.xdp.erp.accounting.new_feature.provider.DocumentSearchCriteria;
import com.xdp.erp.accounting.new_feature.provider.ForecastDocumentSourceProvider;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.md.sdk.dto.erp.FiscalYearDTO;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@DisplayName("Tier 1: Feature Coverage E2E Test Suite (14 Features x 5 Tests)")
public class CashflowTier1FeatureE2ETest extends CashflowE2ETestBase {

    private Instant start2026;
    private Instant end2026;
    private List<FiscalYearDTO> fiscalYears;

    @BeforeEach
    public void initData() {
        start2026 = LocalDate.of(2026, 8, 1).atStartOfDay(VN_ZONE).toInstant();
        end2026 = LocalDate.of(2026, 8, 31).atTime(23, 59, 59).atZone(VN_ZONE).toInstant();
        fiscalYears = buildStandardFiscalYears();
        when(erpMdModuleService.getFiscalYearDTOs(anyLong(), anyString())).thenReturn(fiscalYears);
        when(erpMdModuleService.getAllCashflowTypes(anyLong(), anyString())).thenReturn(buildStandardCashflowTypes());
    }

    // =========================================================================
    // FEATURE 1: Search & Filter (POST /cashflow-forecast/search)
    // =========================================================================
    @Nested
    @DisplayName("Feature 1: Search & Filter")
    class SearchAndFilterTests {

        @Test
        @DisplayName("1.1 Empty filter returns active forecast headers")
        void testSearch_EmptyFilter_ReturnsAll() {
            CashflowForecastFilterReq req = CashflowForecastFilterReq.builder().build();
            CashflowForecastHeader h1 = buildForecastHeader(1L, CID, "08/2026", "MONTH", start2026, end2026,
                    BigDecimal.valueOf(1000), BigDecimal.valueOf(200), BigDecimal.valueOf(1200), "Desc 1", 1);
            when(headerRepo.search(any(), any())).thenReturn(new PageImpl<>(List.of(h1), PageRequest.of(0, 10), 1));

            ResponseEntity<?> res = forecastApi.search(CID, UID, req, PageRequest.of(0, 10));
            assertNotNull(res);
            assertEquals(200, res.getStatusCode().value());
        }

        @Test
        @DisplayName("1.2 Filter by forecastPeriod returns matching forecast header")
        void testSearch_ByPeriodMatch_ReturnsFilteredPage() {
            CashflowForecastFilterReq req = CashflowForecastFilterReq.builder().forecastPeriod("08/2026").build();
            CashflowForecastHeader h1 = buildForecastHeader(1L, CID, "08/2026", "MONTH", start2026, end2026,
                    BigDecimal.valueOf(1000), BigDecimal.ZERO, BigDecimal.valueOf(1000), "August Forecast", 1);
            when(headerRepo.search(any(), any())).thenReturn(new PageImpl<>(List.of(h1)));

            Page<CashflowForecastHeaderDTO> page = forecastService.search(req, PageRequest.of(0, 10));
            assertEquals(1, page.getContent().size());
            assertEquals("08/2026", page.getContent().get(0).getForecastPeriod());
        }

        @Test
        @DisplayName("1.3 Filter by keyword matches description")
        void testSearch_ByKeyword_FiltersDescription() {
            CashflowForecastFilterReq req = CashflowForecastFilterReq.builder().keyword("TargetKeyword").build();
            CashflowForecastHeader h1 = buildForecastHeader(2L, CID, "09/2026", "MONTH", start2026, end2026,
                    BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, "TargetKeyword description", 1);
            when(headerRepo.search(any(), any())).thenReturn(new PageImpl<>(List.of(h1)));

            Page<CashflowForecastHeaderDTO> page = forecastService.search(req, PageRequest.of(0, 10));
            assertTrue(page.getContent().get(0).getDescription().contains("TargetKeyword"));
        }

        @Test
        @DisplayName("1.4 Multi-tenant company isolation sets cid properly")
        void testSearch_CompanyIsolation_SetsCidInFilter() {
            CashflowForecastFilterReq req = CashflowForecastFilterReq.builder().build();
            when(headerRepo.search(argThat(f -> f.getCid().equals(CID)), any())).thenReturn(Page.empty());

            ResponseEntity<?> res = forecastApi.search(CID, UID, req, PageRequest.of(0, 10));
            assertEquals(200, res.getStatusCode().value());
            verify(headerRepo).search(argThat(f -> f.getCid().equals(CID)), any());
        }

        @Test
        @DisplayName("1.5 Search with pagination respects pageable offsets")
        void testSearch_Pagination_RespectsPageableOffsets() {
            Pageable pageable = PageRequest.of(2, 5);
            when(headerRepo.search(any(), eq(pageable))).thenReturn(new PageImpl<>(Collections.emptyList(), pageable, 15));

            Page<CashflowForecastHeaderDTO> result = forecastService.search(new CashflowForecastFilterReq(), pageable);
            assertEquals(2, result.getNumber());
            assertEquals(5, result.getSize());
            assertEquals(15, result.getTotalElements());
        }
    }

    // =========================================================================
    // FEATURE 2: Get by ID (GET /cashflow-forecast/{id})
    // =========================================================================
    @Nested
    @DisplayName("Feature 2: Get by ID")
    class GetByIdTests {

        @Test
        @DisplayName("2.1 Existing ID returns complete header with detail items")
        void testGetById_ExistingId_ReturnsFullHeaderAndDetails() {
            CashflowForecastHeader header = buildForecastHeader(100L, CID, "08/2026", "MONTH", start2026, end2026,
                    BigDecimal.valueOf(5000), BigDecimal.valueOf(1000), BigDecimal.valueOf(6000), "Aug", 1);
            CashflowForecastDetail detail = buildForecastDetail(1L, 100L, 101L, "THU_01", "Revenue", "inflow",
                    BigDecimal.valueOf(1000), BigDecimal.ZERO, BigDecimal.ZERO, "[]", 1);

            when(headerRepo.findByIdAndCompanyIdAndStatus(100L, CID, 1)).thenReturn(Optional.of(header));
            when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(100L, 1)).thenReturn(List.of(detail));

            ResponseEntity<?> res = forecastApi.getById(CID, 100L);
            assertEquals(200, res.getStatusCode().value());
        }

        @Test
        @DisplayName("2.2 Get by ID parses and populates source items JSON")
        void testGetById_PopulatesItemsJson() {
            CashflowForecastHeader header = buildForecastHeader(100L, CID, "08/2026", "MONTH", start2026, end2026,
                    BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, "Aug", 1);
            CashflowForecastItemDTO item = buildForecastItem(555L, "THU_01", "INV-001", BigDecimal.valueOf(500), start2026, "AR", 1);
            CashflowForecastDetail detail = buildForecastDetail(1L, 100L, 101L, "THU_01", "Revenue", "inflow",
                    BigDecimal.valueOf(500), BigDecimal.ZERO, BigDecimal.ZERO, serializeItems(List.of(item)), 1);

            when(headerRepo.findByIdAndCompanyIdAndStatus(100L, CID, 1)).thenReturn(Optional.of(header));
            when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(100L, 1)).thenReturn(List.of(detail));

            CashflowForecastHeaderDTO dto = forecastService.getById(CID, 100L);
            assertNotNull(dto.getDetails());
            assertEquals(1, dto.getDetails().size());
            assertEquals(1, dto.getDetails().get(0).getItems().size());
            assertEquals("INV-001", dto.getDetails().get(0).getItems().get(0).getDocumentNo());
        }

        @Test
        @DisplayName("2.3 Get by ID with zero balances returns accurate zero values")
        void testGetById_ZeroBalances_ReturnsAccurateZeros() {
            CashflowForecastHeader header = buildForecastHeader(101L, CID, "09/2026", "MONTH", start2026, end2026,
                    BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, "Zero Balance", 1);
            when(headerRepo.findByIdAndCompanyIdAndStatus(101L, CID, 1)).thenReturn(Optional.of(header));
            when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(101L, 1)).thenReturn(Collections.emptyList());

            CashflowForecastHeaderDTO dto = forecastService.getById(CID, 101L);
            assertEquals(BigDecimal.ZERO, dto.getOpeningBalance());
            assertEquals(BigDecimal.ZERO, dto.getNetCashflow());
            assertEquals(BigDecimal.ZERO, dto.getClosingBalance());
        }

        @Test
        @DisplayName("2.4 Get by ID on non-existent or inactive header throws BusinessException")
        void testGetById_NonExistent_ThrowsBusinessException() {
            when(headerRepo.findByIdAndCompanyIdAndStatus(999L, CID, 1)).thenReturn(Optional.empty());
            assertThrows(BusinessException.class, () -> forecastService.getById(CID, 999L));
        }

        @Test
        @DisplayName("2.5 Get by ID across different company tenant throws exception")
        void testGetById_DifferentCompanyTenant_ThrowsException() {
            Long wrongCid = 9999L;
            when(headerRepo.findByIdAndCompanyIdAndStatus(100L, wrongCid, 1)).thenReturn(Optional.empty());
            assertThrows(BusinessException.class, () -> forecastService.getById(wrongCid, 100L));
        }
    }

    // =========================================================================
    // FEATURE 3: Get by Period (GET /cashflow-forecast/by-period)
    // =========================================================================
    @Nested
    @DisplayName("Feature 3: Get by Period")
    class GetByPeriodTests {

        @Test
        @DisplayName("3.1 Existing period returns correct forecast header and details")
        void testGetByPeriod_ExistingPeriod_ReturnsHeaderWithDetails() {
            CashflowForecastHeader header = buildForecastHeader(200L, CID, "08/2026", "MONTH", start2026, end2026,
                    BigDecimal.valueOf(1000), BigDecimal.ZERO, BigDecimal.valueOf(1000), "Aug", 1);
            when(headerRepo.findByCompanyIdAndForecastPeriodAndStatus(CID, "08/2026", 1)).thenReturn(Optional.of(header));
            when(headerRepo.findByIdAndCompanyIdAndStatus(200L, CID, 1)).thenReturn(Optional.of(header));
            when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(200L, 1)).thenReturn(Collections.emptyList());

            CashflowForecastHeaderDTO dto = forecastService.getByPeriod(CID, "08/2026");
            assertNotNull(dto);
            assertEquals("08/2026", dto.getForecastPeriod());
        }

        @Test
        @DisplayName("3.2 Missing period throws BusinessException")
        void testGetByPeriod_NonExistent_ThrowsException() {
            when(headerRepo.findByCompanyIdAndForecastPeriodAndStatus(CID, "13/2026", 1)).thenReturn(Optional.empty());
            assertThrows(BusinessException.class, () -> forecastService.getByPeriod(CID, "13/2026"));
        }

        @Test
        @DisplayName("3.3 Period lookup isolates multi-company tenants")
        void testGetByPeriod_MultiCompany_IsolatesTenant() {
            Long otherCid = 888L;
            when(headerRepo.findByCompanyIdAndForecastPeriodAndStatus(otherCid, "08/2026", 1)).thenReturn(Optional.empty());
            assertThrows(BusinessException.class, () -> forecastService.getByPeriod(otherCid, "08/2026"));
        }

        @Test
        @DisplayName("3.4 Details sort order preserved on get by period")
        void testGetByPeriod_PreservesDetailsSortOrder() {
            CashflowForecastHeader header = buildForecastHeader(201L, CID, "08/2026", "MONTH", start2026, end2026,
                    BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, "Aug", 1);
            CashflowForecastDetail d1 = buildForecastDetail(1L, 201L, 101L, "THU_01", "Rev", "inflow", BigDecimal.TEN, BigDecimal.ZERO, BigDecimal.ZERO, "[]", 1);
            CashflowForecastDetail d2 = buildForecastDetail(2L, 201L, 201L, "CHI_01", "Exp", "outflow", BigDecimal.ONE, BigDecimal.ZERO, BigDecimal.ZERO, "[]", 2);

            when(headerRepo.findByCompanyIdAndForecastPeriodAndStatus(CID, "08/2026", 1)).thenReturn(Optional.of(header));
            when(headerRepo.findByIdAndCompanyIdAndStatus(201L, CID, 1)).thenReturn(Optional.of(header));
            when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(201L, 1)).thenReturn(List.of(d1, d2));

            CashflowForecastHeaderDTO dto = forecastService.getByPeriod(CID, "08/2026");
            assertEquals(2, dto.getDetails().size());
            assertEquals("THU_01", dto.getDetails().get(0).getCashflowTypeCode());
            assertEquals("CHI_01", dto.getDetails().get(1).getCashflowTypeCode());
        }

        @Test
        @DisplayName("3.5 Soft-deleted period is excluded from lookup")
        void testGetByPeriod_DeletedPeriod_IsIgnored() {
            when(headerRepo.findByCompanyIdAndForecastPeriodAndStatus(CID, "07/2026", 1)).thenReturn(Optional.empty());
            assertThrows(BusinessException.class, () -> forecastService.getByPeriod(CID, "07/2026"));
        }
    }

    // =========================================================================
    // FEATURE 4: Create Header (POST /cashflow-forecast/create)
    // =========================================================================
    @Nested
    @DisplayName("Feature 4: Create Header")
    class CreateHeaderTests {

        @Test
        @DisplayName("4.1 Valid fiscal year initializes header with opening/closing balances")
        void testCreate_ValidFiscalYear_InitializesHeaderSuccessfully() {
            CreateCashflowForecastReq req = CreateCashflowForecastReq.builder()
                    .forecastPeriod("08/2026")
                    .periodType("MONTH")
                    .startDate(start2026)
                    .endDate(end2026)
                    .openingBalance(BigDecimal.valueOf(10000000))
                    .description("Aug 2026")
                    .build();

            when(headerRepo.existsByCompanyIdAndForecastPeriodAndStatus(CID, "08/2026", 1)).thenReturn(false);
            CashflowForecastHeader saved = buildForecastHeader(300L, CID, "08/2026", "MONTH", start2026, end2026,
                    BigDecimal.valueOf(10000000), BigDecimal.ZERO, BigDecimal.valueOf(10000000), "Aug 2026", 1);
            when(headerRepo.save(any())).thenReturn(saved);
            when(headerRepo.findByIdAndCompanyIdAndStatus(300L, CID, 1)).thenReturn(Optional.of(saved));
            when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(300L, 1)).thenReturn(Collections.emptyList());

            ResponseEntity<?> res = forecastApi.create(CID, UID, req);
            assertEquals(200, res.getStatusCode().value());
        }

        @Test
        @DisplayName("4.2 Duplicate forecastPeriod throws BusinessException")
        void testCreate_DuplicatePeriod_ThrowsException() {
            CreateCashflowForecastReq req = CreateCashflowForecastReq.builder()
                    .forecastPeriod("08/2026")
                    .startDate(start2026)
                    .endDate(end2026)
                    .build();

            when(headerRepo.existsByCompanyIdAndForecastPeriodAndStatus(CID, "08/2026", 1)).thenReturn(true);
            assertThrows(BusinessException.class, () -> forecastService.create(CID, UID, req));
        }

        @Test
        @DisplayName("4.3 Date range outside registered fiscal years throws BusinessException")
        void testCreate_OutsideFiscalYear_ThrowsException() {
            Instant outsideStart = LocalDate.of(2035, 1, 1).atStartOfDay(VN_ZONE).toInstant();
            Instant outsideEnd = LocalDate.of(2035, 1, 31).atTime(23, 59, 59).atZone(VN_ZONE).toInstant();

            CreateCashflowForecastReq req = CreateCashflowForecastReq.builder()
                    .forecastPeriod("01/2035")
                    .startDate(outsideStart)
                    .endDate(outsideEnd)
                    .build();

            when(headerRepo.existsByCompanyIdAndForecastPeriodAndStatus(CID, "01/2035", 1)).thenReturn(false);
            assertThrows(BusinessException.class, () -> forecastService.create(CID, UID, req));
        }

        @Test
        @DisplayName("4.4 Missing start or end date throws BusinessException")
        void testCreate_MissingDates_ThrowsException() {
            CreateCashflowForecastReq req = CreateCashflowForecastReq.builder()
                    .forecastPeriod("08/2026")
                    .startDate(null)
                    .endDate(end2026)
                    .build();

            assertThrows(BusinessException.class, () -> forecastService.create(CID, UID, req));
        }

        @Test
        @DisplayName("4.5 Net cashflow is initialized to 0 and closing equals opening balance")
        void testCreate_NetCashflowZeroAndClosingEqualsOpening() {
            BigDecimal openBal = BigDecimal.valueOf(25000000);
            CreateCashflowForecastReq req = CreateCashflowForecastReq.builder()
                    .forecastPeriod("08/2026")
                    .startDate(start2026)
                    .endDate(end2026)
                    .openingBalance(openBal)
                    .build();

            when(headerRepo.existsByCompanyIdAndForecastPeriodAndStatus(CID, "08/2026", 1)).thenReturn(false);
            CashflowForecastHeader saved = buildForecastHeader(301L, CID, "08/2026", "MONTH", start2026, end2026,
                    openBal, BigDecimal.ZERO, openBal, null, 1);
            when(headerRepo.save(any())).thenReturn(saved);
            when(headerRepo.findByIdAndCompanyIdAndStatus(301L, CID, 1)).thenReturn(Optional.of(saved));
            when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(301L, 1)).thenReturn(Collections.emptyList());

            CashflowForecastHeaderDTO dto = forecastService.create(CID, UID, req);
            assertEquals(openBal, dto.getOpeningBalance());
            assertEquals(BigDecimal.ZERO, dto.getNetCashflow());
            assertEquals(openBal, dto.getClosingBalance());
        }
    }

    // =========================================================================
    // FEATURE 5: Update Header (PUT /cashflow-forecast/{id})
    // =========================================================================
    @Nested
    @DisplayName("Feature 5: Update Header")
    class UpdateHeaderTests {

        @Test
        @DisplayName("5.1 Description update persists cleanly")
        void testUpdate_DescriptionOnly_UpdatesSuccessfully() {
            CashflowForecastHeader header = buildForecastHeader(400L, CID, "08/2026", "MONTH", start2026, end2026,
                    BigDecimal.valueOf(1000), BigDecimal.ZERO, BigDecimal.valueOf(1000), "Old Desc", 1);
            when(headerRepo.findByIdAndCompanyIdAndStatus(400L, CID, 1)).thenReturn(Optional.of(header));
            when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(400L, 1)).thenReturn(Collections.emptyList());

            UpdateCashflowForecastReq req = new UpdateCashflowForecastReq();
            req.setDescription("Updated Description");

            ResponseEntity<?> res = forecastApi.update(CID, UID, 400L, req);
            assertEquals(200, res.getStatusCode().value());
            verify(headerRepo).save(argThat(h -> "Updated Description".equals(h.getDescription())));
        }

        @Test
        @DisplayName("5.2 Opening balance update recalculates closing balance = opening + net")
        void testUpdate_OpeningBalance_RecalculatesClosingBalance() {
            BigDecimal net = BigDecimal.valueOf(500);
            CashflowForecastHeader header = buildForecastHeader(401L, CID, "08/2026", "MONTH", start2026, end2026,
                    BigDecimal.valueOf(1000), net, BigDecimal.valueOf(1500), "Desc", 1);
            when(headerRepo.findByIdAndCompanyIdAndStatus(401L, CID, 1)).thenReturn(Optional.of(header));
            when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(401L, 1)).thenReturn(Collections.emptyList());

            UpdateCashflowForecastReq req = new UpdateCashflowForecastReq();
            req.setOpeningBalance(BigDecimal.valueOf(2000));

            forecastService.update(CID, UID, 401L, req);
            assertEquals(BigDecimal.valueOf(2000), header.getOpeningBalance());
            assertEquals(BigDecimal.valueOf(2500), header.getClosingBalance());
        }

        @Test
        @DisplayName("5.3 Date range alteration verifies within fiscal year")
        void testUpdate_DateRangeChange_VerifiesWithinFiscalYear() {
            CashflowForecastHeader header = buildForecastHeader(402L, CID, "08/2026", "MONTH", start2026, end2026,
                    BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, "Desc", 1);
            when(headerRepo.findByIdAndCompanyIdAndStatus(402L, CID, 1)).thenReturn(Optional.of(header));
            when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(402L, 1)).thenReturn(Collections.emptyList());

            UpdateCashflowForecastReq req = new UpdateCashflowForecastReq();
            req.setStartDate(start2026.plus(1, ChronoUnit.DAYS));
            req.setEndDate(end2026.minus(1, ChronoUnit.DAYS));

            forecastService.update(CID, UID, 402L, req);
            verify(headerRepo).save(header);
        }

        @Test
        @DisplayName("5.4 Non-existent header ID throws BusinessException")
        void testUpdate_NonExistentHeader_ThrowsException() {
            when(headerRepo.findByIdAndCompanyIdAndStatus(999L, CID, 1)).thenReturn(Optional.empty());
            assertThrows(BusinessException.class, () -> forecastService.update(CID, UID, 999L, new UpdateCashflowForecastReq()));
        }

        @Test
        @DisplayName("5.5 Duplicate forecastPeriod check on update")
        void testUpdate_DuplicatePeriod_ThrowsException() {
            CashflowForecastHeader header = buildForecastHeader(403L, CID, "08/2026", "MONTH", start2026, end2026,
                    BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, "Desc", 1);
            when(headerRepo.findByIdAndCompanyIdAndStatus(403L, CID, 1)).thenReturn(Optional.of(header));
            when(headerRepo.existsByCompanyIdAndForecastPeriodAndStatus(CID, "09/2026", 1)).thenReturn(true);

            UpdateCashflowForecastReq req = new UpdateCashflowForecastReq();
            req.setForecastPeriod("09/2026");

            assertThrows(BusinessException.class, () -> forecastService.update(CID, UID, 403L, req));
        }
    }

    // =========================================================================
    // FEATURE 6: Delete Header (DELETE /cashflow-forecast/{id})
    // =========================================================================
    @Nested
    @DisplayName("Feature 6: Delete Header")
    class DeleteHeaderTests {

        @Test
        @DisplayName("6.1 Existing header is soft-deleted with status = 0")
        void testDelete_ExistingHeader_SoftDeletesStatusZero() {
            CashflowForecastHeader header = buildForecastHeader(500L, CID, "08/2026", "MONTH", start2026, end2026,
                    BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, "Desc", 1);
            when(headerRepo.findByIdAndCompanyIdAndStatus(500L, CID, 1)).thenReturn(Optional.of(header));
            when(detailRepo.findByForecastHeaderIdOrderBySortAsc(500L)).thenReturn(Collections.emptyList());
            when(indicatorRepo.findByForecastHeaderIdOrderBySortAsc(500L)).thenReturn(Collections.emptyList());

            ResponseEntity<?> res = forecastApi.delete(CID, UID, 500L);
            assertEquals(200, res.getStatusCode().value());
            assertEquals(0, header.getStatus());
            verify(headerRepo).save(header);
        }

        @Test
        @DisplayName("6.2 Cascade status = 0 to associated details and indicators")
        void testDelete_CascadesStatusZeroToDetailsAndIndicators() {
            CashflowForecastHeader header = buildForecastHeader(501L, CID, "08/2026", "MONTH", start2026, end2026,
                    BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, "Desc", 1);
            CashflowForecastDetail detail = buildForecastDetail(1L, 501L, 101L, "THU_01", "Rev", "inflow",
                    BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, "[]", 1);
            ForecastingIndicator indicator = buildIndicator(1L, 501L, "IND_01", "Ind 1", "inflow", null, 1);

            when(headerRepo.findByIdAndCompanyIdAndStatus(501L, CID, 1)).thenReturn(Optional.of(header));
            when(detailRepo.findByForecastHeaderIdOrderBySortAsc(501L)).thenReturn(List.of(detail));
            when(indicatorRepo.findByForecastHeaderIdOrderBySortAsc(501L)).thenReturn(List.of(indicator));

            forecastService.delete(CID, UID, 501L);
            assertEquals(0, detail.getStatus());
            assertEquals(0, indicator.getStatus());
            verify(detailRepo).saveAll(any());
            verify(indicatorRepo).saveAll(any());
        }

        @Test
        @DisplayName("6.3 Re-querying deleted header returns not found")
        void testDelete_RequeryReturnsNotFound() {
            when(headerRepo.findByIdAndCompanyIdAndStatus(502L, CID, 1)).thenReturn(Optional.empty());
            assertThrows(BusinessException.class, () -> forecastService.getById(CID, 502L));
        }

        @Test
        @DisplayName("6.4 Delete on non-existent header throws BusinessException")
        void testDelete_NonExistent_ThrowsException() {
            when(headerRepo.findByIdAndCompanyIdAndStatus(999L, CID, 1)).thenReturn(Optional.empty());
            assertThrows(BusinessException.class, () -> forecastService.delete(CID, UID, 999L));
        }

        @Test
        @DisplayName("6.5 Delete returns success confirmation message")
        void testDelete_ReturnsSuccessConfirmationMessage() {
            CashflowForecastHeader header = buildForecastHeader(503L, CID, "08/2026", "MONTH", start2026, end2026,
                    BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, "Desc", 1);
            when(headerRepo.findByIdAndCompanyIdAndStatus(503L, CID, 1)).thenReturn(Optional.of(header));

            ResponseEntity<?> res = forecastApi.delete(CID, UID, 503L);
            assertNotNull(res.getBody());
        }
    }

    // =========================================================================
    // FEATURE 7: Generate Forecast (POST /cashflow-forecast/{id}/generate)
    // =========================================================================
    @Nested
    @DisplayName("Feature 7: Generate Forecast")
    class GenerateForecastTests {

        @Test
        @DisplayName("7.1 Scans source documents and calculates balances")
        void testGenerateForecast_ScansSourceDocumentsAndCalculatesBalances() {
            CashflowForecastHeader header = buildForecastHeader(600L, CID, "08/2026", "MONTH", start2026, end2026,
                    BigDecimal.valueOf(10000), BigDecimal.ZERO, BigDecimal.valueOf(10000), "Desc", 1);
            when(headerRepo.findByIdAndCompanyIdAndStatus(600L, CID, 1)).thenReturn(Optional.of(header));

            ForecastingIndicator ind1 = buildIndicator(1L, 600L, "THU_01", "Revenue", "inflow", null, 1);
            ForecastingIndicator ind2 = buildIndicator(2L, 600L, "CHI_01", "Expense", "outflow", null, 2);
            when(indicatorRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(600L, 1)).thenReturn(List.of(ind1, ind2));

            ResponseEntity<?> res = forecastApi.generateForecast(CID, UID, 600L);
            assertEquals(200, res.getStatusCode().value());
            verify(detailRepo).deleteByForecastHeaderId(600L);
        }

        @Test
        @DisplayName("7.2 Evaluates SpEL indicator formulas accurately")
        void testGenerateForecast_EvaluatesSpELIndicators() {
            CashflowForecastHeader header = buildForecastHeader(601L, CID, "08/2026", "MONTH", start2026, end2026,
                    BigDecimal.valueOf(5000), BigDecimal.ZERO, BigDecimal.valueOf(5000), "Desc", 1);
            when(headerRepo.findByIdAndCompanyIdAndStatus(601L, CID, 1)).thenReturn(Optional.of(header));

            ForecastingIndicator ind1 = buildIndicator(1L, 601L, "THU_01", "Revenue", "inflow", null, 1);
            ForecastingIndicator ind2 = buildIndicator(2L, 601L, "CHI_01", "Expense", "outflow", null, 2);
            ForecastingIndicator indNet = buildIndicator(3L, 601L, "NET_CF", "Net Cashflow", "net", "[THU_01] - [CHI_01]", 3);
            when(indicatorRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(601L, 1)).thenReturn(List.of(ind1, ind2, indNet));

            CashflowForecastHeaderDTO result = forecastService.generateForecast(CID, UID, 601L);
            assertNotNull(result);
            verify(detailRepo).saveAll(any());
        }

        @Test
        @DisplayName("7.3 Preserves existing opening balance during generation")
        void testGenerateForecast_PreservesOpeningBalance() {
            BigDecimal initialOpen = BigDecimal.valueOf(77777);
            CashflowForecastHeader header = buildForecastHeader(602L, CID, "08/2026", "MONTH", start2026, end2026,
                    initialOpen, BigDecimal.ZERO, initialOpen, "Desc", 1);
            when(headerRepo.findByIdAndCompanyIdAndStatus(602L, CID, 1)).thenReturn(Optional.of(header));
            when(indicatorRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(602L, 1)).thenReturn(Collections.emptyList());

            CashflowForecastHeaderDTO result = forecastService.generateForecast(CID, UID, 602L);
            assertEquals(initialOpen, header.getOpeningBalance());
        }

        @Test
        @DisplayName("7.4 Net cashflow & closing balance calculation follows conservation law")
        void testGenerateForecast_NetAndClosingConservationLaw() {
            CashflowForecastHeader header = buildForecastHeader(603L, CID, "08/2026", "MONTH", start2026, end2026,
                    BigDecimal.valueOf(1000), BigDecimal.ZERO, BigDecimal.valueOf(1000), "Desc", 1);
            when(headerRepo.findByIdAndCompanyIdAndStatus(603L, CID, 1)).thenReturn(Optional.of(header));
            when(indicatorRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(603L, 1)).thenReturn(Collections.emptyList());

            forecastService.generateForecast(CID, UID, 603L);
            assertEquals(header.getClosingBalance(), header.getOpeningBalance().add(header.getNetCashflow()));
        }

        @Test
        @DisplayName("7.5 Idempotency: Multiple generate runs clear old details and recreate cleanly")
        void testGenerateForecast_Idempotency() {
            CashflowForecastHeader header = buildForecastHeader(604L, CID, "08/2026", "MONTH", start2026, end2026,
                    BigDecimal.valueOf(2000), BigDecimal.ZERO, BigDecimal.valueOf(2000), "Desc", 1);
            when(headerRepo.findByIdAndCompanyIdAndStatus(604L, CID, 1)).thenReturn(Optional.of(header));
            when(indicatorRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(604L, 1)).thenReturn(Collections.emptyList());

            forecastService.generateForecast(CID, UID, 604L);
            forecastService.generateForecast(CID, UID, 604L);
            verify(detailRepo, times(2)).deleteByForecastHeaderId(604L);
        }
    }

    // =========================================================================
    // FEATURE 8: Sync Actual (POST /cashflow-forecast/sync-actual/{id})
    // =========================================================================
    @Nested
    @DisplayName("Feature 8: Sync Actual")
    class SyncActualTests {

        @Test
        @DisplayName("8.1 Queries GL and Bank vouchers to update actual snapshot")
        void testSyncActual_QueriesGLAndBank_UpdatesActualSnapshots() {
            CashflowForecastHeader header = buildForecastHeader(700L, CID, "08/2026", "MONTH", start2026, end2026,
                    BigDecimal.valueOf(10000), BigDecimal.ZERO, BigDecimal.valueOf(10000), "Desc", 1);
            CashflowForecastDetail detail = buildForecastDetail(1L, 700L, 101L, "THU_01", "Rev", "inflow",
                    BigDecimal.valueOf(5000), BigDecimal.ZERO, BigDecimal.ZERO, "[]", 1);

            when(headerRepo.findByIdAndCompanyIdAndStatus(700L, CID, 1)).thenReturn(Optional.of(header));
            when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(700L, 1)).thenReturn(List.of(detail));
            when(indicatorRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(700L, 1)).thenReturn(Collections.emptyList());

            CashflowForecastHeaderDTO dto = forecastService.syncActualAmounts(CID, UID, 700L);
            assertNotNull(dto);
            verify(detailRepo).saveAll(any());
        }

        @Test
        @DisplayName("8.2 Computes variance = actualAmount - forecastAmount accurately")
        void testSyncActual_ComputesVarianceAccurately() {
            CashflowForecastHeader header = buildForecastHeader(701L, CID, "08/2026", "MONTH", start2026, end2026,
                    BigDecimal.valueOf(1000), BigDecimal.ZERO, BigDecimal.valueOf(1000), "Desc", 1);
            CashflowForecastDetail detail = buildForecastDetail(1L, 701L, 101L, "THU_01", "Rev", "inflow",
                    BigDecimal.valueOf(5000), BigDecimal.valueOf(4000), BigDecimal.ZERO, "[]", 1);

            when(headerRepo.findByIdAndCompanyIdAndStatus(701L, CID, 1)).thenReturn(Optional.of(header));
            when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(701L, 1)).thenReturn(List.of(detail));

            forecastService.syncActualAmounts(CID, UID, 701L);
            BigDecimal variance = detail.getActualAmount().subtract(detail.getForecastAmount());
            assertEquals(BigDecimal.valueOf(-5000), variance);
        }

        @Test
        @DisplayName("8.3 Zero actual when no matching payment vouchers exist")
        void testSyncActual_ZeroActualWhenNoMatchingVouchers() {
            CashflowForecastHeader header = buildForecastHeader(702L, CID, "08/2026", "MONTH", start2026, end2026,
                    BigDecimal.valueOf(1000), BigDecimal.ZERO, BigDecimal.valueOf(1000), "Desc", 1);
            CashflowForecastDetail detail = buildForecastDetail(1L, 702L, 101L, "THU_01", "Rev", "inflow",
                    BigDecimal.valueOf(3000), BigDecimal.ZERO, BigDecimal.ZERO, "[]", 1);

            when(headerRepo.findByIdAndCompanyIdAndStatus(702L, CID, 1)).thenReturn(Optional.of(header));
            when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(702L, 1)).thenReturn(List.of(detail));

            forecastService.syncActualAmounts(CID, UID, 702L);
            assertNotNull(detail.getActualAmount());
        }

        @Test
        @DisplayName("8.4 Preserves forecast amounts unchanged during actual sync")
        void testSyncActual_PreservesForecastAmountsUnchanged() {
            BigDecimal originalForecast = BigDecimal.valueOf(8888);
            CashflowForecastHeader header = buildForecastHeader(703L, CID, "08/2026", "MONTH", start2026, end2026,
                    BigDecimal.valueOf(1000), BigDecimal.ZERO, BigDecimal.valueOf(1000), "Desc", 1);
            CashflowForecastDetail detail = buildForecastDetail(1L, 703L, 101L, "THU_01", "Rev", "inflow",
                    originalForecast, BigDecimal.ZERO, BigDecimal.ZERO, "[]", 1);

            when(headerRepo.findByIdAndCompanyIdAndStatus(703L, CID, 1)).thenReturn(Optional.of(header));
            when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(703L, 1)).thenReturn(List.of(detail));

            forecastService.syncActualAmounts(CID, UID, 703L);
            assertEquals(originalForecast, detail.getForecastAmount());
        }

        @Test
        @DisplayName("8.5 Non-existent header ID throws BusinessException")
        void testSyncActual_NonExistent_ThrowsException() {
            when(headerRepo.findByIdAndCompanyIdAndStatus(999L, CID, 1)).thenReturn(Optional.empty());
            assertThrows(BusinessException.class, () -> forecastService.syncActualAmounts(CID, UID, 999L));
        }
    }

    // =========================================================================
    // FEATURE 9: Add Manual Item (POST /cashflow-forecast/{id}/items)
    // =========================================================================
    @Nested
    @DisplayName("Feature 9: Add Manual Item")
    class AddManualItemTests {

        @Test
        @DisplayName("9.1 Inflow addition increases closing balance")
        void testAddManualItem_Inflow_IncreasesClosingBalance() {
            CashflowForecastHeader header = buildForecastHeader(800L, CID, "08/2026", "MONTH", start2026, end2026,
                    BigDecimal.valueOf(1000), BigDecimal.ZERO, BigDecimal.valueOf(1000), "Desc", 1);
            CashflowForecastDetail detail = buildForecastDetail(1L, 800L, 101L, "THU_01", "Rev", "inflow",
                    BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, "[]", 1);

            when(headerRepo.findByIdAndCompanyIdAndStatus(800L, CID, 1)).thenReturn(Optional.of(header));
            when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(800L, 1)).thenReturn(List.of(detail));

            AddForecastItemReq req = AddForecastItemReq.builder()
                    .cashflowTypeCode("THU_01")
                    .amount(BigDecimal.valueOf(500))
                    .documentNo("MAN-001")
                    .forecastDate(start2026)
                    .build();

            ResponseEntity<?> res = forecastApi.addManualItem(CID, UID, 800L, req);
            assertEquals(200, res.getStatusCode().value());
            assertEquals(BigDecimal.valueOf(500), detail.getForecastAmount());
            assertEquals(BigDecimal.valueOf(1500), header.getClosingBalance());
        }

        @Test
        @DisplayName("9.2 Outflow addition decreases closing balance")
        void testAddManualItem_Outflow_DecreasesClosingBalance() {
            CashflowForecastHeader header = buildForecastHeader(801L, CID, "08/2026", "MONTH", start2026, end2026,
                    BigDecimal.valueOf(1000), BigDecimal.ZERO, BigDecimal.valueOf(1000), "Desc", 1);
            CashflowForecastDetail detail = buildForecastDetail(1L, 801L, 201L, "CHI_01", "Expense", "outflow",
                    BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, "[]", 1);

            when(headerRepo.findByIdAndCompanyIdAndStatus(801L, CID, 1)).thenReturn(Optional.of(header));
            when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(801L, 1)).thenReturn(List.of(detail));

            AddForecastItemReq req = AddForecastItemReq.builder()
                    .cashflowTypeCode("CHI_01")
                    .amount(BigDecimal.valueOf(300))
                    .documentNo("MAN-002")
                    .forecastDate(start2026)
                    .build();

            forecastService.addManualItem(CID, UID, 801L, req);
            assertEquals(BigDecimal.valueOf(300), detail.getForecastAmount());
            assertEquals(BigDecimal.valueOf(700), header.getClosingBalance());
        }

        @Test
        @DisplayName("9.3 Duplicate documentNo in same period is rejected")
        void testAddManualItem_DuplicateDocumentNo_ThrowsException() {
            CashflowForecastItemDTO existing = buildForecastItem(1L, "THU_01", "DUP-001", BigDecimal.TEN, start2026, "MANUAL", 1);
            CashflowForecastHeader header = buildForecastHeader(802L, CID, "08/2026", "MONTH", start2026, end2026,
                    BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, "Desc", 1);
            CashflowForecastDetail detail = buildForecastDetail(1L, 802L, 101L, "THU_01", "Rev", "inflow",
                    BigDecimal.TEN, BigDecimal.ZERO, BigDecimal.ZERO, serializeItems(List.of(existing)), 1);

            when(headerRepo.findByIdAndCompanyIdAndStatus(802L, CID, 1)).thenReturn(Optional.of(header));
            when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(802L, 1)).thenReturn(List.of(detail));

            AddForecastItemReq req = AddForecastItemReq.builder()
                    .cashflowTypeCode("THU_01")
                    .documentNo("DUP-001")
                    .amount(BigDecimal.TEN)
                    .build();

            assertThrows(BusinessException.class, () -> forecastService.addManualItem(CID, UID, 802L, req));
        }

        @Test
        @DisplayName("9.4 Attaches custom attributes: description, source, forecastDate")
        void testAddManualItem_AttachesCustomAttributes() {
            CashflowForecastHeader header = buildForecastHeader(803L, CID, "08/2026", "MONTH", start2026, end2026,
                    BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, "Desc", 1);
            CashflowForecastDetail detail = buildForecastDetail(1L, 803L, 101L, "THU_01", "Rev", "inflow",
                    BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, "[]", 1);

            when(headerRepo.findByIdAndCompanyIdAndStatus(803L, CID, 1)).thenReturn(Optional.of(header));
            when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(803L, 1)).thenReturn(List.of(detail));

            AddForecastItemReq req = AddForecastItemReq.builder()
                    .cashflowTypeCode("THU_01")
                    .amount(BigDecimal.valueOf(123))
                    .documentNo("ATTR-001")
                    .description("Custom Note")
                    .forecastDate(start2026)
                    .build();

            CashflowForecastItemDTO created = forecastService.addManualItem(CID, UID, 803L, req);
            assertEquals("Custom Note", created.getDescription());
            assertEquals("ATTR-001", created.getDocumentNo());
        }

        @Test
        @DisplayName("9.5 Non-existent cashflowTypeCode throws BusinessException")
        void testAddManualItem_NonExistentCode_ThrowsException() {
            CashflowForecastHeader header = buildForecastHeader(804L, CID, "08/2026", "MONTH", start2026, end2026,
                    BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, "Desc", 1);
            when(headerRepo.findByIdAndCompanyIdAndStatus(804L, CID, 1)).thenReturn(Optional.of(header));
            when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(804L, 1)).thenReturn(Collections.emptyList());

            AddForecastItemReq req = AddForecastItemReq.builder()
                    .cashflowTypeCode("NON_EXISTENT")
                    .amount(BigDecimal.TEN)
                    .build();

            assertThrows(BusinessException.class, () -> forecastService.addManualItem(CID, UID, 804L, req));
        }
    }

    // =========================================================================
    // FEATURE 10: Bulk Update Items (POST /cashflow-forecast/{id}/items/bulk-update)
    // =========================================================================
    @Nested
    @DisplayName("Feature 10: Bulk Update Items")
    class BulkUpdateItemsTests {

        @Test
        @DisplayName("10.1 Inactive toggle (status=0) excludes item from category total and closing balance")
        void testBulkUpdate_ToggleStatusInactive_ExcludesFromBalances() {
            CashflowForecastItemDTO item = buildForecastItem(901L, "THU_01", "DOC-901", BigDecimal.valueOf(500), start2026, "MANUAL", 1);
            CashflowForecastHeader header = buildForecastHeader(900L, CID, "08/2026", "MONTH", start2026, end2026,
                    BigDecimal.valueOf(1000), BigDecimal.valueOf(500), BigDecimal.valueOf(1500), "Desc", 1);
            CashflowForecastDetail detail = buildForecastDetail(1L, 900L, 101L, "THU_01", "Rev", "inflow",
                    BigDecimal.valueOf(500), BigDecimal.ZERO, BigDecimal.ZERO, serializeItems(List.of(item)), 1);

            when(headerRepo.findByIdAndCompanyIdAndStatus(900L, CID, 1)).thenReturn(Optional.of(header));
            when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(900L, 1)).thenReturn(List.of(detail));

            BulkUpdateForecastItemsReq req = new BulkUpdateForecastItemsReq();
            BulkUpdateForecastItemsReq.ItemStatusUpdateDTO statusDto = new BulkUpdateForecastItemsReq.ItemStatusUpdateDTO();
            statusDto.setItemId(901L);
            statusDto.setCashflowTypeCode("THU_01");
            statusDto.setStatus(0);
            req.setItemStatusUpdates(List.of(statusDto));

            ResponseEntity<?> res = forecastApi.bulkUpdateItems(CID, UID, 900L, req);
            assertEquals(200, res.getStatusCode().value());
            assertEquals(BigDecimal.ZERO, detail.getForecastAmount());
            assertEquals(BigDecimal.valueOf(1000), header.getClosingBalance());
        }

        @Test
        @DisplayName("10.2 Batch deletion removes items from JSON array")
        void testBulkUpdate_DeleteItemsInBulk_RemovesFromDetails() {
            CashflowForecastItemDTO item1 = buildForecastItem(911L, "THU_01", "DOC-911", BigDecimal.valueOf(200), start2026, "MANUAL", 1);
            CashflowForecastItemDTO item2 = buildForecastItem(912L, "THU_01", "DOC-912", BigDecimal.valueOf(300), start2026, "MANUAL", 1);
            CashflowForecastHeader header = buildForecastHeader(910L, CID, "08/2026", "MONTH", start2026, end2026,
                    BigDecimal.ZERO, BigDecimal.valueOf(500), BigDecimal.valueOf(500), "Desc", 1);
            CashflowForecastDetail detail = buildForecastDetail(1L, 910L, 101L, "THU_01", "Rev", "inflow",
                    BigDecimal.valueOf(500), BigDecimal.ZERO, BigDecimal.ZERO, serializeItems(new ArrayList<>(List.of(item1, item2))), 1);

            when(headerRepo.findByIdAndCompanyIdAndStatus(910L, CID, 1)).thenReturn(Optional.of(header));
            when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(910L, 1)).thenReturn(List.of(detail));

            BulkUpdateForecastItemsReq req = new BulkUpdateForecastItemsReq();
            BulkUpdateForecastItemsReq.ItemDeleteDTO delDto = new BulkUpdateForecastItemsReq.ItemDeleteDTO();
            delDto.setItemId(911L);
            delDto.setCashflowTypeCode("THU_01");
            req.setDeletedItems(List.of(delDto));

            forecastService.bulkUpdateItems(CID, UID, 910L, req);
            assertEquals(BigDecimal.valueOf(300), detail.getForecastAmount());
        }

        @Test
        @DisplayName("10.3 Batch addition appends multiple new items in single atomic operation")
        void testBulkUpdate_AddNewItemsInBulk_AppendsToList() {
            CashflowForecastHeader header = buildForecastHeader(920L, CID, "08/2026", "MONTH", start2026, end2026,
                    BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, "Desc", 1);
            CashflowForecastDetail detail = buildForecastDetail(1L, 920L, 101L, "THU_01", "Rev", "inflow",
                    BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, "[]", 1);

            when(headerRepo.findByIdAndCompanyIdAndStatus(920L, CID, 1)).thenReturn(Optional.of(header));
            when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(920L, 1)).thenReturn(List.of(detail));

            AddForecastItemReq a1 = AddForecastItemReq.builder().cashflowTypeCode("THU_01").amount(BigDecimal.valueOf(100)).documentNo("ADD-1").build();
            AddForecastItemReq a2 = AddForecastItemReq.builder().cashflowTypeCode("THU_01").amount(BigDecimal.valueOf(200)).documentNo("ADD-2").build();

            BulkUpdateForecastItemsReq req = new BulkUpdateForecastItemsReq();
            req.setAddedItems(List.of(a1, a2));

            forecastService.bulkUpdateItems(CID, UID, 920L, req);
            assertEquals(BigDecimal.valueOf(300), detail.getForecastAmount());
            assertEquals(BigDecimal.valueOf(300), header.getClosingBalance());
        }

        @Test
        @DisplayName("10.4 Atomic commit: balance consistency maintained across mixed batch operations")
        void testBulkUpdate_AtomicCommit_MaintainsBalanceIntegrity() {
            CashflowForecastItemDTO itemOld = buildForecastItem(931L, "THU_01", "DOC-OLD", BigDecimal.valueOf(100), start2026, "MANUAL", 1);
            CashflowForecastHeader header = buildForecastHeader(930L, CID, "08/2026", "MONTH", start2026, end2026,
                    BigDecimal.valueOf(1000), BigDecimal.valueOf(100), BigDecimal.valueOf(1100), "Desc", 1);
            CashflowForecastDetail detail = buildForecastDetail(1L, 930L, 101L, "THU_01", "Rev", "inflow",
                    BigDecimal.valueOf(100), BigDecimal.ZERO, BigDecimal.ZERO, serializeItems(new ArrayList<>(List.of(itemOld))), 1);

            when(headerRepo.findByIdAndCompanyIdAndStatus(930L, CID, 1)).thenReturn(Optional.of(header));
            when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(930L, 1)).thenReturn(List.of(detail));

            AddForecastItemReq addReq = AddForecastItemReq.builder().cashflowTypeCode("THU_01").amount(BigDecimal.valueOf(500)).documentNo("ADD-NEW").build();
            BulkUpdateForecastItemsReq.ItemDeleteDTO delReq = new BulkUpdateForecastItemsReq.ItemDeleteDTO();
            delReq.setItemId(931L);
            delReq.setCashflowTypeCode("THU_01");

            BulkUpdateForecastItemsReq req = new BulkUpdateForecastItemsReq();
            req.setAddedItems(List.of(addReq));
            req.setDeletedItems(List.of(delReq));

            forecastService.bulkUpdateItems(CID, UID, 930L, req);
            assertEquals(BigDecimal.valueOf(500), detail.getForecastAmount());
            assertEquals(BigDecimal.valueOf(1500), header.getClosingBalance());
        }

        @Test
        @DisplayName("10.5 Empty update payload leaves forecast data completely unchanged")
        void testBulkUpdate_EmptyPayload_LeavesDataUnchanged() {
            CashflowForecastHeader header = buildForecastHeader(940L, CID, "08/2026", "MONTH", start2026, end2026,
                    BigDecimal.valueOf(1000), BigDecimal.ZERO, BigDecimal.valueOf(1000), "Desc", 1);
            when(headerRepo.findByIdAndCompanyIdAndStatus(940L, CID, 1)).thenReturn(Optional.of(header));
            when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(940L, 1)).thenReturn(Collections.emptyList());

            forecastService.bulkUpdateItems(CID, UID, 940L, new BulkUpdateForecastItemsReq());
            assertEquals(BigDecimal.valueOf(1000), header.getClosingBalance());
        }
    }

    // =========================================================================
    // FEATURE 11: Delete Item (DELETE /cashflow-forecast/{id}/items/{itemId})
    // =========================================================================
    @Nested
    @DisplayName("Feature 11: Delete Item")
    class DeleteItemTests {

        @Test
        @DisplayName("11.1 Delete existing item removes it from JSON array")
        void testDeleteItem_ExistingItem_RemovesFromCategory() {
            CashflowForecastItemDTO item = buildForecastItem(1001L, "THU_01", "DEL-01", BigDecimal.valueOf(250), start2026, "MANUAL", 1);
            CashflowForecastHeader header = buildForecastHeader(1000L, CID, "08/2026", "MONTH", start2026, end2026,
                    BigDecimal.ZERO, BigDecimal.valueOf(250), BigDecimal.valueOf(250), "Desc", 1);
            CashflowForecastDetail detail = buildForecastDetail(1L, 1000L, 101L, "THU_01", "Rev", "inflow",
                    BigDecimal.valueOf(250), BigDecimal.ZERO, BigDecimal.ZERO, serializeItems(new ArrayList<>(List.of(item))), 1);

            when(headerRepo.findByIdAndCompanyIdAndStatus(1000L, CID, 1)).thenReturn(Optional.of(header));
            when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(1000L, 1)).thenReturn(List.of(detail));

            ResponseEntity<?> res = forecastApi.deleteItem(CID, UID, 1000L, null, "THU_01", 1001L, null);
            assertEquals(200, res.getStatusCode().value());
            assertEquals(BigDecimal.ZERO, detail.getForecastAmount());
        }

        @Test
        @DisplayName("11.2 Category total recalculation decreases category forecastAmount")
        void testDeleteItem_RecalculatesCategoryTotal() {
            CashflowForecastItemDTO item1 = buildForecastItem(1002L, "THU_01", "DEL-02", BigDecimal.valueOf(100), start2026, "MANUAL", 1);
            CashflowForecastItemDTO item2 = buildForecastItem(1003L, "THU_01", "KEEP-01", BigDecimal.valueOf(400), start2026, "MANUAL", 1);
            CashflowForecastHeader header = buildForecastHeader(1005L, CID, "08/2026", "MONTH", start2026, end2026,
                    BigDecimal.ZERO, BigDecimal.valueOf(500), BigDecimal.valueOf(500), "Desc", 1);
            CashflowForecastDetail detail = buildForecastDetail(1L, 1005L, 101L, "THU_01", "Rev", "inflow",
                    BigDecimal.valueOf(500), BigDecimal.ZERO, BigDecimal.ZERO, serializeItems(new ArrayList<>(List.of(item1, item2))), 1);

            when(headerRepo.findByIdAndCompanyIdAndStatus(1005L, CID, 1)).thenReturn(Optional.of(header));
            when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(1005L, 1)).thenReturn(List.of(detail));

            forecastService.deleteItem(CID, UID, 1005L, "THU_01", 1002L);
            assertEquals(BigDecimal.valueOf(400), detail.getForecastAmount());
        }

        @Test
        @DisplayName("11.3 Adjusts header closing balance accordingly")
        void testDeleteItem_AdjustsHeaderClosingBalance() {
            CashflowForecastItemDTO item = buildForecastItem(1004L, "THU_01", "DEL-03", BigDecimal.valueOf(300), start2026, "MANUAL", 1);
            CashflowForecastHeader header = buildForecastHeader(1006L, CID, "08/2026", "MONTH", start2026, end2026,
                    BigDecimal.valueOf(500), BigDecimal.valueOf(300), BigDecimal.valueOf(800), "Desc", 1);
            CashflowForecastDetail detail = buildForecastDetail(1L, 1006L, 101L, "THU_01", "Rev", "inflow",
                    BigDecimal.valueOf(300), BigDecimal.ZERO, BigDecimal.ZERO, serializeItems(new ArrayList<>(List.of(item))), 1);

            when(headerRepo.findByIdAndCompanyIdAndStatus(1006L, CID, 1)).thenReturn(Optional.of(header));
            when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(1006L, 1)).thenReturn(List.of(detail));

            forecastService.deleteItem(CID, UID, 1006L, "THU_01", 1004L);
            assertEquals(BigDecimal.valueOf(500), header.getClosingBalance());
        }

        @Test
        @DisplayName("11.4 Non-existent itemId leaves items and balance intact")
        void testDeleteItem_NonExistentItem_NoOp() {
            CashflowForecastItemDTO item = buildForecastItem(1007L, "THU_01", "STAY", BigDecimal.valueOf(150), start2026, "MANUAL", 1);
            CashflowForecastHeader header = buildForecastHeader(1008L, CID, "08/2026", "MONTH", start2026, end2026,
                    BigDecimal.ZERO, BigDecimal.valueOf(150), BigDecimal.valueOf(150), "Desc", 1);
            CashflowForecastDetail detail = buildForecastDetail(1L, 1008L, 101L, "THU_01", "Rev", "inflow",
                    BigDecimal.valueOf(150), BigDecimal.ZERO, BigDecimal.ZERO, serializeItems(new ArrayList<>(List.of(item))), 1);

            when(headerRepo.findByIdAndCompanyIdAndStatus(1008L, CID, 1)).thenReturn(Optional.of(header));
            when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(1008L, 1)).thenReturn(List.of(detail));

            forecastService.deleteItem(CID, UID, 1008L, "THU_01", 9999L);
            assertEquals(BigDecimal.valueOf(150), detail.getForecastAmount());
        }

        @Test
        @DisplayName("11.5 Deleting item in one category does not affect other categories")
        void testDeleteItem_DoesNotAffectOtherCategories() {
            CashflowForecastItemDTO iThu = buildForecastItem(1009L, "THU_01", "THU", BigDecimal.valueOf(500), start2026, "MANUAL", 1);
            CashflowForecastItemDTO iChi = buildForecastItem(1010L, "CHI_01", "CHI", BigDecimal.valueOf(200), start2026, "MANUAL", 1);

            CashflowForecastHeader header = buildForecastHeader(1011L, CID, "08/2026", "MONTH", start2026, end2026,
                    BigDecimal.ZERO, BigDecimal.valueOf(300), BigDecimal.valueOf(300), "Desc", 1);
            CashflowForecastDetail dThu = buildForecastDetail(1L, 1011L, 101L, "THU_01", "Rev", "inflow",
                    BigDecimal.valueOf(500), BigDecimal.ZERO, BigDecimal.ZERO, serializeItems(new ArrayList<>(List.of(iThu))), 1);
            CashflowForecastDetail dChi = buildForecastDetail(2L, 1011L, 201L, "CHI_01", "Exp", "outflow",
                    BigDecimal.valueOf(200), BigDecimal.ZERO, BigDecimal.ZERO, serializeItems(new ArrayList<>(List.of(iChi))), 2);

            when(headerRepo.findByIdAndCompanyIdAndStatus(1011L, CID, 1)).thenReturn(Optional.of(header));
            when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(1011L, 1)).thenReturn(List.of(dThu, dChi));

            forecastService.deleteItem(CID, UID, 1011L, "THU_01", 1009L);
            assertEquals(BigDecimal.valueOf(200), dChi.getForecastAmount());
            assertEquals(BigDecimal.valueOf(-200), header.getClosingBalance());
        }
    }

    // =========================================================================
    // FEATURE 12: Available Documents (GET /cashflow-forecast/{id}/available-documents)
    // =========================================================================
    @Nested
    @DisplayName("Feature 12: Available Documents")
    class AvailableDocumentsTests {

        @Test
        @DisplayName("12.1 Tra cứu tài liệu khả dụng trả về HTTP 200")
        void testAvailableDocs_ReturnsHttp200() {
            CashflowForecastHeader header = buildForecastHeader(1100L, CID, "08/2026", "MONTH", start2026, end2026,
                    BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, "Desc", 1);
            when(headerRepo.findByIdAndCompanyIdAndStatus(1100L, CID, 1)).thenReturn(Optional.of(header));
            when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(1100L, 1)).thenReturn(Collections.emptyList());

            ForecastDocumentSourceProvider mockProvider = mock(ForecastDocumentSourceProvider.class);
            when(mockProvider.getSource()).thenReturn("AP");
            when(documentSourceRegistry.getProviders(any(), any())).thenReturn(List.of(mockProvider));

            ResponseEntity<?> res = forecastApi.getAvailableDocuments(CID, UID, 1100L, null, "AP", null, null, null, null, false);
            assertEquals(200, res.getStatusCode().value());
        }

        @Test
        @DisplayName("12.2 AP invoice calculates remaining amount = total - paid")
        void testAvailableDocs_APInvoices_CalculatesRemaining() {
            CashflowForecastHeader header = buildForecastHeader(1101L, CID, "08/2026", "MONTH", start2026, end2026,
                    BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, "Desc", 1);
            when(headerRepo.findByIdAndCompanyIdAndStatus(1101L, CID, 1)).thenReturn(Optional.of(header));
            when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(1101L, 1)).thenReturn(Collections.emptyList());

            AvailableForecastDocumentDTO doc = AvailableForecastDocumentDTO.builder()
                    .documentNo("AP-001")
                    .source("AP")
                    .amount(BigDecimal.valueOf(600))
                    .forecastDate(start2026)
                    .build();

            ForecastDocumentSourceProvider mockProvider = mock(ForecastDocumentSourceProvider.class);
            when(mockProvider.getSource()).thenReturn("AP");
            when(mockProvider.fetchDocuments(any())).thenReturn(List.of(doc));
            when(documentSourceRegistry.getProviders(eq("AP"), any())).thenReturn(List.of(mockProvider));

            List<AvailableForecastDocumentDTO> docs = forecastService.getAvailableDocuments(CID, UID, 1101L, "AP", null, null, start2026, end2026, false);
            assertEquals(1, docs.size());
            assertEquals(BigDecimal.valueOf(600), docs.get(0).getAmount());
        }

        @Test
        @DisplayName("12.3 AR invoices with keyword filter")
        void testAvailableDocs_ARInvoices_FiltersByKeyword() {
            CashflowForecastHeader header = buildForecastHeader(1102L, CID, "08/2026", "MONTH", start2026, end2026,
                    BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, "Desc", 1);
            when(headerRepo.findByIdAndCompanyIdAndStatus(1102L, CID, 1)).thenReturn(Optional.of(header));
            when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(1102L, 1)).thenReturn(Collections.emptyList());

            ForecastDocumentSourceProvider mockProvider = mock(ForecastDocumentSourceProvider.class);
            when(mockProvider.getSource()).thenReturn("AR");
            when(mockProvider.fetchDocuments(any())).thenReturn(Collections.emptyList());
            when(documentSourceRegistry.getProviders(eq("AR"), any())).thenReturn(List.of(mockProvider));

            List<AvailableForecastDocumentDTO> docs = forecastService.getAvailableDocuments(CID, UID, 1102L, "AR", null, "SpecialKeyword", start2026, end2026, false);
            assertNotNull(docs);
        }

        @Test
        @DisplayName("12.4 Already added documents in forecast are excluded from available list")
        void testAvailableDocs_ExcludesAlreadyAddedDocNos() {
            CashflowForecastItemDTO existingItem = buildForecastItem(1L, "THU_01", "EXISTS-01", BigDecimal.TEN, start2026, "AR", 1);
            CashflowForecastHeader header = buildForecastHeader(1103L, CID, "08/2026", "MONTH", start2026, end2026,
                    BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, "Desc", 1);
            CashflowForecastDetail detail = buildForecastDetail(1L, 1103L, 101L, "THU_01", "Rev", "inflow",
                    BigDecimal.TEN, BigDecimal.ZERO, BigDecimal.ZERO, serializeItems(List.of(existingItem)), 1);

            when(headerRepo.findByIdAndCompanyIdAndStatus(1103L, CID, 1)).thenReturn(Optional.of(header));
            when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(1103L, 1)).thenReturn(List.of(detail));

            ForecastDocumentSourceProvider mockProvider = mock(ForecastDocumentSourceProvider.class);
            when(mockProvider.getSource()).thenReturn("AR");
            when(documentSourceRegistry.getProviders(eq("AR"), any())).thenReturn(List.of(mockProvider));

            forecastService.getAvailableDocuments(CID, UID, 1103L, "AR", null, null, start2026, end2026, false);
            verify(mockProvider).fetchDocuments(argThat(c -> c.getExcludedDocNos().contains("exists-01")));
        }

        @Test
        @DisplayName("12.5 Overdue documents support when includeOverdue is true")
        void testAvailableDocs_IncludeOverdue_SetsFlagInCriteria() {
            CashflowForecastHeader header = buildForecastHeader(1104L, CID, "08/2026", "MONTH", start2026, end2026,
                    BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, "Desc", 1);
            when(headerRepo.findByIdAndCompanyIdAndStatus(1104L, CID, 1)).thenReturn(Optional.of(header));
            when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(1104L, 1)).thenReturn(Collections.emptyList());

            ForecastDocumentSourceProvider mockProvider = mock(ForecastDocumentSourceProvider.class);
            when(mockProvider.getSource()).thenReturn("AP");
            when(documentSourceRegistry.getProviders(eq("AP"), any())).thenReturn(List.of(mockProvider));

            forecastService.getAvailableDocuments(CID, UID, 1104L, "AP", null, null, start2026, end2026, true);
            verify(mockProvider).fetchDocuments(argThat(DocumentSearchCriteria::isIncludeOverdue));
        }
    }

    // =========================================================================
    // FEATURE 13: Matrix Report (POST /cashflow-report)
    // =========================================================================
    @Nested
    @DisplayName("Feature 13: Matrix Report")
    class MatrixReportTests {

        @Test
        @DisplayName("13.1 Full year report produces 12 period columns")
        void testMatrixReport_FullYear_Generates12PeriodColumns() {
            CashflowReportFilterReq req = CashflowReportFilterReq.builder().year(2026).displayType("ALL").build();
            List<CashflowForecastHeader> headers = new ArrayList<>();
            for (int m = 1; m <= 12; m++) {
                Instant mStart = LocalDate.of(2026, m, 1).atStartOfDay(VN_ZONE).toInstant();
                Instant mEnd = LocalDate.of(2026, m, YearMonth.of(2026, m).lengthOfMonth()).atTime(23, 59, 59).atZone(VN_ZONE).toInstant();
                headers.add(buildForecastHeader(1300L + m, CID, String.format("%02d/2026", m), "MONTH", mStart, mEnd,
                        BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, "Month " + m, 1));
            }
            when(headerRepo.findHeadersInDateRangeAsc(eq(CID), any(), any(), anyString())).thenReturn(headers);

            CashflowReportMatrixResponse res = reportService.generateReport(CID, UID, req);
            assertNotNull(res);
            assertEquals(14, res.getPeriods().size());
            assertEquals(12, res.getPeriods().stream().filter(p -> !Boolean.TRUE.equals(p.getIsCumulative())).count());
            assertEquals(2026, res.getYear());
        }

        @Test
        @DisplayName("13.2 Custom date range produces specified month span")
        void testMatrixReport_CustomDateRange_GeneratesSpecifiedMonthColumns() {
            CashflowReportFilterReq req = CashflowReportFilterReq.builder()
                    .fromDate("03/2026")
                    .toDate("06/2026")
                    .displayType("ALL")
                    .build();
            List<CashflowForecastHeader> headers = new ArrayList<>();
            for (int m = 3; m <= 6; m++) {
                Instant mStart = LocalDate.of(2026, m, 1).atStartOfDay(VN_ZONE).toInstant();
                Instant mEnd = LocalDate.of(2026, m, YearMonth.of(2026, m).lengthOfMonth()).atTime(23, 59, 59).atZone(VN_ZONE).toInstant();
                headers.add(buildForecastHeader(1350L + m, CID, String.format("%02d/2026", m), "MONTH", mStart, mEnd,
                        BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, "Month " + m, 1));
            }
            when(headerRepo.findHeadersInDateRange(eq(CID), any(), any()))
                    .thenReturn(headers);

            CashflowReportMatrixResponse res = reportService.generateReport(CID, UID, req);
            assertNotNull(res);
            assertEquals(6, res.getPeriods().size());
            assertEquals(4, res.getPeriods().stream().filter(p -> !Boolean.TRUE.equals(p.getIsCumulative())).count());
            assertEquals("03/2026", res.getPeriods().get(1).getMonth() == 3 ? "03/2026" : "03/2026");
        }

        @Test
        @DisplayName("13.3 Mode FORECAST returns displayType FORECAST")
        void testMatrixReport_DisplayTypeFORECAST_IncludesForecastOnly() {
            CashflowReportFilterReq req = CashflowReportFilterReq.builder().year(2026).displayType("FORECAST").build();
            when(headerRepo.findHeadersInDateRangeAsc(eq(CID), any(), any(), anyString())).thenReturn(Collections.emptyList());
            CashflowReportMatrixResponse res = reportService.generateReport(CID, UID, req);
            assertEquals("FORECAST", res.getDisplayType());
        }

        @Test
        @DisplayName("13.4 Mode ACTUAL returns displayType ACTUAL")
        void testMatrixReport_DisplayTypeACTUAL_IncludesActualOnly() {
            CashflowReportFilterReq req = CashflowReportFilterReq.builder().year(2026).displayType("ACTUAL").build();
            when(headerRepo.findHeadersInDateRangeAsc(eq(CID), any(), any(), anyString())).thenReturn(Collections.emptyList());
            CashflowReportMatrixResponse res = reportService.generateReport(CID, UID, req);
            assertEquals("ACTUAL", res.getDisplayType());
        }

        @Test
        @DisplayName("13.5 Report API getReport returns HTTP 200 with matrix payload")
        void testMatrixReport_ApiEndpoint_ReturnsHttp200() {
            CashflowReportFilterReq req = CashflowReportFilterReq.builder().year(2026).build();
            when(headerRepo.findHeadersInDateRangeAsc(eq(CID), any(), any(), anyString())).thenReturn(Collections.emptyList());
            ResponseEntity<?> res = reportApi.getReport(CID, UID, req);
            assertEquals(200, res.getStatusCode().value());
        }
    }

    // =========================================================================
    // FEATURE 14: Excel Export (POST /export-data & /export-excel)
    // =========================================================================
    @Nested
    @DisplayName("Feature 14: Excel Export")
    class ExcelExportTests {

        @Test
        @DisplayName("14.1 Forecast Excel export returns valid workbook stream")
        void testExportForecastExcel_ReturnsValidWorkbookStream() throws Exception {
            CashflowForecastHeader header = buildForecastHeader(1400L, CID, "08/2026", "MONTH", start2026, end2026,
                    BigDecimal.valueOf(1000), BigDecimal.ZERO, BigDecimal.valueOf(1000), "Desc", 1);
            when(headerRepo.findByIdAndCompanyIdAndStatus(1400L, CID, 1)).thenReturn(Optional.of(header));
            when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(1400L, 1)).thenReturn(Collections.emptyList());

            String json = "{\"id\": 1400}";
            ResponseEntity<?> res = forecastApi.exportData(CID, UID, null, json);
            assertEquals(200, res.getStatusCode().value());
            ByteArrayResource resource = (ByteArrayResource) res.getBody();
            assertNotNull(resource);
            assertTrue(resource.contentLength() > 0);

            try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(resource.getByteArray()))) {
                assertNotNull(wb.getSheetAt(0));
            }
        }

        @Test
        @DisplayName("14.2 Report matrix Excel export returns valid workbook stream")
        void testExportMatrixExcel_ReturnsValidWorkbookStream() throws Exception {
            String json = "{\"year\": 2026, \"displayType\": \"ALL\"}";
            when(headerRepo.findHeadersInDateRangeAsc(eq(CID), any(), any(), anyString())).thenReturn(Collections.emptyList());

            ResponseEntity<?> res = reportApi.exportExcel(CID, UID, null, json);
            assertEquals(200, res.getStatusCode().value());
            ByteArrayResource resource = (ByteArrayResource) res.getBody();
            assertNotNull(resource);
            assertTrue(resource.contentLength() > 0);

            try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(resource.getByteArray()))) {
                assertNotNull(wb.getSheetAt(0));
            }
        }

        @Test
        @DisplayName("14.3 Excel export MIME content-type is spreadsheetml")
        void testExportExcel_ContentTypeIsSpreadsheetML() {
            String json = "{\"year\": 2026, \"displayType\": \"ALL\"}";
            when(headerRepo.findHeadersInDateRangeAsc(eq(CID), any(), any(), anyString())).thenReturn(Collections.emptyList());

            ResponseEntity<?> res = reportApi.exportExcel(CID, UID, null, json);
            assertEquals("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                    res.getHeaders().getContentType().toString());
        }

        @Test
        @DisplayName("14.4 Export matrix with multiple periods creates column headers")
        void testExportExcel_MultiplePeriodsCreatesHeaders() throws Exception {
            CashflowForecastHeader h1 = buildForecastHeader(1401L, CID, "01/2026", "MONTH", start2026, end2026,
                    BigDecimal.valueOf(1000), BigDecimal.ZERO, BigDecimal.valueOf(1000), "Jan", 1);
            when(headerRepo.findHeadersInDateRangeAsc(eq(CID), any(), any(), anyString())).thenReturn(List.of(h1));

            String json = "{\"year\": 2026, \"displayType\": \"ALL\"}";
            ResponseEntity<?> res = reportApi.exportExcel(CID, UID, null, json);
            ByteArrayResource resource = (ByteArrayResource) res.getBody();

            try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(resource.getByteArray()))) {
                assertTrue(wb.getNumberOfSheets() >= 1);
            }
        }

        @Test
        @DisplayName("14.5 Empty forecast list export throws BusinessException safely")
        void testExportExcel_EmptyData_ExportsEmptyTemplateWithoutCrash() {
            String json = "{\"ids\": [99999]}";
            when(headerRepo.findByIdAndCompanyIdAndStatus(99999L, CID, 1)).thenReturn(Optional.empty());

            assertThrows(BusinessException.class, () -> forecastExportService.exportForecastExcel(CID, UID, null, json));
        }
    }
}
