package com.xdp.erp.accounting.new_feature.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.erp.accounting.new_feature.constant.ApplicationConstant.ValidationCode;
import com.xdp.erp.accounting.new_feature.dto.ForecastingIndicatorDTO;
import com.xdp.erp.accounting.new_feature.model.CashflowForecastHeader;
import com.xdp.erp.accounting.new_feature.model.ForecastingIndicator;
import com.xdp.erp.accounting.new_feature.repo.CashflowForecastDetailRepo;
import com.xdp.erp.accounting.new_feature.repo.CashflowForecastHeaderRepo;
import com.xdp.erp.accounting.new_feature.repo.ForecastingIndicatorRepo;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.md.sdk.dto.erp.CashflowTypeDTO;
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

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Unit Tests for ForecastingIndicatorService")
class ForecastingIndicatorServiceTest {

    @Mock
    private ForecastingIndicatorRepo indicatorRepo;

    @Mock
    private CashflowForecastHeaderRepo headerRepo;

    @Mock
    private CashflowForecastDetailRepo detailRepo;

    @Mock
    private ErpMdModuleService erpMdModuleService;

    @Spy
    private ObjectMapper objectMapper = new ObjectMapper();

    @InjectMocks
    private ForecastingIndicatorService indicatorService;

    private Long companyId;
    private String userId;
    private CashflowForecastHeader mockHeader1;
    private CashflowForecastHeader mockHeader2;
    private ForecastingIndicator mockIndicator1;

    @BeforeEach
    void setUp() {
        companyId = 137L;
        userId = "user-test";

        mockHeader1 = CashflowForecastHeader.builder()
                .id(1001L)
                .companyId(companyId)
                .forecastPeriod("08/2026")
                .periodType("MONTH")
                .startDate(Instant.parse("2026-08-01T00:00:00Z"))
                .endDate(Instant.parse("2026-08-31T23:59:59Z"))
                .openingBalance(BigDecimal.valueOf(10000000.0))
                .status(1)
                .build();

        mockHeader2 = CashflowForecastHeader.builder()
                .id(1002L)
                .companyId(companyId)
                .forecastPeriod("09/2026")
                .periodType("MONTH")
                .startDate(Instant.parse("2026-09-01T00:00:00Z"))
                .endDate(Instant.parse("2026-09-30T23:59:59Z"))
                .openingBalance(BigDecimal.ZERO)
                .status(1)
                .build();

        mockIndicator1 = ForecastingIndicator.builder()
                .id(501L)
                .companyId(companyId)
                .forecastHeaderId(1001L)
                .forecastPeriod("08/2026")
                .code("CF001")
                .name("Thu bán hàng")
                .nature("inflow")
                .forecastingMethod(ForecastingMethod.AR_DIRECT_DUE_DATE)
                .sort(1)
                .targetValue(BigDecimal.valueOf(1000000.0))
                .forecastAmount(BigDecimal.valueOf(1200000.0))
                .currentValue(BigDecimal.valueOf(1200000.0))
                .source("[]")
                .isCustom(false)
                .status(1)
                .build();
    }

    @Test
    @DisplayName("getByHeaderId - Should return mapped DTO list when header exists")
    void testGetByHeaderId_Success() {
        when(headerRepo.findByIdAndCompanyIdAndStatus(1001L, companyId, 1))
                .thenReturn(Optional.of(mockHeader1));
        when(indicatorRepo.findByForecastHeaderIdOrderBySortAsc(1001L))
                .thenReturn(List.of(mockIndicator1));

        List<ForecastingIndicatorDTO> result = indicatorService.getByHeaderId(companyId, 1001L);

        assertNotNull(result);
        assertEquals(1, result.size());
        assertEquals("CF001", result.get(0).getCode());
        assertEquals("Thu bán hàng", result.get(0).getName());
        assertEquals(ForecastingMethod.AR_DIRECT_DUE_DATE, result.get(0).getForecastingMethod());
    }

    @Test
    @DisplayName("getByHeaderId - Should throw BusinessException when header does not exist")
    void testGetByHeaderId_NotFound_ThrowsException() {
        when(headerRepo.findByIdAndCompanyIdAndStatus(999L, companyId, 1))
                .thenReturn(Optional.empty());

        BusinessException ex = assertThrows(BusinessException.class, () ->
                indicatorService.getByHeaderId(companyId, 999L)
        );
        assertEquals(ValidationCode.cashflow_forecast_not_found.getMsg(), ex.getMessage());
    }


