package com.xdp.erp.accounting.new_feature.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.xdp.erp.accounting.new_feature.constant.ApplicationConstant.ValidationCode;
import com.xdp.erp.accounting.new_feature.dto.AvailableForecastDocumentDTO;
import com.xdp.erp.accounting.new_feature.dto.CashflowForecastHeaderDTO;
import com.xdp.erp.accounting.new_feature.dto.CashflowForecastItemDTO;
import com.xdp.erp.accounting.new_feature.dto.request.*;
import com.xdp.erp.accounting.new_feature.dto.response.SyncPastCashflowHistoryResponse;
import com.xdp.erp.accounting.new_feature.service.CashflowForecastExportService;
import com.xdp.erp.accounting.new_feature.service.CashflowForecastService;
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
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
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

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Unit Tests for CashflowForecastApi")
class CashflowForecastApiTest {

    @Mock
    private CashflowForecastService forecastService;

    @Mock
    private CashflowForecastExportService exportService;

    @InjectMocks
    private CashflowForecastApi forecastApi;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    private final Long CID = 100L;
    private final String UID = "user-test-01";
    private final Long HEADER_ID = 501L;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(forecastApi)
                .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
                .build();
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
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

    private CashflowForecastHeaderDTO buildMockHeader() {
        return CashflowForecastHeaderDTO.builder()
                .id(HEADER_ID)
                .companyId(CID)
                .forecastPeriod("01/2026")
                .periodType("MONTH")
                .startDate(Instant.now())
                .endDate(Instant.now().plus(30, ChronoUnit.DAYS))
                .openingBalance(BigDecimal.valueOf(1000000))
                .netCashflow(BigDecimal.valueOf(500000))
                .closingBalance(BigDecimal.valueOf(1500000))
                .status(1)
                .build();
    }

