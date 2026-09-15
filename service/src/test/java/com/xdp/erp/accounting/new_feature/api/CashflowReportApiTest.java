package com.xdp.erp.accounting.new_feature.api;

import com.xdp.erp.accounting.new_feature.dto.request.CashflowReportFilterReq;
import com.xdp.erp.accounting.new_feature.dto.response.CashflowReportMatrixResponse;
import com.xdp.erp.accounting.new_feature.service.CashflowReportExcelExportService;
import com.xdp.erp.accounting.new_feature.service.CashflowReportService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.ResponseEntity;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Unit Tests for CashflowReportApi")
class CashflowReportApiTest {

    @Mock
    private CashflowReportService reportService;

    @Mock
    private CashflowReportExcelExportService exportService;

    @InjectMocks
    private CashflowReportApi reportApi;

    private final Long CID = 137L;
    private final String UID = "user-test";

    @Test
    @DisplayName("Test POST /cashflow-forecast/report trả về dữ liệu ma trận thành công")
    void testGetReport_Success() {
        CashflowReportFilterReq req = CashflowReportFilterReq.builder()
                .year(2026)
                .displayType("ALL")
                .build();

        CashflowReportMatrixResponse mockRes = CashflowReportMatrixResponse.builder()
                .year(2026)
                .displayType("ALL")
                .build();

        when(reportService.generateReport(eq(CID), eq(UID), any(CashflowReportFilterReq.class)))
                .thenReturn(mockRes);

        ResponseEntity<?> res = reportApi.getReport(CID, UID, req);
        assertNotNull(res);
        assertEquals(200, res.getStatusCode().value());
    }

    @Test
    @DisplayName("Test POST /cashflow-forecast/report/export-excel với MultipartFile và jsonData")
    void testExportExcelMultipart_Success() {
        String jsonData = "{\"year\": 2026, \"displayType\": \"ALL\"}";

        ResponseEntity<?> mockExcelRes = ResponseEntity.ok(new ByteArrayResource(new byte[]{1, 2, 3}));
        doReturn(mockExcelRes).when(exportService).exportReportExcel(eq(CID), eq(UID), isNull(), eq(jsonData), isNull());

        ResponseEntity<?> res = reportApi.exportExcel(CID, UID, null, jsonData);
        assertNotNull(res);
        assertEquals(200, res.getStatusCode().value());
    }
}