    @Test
    @DisplayName("bulkUpdate - Should update existing, create new, and delete removed indicators")
    void testBulkUpdate_Success() {
        when(headerRepo.findByIdAndCompanyIdAndStatus(1001L, companyId, 1))
                .thenReturn(Optional.of(mockHeader1));

        ForecastingIndicator existingIndicator2 = ForecastingIndicator.builder()
                .id(502L)
                .companyId(companyId)
                .forecastHeaderId(1001L)
                .code("CF002")
                .name("Thu khác")
                .nature("inflow")
                .status(1)
                .build();

        when(indicatorRepo.findByForecastHeaderIdOrderBySortAsc(1001L))
                .thenReturn(List.of(mockIndicator1, existingIndicator2));

        // Request contains updated CF001 and new CF003 (CF002 is omitted -> will be soft deleted)
        ForecastingIndicatorDTO updateDto = ForecastingIndicatorDTO.builder()
                .id(501L)
                .code("CF001")
                .name("Thu đã cập nhật")
                .operation("[A] + [B]")
                .targetValue(BigDecimal.valueOf(5000000.0))
                .build();

        ForecastingIndicatorDTO newDto = ForecastingIndicatorDTO.builder()
                .code("CF003")
                .name("Chỉ tiêu mới thêm")
                .nature("outflow")
                .forecastingMethod(ForecastingMethod.AP_DIRECT_DUE_DATE)
                .build();

        ForecastingIndicatorDTO.BulkUpdateReq req = ForecastingIndicatorDTO.BulkUpdateReq.builder()
                .indicators(List.of(updateDto, newDto))
                .deleteRemoved(true)
                .build();

        indicatorService.bulkUpdate(companyId, userId, 1001L, req);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ForecastingIndicator>> captor = ArgumentCaptor.forClass(List.class);
        verify(indicatorRepo).saveAll(captor.capture());

        List<ForecastingIndicator> saved = captor.getValue();
        assertEquals(3, saved.size()); // 501 (updated), new (created), 502 (soft deleted)

        ForecastingIndicator updatedEntity = saved.stream().filter(e -> Long.valueOf(501L).equals(e.getId())).findFirst().orElseThrow();
        assertEquals("Thu đã cập nhật", updatedEntity.getName());
        assertEquals("[A] + [B]", updatedEntity.getOperation());
        assertEquals(0, BigDecimal.valueOf(5000000.0).compareTo(updatedEntity.getTargetValue()));

        ForecastingIndicator deletedEntity = saved.stream().filter(e -> Long.valueOf(502L).equals(e.getId())).findFirst().orElseThrow();
        assertEquals(0, deletedEntity.getStatus());

        ForecastingIndicator newEntity = saved.stream().filter(e -> "CF003".equals(e.getCode())).findFirst().orElseThrow();
        assertEquals("Chỉ tiêu mới thêm", newEntity.getName());
        assertTrue(newEntity.getIsCustom());
        assertEquals(1, newEntity.getStatus());
    }

    @Test
    @DisplayName("copy - Should copy indicators from source period to target period resetting actual amounts")
    void testCopy_Success() {
        ForecastingIndicatorDTO.CopyReq req = ForecastingIndicatorDTO.CopyReq.builder()
                .sourceHeaderId(1001L)
                .targetHeaderId(1002L)
                .isOverride(false)
                .build();

        when(headerRepo.findByIdAndCompanyIdAndStatus(1001L, companyId, 1))
                .thenReturn(Optional.of(mockHeader1));
        when(headerRepo.findByIdAndCompanyIdAndStatus(1002L, companyId, 1))
                .thenReturn(Optional.of(mockHeader2));

        when(indicatorRepo.findByForecastHeaderIdOrderBySortAsc(1001L))
                .thenReturn(List.of(mockIndicator1));
        when(indicatorRepo.findByForecastHeaderIdOrderBySortAsc(1002L))
                .thenReturn(Collections.emptyList());

        indicatorService.copy(companyId, userId, req);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ForecastingIndicator>> captor = ArgumentCaptor.forClass(List.class);
        verify(indicatorRepo).saveAll(captor.capture());

        List<ForecastingIndicator> copied = captor.getValue();
        assertEquals(1, copied.size());
        ForecastingIndicator c = copied.get(0);
        assertEquals(1002L, c.getForecastHeaderId());
        assertEquals("09/2026", c.getForecastPeriod());
        assertEquals("CF001", c.getCode());
        assertEquals(0, BigDecimal.ZERO.compareTo(c.getForecastAmount())); // Reset to 0
        assertEquals(0, BigDecimal.ZERO.compareTo(c.getCurrentValue())); // Reset to 0
        assertEquals("[]", c.getSource()); // Reset source
    }

