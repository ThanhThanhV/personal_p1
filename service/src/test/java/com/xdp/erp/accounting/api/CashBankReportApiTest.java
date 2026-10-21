package com.xdp.erp.accounting.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.erp.accounting.dto.CashBookDTO;
import com.xdp.erp.accounting.dto.request.CashBankReportFilterReq;
import com.xdp.erp.accounting.service.CashBankTransactionReportService;
import com.xdp.lib.exceptions.GlobalExceptionHandler;
import com.xdp.lib.utils.StaticContextAccessor;
import com.xdp.md.sdk.dto.erp.CashflowTypeDTO;
import com.xdp.md.sdk.dto.erp.ErpAccountDTO;
import com.xdp.md.sdk.dto.erp.HouseBankDTO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationContext;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.math.BigDecimal;
import java.util.List;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
@DisplayName("Unit Tests for CashBankReportApi")
class CashBankReportApiTest {

    @Mock
    private CashBankTransactionReportService reportService;

    @InjectMocks
    private CashBankReportApi reportApi;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    private final Long CID = 137L;
    private final String UID = "user-test-01";

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        reportApi = new CashBankReportApi(reportService, objectMapper);
        mockMvc = MockMvcBuilders.standaloneSetup(reportApi).build();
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
    @DisplayName("POST /cash-bank-report thành công trả về danh sách giao dịch và tổng cộng")
    void testGetReportDataPost() throws Exception {
        CashBookDTO opening = CashBookDTO.builder()
                .description("Số dư đầu kỳ")
                .closingBalance(new BigDecimal("1000000"))
                .isSummary(true)
                .build();

        CashBookDTO row1 = CashBookDTO.builder()
                .receiptNumber("PT001")
                .accountCode("111100")
                .contraAccount("131100")
                .transactionDrAmount(new BigDecimal("500000"))
                .closingBalance(new BigDecimal("1500000"))
                .build();

        when(reportService.generateReport(eq(CID), eq(UID), any(CashBankReportFilterReq.class)))
                .thenReturn(List.of(opening, row1));

        CashBankReportFilterReq req = new CashBankReportFilterReq();
        req.setAccountType("CASH");
        req.setDocumentStatus("ALL");

        mockMvc.perform(post("/cash-bank-report/search")
                        .header("cid", CID)
                        .header("uid", UID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data[0].description").value("Số dư đầu kỳ"))
                .andExpect(jsonPath("$.data[1].receiptNumber").value("PT001"));
    }

    @Test
    @DisplayName("GET /cash-bank-report/search thành công với Query Params")
    void testSearchGet() throws Exception {
        CashBookDTO opening = CashBookDTO.builder()
                .description("Số dư đầu kỳ")
                .closingBalance(BigDecimal.ZERO)
                .isSummary(true)
                .build();

        when(reportService.generateReport(eq(CID), eq(UID), any(CashBankReportFilterReq.class)))
                .thenReturn(List.of(opening));

        mockMvc.perform(get("/cash-bank-report/search")
                        .header("cid", CID)
                        .header("uid", UID)
                        .param("fromDate", "2026-03-01")
                        .param("toDate", "2026-03-31")
                        .param("accountType", "BANK")
                        .param("documentStatus", "APPROVED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data[0].description").value("Số dư đầu kỳ"));
    }

    @Test
    @DisplayName("POST /cash-bank-report/export-excel thành công trả về file Excel")
    void testExportExcelPost() throws Exception {
        byte[] mockBytes = "mock excel content".getBytes();
        org.springframework.http.HttpHeaders headers = new org.springframework.http.HttpHeaders();
        headers.setContentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));
        headers.setContentDisposition(org.springframework.http.ContentDisposition.attachment().filename("Bao_cao_giao_dich_tien_va_ngan_hang.xlsx").build());

        when(reportService.exportReportExcel(eq(CID), eq(UID), any(CashBankReportFilterReq.class)))
                .thenReturn(new ResponseEntity<>(mockBytes, headers, org.springframework.http.HttpStatus.OK));

        CashBankReportFilterReq req = new CashBankReportFilterReq();
        req.setAccountType("CASH");

        mockMvc.perform(post("/cash-bank-report/export-excel")
                        .header("cid", CID)
                        .header("uid", UID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content().bytes(mockBytes));
    }

    @Test
    @DisplayName("GET /cash-bank-report/export-excel thành công với Query Params")
    void testExportExcelGet() throws Exception {
        byte[] mockBytes = "mock excel content".getBytes();
        org.springframework.http.HttpHeaders headers = new org.springframework.http.HttpHeaders();
        headers.setContentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));