    // ==========================================
    // 1. POST /cashflow-forecast/search
    // ==========================================
    @Test
    @DisplayName("search - Success with pagination and filter")
    void testSearch_Success() throws Exception {
        CashflowForecastFilterReq req = CashflowForecastFilterReq.builder()
                .forecastPeriod("01/2026")
                .status(1)
                .build();

        Page<CashflowForecastHeaderDTO> page = new PageImpl<>(List.of(buildMockHeader()), PageRequest.of(0, 10), 1);
        when(forecastService.search(any(CashflowForecastFilterReq.class), any(Pageable.class)))
                .thenReturn(page);

        mockMvc.perform(post("/cashflow-forecast/search")
                        .header("cid", CID)
                        .header("uid", UID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.content[0].id").value(HEADER_ID));

        verify(forecastService).search(any(CashflowForecastFilterReq.class), any(Pageable.class));
    }

    @Test
    @DisplayName("search - Success with null body (defensive check prevents NPE)")
    void testSearch_NullFilter_HandledDefensively() {
        Page<CashflowForecastHeaderDTO> page = new PageImpl<>(List.of(buildMockHeader()), PageRequest.of(0, 10), 1);
        when(forecastService.search(any(CashflowForecastFilterReq.class), any(Pageable.class)))
                .thenReturn(page);

        ResponseEntity<?> response = forecastApi.search(CID, UID, null, PageRequest.of(0, 10));
        assertNotNull(response);
        assertEquals(200, response.getStatusCode().value());
        verify(forecastService).search(argThat(f -> f != null && CID.equals(f.getCid()) && UID.equals(f.getUid())), any());
    }

    // ==========================================
    // 2. GET /cashflow-forecast/{id}
    // ==========================================
    @Test
    @DisplayName("getById - Success")
    void testGetById_Success() throws Exception {
        when(forecastService.getById(CID, HEADER_ID)).thenReturn(buildMockHeader());

        mockMvc.perform(get("/cashflow-forecast/{id}", HEADER_ID)
                        .header("cid", CID)
                        .header("uid", UID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.id").value(HEADER_ID));
    }

    @Test
    @DisplayName("getById - Not found business exception handled cleanly")
    void testGetById_NotFound() {
        when(forecastService.getById(CID, 9999L))
                .thenThrow(new BusinessException(ValidationCode.cashflow_forecast_not_found));

        ResponseEntity<?> response = forecastApi.getById(CID, 9999L);
        assertNotNull(response);
        assertEquals(400, response.getStatusCode().value());
    }

    // ==========================================
    // 3. GET /cashflow-forecast/by-period
    // ==========================================
    @Test
    @DisplayName("getByPeriod - Success with query parameter (?forecastPeriod=01/2026)")
    void testGetByPeriod_QueryParam_Success() throws Exception {
        when(forecastService.getByPeriod(CID, "01/2026")).thenReturn(buildMockHeader());

        mockMvc.perform(get("/cashflow-forecast/by-period")
                        .header("cid", CID)
                        .param("forecastPeriod", "01/2026"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.forecastPeriod").value("01/2026"));

        verify(forecastService).getByPeriod(CID, "01/2026");
    }

    @Test
    @DisplayName("getByPeriod - Period not found business exception")
    void testGetByPeriod_NotFound() {
        when(forecastService.getByPeriod(CID, "99/9999"))
                .thenThrow(new BusinessException(ValidationCode.cashflow_forecast_not_found));

        ResponseEntity<?> response = forecastApi.getByPeriod(CID, "99/9999");
        assertNotNull(response);
        assertEquals(400, response.getStatusCode().value());
    }

    // ==========================================
    // 4. POST /cashflow-forecast/create
    // ==========================================
    @Test
    @DisplayName("create - Success with valid payload")
    void testCreate_Success() throws Exception {
        Instant start = Instant.now();
        Instant end = start.plus(30, ChronoUnit.DAYS);
        CreateCashflowForecastReq req = CreateCashflowForecastReq.builder()
                .forecastPeriod("02/2026")
                .periodType("MONTH")
                .startDate(start)
                .endDate(end)
                .openingBalance(BigDecimal.valueOf(500000))
                .description("Dự báo tháng 2")
                .build();

        when(forecastService.create(eq(CID), eq(UID), any(CreateCashflowForecastReq.class)))
                .thenReturn(buildMockHeader());

        mockMvc.perform(post("/cashflow-forecast/create")
                        .header("cid", CID)
                        .header("uid", UID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
    }

    @Test
    @DisplayName("create - Bean validation failure on blank forecastPeriod")
    void testCreate_ValidationFailure_BlankPeriod() throws Exception {
        CreateCashflowForecastReq req = CreateCashflowForecastReq.builder()
                .forecastPeriod("") // Blank violates @NotBlank
                .startDate(Instant.now())
                .endDate(Instant.now().plus(30, ChronoUnit.DAYS))
                .build();

        mockMvc.perform(post("/cashflow-forecast/create")
                        .header("cid", CID)
                        .header("uid", UID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest());

        verify(forecastService, never()).create(any(), any(), any());
    }

    @Test
    @DisplayName("create - Bean validation failure on null startDate")
    void testCreate_ValidationFailure_NullStartDate() throws Exception {
        CreateCashflowForecastReq req = CreateCashflowForecastReq.builder()
                .forecastPeriod("03/2026")
                .startDate(null) // Null violates @NotNull
                .endDate(Instant.now().plus(30, ChronoUnit.DAYS))
                .build();

        mockMvc.perform(post("/cashflow-forecast/create")
                        .header("cid", CID)
                        .header("uid", UID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("create - Business exception on duplicate period")
    void testCreate_DuplicatePeriod() {
        CreateCashflowForecastReq req = CreateCashflowForecastReq.builder()
                .forecastPeriod("01/2026")
                .startDate(Instant.now())
                .endDate(Instant.now().plus(30, ChronoUnit.DAYS))
                .build();

        when(forecastService.create(eq(CID), eq(UID), any()))
                .thenThrow(new BusinessException(ValidationCode.cashflow_forecast_period_already_exists));

        ResponseEntity<?> res = forecastApi.create(CID, UID, req);
        assertNotNull(res);
        assertEquals(400, res.getStatusCode().value());
    }

    // ==========================================
    // 5. PUT /cashflow-forecast/{id} & /update/{id}
    // ==========================================
    @Test
    @DisplayName("update - Success with standard REST path PUT /{id}")
    void testUpdate_StandardPath_Success() throws Exception {
        UpdateCashflowForecastReq req = UpdateCashflowForecastReq.builder()
                .forecastPeriod("01/2026")
                .startDate(Instant.now())
                .endDate(Instant.now().plus(30, ChronoUnit.DAYS))
                .openingBalance(BigDecimal.valueOf(2000000))
                .build();

        when(forecastService.update(eq(CID), eq(UID), eq(HEADER_ID), any(UpdateCashflowForecastReq.class)))
                .thenReturn(buildMockHeader());

        mockMvc.perform(put("/cashflow-forecast/{id}", HEADER_ID)
                        .header("cid", CID)
                        .header("uid", UID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
    }

    @Test
    @DisplayName("update - Success with alias path PUT /update/{id}")
    void testUpdate_AliasPath_Success() throws Exception {
        UpdateCashflowForecastReq req = UpdateCashflowForecastReq.builder()
                .startDate(Instant.now())
                .endDate(Instant.now().plus(30, ChronoUnit.DAYS))
                .build();

        when(forecastService.update(eq(CID), eq(UID), eq(HEADER_ID), any(UpdateCashflowForecastReq.class)))
                .thenReturn(buildMockHeader());

        mockMvc.perform(put("/cashflow-forecast/update/{id}", HEADER_ID)
                        .header("cid", CID)
                        .header("uid", UID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        verify(forecastService).update(eq(CID), eq(UID), eq(HEADER_ID), any());
    }

    @Test
    @DisplayName("update - Validation error when startDate is null")
    void testUpdate_ValidationError_NullStartDate() throws Exception {
        UpdateCashflowForecastReq req = UpdateCashflowForecastReq.builder()
                .startDate(null)
                .endDate(Instant.now())
                .build();

        mockMvc.perform(put("/cashflow-forecast/{id}", HEADER_ID)
                        .header("cid", CID)
                        .header("uid", UID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest());
    }

    // ==========================================
    // 6. DELETE /cashflow-forecast/{id} & /delete/{id}
    // ==========================================
    @Test
    @DisplayName("delete - Success with standard path DELETE /{id}")
    void testDelete_StandardPath_Success() throws Exception {
        doNothing().when(forecastService).delete(CID, UID, HEADER_ID);

        mockMvc.perform(delete("/cashflow-forecast/{id}", HEADER_ID)
                        .header("cid", CID)
                        .header("uid", UID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        verify(forecastService).delete(CID, UID, HEADER_ID);
    }

    @Test
    @DisplayName("delete - Success with alias path DELETE /delete/{id}")
    void testDelete_AliasPath_Success() throws Exception {
        doNothing().when(forecastService).delete(CID, UID, HEADER_ID);

        mockMvc.perform(delete("/cashflow-forecast/delete/{id}", HEADER_ID)
                        .header("cid", CID)
                        .header("uid", UID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
    }

    // ==========================================
    // 7. POST /cashflow-forecast/{id}/generate & /generate/{id}
    // ==========================================
    @Test
    @DisplayName("generateForecast - Success with standard path POST /{id}/generate")
    void testGenerateForecast_StandardPath_Success() throws Exception {
        when(forecastService.generateForecast(CID, UID, HEADER_ID)).thenReturn(buildMockHeader());

        mockMvc.perform(post("/cashflow-forecast/{id}/generate", HEADER_ID)
                        .header("cid", CID)
                        .header("uid", UID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
    }

    @Test
    @DisplayName("generateForecast - Success with alias path POST /generate/{id}")
    void testGenerateForecast_AliasPath_Success() throws Exception {
        when(forecastService.generateForecast(CID, UID, HEADER_ID)).thenReturn(buildMockHeader());

        mockMvc.perform(post("/cashflow-forecast/generate/{id}", HEADER_ID)
                        .header("cid", CID)
                        .header("uid", UID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        verify(forecastService).generateForecast(CID, UID, HEADER_ID);
    }

    // ==========================================
    // 8. POST /cashflow-forecast/sync-actual/{id} & /{id}/sync-actual
    // ==========================================
    @Test
    @DisplayName("syncActual - Success with standard path POST /sync-actual/{id}")
    void testSyncActual_StandardPath_Success() throws Exception {
        when(forecastService.syncActualAmounts(CID, UID, HEADER_ID)).thenReturn(buildMockHeader());

        mockMvc.perform(post("/cashflow-forecast/sync-actual/{id}", HEADER_ID)
                        .header("cid", CID)
                        .header("uid", UID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.id").value(HEADER_ID));

        verify(forecastService).syncActualAmounts(CID, UID, HEADER_ID);
    }

    @Test
    @DisplayName("syncActual - Success with alias path POST /{id}/sync-actual")
    void testSyncActual_AliasPath_Success() throws Exception {
        when(forecastService.syncActualAmounts(CID, UID, HEADER_ID)).thenReturn(buildMockHeader());

        mockMvc.perform(post("/cashflow-forecast/{id}/sync-actual", HEADER_ID)
                        .header("cid", CID)
                        .header("uid", UID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        verify(forecastService).syncActualAmounts(CID, UID, HEADER_ID);
    }

    @Test
    @DisplayName("syncActual - Header not found business exception")
    void testSyncActual_NotFound() {
        when(forecastService.syncActualAmounts(CID, UID, 9999L))
                .thenThrow(new BusinessException(ValidationCode.cashflow_forecast_not_found));

        ResponseEntity<?> response = forecastApi.syncActual(CID, UID, 9999L);
        assertNotNull(response);
        assertEquals(400, response.getStatusCode().value());
    }

    // ==========================================
    // 9. GET /cashflow-forecast/{id}/details
    // ==========================================
    @Test
    @DisplayName("getDetails - Success returning audit item breakdown")
    void testGetDetails_Success() throws Exception {
        CashflowForecastItemDTO item = CashflowForecastItemDTO.builder()
                .id(1L)
                .forecastHeaderId(HEADER_ID)
                .cashflowTypeCode("THU_HDKD")
                .amount(BigDecimal.valueOf(100000))
                .build();

        when(forecastService.getDetails(eq(HEADER_ID), any(), any(), eq("THU_HDKD")))
                .thenReturn(List.of(item));

        mockMvc.perform(get("/cashflow-forecast/{id}/details", HEADER_ID)
                        .header("cid", CID)
                        .param("cashflowTypeCode", "THU_HDKD"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data[0].amount").value(100000));
    }

    // ==========================================
    // 10. POST /cashflow-forecast/{id}/items & /items/add
    // ==========================================
    @Test
    @DisplayName("addManualItem - Success with standard path POST /{id}/items")
    void testAddManualItem_StandardPath_Success() throws Exception {
        AddForecastItemReq req = AddForecastItemReq.builder()
                .cashflowTypeId(10L)
                .cashflowTypeCode("THU_HDKD")
                .amount(BigDecimal.valueOf(250000))
                .forecastDate(Instant.now())
                .build();

        CashflowForecastItemDTO resItem = CashflowForecastItemDTO.builder()
                .id(99L)
                .amount(BigDecimal.valueOf(250000))
                .build();

        when(forecastService.addManualItem(eq(CID), eq(UID), eq(HEADER_ID), any(AddForecastItemReq.class)))
                .thenReturn(resItem);

        mockMvc.perform(post("/cashflow-forecast/{id}/items", HEADER_ID)
                        .header("cid", CID)
                        .header("uid", UID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.id").value(99L));
    }

    @Test
    @DisplayName("addManualItem - Success with alias path POST /items/add passing headerId in body")
    void testAddManualItem_AliasPath_Success() throws Exception {
        AddForecastItemReq req = AddForecastItemReq.builder()
                .forecastHeaderId(HEADER_ID)
                .cashflowTypeId(10L)
                .cashflowTypeCode("THU_HDKD")
                .amount(BigDecimal.valueOf(300000))
                .build();

        CashflowForecastItemDTO resItem = CashflowForecastItemDTO.builder()
                .id(100L)
                .amount(BigDecimal.valueOf(300000))
                .build();

        when(forecastService.addManualItem(eq(CID), eq(UID), eq(HEADER_ID), any(AddForecastItemReq.class)))
                .thenReturn(resItem);

        mockMvc.perform(post("/cashflow-forecast/items/add")
                        .header("cid", CID)
                        .header("uid", UID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        verify(forecastService).addManualItem(eq(CID), eq(UID), eq(HEADER_ID), any());
    }

    @Test
    @DisplayName("addManualItem - Validation error when amount is null")
    void testAddManualItem_ValidationError_NullAmount() throws Exception {
        AddForecastItemReq req = AddForecastItemReq.builder()
                .cashflowTypeId(10L)
                .amount(null) // Violates @NotNull
                .build();

        mockMvc.perform(post("/cashflow-forecast/{id}/items", HEADER_ID)
                        .header("cid", CID)
                        .header("uid", UID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("addManualItem - Validation error when amount is negative")
    void testAddManualItem_ValidationError_NegativeAmount() throws Exception {
        AddForecastItemReq req = AddForecastItemReq.builder()
                .cashflowTypeId(10L)
                .amount(BigDecimal.valueOf(-100)) // Violates @PositiveOrZero
                .build();

        mockMvc.perform(post("/cashflow-forecast/{id}/items", HEADER_ID)
                        .header("cid", CID)
                        .header("uid", UID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest());
    }

    // ==========================================
    // 11. DELETE /cashflow-forecast/{id}/items/{itemId} & /items/delete
    // ==========================================
    @Test
    @DisplayName("deleteItem - Success with standard path DELETE /{id}/items/{itemId}")
    void testDeleteItem_StandardPath_Success() throws Exception {
        doNothing().when(forecastService).deleteItem(CID, UID, HEADER_ID, "THU_HDKD", 88L);

        mockMvc.perform(delete("/cashflow-forecast/{id}/items/{itemId}", HEADER_ID, 88L)
                        .header("cid", CID)
                        .header("uid", UID)
                        .param("cashflowTypeCode", "THU_HDKD"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        verify(forecastService).deleteItem(CID, UID, HEADER_ID, "THU_HDKD", 88L);
    }

    @Test
    @DisplayName("deleteItem - Success with alias path DELETE /items/delete?id=...&itemId=...")
    void testDeleteItem_AliasPath_Delete_Success() throws Exception {
        doNothing().when(forecastService).deleteItem(CID, UID, HEADER_ID, "CHI_HDKD", 99L);

        mockMvc.perform(delete("/cashflow-forecast/items/delete")
                        .header("cid", CID)
                        .header("uid", UID)
                        .param("id", String.valueOf(HEADER_ID))
                        .param("itemId", "99")
                        .param("cashflowTypeCode", "CHI_HDKD"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        verify(forecastService).deleteItem(CID, UID, HEADER_ID, "CHI_HDKD", 99L);
    }

    @Test
    @DisplayName("deleteItem - Success with alias path POST /items/delete?id=...&itemId=...")
    void testDeleteItem_AliasPath_Post_Success() throws Exception {
        doNothing().when(forecastService).deleteItem(CID, UID, HEADER_ID, "CHI_HDKD", 99L);

        mockMvc.perform(post("/cashflow-forecast/items/delete")
                        .header("cid", CID)
                        .header("uid", UID)
                        .param("id", String.valueOf(HEADER_ID))
                        .param("itemId", "99")
                        .param("cashflowTypeCode", "CHI_HDKD"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
    }

    // ==========================================
    // 12. GET /cashflow-forecast/{id}/available-documents & /available-documents
    // ==========================================
    @Test
    @DisplayName("getAvailableDocuments - Success with standard path GET /{id}/available-documents")
    void testGetAvailableDocuments_StandardPath_Success() throws Exception {
        AvailableForecastDocumentDTO doc = AvailableForecastDocumentDTO.builder()
                .documentNo("INV-001")
                .amount(BigDecimal.valueOf(750000))
                .source("AR")
                .build();

        when(forecastService.getAvailableDocuments(eq(CID), eq(UID), eq(HEADER_ID), any(), any(), any(), any(), any(), any()))
                .thenReturn(List.of(doc));

        mockMvc.perform(get("/cashflow-forecast/{id}/available-documents", HEADER_ID)
                        .header("cid", CID)
                        .header("uid", UID)
                        .param("source", "AR"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data[0].documentNo").value("INV-001"));
    }

    @Test
    @DisplayName("getAvailableDocuments - Success with alias path GET /available-documents?id=...")
    void testGetAvailableDocuments_AliasPath_Success() throws Exception {
        when(forecastService.getAvailableDocuments(eq(CID), any(), eq(HEADER_ID), any(), any(), any(), any(), any(), any()))
                .thenReturn(Collections.emptyList());

        mockMvc.perform(get("/cashflow-forecast/available-documents")
                        .header("cid", CID)
                        .param("id", String.valueOf(HEADER_ID)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        verify(forecastService).getAvailableDocuments(eq(CID), any(), eq(HEADER_ID), any(), any(), any(), any(), any(), any());
    }

    // ==========================================
    // 13. POST /cashflow-forecast/{id}/items/bulk-update & /items/bulk-update
    // ==========================================
    @Test
    @DisplayName("bulkUpdateItems - Success with standard path POST /{id}/items/bulk-update")
    void testBulkUpdateItems_StandardPath_Success() throws Exception {
        BulkUpdateForecastItemsReq req = BulkUpdateForecastItemsReq.builder()
                .deletedItems(List.of(BulkUpdateForecastItemsReq.ItemDeleteDTO.builder()
                        .itemId(123L)
                        .cashflowTypeCode("THU_HDKD")
                        .build()))
                .build();

        doNothing().when(forecastService).bulkUpdateItems(eq(CID), eq(UID), eq(HEADER_ID), any());

        mockMvc.perform(post("/cashflow-forecast/{id}/items/bulk-update", HEADER_ID)
                        .header("cid", CID)
                        .header("uid", UID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
    }

    @Test
    @DisplayName("bulkUpdateItems - Success with alias path POST /items/bulk-update passing headerId in body")
    void testBulkUpdateItems_AliasPath_Success() throws Exception {
        BulkUpdateForecastItemsReq req = BulkUpdateForecastItemsReq.builder()
                .forecastHeaderId(HEADER_ID)
                .itemStatusUpdates(List.of(BulkUpdateForecastItemsReq.ItemStatusUpdateDTO.builder()
                        .itemId(456L)
                        .status(1)
                        .build()))
                .build();

        doNothing().when(forecastService).bulkUpdateItems(eq(CID), eq(UID), eq(HEADER_ID), any());

        mockMvc.perform(post("/cashflow-forecast/items/bulk-update")
                        .header("cid", CID)
                        .header("uid", UID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        verify(forecastService).bulkUpdateItems(eq(CID), eq(UID), eq(HEADER_ID), any());
    }

    // ==========================================
    // 14. POST /cashflow-forecast/export-data & /export-excel
    // ==========================================
    @Test
    @DisplayName("exportData - Success with standard path POST /export-data")
    void testExportData_StandardPath_Success() {
        MockMultipartFile file = new MockMultipartFile("file", "template.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", new byte[]{1, 2, 3});
        String jsonData = "{\"ids\": [" + HEADER_ID + "]}";

        ResponseEntity<?> mockExcelRes = ResponseEntity.ok(new ByteArrayResource(new byte[]{1, 2, 3, 4}));
        doReturn(mockExcelRes).when(exportService).exportForecastExcel(eq(CID), eq(UID), any(), eq(jsonData));

        ResponseEntity<?> response = forecastApi.exportData(CID, UID, file, jsonData);
        assertNotNull(response);
        assertEquals(200, response.getStatusCode().value());
    }

    @Test
    @DisplayName("exportData - Success with alias path POST /export-excel")
    void testExportData_AliasPath_Success() {
        String jsonData = "{\"id\": " + HEADER_ID + "}";
        ResponseEntity<?> mockExcelRes = ResponseEntity.ok(new ByteArrayResource(new byte[]{1, 2, 3, 4}));
        doReturn(mockExcelRes).when(exportService).exportForecastExcel(eq(CID), eq(UID), isNull(), eq(jsonData));

        ResponseEntity<?> response = forecastApi.exportData(CID, UID, null, jsonData);
        assertNotNull(response);
        assertEquals(200, response.getStatusCode().value());

        verify(exportService).exportForecastExcel(eq(CID), eq(UID), isNull(), eq(jsonData));
    }

    // ==========================================
    // 15. POST /cashflow-forecast/history/sync-past & /rebuild-history
    // ==========================================
    @Test
    @DisplayName("syncPastHistory - Success with POST /history/sync-past")
    void testSyncPastHistory_Success() throws Exception {
        SyncPastCashflowHistoryRequest req = SyncPastCashflowHistoryRequest.builder()
                .fromDate("01/2024")
                .toDate("05/2026")
                .dryRun(false)
                .build();

        SyncPastCashflowHistoryResponse mockRes = SyncPastCashflowHistoryResponse.builder()
                .totalPeriods(29)
                .successCount(29)
                .fromPeriod("01/2024")
                .toPeriod("05/2026")
                .syncedPeriods(List.of("01/2024", "02/2024", "05/2026"))
                .message("Đồng bộ thành công 29/29 kỳ")
                .build();

        when(forecastService.syncPastHistory(eq(CID), eq(UID), any(SyncPastCashflowHistoryRequest.class)))
                .thenReturn(mockRes);

        mockMvc.perform(post("/cashflow-forecast/history/sync-past")
                        .header("cid", CID)
                        .header("uid", UID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.totalPeriods").value(29))
                .andExpect(jsonPath("$.data.successCount").value(29));
    }

    @Test
    @DisplayName("syncPastHistory - Success with alias POST /rebuild-history")
    void testSyncPastHistory_AliasRebuild_Success() throws Exception {
        SyncPastCashflowHistoryRequest req = SyncPastCashflowHistoryRequest.builder()
                .dryRun(true)
                .build();

        SyncPastCashflowHistoryResponse mockRes = SyncPastCashflowHistoryResponse.builder()
                .totalPeriods(12)
                .successCount(12)
                .message("Chạy thử thành công")
                .build();

        when(forecastService.syncPastHistory(eq(CID), eq(UID), any(SyncPastCashflowHistoryRequest.class)))
                .thenReturn(mockRes);

        mockMvc.perform(post("/cashflow-forecast/rebuild-history")
                        .header("cid", CID)
                        .header("uid", UID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.totalPeriods").value(12));
    }
}