    @Test
    @DisplayName("copy - Target already configured without override should throw BusinessException")
    void testCopy_TargetConfigured_WithoutOverride_ThrowsException() {
        ForecastingIndicatorDTO.CopyReq req = ForecastingIndicatorDTO.CopyReq.builder()
                .sourceHeaderId(1001L)
                .targetHeaderId(1002L)
                .isOverride(false)
                .build();

        when(headerRepo.findByIdAndCompanyIdAndStatus(1001L, companyId, 1))
                .thenReturn(Optional.of(mockHeader1));
        when(headerRepo.findByIdAndCompanyIdAndStatus(1002L, companyId, 1))
                .thenReturn(Optional.of(mockHeader2));

        when(indicatorRepo.findByForecastHeaderIdOrderBySortAsc(1001L))
                .thenReturn(List.of(mockIndicator1));
        when(indicatorRepo.findByForecastHeaderIdOrderBySortAsc(1002L))
                .thenReturn(List.of(mockIndicator1)); // Already has indicators

        BusinessException ex = assertThrows(BusinessException.class, () ->
                indicatorService.copy(companyId, userId, req)
        );
        assertEquals(ValidationCode.cashflow_forecast_target_period_already_configured.getMsg(), ex.getMessage());
    }

    @Test
    @DisplayName("copy - Target already configured with override = true should overwrite target indicators")
    void testCopy_TargetConfigured_WithOverride_Success() {
        ForecastingIndicatorDTO.CopyReq req = ForecastingIndicatorDTO.CopyReq.builder()
                .sourceHeaderId(1001L)
                .targetHeaderId(1002L)
                .isOverride(true)
                .build();

        when(headerRepo.findByIdAndCompanyIdAndStatus(1001L, companyId, 1))
                .thenReturn(Optional.of(mockHeader1));
        when(headerRepo.findByIdAndCompanyIdAndStatus(1002L, companyId, 1))
                .thenReturn(Optional.of(mockHeader2));

        when(indicatorRepo.findByForecastHeaderIdOrderBySortAsc(1001L))
                .thenReturn(List.of(mockIndicator1));
        when(indicatorRepo.findByForecastHeaderIdOrderBySortAsc(1002L))
                .thenReturn(List.of(mockIndicator1));

        indicatorService.copy(companyId, userId, req);

        verify(indicatorRepo).deleteByForecastHeaderId(1002L);
        verify(indicatorRepo).saveAll(anyList());
    }

    @Test
    @DisplayName("resetToDefault - Should delete current indicators and seed from master data cashflow types")
    void testResetToDefault_Success() {
        when(headerRepo.findByIdAndCompanyIdAndStatus(1001L, companyId, 1))
                .thenReturn(Optional.of(mockHeader1));

        CashflowTypeDTO cfType = CashflowTypeDTO.builder()
                .id(1L)
                .cashflowTypeCode("CF_DEFAULT")
                .cashflowTypeName("Thu chuẩn mặc định")
                .nature("inflow")
                .forecastingMethod(ForecastingMethod.AR_DIRECT_DUE_DATE)
                .sort(1)
                .build();

        when(erpMdModuleService.getAllCashflowTypes(companyId, userId))
                .thenReturn(List.of(cfType));

        indicatorService.resetToDefault(companyId, userId, 1001L);

        verify(indicatorRepo).deleteByForecastHeaderId(1001L);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ForecastingIndicator>> captor = ArgumentCaptor.forClass(List.class);
        verify(indicatorRepo).saveAll(captor.capture());

        List<ForecastingIndicator> seeded = captor.getValue();
        assertEquals(1, seeded.size());
        assertEquals("CF_DEFAULT", seeded.get(0).getCode());
        assertEquals("Thu chuẩn mặc định", seeded.get(0).getName());
        assertFalse(seeded.get(0).getIsCustom());
    }