        when(reportService.exportReportExcel(eq(CID), eq(UID), isNull(), any(CashBankReportFilterReq.class)))
                .thenReturn(new ResponseEntity<>(mockBytes, headers, org.springframework.http.HttpStatus.OK));

        mockMvc.perform(get("/cash-bank-report/export-excel")
                        .header("cid", CID)
                        .header("uid", UID)
                        .param("accountType", "BANK"))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content().bytes(mockBytes));
    }

    @Test
    @DisplayName("POST /cash-bank-report/search xử lý Exception an toàn")
    void testExceptionHandling() {
        when(reportService.generateReport(eq(CID), eq(UID), any()))
                .thenThrow(new RuntimeException("Database error simulation"));

        ResponseEntity<?> response = reportApi.search(
                CID, UID, new CashBankReportFilterReq()
        );

        assertNotNull(response);
    }

    @Test
    @DisplayName("POST /cash-bank-report/export-excel Multipart với file và jsonData thành công")
    void testExportExcelMultipart_WithFileAndJsonData() throws Exception {
        byte[] mockBytes = "mock excel file bytes".getBytes();
        org.springframework.http.HttpHeaders headers = new org.springframework.http.HttpHeaders();
        headers.setContentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));

        when(reportService.exportReportExcel(eq(CID), eq(UID), any(MultipartFile.class), any(CashBankReportFilterReq.class)))
                .thenReturn(new ResponseEntity<>(mockBytes, headers, org.springframework.http.HttpStatus.OK));

        MockMultipartFile file = new MockMultipartFile("file", "template.xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "template content".getBytes());
        MockMultipartFile jsonData = new MockMultipartFile("jsonData", "", "application/json", "{\"accountType\":\"CASH\"}".getBytes());

        mockMvc.perform(multipart("/cash-bank-report/export-excel")
                        .file(file)
                        .file(jsonData)
                        .header("cid", CID)
                        .header("uid", UID))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content().bytes(mockBytes));
    }

    @Test
    @DisplayName("POST /cash-bank-report/export-excel Multipart không có file chỉ có jsonData")
    void testExportExcelMultipart_NoFile() throws Exception {
        byte[] mockBytes = "mock excel content".getBytes();
        org.springframework.http.HttpHeaders headers = new org.springframework.http.HttpHeaders();
        headers.setContentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));

        when(reportService.exportReportExcel(eq(CID), eq(UID), isNull(), any(CashBankReportFilterReq.class)))
                .thenReturn(new ResponseEntity<>(mockBytes, headers, org.springframework.http.HttpStatus.OK));

        MockMultipartFile jsonData = new MockMultipartFile("jsonData", "", "application/json", "{\"accountType\":\"BANK\"}".getBytes());

        mockMvc.perform(multipart("/cash-bank-report/export-excel")
                        .file(jsonData)
                        .header("cid", CID)
                        .header("uid", UID))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content().bytes(mockBytes));
    }

    @Test
    @DisplayName("POST /cash-bank-report/export-excel Multipart không có jsonData vẫn an toàn")
    void testExportExcelMultipart_EmptyJsonData() throws Exception {
        byte[] mockBytes = "mock excel content".getBytes();
        org.springframework.http.HttpHeaders headers = new org.springframework.http.HttpHeaders();
        headers.setContentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));

        when(reportService.exportReportExcel(eq(CID), eq(UID), isNull(), any(CashBankReportFilterReq.class)))
                .thenReturn(new ResponseEntity<>(mockBytes, headers, org.springframework.http.HttpStatus.OK));

        mockMvc.perform(multipart("/cash-bank-report/export-excel")
                        .header("cid", CID)
                        .header("uid", UID))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content().bytes(mockBytes));
    }

    @Test
    @DisplayName("POST /cash-bank-report/search với request body rỗng thành công")
    void testSearchPost_EmptyBody() throws Exception {
        CashBookDTO opening = CashBookDTO.builder()
                .description("Số dư đầu kỳ")
                .closingBalance(BigDecimal.ZERO)
                .isSummary(true)
                .build();

        when(reportService.generateReport(eq(CID), eq(UID), any(CashBankReportFilterReq.class)))
                .thenReturn(List.of(opening));

        mockMvc.perform(post("/cash-bank-report/search")
                        .header("cid", CID)
                        .header("uid", UID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data[0].description").value("Số dư đầu kỳ"));
    }

    @Test
    @DisplayName("GET /cash-bank-report/search không truyền query param nào thành công")
    void testSearchGet_EmptyParams() throws Exception {
        CashBookDTO opening = CashBookDTO.builder()
                .description("Số dư đầu kỳ")
                .closingBalance(BigDecimal.ZERO)
                .isSummary(true)
                .build();

        when(reportService.generateReport(eq(CID), eq(UID), any(CashBankReportFilterReq.class)))
                .thenReturn(List.of(opening));

        mockMvc.perform(get("/cash-bank-report/search")
                        .header("cid", CID)
                        .header("uid", UID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
    }

    @Test
    @DisplayName("GET /cash-bank-report/export-excel xử lý Exception an toàn")
    void testExportExcelGet_ExceptionHandling() {
        when(reportService.exportReportExcel(eq(CID), eq(UID), isNull(), any()))
                .thenThrow(new RuntimeException("Export get error"));

        ResponseEntity<?> response = reportApi.exportExcelGet(CID, UID, new CashBankReportFilterReq());
        assertNotNull(response);
    }

    @Test
    @DisplayName("POST /cash-bank-report/export-excel xử lý Exception an toàn")
    void testExportExcelPost_ExceptionHandling() {
        when(reportService.exportReportExcel(eq(CID), eq(UID), any(CashBankReportFilterReq.class)))
                .thenThrow(new RuntimeException("Export post error"));

        ResponseEntity<?> response = reportApi.exportExcel(CID, UID, new CashBankReportFilterReq());
        assertNotNull(response);
    }

    @Test
    @DisplayName("POST /cash-bank-report/export-excel Multipart xử lý Exception an toàn")
    void testExportExcelMultipart_ExceptionHandling() {
        when(reportService.exportReportExcel(eq(CID), eq(UID), any(), any()))
                .thenThrow(new RuntimeException("Export multipart error"));

        ResponseEntity<?> response = reportApi.exportExcelMultipart(CID, UID, null, "{\"accountType\":\"CASH\"}");
        assertNotNull(response);
    }

    @Test
    @DisplayName("GET /cash-bank-report/search với multi-token documentStatus và currencyId")
    void testSearchGet_WithMultiTokenDocumentStatus() throws Exception {
        CashBookDTO tx = CashBookDTO.builder()
                .receiptNumber("PT_MULTI_STATUS")
                .currencyId(2L)
                .currencyCode("USD")
                .documentStatus(1)
                .build();

        when(reportService.generateReport(eq(CID), eq(UID), any(CashBankReportFilterReq.class)))
                .thenReturn(List.of(tx));

        mockMvc.perform(get("/cash-bank-report/search")
                        .header("cid", CID)
                        .header("uid", UID)
                        .param("documentStatus", "1,2")
                        .param("currencyId", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data[0].receiptNumber").value("PT_MULTI_STATUS"))
                .andExpect(jsonPath("$.data[0].currencyCode").value("USD"));
    }

    @Test
    @DisplayName("GET /cash-bank-report/export-excel với currencyId và accountType query params")
    void testExportExcelGet_WithCurrencyParam() throws Exception {
        byte[] mockBytes = "mock currency excel content".getBytes();
        org.springframework.http.HttpHeaders headers = new org.springframework.http.HttpHeaders();
        headers.setContentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));

        when(reportService.exportReportExcel(eq(CID), eq(UID), isNull(), any(CashBankReportFilterReq.class)))
                .thenReturn(new ResponseEntity<>(mockBytes, headers, org.springframework.http.HttpStatus.OK));

        mockMvc.perform(get("/cash-bank-report/export-excel")
                        .header("cid", CID)
                        .header("uid", UID)
                        .param("currencyId", "2")
                        .param("accountType", "CASH"))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content().bytes(mockBytes));
    }

    @Test
    @DisplayName("GET /cash-bank-report/search với khoảng ngày đảo ngược fromDate > toDate thành công")
    void testSearchGet_InvertedDateParams() throws Exception {
        CashBookDTO opening = CashBookDTO.builder()
                .description("Số dư đầu kỳ")
                .closingBalance(BigDecimal.ZERO)
                .isSummary(true)
                .build();

        when(reportService.generateReport(eq(CID), eq(UID), any(CashBankReportFilterReq.class)))
                .thenReturn(List.of(opening));

        mockMvc.perform(get("/cash-bank-report/search")
                        .header("cid", CID)
                        .header("uid", UID)
                        .param("fromDate", "2026-03-31")
                        .param("toDate", "2026-03-01"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data[0].description").value("Số dư đầu kỳ"));
    }

    @Test
    @DisplayName("POST /cash-bank-report/export-excel Multipart với jsonData chứa trường không xác định an toàn")
    void testExportExcelMultipart_WithUnknownJsonProperties() throws Exception {
        byte[] mockBytes = "mock excel content".getBytes();
        org.springframework.http.HttpHeaders headers = new org.springframework.http.HttpHeaders();
        headers.setContentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));

        when(reportService.exportReportExcel(eq(CID), eq(UID), isNull(), any(CashBankReportFilterReq.class)))
                .thenReturn(new ResponseEntity<>(mockBytes, headers, org.springframework.http.HttpStatus.OK));

        MockMultipartFile jsonData = new MockMultipartFile("jsonData", "", "application/json",
                "{\"unknownField\": \"hacker_payload\", \"accountType\": \"BANK\"}".getBytes());

        mockMvc.perform(multipart("/cash-bank-report/export-excel")
                        .file(jsonData)
                        .header("cid", CID)
                        .header("uid", UID))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content().bytes(mockBytes));
    }

    @Test
    @DisplayName("GET /cash-bank-report/search với trạng thái chứng từ tiếng Việt ĐÃ DUYỆT")
    void testSearchGet_WithVietnameseStatus() throws Exception {
        CashBookDTO tx = CashBookDTO.builder()
                .receiptNumber("PT_VN_01")
                .documentStatusName("Đã duyệt")
                .build();

        when(reportService.generateReport(eq(CID), eq(UID), any(CashBankReportFilterReq.class)))
                .thenReturn(List.of(tx));

        mockMvc.perform(get("/cash-bank-report/search")
                        .header("cid", CID)
                        .header("uid", UID)
                        .param("documentStatus", "ĐÃ DUYỆT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data[0].receiptNumber").value("PT_VN_01"));
    }

    @Test
    @DisplayName("POST /cash-bank-report/export-excel Multipart không có cả file lẫn jsonData")
    void testExportExcelMultipart_EmptyFileAndEmptyJsonData() throws Exception {
        byte[] mockBytes = "mock excel content".getBytes();
        org.springframework.http.HttpHeaders headers = new org.springframework.http.HttpHeaders();
        headers.setContentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));

        when(reportService.exportReportExcel(eq(CID), eq(UID), isNull(), any(CashBankReportFilterReq.class)))
                .thenReturn(new ResponseEntity<>(mockBytes, headers, org.springframework.http.HttpStatus.OK));

        mockMvc.perform(multipart("/cash-bank-report/export-excel")
                        .header("cid", CID)
                        .header("uid", UID))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content().bytes(mockBytes));
    }
}
