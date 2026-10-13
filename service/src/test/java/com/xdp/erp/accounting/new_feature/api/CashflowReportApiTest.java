package com.xdp.erp.accounting.new_feature.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.erp.accounting.new_feature.dto.request.CashflowReportFilterReq;
import com.xdp.erp.accounting.new_feature.dto.response.CashflowReportMatrixResponse;
import com.xdp.erp.accounting.new_feature.service.CashflowReportExcelExportService;
import com.xdp.erp.accounting.new_feature.service.CashflowReportService;
import com.xdp.lib.exceptions.BusinessException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import com.xdp.lib.exceptions.GlobalExceptionHandler;
import com.xdp.lib.utils.StaticContextAccessor;
import org.springframework.context.ApplicationContext;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Unit Tests for CashflowReportApi")
class CashflowReportApiTest {

    @Mock
    private CashflowReportService reportService;

    @Mock
    private CashflowReportExcelExportService exportService;

    @InjectMocks
    private CashflowReportApi reportApi;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    private final Long CID = 137L;
    private final String UID = "user-test";

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(reportApi).build();
        objectMapper = new ObjectMapper();
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(new MockHttpServletRequest()));

        ApplicationContext applicationContext = mock(ApplicationContext.class);
        GlobalExceptionHandler globalExceptionHandler = new GlobalExceptionHandler();
        lenient().when(applicationContext.getBean(GlobalExceptionHandler.class)).thenReturn(globalExceptionHandler);
        new StaticContextAccessor().setApplicationContext(applicationContext);
    }

    @AfterEach
    void tearDown() {
        RequestContextHolder.resetRequestAttributes();
    }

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
    @DisplayName("Test POST /cashflow-report/matrix via MockMvc (testing /matrix route alias)")
    void testGetReport_MatrixRouteAlias_Success() throws Exception {
        CashflowReportFilterReq req = CashflowReportFilterReq.builder()
                .year(2026)
                .fromDate("01/2026")
                .toDate("12/2026")
                .displayType("ALL")
                .build();

        CashflowReportMatrixResponse mockRes = CashflowReportMatrixResponse.builder()
                .year(2026)
                .displayType("ALL")
                .build();

        when(reportService.generateReport(eq(CID), eq(UID), any(CashflowReportFilterReq.class)))
                .thenReturn(mockRes);

        mockMvc.perform(post("/cashflow-report/matrix")
                        .header("cid", CID)
                        .header("uid", UID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        verify(reportService).generateReport(eq(CID), eq(UID), any(CashflowReportFilterReq.class));
    }

    @Test
    @DisplayName("Test POST /cashflow-report root path via MockMvc")
    void testGetReport_RootPath_Success() throws Exception {
        CashflowReportMatrixResponse mockRes = CashflowReportMatrixResponse.builder()
                .year(2026)
                .displayType("FORECAST")
                .build();

        when(reportService.generateReport(eq(CID), eq(UID), any(CashflowReportFilterReq.class)))
                .thenReturn(mockRes);

        mockMvc.perform(post("/cashflow-report")
                        .header("cid", CID)
                        .header("uid", UID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"year\": 2026, \"displayType\": \"FORECAST\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
    }

    @Test
    @DisplayName("Test POST /cashflow-report/matrix validation failure with invalid displayType")
    void testGetReport_ValidationError_InvalidDisplayType() throws Exception {
        CashflowReportFilterReq req = CashflowReportFilterReq.builder()
                .year(2026)
                .displayType("INVALID_TYPE") // Violates @Pattern
                .build();

        mockMvc.perform(post("/cashflow-report/matrix")
                        .header("cid", CID)
                        .header("uid", UID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest());

        verify(reportService, never()).generateReport(any(), any(), any());
    }

    @Test
    @DisplayName("Test POST /cashflow-report/matrix validation failure with invalid year")
    void testGetReport_ValidationError_InvalidYear() throws Exception {
        CashflowReportFilterReq req = CashflowReportFilterReq.builder()
                .year(1800) // Violates @Min(1900)
                .displayType("ALL")
                .build();

        mockMvc.perform(post("/cashflow-report/matrix")
                        .header("cid", CID)
                        .header("uid", UID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Test POST /cashflow-report/matrix validation failure with invalid fromDate format")
    void testGetReport_ValidationError_InvalidDateFormat() throws Exception {
        CashflowReportFilterReq req = CashflowReportFilterReq.builder()
                .year(2026)
                .fromDate("2026-01-01") // Violates MM/yyyy
                .displayType("ALL")
                .build();

        mockMvc.perform(post("/cashflow-report/matrix")
                        .header("cid", CID)
                        .header("uid", UID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Test POST /cashflow-report/matrix exception handling")
    void testGetReport_ServiceException() {
        when(reportService.generateReport(eq(CID), eq(UID), any()))
                .thenThrow(new BusinessException("Lỗi hệ thống"));

        ResponseEntity<?> res = reportApi.getReport(CID, UID, new CashflowReportFilterReq());
        assertNotNull(res);
        assertEquals(400, res.getStatusCode().value());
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

    @Test
    @DisplayName("Test POST /cashflow-report/export-data route alias")
    void testExportExcel_AliasExportData_Success() {
        MockMultipartFile file = new MockMultipartFile("file", "template.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", new byte[]{1, 2, 3});
        String jsonData = "{\"year\": 2026}";

        ResponseEntity<?> mockExcelRes = ResponseEntity.ok(new ByteArrayResource(new byte[]{1, 2, 3}));
        doReturn(mockExcelRes).when(exportService).exportReportExcel(eq(CID), eq(UID), any(), eq(jsonData), isNull());

        ResponseEntity<?> res = reportApi.exportExcel(CID, UID, file, jsonData);
        assertNotNull(res);
        assertEquals(200, res.getStatusCode().value());

        verify(exportService).exportReportExcel(eq(CID), eq(UID), any(), eq(jsonData), isNull());
    }

    @Test
    @DisplayName("Test POST /cashflow-report/snapshot trả về dữ liệu ma trận từ snapshot thành công")
    void testGetReportFromSnapshot_Success() {
        CashflowReportFilterReq req = CashflowReportFilterReq.builder()
                .year(2026)
                .displayType("ALL")
                .build();

        when(reportService.generateReportFromSnapshot(eq(CID), eq(UID), any()))
                .thenReturn(CashflowReportMatrixResponse.builder().year(2026).build());

        ResponseEntity<?> res = reportApi.getReportFromSnapshot(CID, UID, req);
        assertNotNull(res);
        assertEquals(200, res.getStatusCode().value());
        verify(reportService).generateReportFromSnapshot(eq(CID), eq(UID), any());
    }

    @Test
    @DisplayName("Test POST /cashflow-forecast/report/matrix/snapshot URL route alias thành công")
    void testGetReportFromSnapshot_AliasRoute_Success() throws Exception {
        CashflowReportFilterReq req = CashflowReportFilterReq.builder()
                .year(2026)
                .displayType("ALL")
                .build();

        when(reportService.generateReportFromSnapshot(eq(CID), eq(UID), any()))
                .thenReturn(CashflowReportMatrixResponse.builder().year(2026).build());

        mockMvc.perform(post("/cashflow-forecast/report/matrix/snapshot")
                        .header("cid", CID)
                        .header("uid", UID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Test POST /cashflow-report/snapshot exception handling")
    void testGetReportFromSnapshot_Exception() {
        when(reportService.generateReportFromSnapshot(eq(CID), eq(UID), any()))
                .thenThrow(new BusinessException("Lỗi snapshot"));

        ResponseEntity<?> res = reportApi.getReportFromSnapshot(CID, UID, new CashflowReportFilterReq());
        assertNotNull(res);
        assertEquals(400, res.getStatusCode().value());
    }

    @Test
    @DisplayName("Test POST /cashflow-report/snapshot/export-excel thành công với MultipartFile và jsonData")
    void testExportSnapshotExcel_Multipart_Success() {
        String jsonData = "{\"year\": 2026, \"displayType\": \"ALL\"}";
        ResponseEntity<?> mockExcelRes = ResponseEntity.ok(new ByteArrayResource(new byte[]{1, 2, 3}));
        doReturn(mockExcelRes).when(exportService).exportReportSnapshotExcel(eq(CID), eq(UID), isNull(), eq(jsonData), isNull());

        ResponseEntity<?> res = reportApi.exportSnapshotExcel(CID, UID, null, jsonData);
        assertNotNull(res);
        assertEquals(200, res.getStatusCode().value());
        verify(exportService).exportReportSnapshotExcel(eq(CID), eq(UID), isNull(), eq(jsonData), isNull());
    }

    @Test
    @DisplayName("Test POST /cashflow-forecast/report/snapshot/export-excel URL alias thành công")
    void testExportSnapshotExcel_Alias_Success() throws Exception {
        String jsonData = "{\"year\": 2026}";
        ResponseEntity<?> mockExcelRes = ResponseEntity.ok(new ByteArrayResource(new byte[]{1, 2, 3}));
        doReturn(mockExcelRes).when(exportService).exportReportSnapshotExcel(eq(CID), eq(UID), any(), eq(jsonData), isNull());

        MockMultipartFile jsonPart = new MockMultipartFile("jsonData", "", "text/plain", jsonData.getBytes());
        mockMvc.perform(multipart("/cashflow-forecast/report/snapshot/export-excel")
                        .file(jsonPart)
                        .header("cid", CID)
                        .header("uid", UID))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Test POST /cashflow-report/snapshot/export-excel JSON body thành công")
    void testExportSnapshotExcelJson_Success() throws Exception {
        CashflowReportFilterReq req = CashflowReportFilterReq.builder()
                .year(2026)
                .displayType("ALL")
                .build();
        ResponseEntity<?> mockExcelRes = ResponseEntity.ok(new ByteArrayResource(new byte[]{1, 2, 3}));
        doReturn(mockExcelRes).when(exportService).exportReportSnapshotExcel(eq(CID), eq(UID), isNull(), isNull(), any());

        mockMvc.perform(post("/cashflow-report/snapshot/export-excel")
                        .header("cid", CID)
                        .header("uid", UID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Test POST /cashflow-report/snapshot/export-excel exception handling")
    void testExportSnapshotExcel_Exception() {
        when(exportService.exportReportSnapshotExcel(eq(CID), eq(UID), any(), any(), any()))
                .thenThrow(new BusinessException("Lỗi export snapshot"));

        ResponseEntity<?> res = reportApi.exportSnapshotExcel(CID, UID, null, "{}");
        assertNotNull(res);
        assertEquals(400, res.getStatusCode().value());
    }
}