    @Test
    @DisplayName("validateFormula - Should validate correct formula syntax and existing codes")
    void testValidateFormula_Valid() {
        ForecastingIndicatorDTO.ValidateFormulaReq req = ForecastingIndicatorDTO.ValidateFormulaReq.builder()
                .operation("[CF01] + [CF02] * 2 - [CF03]")
                .availableCodes(List.of("CF01", "CF02", "CF03", "CF04"))
                .build();

        ForecastingIndicatorDTO.ValidateFormulaRes res = indicatorService.validateFormula(req);

        assertTrue(res.getIsValid());
        assertEquals("#CF01 + #CF02 * 2 - #CF03", res.getSpelExpression());
        assertEquals(3, res.getReferencedCodes().size());
        assertTrue(res.getMissingCodes().isEmpty());
    }

    @Test
    @DisplayName("validateFormula - Should detect missing codes")
    void testValidateFormula_MissingCodes() {
        ForecastingIndicatorDTO.ValidateFormulaReq req = ForecastingIndicatorDTO.ValidateFormulaReq.builder()
                .operation("[CF01] + [CF99]")
                .availableCodes(List.of("CF01", "CF02"))
                .build();

        ForecastingIndicatorDTO.ValidateFormulaRes res = indicatorService.validateFormula(req);

        assertFalse(res.getIsValid());
        assertEquals(List.of("CF99"), res.getMissingCodes());
        assertNotNull(res.getErrorMessage());
    }

    @Test
    @DisplayName("validateFormula - Should detect invalid SpEL syntax")
    void testValidateFormula_InvalidSyntax() {
        ForecastingIndicatorDTO.ValidateFormulaReq req = ForecastingIndicatorDTO.ValidateFormulaReq.builder()
                .operation("[CF01] +++ (([CF02]")
                .availableCodes(List.of("CF01", "CF02"))
                .build();

        ForecastingIndicatorDTO.ValidateFormulaRes res = indicatorService.validateFormula(req);

        assertFalse(res.getIsValid());
        assertNotNull(res.getErrorMessage());
    }

    @Test
    @DisplayName("bulkUpdate - Should throw exception when indicator code is blank")
    void testBulkUpdate_BlankCode_ThrowsException() {
        when(headerRepo.findByIdAndCompanyIdAndStatus(1001L, companyId, 1))
                .thenReturn(Optional.of(mockHeader1));

        ForecastingIndicatorDTO dto = ForecastingIndicatorDTO.builder()
                .code(" ")
                .name("Chỉ tiêu không có mã")
                .build();

        ForecastingIndicatorDTO.BulkUpdateReq req = ForecastingIndicatorDTO.BulkUpdateReq.builder()
                .indicators(List.of(dto))
                .build();

        BusinessException ex = assertThrows(BusinessException.class, () ->
                indicatorService.bulkUpdate(companyId, userId, 1001L, req)
        );
        assertEquals(ValidationCode.cashflow_forecast_indicator_code_required.getMsg(), ex.getMessage());
    }

    @Test
    @DisplayName("bulkUpdate - Should throw exception when duplicate indicator codes exist in payload")
    void testBulkUpdate_DuplicateCodes_ThrowsException() {
        when(headerRepo.findByIdAndCompanyIdAndStatus(1001L, companyId, 1))
                .thenReturn(Optional.of(mockHeader1));

        ForecastingIndicatorDTO dto1 = ForecastingIndicatorDTO.builder()
                .code("CF_DUP")
                .name("Chỉ tiêu 1")
                .build();
        ForecastingIndicatorDTO dto2 = ForecastingIndicatorDTO.builder()
                .code("cf_dup")
                .name("Chỉ tiêu 2")
                .build();

        ForecastingIndicatorDTO.BulkUpdateReq req = ForecastingIndicatorDTO.BulkUpdateReq.builder()
                .indicators(List.of(dto1, dto2))
                .build();

        BusinessException ex = assertThrows(BusinessException.class, () ->
                indicatorService.bulkUpdate(companyId, userId, 1001L, req)
        );
        assertEquals(ValidationCode.cashflow_forecast_duplicate_indicator_code.getMsg(), ex.getMessage());
    }

