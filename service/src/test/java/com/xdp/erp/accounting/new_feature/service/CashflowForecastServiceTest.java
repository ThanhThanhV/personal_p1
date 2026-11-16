package com.xdp.erp.accounting.new_feature.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.erp.accounting.model.ApTransHeader;
import com.xdp.erp.accounting.model.ArTransHeader;
import com.xdp.erp.accounting.new_feature.client.ScmPoShareService;
import com.xdp.erp.accounting.new_feature.client.ScmSoShareService;
import com.xdp.erp.accounting.new_feature.constant.ApplicationConstant.ValidationCode;
import com.xdp.erp.accounting.new_feature.dto.*;
import com.xdp.erp.accounting.new_feature.dto.request.*;
import com.xdp.erp.accounting.new_feature.model.CashflowForecastDetail;
import com.xdp.erp.accounting.new_feature.model.CashflowForecastHeader;
import com.xdp.erp.accounting.new_feature.model.ForecastingIndicator;
import com.xdp.erp.accounting.new_feature.repo.CashflowForecastDetailRepo;
import com.xdp.erp.accounting.new_feature.repo.CashflowForecastHeaderRepo;
import com.xdp.erp.accounting.new_feature.repo.ForecastingIndicatorRepo;
import com.xdp.erp.accounting.new_feature.provider.*;
import com.xdp.erp.accounting.new_feature.strategy.ForecastDataProviderStrategy;
import com.xdp.erp.accounting.new_feature.strategy.ForecastStrategyRegistry;
import com.xdp.erp.accounting.repo.ApTransHeaderRepo;
import com.xdp.erp.accounting.repo.ArTransHeaderRepo;
import com.xdp.erp.accounting.repo.GlTransHeaderRepo;
import com.xdp.erp.accounting.repo.GlTransDetailsRepo;
import com.xdp.erp.accounting.new_feature.repo.TreasuryProfileRepo;
import com.xdp.erp.accounting.new_feature.repo.TreasuryForecastRepo;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.md.sdk.dto.erp.CashflowTypeDTO;
import com.xdp.md.sdk.dto.erp.ErpAccountDTO;
import com.xdp.md.sdk.dto.erp.FiscalYearDTO;
import com.xdp.md.sdk.dto.erp.SetOfBookDTO;
import com.xdp.md.sdk.enums.ForecastingMethod;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Unit Tests for CashflowForecastService")
class CashflowForecastServiceTest {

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
    private GlTransHeaderRepo glTransHeaderRepo;

    @Mock
    private TreasuryProfileRepo treasuryProfileRepo;

    @Mock
    private TreasuryForecastRepo treasuryForecastRepo;

    @Mock
    private ErpMdModuleService erpMdModuleService;


    @Mock
    private ForecastStrategyRegistry strategyRegistry;

    @Mock
    private com.xdp.erp.accounting.new_feature.provider.ForecastDocumentSourceRegistry documentSourceRegistry;

    @Spy
    private OperationExpressionEvaluator operationEvaluator = new OperationExpressionEvaluator();

    @Spy
    private ObjectMapper objectMapper = new ObjectMapper();

    @Mock
    private CashflowActualAmountService actualAmountService;

    @InjectMocks
    private CashflowForecastService cashflowForecastService;

    private Long companyId;
    private String userId;
    private Instant now;
    private Instant startDate;
    private Instant endDate;
    private CashflowForecastHeader mockHeader;

    @BeforeEach
    void setUp() {
        objectMapper.registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule());
        companyId = 137L;
        userId = "system";
        now = Instant.now();
        startDate = now.minus(15, ChronoUnit.DAYS);
        endDate = now.plus(15, ChronoUnit.DAYS);

        mockHeader = CashflowForecastHeader.builder()
                .id(1001L)
                .companyId(companyId)
                .forecastPeriod("08/2026")
                .periodType("MONTH")
                .startDate(startDate)
                .endDate(endDate)
                .openingBalance(BigDecimal.valueOf(10000000.0))
                .netCashflow(BigDecimal.ZERO)
                .closingBalance(BigDecimal.valueOf(10000000.0))
                .description("Dự báo dòng tiền tháng 08/2026")
                .status(1)
                .createBy(userId)
                .updateBy(userId)
                .createDate(now)
                .modifiedDate(now)
                .build();