    @Test
    @DisplayName("bulkUpdate - Should throw exception when SUMMARY indicator has empty operation")
    void testBulkUpdate_SummaryWithoutOperation_ThrowsException() {
        when(headerRepo.findByIdAndCompanyIdAndStatus(1001L, companyId, 1))
                .thenReturn(Optional.of(mockHeader1));

        ForecastingIndicatorDTO dto = ForecastingIndicatorDTO.builder()
                .code("CF_SUM")
                .name("Chỉ tiêu tổng hợp")
                .type("SUMMARY")
                .operation("")
                .build();

        ForecastingIndicatorDTO.BulkUpdateReq req = ForecastingIndicatorDTO.BulkUpdateReq.builder()
                .indicators(List.of(dto))
                .build();

        BusinessException ex = assertThrows(BusinessException.class, () ->
                indicatorService.bulkUpdate(companyId, userId, 1001L, req)
        );
        assertEquals(ValidationCode.cashflow_forecast_summary_require_operation.getMsg(), ex.getMessage());
    }

    @Test
    @DisplayName("bulkUpdate - Should throw exception when duplicate cashflowTypeId among DETAIL indicators")
    void testBulkUpdate_DuplicateCashflowTypeId_ThrowsException() {
        when(headerRepo.findByIdAndCompanyIdAndStatus(1001L, companyId, 1))
                .thenReturn(Optional.of(mockHeader1));

        ForecastingIndicatorDTO dto1 = ForecastingIndicatorDTO.builder()
                .code("CF01")
                .name("Chỉ tiêu chi 1")
                .type("DETAIL")
                .cashflowTypeId(99L)
                .build();

        ForecastingIndicatorDTO dto2 = ForecastingIndicatorDTO.builder()
                .code("CF02")
                .name("Chỉ tiêu chi 2")
                .type("DETAIL")
                .cashflowTypeId(99L)
                .build();

        ForecastingIndicatorDTO.BulkUpdateReq req = ForecastingIndicatorDTO.BulkUpdateReq.builder()
                .indicators(List.of(dto1, dto2))
                .build();

        BusinessException ex = assertThrows(BusinessException.class, () ->
                indicatorService.bulkUpdate(companyId, userId, 1001L, req)
        );
        assertEquals(ValidationCode.cashflow_forecast_duplicate_cashflow_type.getMsg(), ex.getMessage());
    }

    @Test
    @DisplayName("bulkUpdate - Should throw exception when nature and method mismatch")
    void testBulkUpdate_NatureMethodMismatch_ThrowsException() {
        when(headerRepo.findByIdAndCompanyIdAndStatus(1001L, companyId, 1))
                .thenReturn(Optional.of(mockHeader1));

        ForecastingIndicatorDTO dto = ForecastingIndicatorDTO.builder()
                .code("CF_MISMATCH")
                .name("Thu nhưng gán AP")
                .nature("inflow")
                .forecastingMethod(ForecastingMethod.AP_DIRECT_DUE_DATE)
                .build();

        ForecastingIndicatorDTO.BulkUpdateReq req = ForecastingIndicatorDTO.BulkUpdateReq.builder()
                .indicators(List.of(dto))
                .build();

        BusinessException ex = assertThrows(BusinessException.class, () ->
                indicatorService.bulkUpdate(companyId, userId, 1001L, req)
        );
        assertEquals(ValidationCode.cashflow_forecast_nature_method_mismatch.getMsg(), ex.getMessage());
    }

    @Test
    @DisplayName("bulkUpdate - Should throw exception when circular dependency detected")
    void testBulkUpdate_CircularDependency_ThrowsException() {
        when(headerRepo.findByIdAndCompanyIdAndStatus(1001L, companyId, 1))
                .thenReturn(Optional.of(mockHeader1));

        ForecastingIndicatorDTO dto1 = ForecastingIndicatorDTO.builder()
                .code("CF_A")
                .name("Chỉ tiêu A")
                .type("SUMMARY")
                .operation("[CF_B] + 10")
                .build();

        ForecastingIndicatorDTO dto2 = ForecastingIndicatorDTO.builder()
                .code("CF_B")
                .name("Chỉ tiêu B")
                .type("SUMMARY")
                .operation("[CF_A] * 2")
                .build();

        ForecastingIndicatorDTO.BulkUpdateReq req = ForecastingIndicatorDTO.BulkUpdateReq.builder()
                .indicators(List.of(dto1, dto2))
                .build();

        BusinessException ex = assertThrows(BusinessException.class, () ->
                indicatorService.bulkUpdate(companyId, userId, 1001L, req)
        );
        assertEquals(ValidationCode.cashflow_forecast_circular_dependency.getMsg(), ex.getMessage());
    }
}