        org.springframework.test.util.ReflectionTestUtils.setField(cashflowForecastService, "apTransHeaderRepo", apTransHeaderRepo);
        org.springframework.test.util.ReflectionTestUtils.setField(cashflowForecastService, "arTransHeaderRepo", arTransHeaderRepo);
        org.springframework.test.util.ReflectionTestUtils.setField(cashflowForecastService, "treasuryPaymentRepo", treasuryPaymentRepo);
    }

    @Test
    @DisplayName("create - Should successfully create forecast header when date range is inside fiscal year")
    void testCreate_Success() {
        CreateCashflowForecastReq req = new CreateCashflowForecastReq();
        req.setForecastPeriod("09/2026");
        req.setPeriodType("MONTH");
        req.setStartDate(startDate);
        req.setEndDate(endDate);
        req.setOpeningBalance(BigDecimal.valueOf(50000000.0));
        req.setDescription("Dự báo tháng 9");

        FiscalYearDTO mockFiscalYear = FiscalYearDTO.builder()
                .id(1L)
                .fiscalYear("2026")
                .startDate(startDate.minus(60, ChronoUnit.DAYS))
                .endDate(endDate.plus(60, ChronoUnit.DAYS))
                .build();

        when(headerRepo.existsByCompanyIdAndForecastPeriodAndStatus(companyId, req.getForecastPeriod(), 1))
                .thenReturn(false);
        when(erpMdModuleService.getFiscalYearDTOs(companyId, userId))
                .thenReturn(List.of(mockFiscalYear));

        CashflowForecastHeader savedHeader = CashflowForecastHeader.builder()
                .id(1002L)
                .companyId(companyId)
                .forecastPeriod(req.getForecastPeriod())
                .periodType(req.getPeriodType())
                .startDate(startDate)
                .endDate(endDate)
                .openingBalance(req.getOpeningBalance())
                .netCashflow(BigDecimal.ZERO)
                .closingBalance(req.getOpeningBalance())
                .description(req.getDescription())
                .status(1)
                .build();

        when(headerRepo.save(any(CashflowForecastHeader.class))).thenReturn(savedHeader);
        when(headerRepo.findByIdAndCompanyIdAndStatus(1002L, companyId, 1)).thenReturn(Optional.of(savedHeader));
        when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(1002L, 1)).thenReturn(Collections.emptyList());

        CashflowForecastHeaderDTO result = cashflowForecastService.create(companyId, userId, req);

        assertNotNull(result);
        assertEquals(1002L, result.getId());
        assertEquals("09/2026", result.getForecastPeriod());
        assertEquals(0, BigDecimal.valueOf(50000000.0).compareTo(result.getOpeningBalance()));
        verify(headerRepo).save(any(CashflowForecastHeader.class));
    }

    @Test
    @DisplayName("create - Should auto roll-forward opening balance from previous period when opening balance is null")
    void testCreate_WithNoOpeningBalance_RollsForwardFromPreviousPeriod() {
        CreateCashflowForecastReq req = new CreateCashflowForecastReq();
        req.setForecastPeriod("08/2026");
        req.setPeriodType("MONTH");
        req.setStartDate(startDate);
        req.setEndDate(endDate);
        req.setOpeningBalance(null); // null -> roll forward

        FiscalYearDTO mockFiscalYear = FiscalYearDTO.builder()
                .id(1L)
                .fiscalYear("2026")
                .startDate(startDate.minus(60, ChronoUnit.DAYS))
                .endDate(endDate.plus(60, ChronoUnit.DAYS))
                .build();

        CashflowForecastHeader prevPeriod = CashflowForecastHeader.builder()
                .id(1000L)
                .closingBalance(BigDecimal.valueOf(88000000.0))
                .build();

        when(headerRepo.existsByCompanyIdAndForecastPeriodAndStatus(companyId, req.getForecastPeriod(), 1))
                .thenReturn(false);
        when(erpMdModuleService.getFiscalYearDTOs(companyId, userId))
                .thenReturn(List.of(mockFiscalYear));
        when(headerRepo.findFirstByCompanyIdAndStatusAndStartDateLessThanOrderByStartDateDesc(companyId, 1, startDate))
                .thenReturn(Optional.of(prevPeriod));

        CashflowForecastHeader savedHeader = CashflowForecastHeader.builder()
                .id(1003L)
                .companyId(companyId)
                .forecastPeriod(req.getForecastPeriod())
                .openingBalance(BigDecimal.valueOf(88000000.0))
                .closingBalance(BigDecimal.valueOf(88000000.0))
                .status(1)
                .build();

        when(headerRepo.save(any(CashflowForecastHeader.class))).thenReturn(savedHeader);
        when(headerRepo.findByIdAndCompanyIdAndStatus(1003L, companyId, 1)).thenReturn(Optional.of(savedHeader));
        when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(1003L, 1)).thenReturn(Collections.emptyList());

        CashflowForecastHeaderDTO result = cashflowForecastService.create(companyId, userId, req);

        assertNotNull(result);
        assertEquals(0, BigDecimal.valueOf(88000000.0).compareTo(result.getOpeningBalance()));
    }

    @Test
    @DisplayName("create - Should throw BusinessException when forecast period already exists")
    void testCreate_PeriodAlreadyExists_ThrowsException() {
        CreateCashflowForecastReq req = new CreateCashflowForecastReq();
        req.setForecastPeriod("08/2026");
        req.setStartDate(startDate);
        req.setEndDate(endDate);

        when(headerRepo.existsByCompanyIdAndForecastPeriodAndStatus(companyId, "08/2026", 1))
                .thenReturn(true);

        BusinessException ex = assertThrows(BusinessException.class, () ->
                cashflowForecastService.create(companyId, userId, req)
        );
        assertEquals(ValidationCode.cashflow_forecast_period_already_exists.getMsg(), ex.getMessage());
    }

    @Test
    @DisplayName("create - Should throw BusinessException when date range falls outside fiscal year")
    void testCreate_OutsideFiscalYear_ThrowsException() {
        CreateCashflowForecastReq req = new CreateCashflowForecastReq();
        req.setForecastPeriod("08/2026");
        req.setStartDate(startDate);
        req.setEndDate(endDate);

        // Fiscal year only covers a past period
        FiscalYearDTO pastFiscalYear = FiscalYearDTO.builder()
                .id(1L)
                .fiscalYear("2025")
                .startDate(startDate.minus(400, ChronoUnit.DAYS))
                .endDate(startDate.minus(50, ChronoUnit.DAYS))
                .build();

        when(headerRepo.existsByCompanyIdAndForecastPeriodAndStatus(companyId, "08/2026", 1))
                .thenReturn(false);
        when(erpMdModuleService.getFiscalYearDTOs(companyId, userId))
                .thenReturn(List.of(pastFiscalYear));

        BusinessException ex = assertThrows(BusinessException.class, () ->
                cashflowForecastService.create(companyId, userId, req)
        );
        assertEquals(ValidationCode.cashflow_forecast_outside_fiscal_year.getMsg(), ex.getMessage());
    }

    @Test
    @DisplayName("create - Should throw BusinessException when startDate is after endDate")
    void testCreate_StartDateAfterEndDate_ThrowsException() {
        CreateCashflowForecastReq req = new CreateCashflowForecastReq();
        req.setForecastPeriod("08/2026");
        req.setStartDate(endDate);
        req.setEndDate(startDate); // start > end

        BusinessException ex = assertThrows(BusinessException.class, () ->
                cashflowForecastService.create(companyId, userId, req)
        );
        assertEquals(ValidationCode.cashflow_forecast_start_date_after_end_date.getMsg(), ex.getMessage());
    }

    @Test
    @DisplayName("create - Should throw BusinessException when startDate or endDate is null")
    void testCreate_DateRangeNull_ThrowsException() {
        CreateCashflowForecastReq req = new CreateCashflowForecastReq();
        req.setForecastPeriod("08/2026");
        req.setStartDate(null);
        req.setEndDate(null);

        BusinessException ex = assertThrows(BusinessException.class, () ->
                cashflowForecastService.create(companyId, userId, req)
        );
        assertEquals(ValidationCode.cashflow_forecast_date_range_required.getMsg(), ex.getMessage());
    }

    @Test
    @DisplayName("resolveOpeningBalance - Tier 1: User requested opening balance takes highest precedence")
    void testResolveOpeningBalance_Tier1_UserRequested() {
        BigDecimal result = cashflowForecastService.resolveOpeningBalance(companyId, userId, startDate, BigDecimal.valueOf(123456.0));
        assertEquals(0, BigDecimal.valueOf(123456.0).compareTo(result));
    }

    @Test
    @DisplayName("resolveOpeningBalance - Tier 2: Previous period closing balance takes precedence over GL actual balance")
    void testResolveOpeningBalance_Tier2_PrevPeriodClosingBalance() {
        CashflowForecastHeader prevPeriod = CashflowForecastHeader.builder()
                .id(1000L)
                .closingBalance(BigDecimal.valueOf(99000000.0))
                .build();

        when(headerRepo.findFirstByCompanyIdAndStatusAndStartDateLessThanOrderByStartDateDesc(companyId, 1, startDate))
                .thenReturn(Optional.of(prevPeriod));

        BigDecimal result = cashflowForecastService.resolveOpeningBalance(companyId, userId, startDate, null);
        assertEquals(0, BigDecimal.valueOf(99000000.0).compareTo(result));
    }

    @Test
    @DisplayName("resolveOpeningBalance - Tier 3: When no prev period exists, fetches actual GL cash balance (TK 111, 112)")
    void testResolveOpeningBalance_Tier3_ActualGLCashBalance() {
        when(headerRepo.findFirstByCompanyIdAndStatusAndStartDateLessThanOrderByStartDateDesc(companyId, 1, startDate))
                .thenReturn(Optional.empty());

        ErpAccountDTO cashAcc = ErpAccountDTO.builder()
                .id(11L)
                .accountCode("1111")
                .accountType(1)
                .build();

        ErpAccountDTO bankAcc = ErpAccountDTO.builder()
                .id(12L)
                .accountCode("1121")
                .accountType(1)
                .build();

        SetOfBookDTO mockSob = SetOfBookDTO.builder()
                .id(1L)
                .sobCode("VAS")
                .build();

        when(erpMdModuleService.getSetOfBookDTOs(companyId, userId))
                .thenReturn(List.of(mockSob));
        when(erpMdModuleService.listAccountBySobId(companyId, userId, 1L))
                .thenReturn(List.of(cashAcc, bankAcc));

        when(glTransDetailsRepo.calculateActualCashBalance(eq(companyId), anyList(), eq(startDate)))
                .thenReturn(BigDecimal.valueOf(75000000.0));

        BigDecimal result = cashflowForecastService.resolveOpeningBalance(companyId, userId, startDate, null);
        assertEquals(0, BigDecimal.valueOf(75000000.0).compareTo(result));
    }

    @Test
    @DisplayName("generateForecast - Forward Roll-Forward should update opening balance of next period")
    void testGenerateForecast_ForwardRollForward_UpdatesNextPeriod() {
        when(headerRepo.findByIdAndCompanyIdAndStatus(mockHeader.getId(), companyId, 1))
                .thenReturn(Optional.of(mockHeader));
        ForecastingIndicator ind = ForecastingIndicator.builder()
                .id(101L)
                .forecastHeaderId(mockHeader.getId())
                .code("THU_01")
                .nature("inflow")
                .forecastAmount(BigDecimal.ZERO)
                .status(1)
                .build();

        when(indicatorRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(mockHeader.getId(), 1))
                .thenReturn(List.of(ind));

        CashflowForecastHeader nextHeader = CashflowForecastHeader.builder()
                .id(2002L)
                .forecastPeriod("09/2026")
                .startDate(startDate.plus(30, ChronoUnit.DAYS))
                .openingBalance(BigDecimal.ZERO)
                .netCashflow(BigDecimal.valueOf(10000000.0))
                .closingBalance(BigDecimal.valueOf(10000000.0))
                .status(1)
                .build();

        when(headerRepo.findFirstByCompanyIdAndStatusAndStartDateGreaterThanOrderByStartDateAsc(companyId, 1, mockHeader.getStartDate()))
                .thenReturn(Optional.of(nextHeader));

        cashflowForecastService.generateForecast(companyId, userId, mockHeader.getId());

        // Verify nextHeader openingBalance was updated to mockHeader's closing balance (10M)
        assertEquals(0, mockHeader.getClosingBalance().compareTo(nextHeader.getOpeningBalance()));
        // Next closing balance = 10M (opening) + 10M (net) = 20M
        assertEquals(0, BigDecimal.valueOf(20000000.0).compareTo(nextHeader.getClosingBalance()));
        verify(headerRepo).save(nextHeader);
    }



    @Test
    @DisplayName("getById - Should return forecast header DTO with parsed detail items")
    void testGetById_Success() {
        CashflowForecastDetail detail = CashflowForecastDetail.builder()
                .id(2001L)
                .forecastHeaderId(mockHeader.getId())
                .cashflowTypeId(301L)
                .cashflowTypeCode("THU_HDKD")
                .cashflowTypeName("Thu hoạt động kinh doanh")
                .nature("inflow")
                .forecastAmount(BigDecimal.valueOf(2500000.0))
                .source("[{\"id\":1,\"amount\":2500000,\"description\":\"Thu khách hàng A\"}]")
                .sort(1)
                .status(1)
                .build();

        when(headerRepo.findByIdAndCompanyIdAndStatus(mockHeader.getId(), companyId, 1))
                .thenReturn(Optional.of(mockHeader));
        when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(mockHeader.getId(), 1))
                .thenReturn(List.of(detail));

        CashflowForecastHeaderDTO result = cashflowForecastService.getById(companyId, mockHeader.getId());

        assertNotNull(result);
        assertEquals(mockHeader.getId(), result.getId());
        assertEquals(1, result.getDetails().size());
        assertEquals("THU_HDKD", result.getDetails().get(0).getCashflowTypeCode());
        assertNotNull(result.getDetails().get(0).getItems());
        assertEquals(1, result.getDetails().get(0).getItems().size());
        assertEquals("Thu khách hàng A", result.getDetails().get(0).getItems().get(0).getDescription());
    }

    @Test
    @DisplayName("getById - Should throw BusinessException when header not found")
    void testGetById_NotFound_ThrowsException() {
        when(headerRepo.findByIdAndCompanyIdAndStatus(999L, companyId, 1))
                .thenReturn(Optional.empty());

        BusinessException ex = assertThrows(BusinessException.class, () ->
                cashflowForecastService.getById(companyId, 999L)
        );
        assertEquals(ValidationCode.cashflow_forecast_not_found.getMsg(), ex.getMessage());
    }

    @Test
    @DisplayName("update - Should update description and opening balance, recalculating closing balance")
    void testUpdate_Success() {
        UpdateCashflowForecastReq req = new UpdateCashflowForecastReq();
        req.setDescription("Mô tả cập nhật");
        req.setOpeningBalance(BigDecimal.valueOf(20000000.0));

        mockHeader.setNetCashflow(BigDecimal.valueOf(5000000.0));

        when(headerRepo.findByIdAndCompanyIdAndStatus(mockHeader.getId(), companyId, 1))
                .thenReturn(Optional.of(mockHeader));
        when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(mockHeader.getId(), 1))
                .thenReturn(Collections.emptyList());

        CashflowForecastHeaderDTO result = cashflowForecastService.update(companyId, userId, mockHeader.getId(), req);

        assertNotNull(result);
        assertEquals("Mô tả cập nhật", mockHeader.getDescription());
        assertEquals(0, BigDecimal.valueOf(20000000.0).compareTo(mockHeader.getOpeningBalance()));
        assertEquals(0, BigDecimal.valueOf(25000000.0).compareTo(mockHeader.getClosingBalance()));
        verify(headerRepo).save(mockHeader);
    }

    @Test
    @DisplayName("delete - Should soft delete header and all details by setting status to 0")
    void testDelete_Success() {
        CashflowForecastDetail detail = CashflowForecastDetail.builder()
                .id(2001L)
                .forecastHeaderId(mockHeader.getId())
                .status(1)
                .build();

        when(headerRepo.findByIdAndCompanyIdAndStatus(mockHeader.getId(), companyId, 1))
                .thenReturn(Optional.of(mockHeader));
        when(detailRepo.findByForecastHeaderIdOrderBySortAsc(mockHeader.getId()))
                .thenReturn(List.of(detail));

        cashflowForecastService.delete(companyId, userId, mockHeader.getId());

        assertEquals(0, mockHeader.getStatus());
        assertEquals(0, detail.getStatus());
        verify(headerRepo).save(mockHeader);
        verify(detailRepo).saveAll(anyList());
    }

    @Test
    @DisplayName("search - Should return paged list of headers")
    void testSearch_Success() {
        CashflowForecastFilterReq filter = new CashflowForecastFilterReq();
        Pageable pageable = PageRequest.of(0, 10);
        Page<CashflowForecastHeader> page = new PageImpl<>(List.of(mockHeader), pageable, 1);

        when(headerRepo.search(filter, pageable)).thenReturn(page);

        Page<CashflowForecastHeaderDTO> result = cashflowForecastService.search(filter, pageable);

        assertNotNull(result);
        assertEquals(1, result.getTotalElements());
        assertEquals("08/2026", result.getContent().get(0).getForecastPeriod());
    }

    @Test
    @DisplayName("generateForecast - Should execute full forecasting flow with AP, AR, SpEL formula and balance calculation")
    void testGenerateForecast_Success() {
        // 1. Mock CashflowTypes
        CashflowTypeDTO cfInflow = CashflowTypeDTO.builder()
                .id(1L)
                .cashflowTypeCode("THU_HDKD")
                .cashflowTypeName("Thu bán hàng")
                .nature("inflow")
                .forecastingMethod(ForecastingMethod.AR_DIRECT_DUE_DATE)
                .sort(1)
                .build();

        CashflowTypeDTO cfOutflow = CashflowTypeDTO.builder()
                .id(2L)
                .cashflowTypeCode("CHI_HDMH")
                .cashflowTypeName("Chi mua hàng")
                .nature("outflow")
                .forecastingMethod(ForecastingMethod.AP_DIRECT_DUE_DATE)
                .sort(2)
                .build();

        CashflowTypeDTO cfNet = CashflowTypeDTO.builder()
                .id(3L)
                .cashflowTypeCode("LCTT_THUAN")
                .cashflowTypeName("Lưu chuyển tiền thuần")
                .nature("net")
                .operation("[THU_HDKD] - [CHI_HDMH]")
                .sort(3)
                .build();

        List<CashflowTypeDTO> allCashflowTypes = new ArrayList<>(List.of(cfInflow, cfOutflow, cfNet));

        when(headerRepo.findByIdAndCompanyIdAndStatus(mockHeader.getId(), companyId, 1))
                .thenReturn(Optional.of(mockHeader));
        when(erpMdModuleService.getAllCashflowTypes(companyId, userId))
                .thenReturn(allCashflowTypes);

        // Mock Strategies
        ForecastDataProviderStrategy mockArStrategy = mock(ForecastDataProviderStrategy.class);
        ForecastDataProviderStrategy mockApStrategy = mock(ForecastDataProviderStrategy.class);

        CashflowForecastItemDTO itemInflow = CashflowForecastItemDTO.builder()
                .amount(BigDecimal.valueOf(100000000.0))
                .description("Thu tiền bán hàng KH 1")
                .build();

        CashflowForecastItemDTO itemOutflow = CashflowForecastItemDTO.builder()
                .amount(BigDecimal.valueOf(60000000.0))
                .description("Chi tiền mua thép NCC 1")
                .build();

        when(strategyRegistry.getStrategy(ForecastingMethod.AR_DIRECT_DUE_DATE))
                .thenReturn(Optional.of(mockArStrategy));
        when(strategyRegistry.getStrategy(ForecastingMethod.AP_DIRECT_DUE_DATE))
                .thenReturn(Optional.of(mockApStrategy));

        when(mockArStrategy.collectForecastItems(eq(companyId), eq(userId), any(), any(), any()))
                .thenReturn(new ArrayList<>(List.of(itemInflow)));

        when(mockApStrategy.collectForecastItems(eq(companyId), eq(userId), any(), any(), any()))
                .thenReturn(new ArrayList<>(List.of(itemOutflow)));

        when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(mockHeader.getId(), 1))
                .thenReturn(Collections.emptyList());

        // Execute
        CashflowForecastHeaderDTO result = cashflowForecastService.generateForecast(companyId, userId, mockHeader.getId());

        assertNotNull(result);

        // Verify cleanup of old details
        verify(detailRepo).deleteByForecastHeaderId(mockHeader.getId());

        // Verify save of new details
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<CashflowForecastDetail>> detailsCaptor = ArgumentCaptor.forClass(List.class);
        verify(detailRepo).saveAll(detailsCaptor.capture());

        List<CashflowForecastDetail> savedDetails = detailsCaptor.getValue();
        assertEquals(3, savedDetails.size());

        // Check inflow detail
        CashflowForecastDetail detailInflow = savedDetails.stream().filter(d -> "THU_HDKD".equals(d.getCashflowTypeCode())).findFirst().orElseThrow();
        assertEquals(0, BigDecimal.valueOf(100000000.0).compareTo(detailInflow.getForecastAmount()));

        // Check outflow detail
        CashflowForecastDetail detailOutflow = savedDetails.stream().filter(d -> "CHI_HDMH".equals(d.getCashflowTypeCode())).findFirst().orElseThrow();
        assertEquals(0, BigDecimal.valueOf(60000000.0).compareTo(detailOutflow.getForecastAmount()));

        // Check SpEL evaluated net detail
        CashflowForecastDetail detailNet = savedDetails.stream().filter(d -> "LCTT_THUAN".equals(d.getCashflowTypeCode())).findFirst().orElseThrow();
        assertEquals(0, BigDecimal.valueOf(40000000.0).compareTo(detailNet.getForecastAmount()));

        // Check header net and closing balance calculation
        // Total Inflow (100,000,000) - Total Outflow (60,000,000) = 40,000,000
        // Opening (10,000,000) + Net (40,000,000) = 50,000,000
        assertEquals(0, BigDecimal.valueOf(40000000.0).compareTo(mockHeader.getNetCashflow()));
        assertEquals(0, BigDecimal.valueOf(50000000.0).compareTo(mockHeader.getClosingBalance()));

        // Verify snapshot indicators were saved
        verify(indicatorRepo).saveAll(anyList());
    }

    @Test
    @DisplayName("generateForecast - When ForecastingIndicators already exist, should forecast based on indicators and update them")
    void testGenerateForecast_WhenIndicatorsExist_ForecastsBasedOnIndicators() {
        // Mock existing configured indicators
        ForecastingIndicator indInflow = ForecastingIndicator.builder()
                .id(101L)
                .forecastHeaderId(mockHeader.getId())
                .code("THU_CUSTOM")
                .name("Thu tùy biến")
                .nature("inflow")
                .forecastingMethod(ForecastingMethod.AR_DIRECT_DUE_DATE)
                .sort(1)
                .status(1)
                .build();

        ForecastingIndicator indOutflow = ForecastingIndicator.builder()
                .id(102L)
                .forecastHeaderId(mockHeader.getId())
                .code("CHI_CUSTOM")
                .name("Chi tùy biến")
                .nature("outflow")
                .forecastingMethod(ForecastingMethod.AP_DIRECT_DUE_DATE)
                .sort(2)
                .status(1)
                .build();

        ForecastingIndicator indNet = ForecastingIndicator.builder()
                .id(103L)
                .forecastHeaderId(mockHeader.getId())
                .code("NET_CUSTOM")
                .name("Thuần tùy biến")
                .nature("net")
                .operation("[THU_CUSTOM] - [CHI_CUSTOM]")
                .sort(3)
                .status(1)
                .build();

        List<ForecastingIndicator> existingIndicators = new ArrayList<>(List.of(indInflow, indOutflow, indNet));

        when(headerRepo.findByIdAndCompanyIdAndStatus(mockHeader.getId(), companyId, 1))
                .thenReturn(Optional.of(mockHeader));
        when(indicatorRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(mockHeader.getId(), 1))
                .thenReturn(existingIndicators);


        // Mock Strategies
        ForecastDataProviderStrategy mockArStrategy = mock(ForecastDataProviderStrategy.class);
        ForecastDataProviderStrategy mockApStrategy = mock(ForecastDataProviderStrategy.class);

        CashflowForecastItemDTO itemInflow = CashflowForecastItemDTO.builder()
                .amount(BigDecimal.valueOf(200000000.0))
                .description("Thu KH VIP")
                .build();

        CashflowForecastItemDTO itemOutflow = CashflowForecastItemDTO.builder()
                .amount(BigDecimal.valueOf(80000000.0))
                .description("Chi NCC VIP")
                .build();

        when(strategyRegistry.getStrategy(ForecastingMethod.AR_DIRECT_DUE_DATE))
                .thenReturn(Optional.of(mockArStrategy));
        when(strategyRegistry.getStrategy(ForecastingMethod.AP_DIRECT_DUE_DATE))
                .thenReturn(Optional.of(mockApStrategy));

        when(mockArStrategy.collectForecastItems(eq(companyId), eq(userId), any(), any(), any()))
                .thenReturn(new ArrayList<>(List.of(itemInflow)));
        when(mockApStrategy.collectForecastItems(eq(companyId), eq(userId), any(), any(), any()))
                .thenReturn(new ArrayList<>(List.of(itemOutflow)));

        // Execute
        CashflowForecastHeaderDTO result = cashflowForecastService.generateForecast(companyId, userId, mockHeader.getId());

        assertNotNull(result);
        verify(detailRepo).deleteByForecastHeaderId(mockHeader.getId());
        verify(indicatorRepo).saveAll(existingIndicators);

        // Check updated indicators
        assertEquals(0, BigDecimal.valueOf(200000000.0).compareTo(indInflow.getForecastAmount()));
        assertEquals(0, BigDecimal.valueOf(80000000.0).compareTo(indOutflow.getForecastAmount()));
        assertEquals(0, BigDecimal.valueOf(120000000.0).compareTo(indNet.getForecastAmount()));

        // Check header Net: 200M - 80M = 120M
        assertEquals(0, BigDecimal.valueOf(120000000.0).compareTo(mockHeader.getNetCashflow()));
        // Closing: 10M + 120M = 130M
        assertEquals(0, BigDecimal.valueOf(130000000.0).compareTo(mockHeader.getClosingBalance()));
    }


    @Test
    @DisplayName("addManualItem - Should add manual item and update forecast amount of detail")
    void testAddManualItem_Success() {
        CashflowForecastDetail detail = CashflowForecastDetail.builder()
                .id(2001L)
                .forecastHeaderId(mockHeader.getId())
                .cashflowTypeId(301L)
                .cashflowTypeCode("THU_KHAC")
                .cashflowTypeName("Thu khác")
                .forecastAmount(BigDecimal.valueOf(1000000.0))
                .source("[{\"id\":10,\"amount\":1000000,\"description\":\"Thu thanh lý\"}]")
                .status(1)
                .build();

        when(headerRepo.findByIdAndCompanyIdAndStatus(mockHeader.getId(), companyId, 1))
                .thenReturn(Optional.of(mockHeader));
        when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(mockHeader.getId(), 1))
                .thenReturn(List.of(detail));

        AddForecastItemReq req = new AddForecastItemReq();
        req.setCashflowTypeCode("THU_KHAC");
        req.setAmount(BigDecimal.valueOf(2000000.0));
        req.setDescription("Thu phạt hợp đồng");
        req.setDocumentNo("PT-001");

        CashflowForecastItemDTO addedItem = cashflowForecastService.addManualItem(companyId, userId, mockHeader.getId(), req);

        assertNotNull(addedItem);
        assertEquals(0, BigDecimal.valueOf(2000000.0).compareTo(addedItem.getAmount()));
        assertEquals("MANUAL", addedItem.getSource());
        assertEquals(0, BigDecimal.valueOf(3000000.0).compareTo(detail.getForecastAmount()));
        verify(detailRepo).saveAll(anyList());
    }

    @Test
    @DisplayName("deleteItem - Should remove item from detail source and recalculate forecast amount")
    void testDeleteItem_Success() {
        CashflowForecastDetail detail = CashflowForecastDetail.builder()
                .id(2001L)
                .forecastHeaderId(mockHeader.getId())
                .cashflowTypeId(301L)
                .cashflowTypeCode("THU_KHAC")
                .cashflowTypeName("Thu khác")
                .forecastAmount(BigDecimal.valueOf(3000000.0))
                .source("[{\"id\":10,\"amount\":1000000},{\"id\":20,\"amount\":2000000}]")
                .status(1)
                .build();

        when(headerRepo.findByIdAndCompanyIdAndStatus(mockHeader.getId(), companyId, 1))
                .thenReturn(Optional.of(mockHeader));
        when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(mockHeader.getId(), 1))
                .thenReturn(List.of(detail));

        cashflowForecastService.deleteItem(companyId, userId, mockHeader.getId(), "THU_KHAC", 10L);

        assertEquals(0, BigDecimal.valueOf(2000000.0).compareTo(detail.getForecastAmount()));
        verify(detailRepo).saveAll(anyList());
    }

    @Test
    @DisplayName("getDetails - Should retrieve items and filter by date range")
    void testGetDetails_WithDateFilter() {
        Instant d1 = now.minus(5, ChronoUnit.DAYS);
        Instant d2 = now.plus(5, ChronoUnit.DAYS);
        Instant d3 = now.plus(20, ChronoUnit.DAYS);

        CashflowForecastDetail detail = CashflowForecastDetail.builder()
                .id(2001L)
                .forecastHeaderId(mockHeader.getId())
                .cashflowTypeCode("THU_HDKD")
                .source(String.format("[{\"id\":1,\"forecastDate\":\"%s\",\"amount\":100},{\"id\":2,\"forecastDate\":\"%s\",\"amount\":200},{\"id\":3,\"forecastDate\":\"%s\",\"amount\":300}]",
                        d1, d2, d3))
                .status(1)
                .build();

        when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(mockHeader.getId(), 1))
                .thenReturn(List.of(detail));

        // Filter between d1 and d2
        List<CashflowForecastItemDTO> filtered = cashflowForecastService.getDetails(mockHeader.getId(), d1, d2, "THU_HDKD");

        assertEquals(2, filtered.size());
        assertEquals(1L, filtered.get(0).getId());
        assertEquals(2L, filtered.get(1).getId());
    }

    @Test
    @DisplayName("bulkUpdateItems - Should add new items, update statuses, delete items, re-evaluate formulas, and sync indicators")
    void testBulkUpdateItems_SuccessAndRecalculateAll() {
        CashflowForecastDetail detailInflow = CashflowForecastDetail.builder()
                .id(2001L)
                .forecastHeaderId(mockHeader.getId())
                .cashflowTypeId(301L)
                .cashflowTypeCode("THU_TU_HDKD")
                .cashflowTypeName("Thu từ HĐKD")
                .nature("inflow")
                .forecastAmount(BigDecimal.valueOf(1000.0))
                .source("[{\"id\":10,\"amount\":1000,\"status\":1,\"documentNo\":\"DOC-01\"}]")
                .status(1)
                .build();

        CashflowForecastDetail detailFormula = CashflowForecastDetail.builder()
                .id(2002L)
                .forecastHeaderId(mockHeader.getId())
                .cashflowTypeId(302L)
                .cashflowTypeCode("Tonghop")
                .cashflowTypeName("Tổng hợp thu")
                .nature("inflow")
                .operation("[THU_TU_HDKD]")
                .forecastAmount(BigDecimal.valueOf(1000.0))
                .source("[]")
                .status(1)
                .build();

        ForecastingIndicator indInflow = ForecastingIndicator.builder()
                .id(5001L)
                .forecastHeaderId(mockHeader.getId())
                .code("THU_TU_HDKD")
                .forecastAmount(BigDecimal.valueOf(1000.0))
                .currentValue(BigDecimal.valueOf(1000.0))
                .source("[{\"id\":10,\"amount\":1000,\"status\":1,\"documentNo\":\"DOC-01\"}]")
                .status(1)
                .build();

        ForecastingIndicator indFormula = ForecastingIndicator.builder()
                .id(5002L)
                .forecastHeaderId(mockHeader.getId())
                .code("Tonghop")
                .forecastAmount(BigDecimal.valueOf(1000.0))
                .currentValue(BigDecimal.valueOf(1000.0))
                .operation("[THU_TU_HDKD]")
                .source("[]")
                .status(1)
                .build();

        when(headerRepo.findByIdAndCompanyIdAndStatus(mockHeader.getId(), companyId, 1))
                .thenReturn(Optional.of(mockHeader));
        when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(mockHeader.getId(), 1))
                .thenReturn(List.of(detailInflow, detailFormula));
        when(indicatorRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(mockHeader.getId(), 1))
                .thenReturn(List.of(indInflow, indFormula));
        when(operationEvaluator.evaluate(eq("[THU_TU_HDKD]"), anyMap()))
                .thenAnswer(inv -> {
                    Map<String, BigDecimal> map = inv.getArgument(1);
                    return map.get("THU_TU_HDKD");
                });

        BulkUpdateForecastItemsReq req = new BulkUpdateForecastItemsReq();
        AddForecastItemReq added = new AddForecastItemReq();
        added.setCashflowTypeCode("THU_TU_HDKD");
        added.setAmount(BigDecimal.valueOf(500.0));
        added.setDocumentNo("DOC-02");
        req.setAddedItems(List.of(added));

        mockHeader.setOpeningBalance(BigDecimal.valueOf(200.0));

        cashflowForecastService.bulkUpdateItems(companyId, userId, mockHeader.getId(), req);

        // detailInflow should now be 1000 + 500 = 1500
        assertEquals(0, BigDecimal.valueOf(1500.0).compareTo(detailInflow.getForecastAmount()));
        // detailFormula should be re-evaluated to 1500 (NOT wiped to 0!)
        assertEquals(0, BigDecimal.valueOf(1500.0).compareTo(detailFormula.getForecastAmount()));

        // indInflow and indFormula should be updated to 1500
        assertEquals(0, BigDecimal.valueOf(1500.0).compareTo(indInflow.getForecastAmount()));
        assertEquals(0, BigDecimal.valueOf(1500.0).compareTo(indFormula.getForecastAmount()));

        // header net cash flow should be 1500 (formula line is not double counted!)
        assertEquals(0, BigDecimal.valueOf(1500.0).compareTo(mockHeader.getNetCashflow()));
        // closing balance = 200 + 1500 = 1700
        assertEquals(0, BigDecimal.valueOf(1700.0).compareTo(mockHeader.getClosingBalance()));

        verify(detailRepo).saveAll(anyList());
        verify(indicatorRepo).saveAll(anyList());
        verify(headerRepo).save(mockHeader);
    }

    @Test
    @DisplayName("bulkUpdateItems - Should aggregate parentId summary and out-of-order multi-level formulas without double counting")
    void testBulkUpdateItems_ParentIdAndOutOfOrderFormulas() {
        CashflowForecastDetail detailTopFormula = CashflowForecastDetail.builder()
                .id(401L)
                .forecastHeaderId(mockHeader.getId())
                .cashflowTypeId(300L)
                .cashflowTypeCode("TOP_THU")
                .nature("inflow")
                .type("SUMMARY")
                .operation("[PARENT_THU]")
                .forecastAmount(BigDecimal.ZERO)
                .source("[]")
                .sort(1)
                .status(1)
                .build();

        CashflowForecastDetail detailParentSummary = CashflowForecastDetail.builder()
                .id(402L)
                .forecastHeaderId(mockHeader.getId())
                .cashflowTypeId(301L)
                .cashflowTypeCode("PARENT_THU")
                .nature("inflow")
                .type("SUMMARY")
                .forecastAmount(BigDecimal.ZERO)
                .source("[]")
                .sort(2)
                .status(1)
                .build();

        CashflowForecastDetail detailLeaf = CashflowForecastDetail.builder()
                .id(403L)
                .forecastHeaderId(mockHeader.getId())
                .cashflowTypeId(302L)
                .cashflowTypeParentId(301L)
                .cashflowTypeCode("THU_BAN_HANG")
                .nature("inflow")
                .type("DETAIL")
                .forecastAmount(BigDecimal.valueOf(1000.0))
                .source("[{\"id\":10,\"amount\":1000,\"status\":1,\"documentNo\":\"DOC-01\"}]")
                .sort(3)
                .status(1)
                .build();

        ForecastingIndicator indTop = ForecastingIndicator.builder()
                .id(501L).forecastHeaderId(mockHeader.getId()).code("TOP_THU").type("SUMMARY").operation("[PARENT_THU]").status(1).build();
        ForecastingIndicator indParent = ForecastingIndicator.builder()
                .id(502L).forecastHeaderId(mockHeader.getId()).code("PARENT_THU").type("SUMMARY").status(1).build();
        ForecastingIndicator indLeaf = ForecastingIndicator.builder()
                .id(503L).forecastHeaderId(mockHeader.getId()).code("THU_BAN_HANG").type("DETAIL").parentId(301L).status(1).build();

        when(headerRepo.findByIdAndCompanyIdAndStatus(mockHeader.getId(), companyId, 1))
                .thenReturn(Optional.of(mockHeader));
        when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(mockHeader.getId(), 1))
                .thenReturn(List.of(detailTopFormula, detailParentSummary, detailLeaf));
        when(indicatorRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(mockHeader.getId(), 1))
                .thenReturn(List.of(indTop, indParent, indLeaf));
        when(operationEvaluator.evaluate(eq("[PARENT_THU]"), anyMap()))
                .thenAnswer(inv -> {
                    Map<String, BigDecimal> map = inv.getArgument(1);
                    return map.getOrDefault("PARENT_THU", BigDecimal.ZERO);
                });

        BulkUpdateForecastItemsReq req = new BulkUpdateForecastItemsReq();
        AddForecastItemReq added = new AddForecastItemReq();
        added.setCashflowTypeCode("THU_BAN_HANG");
        added.setAmount(BigDecimal.valueOf(500.0));
        added.setDocumentNo("DOC-02");
        req.setAddedItems(List.of(added));

        mockHeader.setOpeningBalance(BigDecimal.valueOf(200.0));

        cashflowForecastService.bulkUpdateItems(companyId, userId, mockHeader.getId(), req);

        assertEquals(0, BigDecimal.valueOf(1500.0).compareTo(detailLeaf.getForecastAmount()));
        assertEquals(0, BigDecimal.valueOf(1500.0).compareTo(detailParentSummary.getForecastAmount()));
        assertEquals(0, BigDecimal.valueOf(1500.0).compareTo(detailTopFormula.getForecastAmount()));
        assertEquals(0, BigDecimal.valueOf(1500.0).compareTo(indParent.getForecastAmount()));
        assertEquals(0, BigDecimal.valueOf(1500.0).compareTo(indTop.getForecastAmount()));
        assertEquals(0, BigDecimal.valueOf(1500.0).compareTo(mockHeader.getNetCashflow()));
        assertEquals(0, BigDecimal.valueOf(1700.0).compareTo(mockHeader.getClosingBalance()));
    }

    @Test
    @DisplayName("generateForecast - Should correctly map and calculate multi-tier invoices matching distinct CashflowTypes")
    void testGenerateForecast_WithRealStrategiesAndMultiCashflowTypeMatching() {
        // Mock SCM clients for real strategies
        ScmPoShareService mockPoClient = mock(ScmPoShareService.class);
        ScmSoShareService mockSoClient = mock(ScmSoShareService.class);
        com.xdp.erp.accounting.repo.ApTransDetailsRepo mockApDetailsRepo = mock(com.xdp.erp.accounting.repo.ApTransDetailsRepo.class);
        com.xdp.erp.accounting.repo.ArTransDetailsRepo mockArDetailsRepo = mock(com.xdp.erp.accounting.repo.ArTransDetailsRepo.class);
        org.mockito.Mockito.lenient().when(mockPoClient.fetchApprovedPurchaseOrders(any(), any(), any(), any(), anySet())).thenReturn(Collections.emptyList());
        org.mockito.Mockito.lenient().when(mockSoClient.fetchApprovedSalesOrders(any(), any(), any(), any(), anySet())).thenReturn(Collections.emptyList());

        ApForecastSourceProvider apSrc = new ApForecastSourceProvider(apTransHeaderRepo, mockApDetailsRepo, erpMdModuleService);
        ArForecastSourceProvider arSrc = new ArForecastSourceProvider(arTransHeaderRepo, mockArDetailsRepo, erpMdModuleService);
        PoForecastSourceProvider poSrc = new PoForecastSourceProvider(mockPoClient, apTransHeaderRepo, erpMdModuleService);
        SoForecastSourceProvider soSrc = new SoForecastSourceProvider(mockSoClient, arTransHeaderRepo, erpMdModuleService);
        TreasuryForecastSourceProvider trSrc = new TreasuryForecastSourceProvider(treasuryPaymentRepo);
        HistoricalForecastSourceProvider hiSrc = new HistoricalForecastSourceProvider(headerRepo, detailRepo, glTransDetailsRepo);

        ForecastDocumentSourceRegistry realDocRegistry = new ForecastDocumentSourceRegistry(List.of(apSrc, arSrc, poSrc, soSrc, trSrc, hiSrc));
        ForecastStrategyRegistry realRegistry = new ForecastStrategyRegistry(realDocRegistry);

        when(strategyRegistry.getStrategy(ForecastingMethod.AP_DIRECT_DUE_DATE)).thenReturn(realRegistry.getStrategy(ForecastingMethod.AP_DIRECT_DUE_DATE));
        when(strategyRegistry.getStrategy(ForecastingMethod.AR_DIRECT_DUE_DATE)).thenReturn(realRegistry.getStrategy(ForecastingMethod.AR_DIRECT_DUE_DATE));

        // 1. 4 Cashflow Types
        CashflowTypeDTO cfThuHang = CashflowTypeDTO.builder()
                .id(1L).cashflowTypeCode("THU_BAN_HANG").cashflowTypeName("Thu bán hàng")
                .nature("inflow").forecastingMethod(ForecastingMethod.AR_DIRECT_DUE_DATE).sort(1).build();

        CashflowTypeDTO cfThuDV = CashflowTypeDTO.builder()
                .id(2L).cashflowTypeCode("THU_DICH_VU").cashflowTypeName("Thu dịch vụ")
                .nature("inflow").forecastingMethod(ForecastingMethod.AR_DIRECT_DUE_DATE).sort(2).build();

        CashflowTypeDTO cfChiHang = CashflowTypeDTO.builder()
                .id(3L).cashflowTypeCode("CHI_MUA_HANG").cashflowTypeName("Chi mua nguyên vật liệu")
                .nature("outflow").forecastingMethod(ForecastingMethod.AP_DIRECT_DUE_DATE).sort(3).build();

        CashflowTypeDTO cfChiDien = CashflowTypeDTO.builder()
                .id(4L).cashflowTypeCode("CHI_TIEN_DIEN").cashflowTypeName("Chi tiền điện")
                .nature("outflow").forecastingMethod(ForecastingMethod.AP_DIRECT_DUE_DATE).sort(4).build();

        CashflowTypeDTO cfLCTT = CashflowTypeDTO.builder()
                .id(5L).cashflowTypeCode("LCTT_THUAN").cashflowTypeName("Lưu chuyển tiền thuần")
                .nature("net").operation("[THU_BAN_HANG] + [THU_DICH_VU] - [CHI_MUA_HANG] - [CHI_TIEN_DIEN]").sort(5).build();

        List<CashflowTypeDTO> allCfTypes = new ArrayList<>(List.of(cfThuHang, cfThuDV, cfChiHang, cfChiDien, cfLCTT));

        // 2. Invoices
        // AR Invoices
        ArTransHeader invAr1 = new ArTransHeader();
        invAr1.setId(1001L);
        invAr1.setDocumentNumber("HD-BAN-01");
        invAr1.setCashflowTypeId(1L); // mapped to cfThuHang (1L)
        invAr1.setDueDate(now.plus(2, ChronoUnit.DAYS));
        invAr1.setDebitAmount(BigDecimal.valueOf(100000000.0));
        invAr1.setPaymentAmount(BigDecimal.valueOf(20000000.0)); // Remaining: 80,000,000

        ArTransHeader invAr2 = new ArTransHeader();
        invAr2.setId(1002L);
        invAr2.setDocumentNumber("HD-DV-01");
        invAr2.setCashflowTypeId(2L); // mapped to cfThuDV (2L)
        invAr2.setDueDate(now.plus(4, ChronoUnit.DAYS));
        invAr2.setDebitAmount(BigDecimal.valueOf(50000000.0));
        invAr2.setPaymentAmount(BigDecimal.ZERO); // Remaining: 50,000,000

        ArTransHeader invArPaid = new ArTransHeader();
        invArPaid.setId(1003L);
        invArPaid.setDocumentNumber("HD-PAID-01");
        invArPaid.setCashflowTypeId(1L);
        invArPaid.setDueDate(now.plus(5, ChronoUnit.DAYS));
        invArPaid.setDebitAmount(BigDecimal.valueOf(30000000.0));
        invArPaid.setPaymentAmount(BigDecimal.valueOf(30000000.0)); // Fully paid -> Ignored

        ArTransHeader invArPastMonth = new ArTransHeader();
        invArPastMonth.setId(1099L);
        invArPastMonth.setDocumentNumber("HD-PAST-MONTH");
        invArPastMonth.setCashflowTypeId(1L);
        invArPastMonth.setDueDate(now.minus(60, ChronoUnit.DAYS)); // Past month!
        invArPastMonth.setDebitAmount(BigDecimal.valueOf(99000000.0));
        invArPastMonth.setPaymentAmount(BigDecimal.ZERO);

        // AP Invoices
        ApTransHeader invAp1 = new ApTransHeader();
        invAp1.setId(2001L);
        invAp1.setDocumentNumber("HD-MUA-01");
        invAp1.setCashflowTypeId(3L); // mapped to cfChiHang (3L)
        invAp1.setDueDate(now.plus(3, ChronoUnit.DAYS));
        invAp1.setCreditAmount(BigDecimal.valueOf(60000000.0));
        invAp1.setPaymentAmount(BigDecimal.valueOf(10000000.0)); // Remaining: 50,000,000

        ApTransHeader invAp2 = new ApTransHeader();
        invAp2.setId(2002L);
        invAp2.setDocumentNumber("HD-DIEN-01");
        invAp2.setCashflowTypeId(4L); // mapped to cfChiDien (4L)
        invAp2.setDueDate(now.plus(6, ChronoUnit.DAYS));
        invAp2.setCreditAmount(BigDecimal.valueOf(15000000.0));
        invAp2.setPaymentAmount(BigDecimal.ZERO); // Remaining: 15,000,000

        when(headerRepo.findByIdAndCompanyIdAndStatus(mockHeader.getId(), companyId, 1)).thenReturn(Optional.of(mockHeader));
        when(erpMdModuleService.getAllCashflowTypes(companyId, userId)).thenReturn(allCfTypes);
        when(arTransHeaderRepo.findApprovedInvoicesForForecast(eq(companyId), any(), any())).thenReturn(List.of(invAr1, invAr2, invArPaid, invArPastMonth));
        when(apTransHeaderRepo.findApprovedInvoicesForForecast(eq(companyId), any(), any())).thenReturn(List.of(invAp1, invAp2));

        when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(mockHeader.getId(), 1)).thenReturn(Collections.emptyList());

        // Execute
        CashflowForecastHeaderDTO result = cashflowForecastService.generateForecast(companyId, userId, mockHeader.getId());
        assertNotNull(result);

        // Verify saveAll captured details
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<CashflowForecastDetail>> captor = ArgumentCaptor.forClass(List.class);
        verify(detailRepo).saveAll(captor.capture());
        List<CashflowForecastDetail> saved = captor.getValue();
        assertEquals(5, saved.size());

        // Verify each distinct cashflow detail has exact matched amount and invoice source
        CashflowForecastDetail dThuHang = saved.stream().filter(d -> "THU_BAN_HANG".equals(d.getCashflowTypeCode())).findFirst().orElseThrow();
        assertEquals(0, BigDecimal.valueOf(130000000.0).compareTo(dThuHang.getForecastAmount()));
        assertTrue(dThuHang.getSource().contains("HD-BAN-01"));
        assertTrue(dThuHang.getSource().contains("HD-PAID-01"));
        assertFalse(dThuHang.getSource().contains("HD-DV-01"));
        assertFalse(dThuHang.getSource().contains("HD-PAST-MONTH"));

        CashflowForecastDetail dThuDV = saved.stream().filter(d -> "THU_DICH_VU".equals(d.getCashflowTypeCode())).findFirst().orElseThrow();
        assertEquals(0, BigDecimal.valueOf(50000000.0).compareTo(dThuDV.getForecastAmount()));
        assertTrue(dThuDV.getSource().contains("HD-DV-01"));
        assertFalse(dThuDV.getSource().contains("HD-BAN-01"));

        CashflowForecastDetail dChiHang = saved.stream().filter(d -> "CHI_MUA_HANG".equals(d.getCashflowTypeCode())).findFirst().orElseThrow();
        assertEquals(0, BigDecimal.valueOf(60000000.0).compareTo(dChiHang.getForecastAmount()));
        assertTrue(dChiHang.getSource().contains("HD-MUA-01"));
        assertFalse(dChiHang.getSource().contains("HD-DIEN-01"));

        CashflowForecastDetail dChiDien = saved.stream().filter(d -> "CHI_TIEN_DIEN".equals(d.getCashflowTypeCode())).findFirst().orElseThrow();
        assertEquals(0, BigDecimal.valueOf(15000000.0).compareTo(dChiDien.getForecastAmount()));
        assertTrue(dChiDien.getSource().contains("HD-DIEN-01"));
        assertFalse(dChiDien.getSource().contains("HD-MUA-01"));

        // Net SpEL: 130,000,000 + 50,000,000 - 60,000,000 - 15,000,000 = 105,000,000
        CashflowForecastDetail dLCTT = saved.stream().filter(d -> "LCTT_THUAN".equals(d.getCashflowTypeCode())).findFirst().orElseThrow();
        assertEquals(0, BigDecimal.valueOf(105000000.0).compareTo(dLCTT.getForecastAmount()));

        // Header Net Flow: (130M + 50M) - (60M + 15M) = 105,000,000
        // Header Closing: 10,000,000 (Opening) + 105,000,000 = 115,000,000
        assertEquals(0, BigDecimal.valueOf(105000000.0).compareTo(mockHeader.getNetCashflow()));
        assertEquals(0, BigDecimal.valueOf(115000000.0).compareTo(mockHeader.getClosingBalance()));
    }

    @Test
    @DisplayName("getAvailableDocuments - Should delegate to registry and exclude existing forecast items")
    void testGetAvailableDocuments_DelegatesToRegistry() {
        when(headerRepo.findByIdAndCompanyIdAndStatus(mockHeader.getId(), companyId, 1))
                .thenReturn(Optional.of(mockHeader));

        CashflowForecastDetail detail = CashflowForecastDetail.builder()
                .forecastHeaderId(mockHeader.getId())
                .cashflowTypeCode("THU_BAN_HANG")
                .nature("inflow")
                .source("[{\"documentNo\":\"HD-EXISTING-01\",\"refDocumentId\":\"101\"}]")
                .build();

        when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(mockHeader.getId(), 1))
                .thenReturn(List.of(detail));

        com.xdp.erp.accounting.new_feature.provider.ForecastDocumentSourceProvider mockProvider =
                mock(com.xdp.erp.accounting.new_feature.provider.ForecastDocumentSourceProvider.class);

        when(documentSourceRegistry.getProviders(eq("AR"), any()))
                .thenReturn(List.of(mockProvider));

        AvailableForecastDocumentDTO doc = AvailableForecastDocumentDTO.builder()
                .documentNo("HD-AVAILABLE-01")
                .refDocumentId("102")
                .source("AR")
                .amount(BigDecimal.valueOf(500))
                .forecastDate(now)
                .build();

        when(mockProvider.fetchDocuments(any())).thenReturn(List.of(doc));

        List<AvailableForecastDocumentDTO> results = cashflowForecastService.getAvailableDocuments(
                companyId, userId, mockHeader.getId(), "AR", "THU_BAN_HANG", null, null, null
        );

        assertEquals(1, results.size());
        assertEquals("HD-AVAILABLE-01", results.get(0).getDocumentNo());

        ArgumentCaptor<DocumentSearchCriteria> criteriaCaptor = ArgumentCaptor.forClass(DocumentSearchCriteria.class);
        verify(mockProvider).fetchDocuments(criteriaCaptor.capture());
        assertFalse(criteriaCaptor.getValue().isIncludeOverdue());
    }

    @Test
    @DisplayName("getAvailableDocuments - Should filter active providers by forecastSources from CashflowTypeDTO")
    void testGetAvailableDocuments_FilterByForecastSources() {
        when(headerRepo.findByIdAndCompanyIdAndStatus(mockHeader.getId(), companyId, 1))
                .thenReturn(Optional.of(mockHeader));

        CashflowForecastDetail detail = CashflowForecastDetail.builder()
                .forecastHeaderId(mockHeader.getId())
                .cashflowTypeId(10L)
                .cashflowTypeCode("THU_BAN_HANG")
                .nature("inflow")
                .forecastingMethod(ForecastingMethod.AR_DIRECT_DUE_DATE)
                .build();

        when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(mockHeader.getId(), 1))
                .thenReturn(List.of(detail));

        CashflowTypeDTO cfDto = CashflowTypeDTO.builder()
                .id(10L)
                .cashflowTypeCode("THU_BAN_HANG")
                .nature("inflow")
                .forecastingMethod(ForecastingMethod.AR_DIRECT_DUE_DATE)
                .forecastSources(List.of("AR")) // Chỉ cho phép nguồn AR, loại trừ SO và GL
                .build();

        when(erpMdModuleService.getAllCashflowTypes(eq(companyId), any()))
                .thenReturn(List.of(cfDto));

        com.xdp.erp.accounting.new_feature.provider.ForecastDocumentSourceProvider arProvider =
                mock(com.xdp.erp.accounting.new_feature.provider.ForecastDocumentSourceProvider.class);
        when(arProvider.getSource()).thenReturn("AR");

        com.xdp.erp.accounting.new_feature.provider.ForecastDocumentSourceProvider soProvider =
                mock(com.xdp.erp.accounting.new_feature.provider.ForecastDocumentSourceProvider.class);
        when(soProvider.getSource()).thenReturn("SO");

        when(documentSourceRegistry.getProvidersForMethod(ForecastingMethod.AR_DIRECT_DUE_DATE))
                .thenReturn(List.of(arProvider, soProvider));

        AvailableForecastDocumentDTO arDoc = AvailableForecastDocumentDTO.builder()
                .documentNo("HD-AR-1")
                .source("AR")
                .amount(BigDecimal.valueOf(1000))
                .forecastDate(now)
                .build();
        when(arProvider.fetchDocuments(any())).thenReturn(List.of(arDoc));

        // Gọi không truyền param source
        List<AvailableForecastDocumentDTO> results = cashflowForecastService.getAvailableDocuments(
                companyId, userId, mockHeader.getId(), null, "THU_BAN_HANG", null, null, null
        );

        assertEquals(1, results.size());
        assertEquals("HD-AR-1", results.get(0).getDocumentNo());

        // verify arProvider được gọi, còn soProvider không được gọi vì không nằm trong forecastSources
        verify(arProvider).fetchDocuments(any());
        verify(soProvider, never()).fetchDocuments(any());
    }

    @Test
    @DisplayName("generateForecast - Should calculate and persist actualAmount onto details")
    void testGenerateForecast_PersistsActualAmountOnDetails() {
        when(headerRepo.findByIdAndCompanyIdAndStatus(mockHeader.getId(), companyId, 1))
                .thenReturn(Optional.of(mockHeader));

        CashflowTypeDTO cfDto = CashflowTypeDTO.builder()
                .id(1L)
                .cashflowTypeCode("THU_01")
                .cashflowTypeName("Thu KD")
                .nature("inflow")
                .forecastingMethod(ForecastingMethod.AR_DIRECT_DUE_DATE)
                .sort(1)
                .build();
        when(erpMdModuleService.getAllCashflowTypes(companyId, userId)).thenReturn(List.of(cfDto));

        ForecastDataProviderStrategy mockStrategy = mock(ForecastDataProviderStrategy.class);
        when(strategyRegistry.getStrategy(ForecastingMethod.AR_DIRECT_DUE_DATE)).thenReturn(Optional.of(mockStrategy));
        CashflowForecastItemDTO itemDto = CashflowForecastItemDTO.builder()
                .id(11L)
                .source("AR")
                .documentNo("HD-01")
                .amount(new BigDecimal("10000000.00"))
                .build();
        when(mockStrategy.collectForecastItems(any(), any(), any(), any(), any()))
                .thenReturn(List.of(itemDto));

        // Mock actual amount service calculation
        doAnswer(invocation -> {
            List<CashflowForecastDetail> details = invocation.getArgument(1);
            for (CashflowForecastDetail d : details) {
                d.setActualAmount(new BigDecimal("8000000.00"));
            }
            return Collections.emptyMap();
        }).when(actualAmountService).calculateActualAmountsForDetails(eq(companyId), anyList());

        when(headerRepo.findByIdAndCompanyIdAndStatus(mockHeader.getId(), companyId, 1))
                .thenReturn(Optional.of(mockHeader));

        ArgumentCaptor<List<CashflowForecastDetail>> captor = ArgumentCaptor.forClass(List.class);

        cashflowForecastService.generateForecast(companyId, userId, mockHeader.getId());

        verify(detailRepo).saveAll(captor.capture());
        List<CashflowForecastDetail> savedDetails = captor.getValue();
        assertNotNull(savedDetails);
        assertFalse(savedDetails.isEmpty());
        assertEquals(0, new BigDecimal("8000000.00").compareTo(savedDetails.get(0).getActualAmount()));
    }

    @Test
    @DisplayName("syncActualAmounts - Should recalculate and save actual amounts for existing details")
    void testSyncActualAmounts() {
        when(headerRepo.findByIdAndCompanyIdAndStatus(mockHeader.getId(), companyId, 1))
                .thenReturn(Optional.of(mockHeader));

        CashflowForecastDetail detail = CashflowForecastDetail.builder()
                .id(501L)
                .forecastHeaderId(mockHeader.getId())
                .cashflowTypeCode("THU_01")
                .forecastAmount(new BigDecimal("20000000.00"))
                .status(1)
                .build();
        when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(mockHeader.getId(), 1))
                .thenReturn(List.of(detail));

        doAnswer(invocation -> {
            List<CashflowForecastDetail> details = invocation.getArgument(1);
            for (CashflowForecastDetail d : details) {
                d.setActualAmount(new BigDecimal("15000000.00"));
            }
            return Collections.emptyMap();
        }).when(actualAmountService).calculateActualAmountsForDetails(eq(companyId), anyList());

        cashflowForecastService.syncActualAmounts(companyId, userId, mockHeader.getId());

        verify(actualAmountService).calculateActualAmountsForDetails(eq(companyId), anyList());
        verify(detailRepo).saveAll(anyList());
        assertEquals(0, new BigDecimal("15000000.00").compareTo(detail.getActualAmount()));
    }

    @Test
    @DisplayName("generateForecast - Indicator with ForecastingMethod.MANUAL should create source MANUAL and preserve amount")
    void testGenerateForecast_ManualMethod_Success() {
        when(headerRepo.findByIdAndCompanyIdAndStatus(mockHeader.getId(), companyId, 1))
                .thenReturn(Optional.of(mockHeader));

        ForecastingIndicator manualInd = ForecastingIndicator.builder()
                .id(105L)
                .forecastHeaderId(mockHeader.getId())
                .code("MANUAL_SALARY")
                .name("Lương nhân viên thủ công")
                .nature("outflow")
                .forecastingMethod(ForecastingMethod.MANUAL)
                .targetValue(new BigDecimal("45000000.00"))
                .sort(1)
                .status(1)
                .build();

        when(indicatorRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(mockHeader.getId(), 1))
                .thenReturn(List.of(manualInd));

        cashflowForecastService.generateForecast(companyId, userId, mockHeader.getId());

        verify(detailRepo).saveAll(argThat(list -> {
            List<CashflowForecastDetail> details = (List<CashflowForecastDetail>) list;
            CashflowForecastDetail manualDetail = details.stream()
                    .filter(d -> "MANUAL_SALARY".equals(d.getCashflowTypeCode()))
                    .findFirst()
                    .orElse(null);
            assertNotNull(manualDetail);
            assertEquals(ForecastingMethod.MANUAL, manualDetail.getForecastingMethod());
            assertEquals(0, new BigDecimal("45000000.00").compareTo(manualDetail.getForecastAmount()));
            assertTrue(manualDetail.getSource().contains("\"source\":\"MANUAL\""));
            return true;
        }));
    }

    @Test
    @DisplayName("bulkUpdateItems - With detailAmountUpdates should update forecast amount directly for MANUAL indicator")
    void testBulkUpdateItems_DetailAmountUpdates_Success() {
        when(headerRepo.findByIdAndCompanyIdAndStatus(mockHeader.getId(), companyId, 1))
                .thenReturn(Optional.of(mockHeader));

        CashflowForecastDetail detail = CashflowForecastDetail.builder()
                .id(205L)
                .forecastHeaderId(mockHeader.getId())
                .cashflowTypeCode("MANUAL_EXPENSE")
                .forecastingMethod(ForecastingMethod.MANUAL)
                .forecastAmount(new BigDecimal("10000000.00"))
                .source("[{\"id\":1,\"source\":\"MANUAL\",\"amount\":10000000,\"status\":1}]")
                .status(1)
                .build();

        when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(mockHeader.getId(), 1))
                .thenReturn(List.of(detail));

        BulkUpdateForecastItemsReq req = BulkUpdateForecastItemsReq.builder()
                .forecastHeaderId(mockHeader.getId())
                .detailAmountUpdates(List.of(
                        BulkUpdateForecastItemsReq.DetailAmountUpdateDTO.builder()
                                .cashflowTypeCode("MANUAL_EXPENSE")
                                .forecastAmount(new BigDecimal("35000000.00"))
                                .build()
                ))
                .build();

        cashflowForecastService.bulkUpdateItems(companyId, userId, mockHeader.getId(), req);

        assertEquals(0, new BigDecimal("35000000.00").compareTo(detail.getForecastAmount()));
        assertTrue(detail.getSource().contains("35000000"));
        verify(headerRepo).save(mockHeader);
    }

    @Test
    @DisplayName("bulkUpdateItems - With item amount update in itemStatusUpdates should update item amount")
    void testBulkUpdateItems_ItemAmountUpdate_Success() {
        when(headerRepo.findByIdAndCompanyIdAndStatus(mockHeader.getId(), companyId, 1))
                .thenReturn(Optional.of(mockHeader));

        CashflowForecastDetail detail = CashflowForecastDetail.builder()
                .id(206L)
                .forecastHeaderId(mockHeader.getId())
                .cashflowTypeCode("CF_INFLOW")
                .forecastAmount(new BigDecimal("10000000.00"))
                .source("[{\"id\":99,\"source\":\"MANUAL\",\"amount\":10000000,\"status\":1}]")
                .status(1)
                .build();

        when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(mockHeader.getId(), 1))
                .thenReturn(List.of(detail));

        BulkUpdateForecastItemsReq req = BulkUpdateForecastItemsReq.builder()
                .forecastHeaderId(mockHeader.getId())
                .itemStatusUpdates(List.of(
                        BulkUpdateForecastItemsReq.ItemStatusUpdateDTO.builder()
                                .itemId(99L)
                                .cashflowTypeCode("CF_INFLOW")
                                .status(1)
                                .amount(new BigDecimal("22000000.00"))
                                .build()
                ))
                .build();

        cashflowForecastService.bulkUpdateItems(companyId, userId, mockHeader.getId(), req);

        assertEquals(0, new BigDecimal("22000000.00").compareTo(detail.getForecastAmount()));
        assertTrue(detail.getSource().contains("22000000"));
    }

    @Test
    @DisplayName("syncAllActiveForecastActualAmounts - Should sync all active forecast headers")
    void testSyncAllActiveForecastActualAmounts_Success() {
        CashflowForecastHeader h1 = CashflowForecastHeader.builder()
                .id(101L)
                .companyId(companyId)
                .forecastPeriod("08/2026")
                .status(1)
                .build();
        CashflowForecastHeader h2 = CashflowForecastHeader.builder()
                .id(102L)
                .companyId(companyId)
                .forecastPeriod("09/2026")
                .status(1)
                .build();

        when(headerRepo.findByStatus(1)).thenReturn(List.of(h1, h2));
        when(headerRepo.findByIdAndCompanyIdAndStatus(101L, companyId, 1)).thenReturn(Optional.of(h1));
        when(headerRepo.findByIdAndCompanyIdAndStatus(102L, companyId, 1)).thenReturn(Optional.of(h2));
        when(detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(anyLong(), eq(1)))
                .thenReturn(Collections.emptyList());

        cashflowForecastService.syncAllActiveForecastActualAmounts();

        verify(headerRepo).findByStatus(1);
    }

    @Test
    @DisplayName("syncAllActiveForecastActualAmounts - Should sync both forecast and actual amounts for active headers")
    void testSyncAllActiveForecastActualAmounts_SyncsBothForecastAndActual() {
        CashflowForecastHeader h = CashflowForecastHeader.builder()
                .id(201L)
                .companyId(companyId)
                .forecastPeriod("10/2026")
                .status(1)
                .startDate(Instant.now())
                .endDate(Instant.now())
                .build();

        ForecastingIndicator ind = ForecastingIndicator.builder()
                .id(301L)
                .companyId(companyId)
                .forecastHeaderId(201L)
                .code("MANUAL_CF")
                .name("Manual Flow")
                .forecastingMethod(ForecastingMethod.MANUAL)
                .nature("inflow")
                .forecastAmount(BigDecimal.valueOf(5000000))
                .status(1)
                .build();

        when(headerRepo.findByStatus(1)).thenReturn(List.of(h));
        when(headerRepo.findByIdAndCompanyIdAndStatus(201L, companyId, 1)).thenReturn(Optional.of(h));
        when(indicatorRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(201L, 1)).thenReturn(List.of(ind));

        cashflowForecastService.syncAllActiveForecastActualAmounts();

        verify(headerRepo).findByStatus(1);
        verify(detailRepo).saveAll(any());
        verify(actualAmountService).calculateActualAmountsForDetails(eq(companyId), any());
    }

    @Test
    @DisplayName("cleanCancelledDocumentsFromDetails - Should remove cancelled AP invoices and recalculate forecast amount")
    void testCleanCancelledDocumentsFromDetails_PurgesCancelledApInvoice() {
        CashflowForecastItemDTO validItem = CashflowForecastItemDTO.builder()
                .id(1L)
                .source("AP")
                .refDocumentId("501")
                .documentNo("AP-INV-501")
                .amount(new BigDecimal("10000000.00"))
                .status(1)
                .build();

        CashflowForecastItemDTO cancelledItem = CashflowForecastItemDTO.builder()
                .id(2L)
                .source("AP")
                .refDocumentId("502")
                .documentNo("AP-INV-502")
                .amount(new BigDecimal("5000000.00"))
                .status(1)
                .build();

        CashflowForecastDetail detail = CashflowForecastDetail.builder()
                .id(10L)
                .companyId(companyId)
                .forecastHeaderId(mockHeader.getId())
                .cashflowTypeCode("CF_AP")
                .nature("outflow")
                .forecastAmount(new BigDecimal("15000000.00"))
                .source(com.xdp.erp.accounting.new_feature.utils.CashflowCommonUtils.writeItemsJson(objectMapper, List.of(validItem, cancelledItem)))
                .status(1)
                .build();

        // AP 501: Active and Approved
        ApTransHeader ap501 = ApTransHeader.builder()
                .id(501L)
                .status(1)
                .transStage(3)
                .cancelStatus(0)
                .build();

        // AP 502: Approved earlier but then CANCELLED (cancelStatus = 2)
        ApTransHeader ap502 = ApTransHeader.builder()
                .id(502L)
                .status(1)
                .transStage(3)
                .cancelStatus(2)
                .build();

        when(apTransHeaderRepo.findAllById(any())).thenReturn(List.of(ap501, ap502));

        boolean anyRemoved = cashflowForecastService.cleanCancelledDocumentsFromDetails(companyId, List.of(detail));

        assertTrue(anyRemoved);
        assertEquals(0, new BigDecimal("10000000.00").compareTo(detail.getForecastAmount()));
        assertFalse(detail.getSource().contains("AP-INV-502"));
        assertTrue(detail.getSource().contains("AP-INV-501"));
    }
}

