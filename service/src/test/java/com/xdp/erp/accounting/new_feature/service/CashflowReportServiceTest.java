package com.xdp.erp.accounting.new_feature.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.erp.accounting.model.ApTransHeader;
import com.xdp.erp.accounting.model.ArTransHeader;
import com.xdp.erp.accounting.model.GlTransHeader;
import com.xdp.erp.accounting.new_feature.dto.CashflowForecastItemDTO;
import com.xdp.erp.accounting.new_feature.dto.request.CashflowReportFilterReq;
import com.xdp.erp.accounting.new_feature.dto.response.*;
import com.xdp.erp.accounting.new_feature.model.CashflowForecastDetail;
import com.xdp.erp.accounting.new_feature.model.CashflowForecastHeader;
import com.xdp.erp.accounting.new_feature.model.TreasuryPayment;
import com.xdp.erp.accounting.new_feature.repo.CashflowForecastDetailRepo;
import com.xdp.erp.accounting.new_feature.repo.CashflowForecastHeaderRepo;
import com.xdp.erp.accounting.new_feature.repo.TreasuryPaymentRepo;
import com.xdp.erp.accounting.repo.ApTransHeaderRepo;
import com.xdp.erp.accounting.repo.ArTransHeaderRepo;
import com.xdp.erp.accounting.repo.GlTransDetailsRepo;
import com.xdp.erp.accounting.repo.GlTransHeaderRepo;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.md.sdk.dto.erp.CashflowTypeDTO;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.ResponseEntity;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Unit Tests for CashflowReportService and CashflowReportExcelExportService")
class CashflowReportServiceTest {

    @Mock
    private CashflowForecastHeaderRepo headerRepo;

    @Mock
    private CashflowForecastDetailRepo detailRepo;

    @Mock
    private ErpMdModuleService erpMdModuleService;

    @Mock
    private GlTransDetailsRepo glTransDetailsRepo;

    @Mock
    private ArTransHeaderRepo arTransHeaderRepo;

    @Mock
    private ApTransHeaderRepo apTransHeaderRepo;

    @Mock
    private GlTransHeaderRepo glTransHeaderRepo;

    @Mock
    private TreasuryPaymentRepo treasuryPaymentRepo;

    @Mock
    private OperationExpressionEvaluator operationEvaluator;

    @Spy
    private ObjectMapper objectMapper = new ObjectMapper();

    @InjectMocks
    private CashflowReportService reportService;

    private CashflowReportExcelExportService exportService;

    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private final Long CID = 137L;
    private final String UID = "user-test";

    @BeforeEach
    void setUp() {
        exportService = new CashflowReportExcelExportService(reportService, objectMapper, erpMdModuleService);
    }

    @Test
    @DisplayName("Test Báo cáo Dòng tiền: Cân đối số dư liên tục và tính số thực tế từ chứng từ đã thanh toán")
    void testGenerateReport_BalanceContinuityAndActualPayments() throws Exception {
        int year = 2026;

        // 1. Mock CashflowTypes: 1 Thu, 2 Chi (1 từ KD, 1 từ Dự án)
        CashflowTypeDTO cfThu = CashflowTypeDTO.builder()
                .id(101L)
                .cashflowTypeCode("THU_01")
                .cashflowTypeName("Doanh thu bán hàng")
                .nature("inflow")
                .sort(1)
                .isBold(0)
                .build();

        CashflowTypeDTO cfChiKd = CashflowTypeDTO.builder()
                .id(201L)
                .cashflowTypeCode("CHI_KD_01")
                .cashflowTypeName("Chi mua nguyên vật liệu")
                .nature("outflow")
                .cashflowTypeGroup("KD")
                .cashflowTypeGroupName("Dòng tiền chi từ KD")
                .sort(2)
                .isBold(0)
                .build();

        CashflowTypeDTO cfChiDa = CashflowTypeDTO.builder()
                .id(202L)
                .cashflowTypeCode("CHI_DA_01")
                .cashflowTypeName("Chi xây dựng nhà xưởng")
                .nature("outflow")
                .cashflowTypeGroup("DA")
                .cashflowTypeGroupName("Chi phí dự án")
                .sort(3)
                .isBold(0)
                .build();

        when(erpMdModuleService.getAllCashflowTypes(eq(CID), eq(UID))).thenReturn(Arrays.asList(cfThu, cfChiKd, cfChiDa));

        // 2. Mock 12 headers cho 12 tháng năm 2026
        List<CashflowForecastHeader> headers = new ArrayList<>();
        List<CashflowForecastDetail> allDetails = new ArrayList<>();

        // Tháng 1:
        CashflowForecastHeader h1 = CashflowForecastHeader.builder()
                .id(1001L)
                .companyId(CID)
                .forecastPeriod("01/2026")
                .startDate(LocalDate.of(year, 1, 1).atStartOfDay(VN_ZONE).toInstant())
                .endDate(LocalDate.of(year, 1, 31).atTime(23, 59, 59).atZone(VN_ZONE).toInstant())
                .openingBalance(new BigDecimal("100000000.00"))
                .status(1)
                .build();
        headers.add(h1);

        // Chứng từ cho Tháng 1:
        // AR: Hóa đơn 50tr, thực tế khách mới trả 40tr
        CashflowForecastItemDTO arItem = CashflowForecastItemDTO.builder()
                .id(1L)
                .source("AR")
                .documentNo("AR-001")
                .refDocumentId("5001")
                .amount(new BigDecimal("50000000.00"))
                .cashflowTypeId(101L)
                .cashflowTypeCode("THU_01")
                .build();

        // AP: Hóa đơn chi NVL 30tr, thực tế cty mới trả 25tr
        CashflowForecastItemDTO apItem = CashflowForecastItemDTO.builder()
                .id(2L)
                .source("AP")
                .documentNo("AP-001")
                .refDocumentId("6001")
                .amount(new BigDecimal("30000000.00"))
                .cashflowTypeId(201L)
                .cashflowTypeCode("CHI_KD_01")
                .build();

        // Treasury: Giải ngân / chi dự án 10tr, đã duyệt chi 10tr
        CashflowForecastItemDTO loanItem = CashflowForecastItemDTO.builder()
                .id(3L)
                .source("LOAN")
                .documentNo("TP-001")
                .refDocumentId("7001")
                .amount(new BigDecimal("10000000.00"))
                .cashflowTypeId(202L)
                .cashflowTypeCode("CHI_DA_01")
                .build();

        CashflowForecastDetail d1Thu = CashflowForecastDetail.builder()
                .id(2001L)
                .forecastHeaderId(1001L)
                .cashflowTypeId(101L)
                .cashflowTypeCode("THU_01")
                .cashflowTypeName("Doanh thu bán hàng")
                .nature("inflow")
                .forecastAmount(new BigDecimal("50000000.00"))
                .source(objectMapper.writeValueAsString(Collections.singletonList(arItem)))
                .status(1)
                .build();

        CashflowForecastDetail d1ChiKd = CashflowForecastDetail.builder()
                .id(2002L)
                .forecastHeaderId(1001L)
                .cashflowTypeId(201L)
                .cashflowTypeCode("CHI_KD_01")
                .cashflowTypeName("Chi mua nguyên vật liệu")
                .cashflowTypeGroup("KD")
                .cashflowTypeGroupName("Dòng tiền chi từ KD")
                .nature("outflow")
                .forecastAmount(new BigDecimal("30000000.00"))
                .source(objectMapper.writeValueAsString(Collections.singletonList(apItem)))
                .status(1)
                .build();

        CashflowForecastDetail d1ChiDa = CashflowForecastDetail.builder()
                .id(2003L)
                .forecastHeaderId(1001L)
                .cashflowTypeId(202L)
                .cashflowTypeCode("CHI_DA_01")
                .cashflowTypeName("Chi xây dựng nhà xưởng")
                .cashflowTypeGroup("DA")
                .cashflowTypeGroupName("Chi phí dự án")
                .nature("outflow")
                .forecastAmount(new BigDecimal("10000000.00"))
                .source(objectMapper.writeValueAsString(Collections.singletonList(loanItem)))
                .status(1)
                .build();

        allDetails.add(d1Thu);
        allDetails.add(d1ChiKd);
        allDetails.add(d1ChiDa);

        // Tháng 2:
        CashflowForecastHeader h2 = CashflowForecastHeader.builder()
                .id(1002L)
                .companyId(CID)
                .forecastPeriod("02/2026")
                .startDate(LocalDate.of(year, 2, 1).atStartOfDay(VN_ZONE).toInstant())
                .endDate(LocalDate.of(year, 2, 28).atTime(23, 59, 59).atZone(VN_ZONE).toInstant())
                .openingBalance(new BigDecimal("110000000.00"))
                .status(1)
                .build();
        headers.add(h2);

        // Detail tháng 2: Thu 60tr (thực tế 60tr), Chi 20tr (thực tế 15tr)
        CashflowForecastItemDTO arItem2 = CashflowForecastItemDTO.builder()
                .id(4L)
                .source("AR")
                .documentNo("AR-002")
                .refDocumentId("5002")
                .amount(new BigDecimal("60000000.00"))
                .cashflowTypeId(101L)
                .cashflowTypeCode("THU_01")
                .build();

        CashflowForecastItemDTO apItem2 = CashflowForecastItemDTO.builder()
                .id(5L)
                .source("AP")
                .documentNo("AP-002")
                .refDocumentId("6002")
                .amount(new BigDecimal("20000000.00"))
                .cashflowTypeId(201L)
                .cashflowTypeCode("CHI_KD_01")
                .build();

        CashflowForecastDetail d2Thu = CashflowForecastDetail.builder()
                .id(2004L)
                .forecastHeaderId(1002L)
                .cashflowTypeId(101L)
                .cashflowTypeCode("THU_01")
                .cashflowTypeName("Doanh thu bán hàng")
                .nature("inflow")
                .forecastAmount(new BigDecimal("60000000.00"))
                .source(objectMapper.writeValueAsString(Collections.singletonList(arItem2)))
                .status(1)
                .build();

        CashflowForecastDetail d2ChiKd = CashflowForecastDetail.builder()
                .id(2005L)
                .forecastHeaderId(1002L)
                .cashflowTypeId(201L)
                .cashflowTypeCode("CHI_KD_01")
                .cashflowTypeName("Chi mua nguyên vật liệu")
                .cashflowTypeGroup("KD")
                .cashflowTypeGroupName("Dòng tiền chi từ KD")
                .nature("outflow")
                .forecastAmount(new BigDecimal("20000000.00"))
                .source(objectMapper.writeValueAsString(Collections.singletonList(apItem2)))
                .status(1)
                .build();

        allDetails.add(d2Thu);
        allDetails.add(d2ChiKd);

        // Các tháng 3 - 12 (thêm headers trống để đủ 12 tháng)
        for (int m = 3; m <= 12; m++) {
            CashflowForecastHeader hm = CashflowForecastHeader.builder()
                    .id(1000L + m)
                    .companyId(CID)
                    .forecastPeriod(String.format("%02d/%d", m, year))
                    .startDate(LocalDate.of(year, m, 1).atStartOfDay(VN_ZONE).toInstant())
                    .endDate(LocalDate.of(year, m, 25).atTime(23, 59, 59).atZone(VN_ZONE).toInstant())
                    .status(1)
                    .build();
            headers.add(hm);
        }

        when(headerRepo.findHeadersInDateRangeAsc(eq(CID), any(Instant.class), any(Instant.class), anyString()))
                .thenReturn(headers);
        when(detailRepo.findByForecastHeaderIdInAndStatusOrderBySortAsc(anyCollection(), eq(1)))
                .thenReturn(allDetails);

        // 3. Mock chứng từ trong DB:
        // AR:
        ArTransHeader ar1 = ArTransHeader.builder().id(5001L).documentNumber("AR-001").paymentAmount(new BigDecimal("40000000.00")).transStage(3).cancelStatus(0).build();
        ArTransHeader ar2 = ArTransHeader.builder().id(5002L).documentNumber("AR-002").paymentAmount(new BigDecimal("60000000.00")).transStage(3).cancelStatus(0).build();
        when(arTransHeaderRepo.findAllById(anySet())).thenReturn(Arrays.asList(ar1, ar2));

        // AP:
        ApTransHeader ap1 = ApTransHeader.builder().id(6001L).documentNumber("AP-001").paymentAmount(new BigDecimal("25000000.00")).transStage(3).cancelStatus(0).build();
        ApTransHeader ap2 = ApTransHeader.builder().id(6002L).documentNumber("AP-002").paymentAmount(new BigDecimal("15000000.00")).transStage(3).cancelStatus(0).build();
        when(apTransHeaderRepo.findAllById(anySet())).thenReturn(Arrays.asList(ap1, ap2));

        // Treasury:
        TreasuryPayment tp1 = TreasuryPayment.builder().id(7001L).documentNumber("TP-001").localAmount(new BigDecimal("10000000.00")).transactionStage(3).build();
        when(treasuryPaymentRepo.findAllById(anySet())).thenReturn(Collections.singletonList(tp1));

        // GL Initial Actual Cash: 100tr
        when(erpMdModuleService.getSetOfBookDTOs(eq(CID), eq(UID))).thenReturn(Collections.emptyList());

        // 4. Gọi Service sinh Báo cáo
        CashflowReportFilterReq req = CashflowReportFilterReq.builder()
                .year(year)
                .displayType("ALL")
                .currentMonth(6)
                .build();

        CashflowReportMatrixResponse response = reportService.generateReport(CID, UID, req);

        // 5. Kiểm tra kết quả
        assertNotNull(response);
        assertEquals(year, response.getYear());
        assertEquals("ALL", response.getDisplayType());
        assertEquals(6, response.getCurrentMonth());

        // Cột: PREV_YEAR, CURRENT_YTD, M01 .. M12, TOTAL = 15 cột
        assertEquals(15, response.getPeriods().size());
        assertEquals("PREV_YEAR", response.getPeriods().get(0).getPeriodKey());
        assertEquals("CURRENT_YTD", response.getPeriods().get(1).getPeriodKey());
        assertEquals("M01", response.getPeriods().get(2).getPeriodKey());
        assertEquals("M12", response.getPeriods().get(13).getPeriodKey());
        assertEquals("TOTAL", response.getPeriods().get(14).getPeriodKey());
        assertEquals("Tổng cộng", response.getPeriods().get(14).getPeriodName());

        // Kiểm tra số liệu Tháng 1:
        CashflowReportMatrixRow openRow = findRow(response.getRows(), "OPENING_BALANCE");
        CashflowReportMatrixRow inflowRow = findRow(response.getRows(), "INFLOW_TOTAL");
        CashflowReportMatrixRow outflowRow = findRow(response.getRows(), "OUTFLOW_TOTAL");
        CashflowReportMatrixRow netRow = findRow(response.getRows(), "NET_CASHFLOW");
        CashflowReportMatrixRow closeRow = findRow(response.getRows(), "CLOSING_BALANCE");
        CashflowReportMatrixRow closeTopRow = findRow(response.getRows(), "CLOSING_BALANCE_TOP");

        assertNotNull(openRow);
        assertNotNull(inflowRow);
        assertNotNull(outflowRow);
        assertNotNull(netRow);
        assertNotNull(closeRow);
        assertNotNull(closeTopRow);

        // Tháng 1:
        // Dự báo: Đầu kỳ 100tr, Thu 50tr, Chi (30 + 10 = 40tr), Net 10tr, Cuối kỳ 110tr
        // Thực tế: Đầu kỳ 100tr, Thu 40tr (thực tế khách trả), Chi (25 + 10 = 35tr), Net 5tr, Cuối kỳ 105tr
        CashflowPeriodAmountDTO m1Open = openRow.getValues().get("M01");
        CashflowPeriodAmountDTO m1In = inflowRow.getValues().get("M01");
        CashflowPeriodAmountDTO m1Out = outflowRow.getValues().get("M01");
        CashflowPeriodAmountDTO m1Net = netRow.getValues().get("M01");
        CashflowPeriodAmountDTO m1Close = closeRow.getValues().get("M01");

        assertEquals(0, new BigDecimal("100000000.00").compareTo(m1Open.getForecastAmount()));
        assertEquals(0, new BigDecimal("50000000.00").compareTo(m1In.getForecastAmount()));
        assertEquals(0, new BigDecimal("40000000.00").compareTo(m1Out.getForecastAmount()));
        assertEquals(0, new BigDecimal("10000000.00").compareTo(m1Net.getForecastAmount()));
        assertEquals(0, new BigDecimal("110000000.00").compareTo(m1Close.getForecastAmount()));

        // Thực tế Tháng 1:
        assertEquals(0, new BigDecimal("40000000.00").compareTo(m1In.getActualAmount()), "Thực tế thu phải là 40tr từ paymentAmount");
        assertEquals(0, new BigDecimal("35000000.00").compareTo(m1Out.getActualAmount()), "Thực tế chi phải là 25tr + 10tr = 35tr");
        assertEquals(0, new BigDecimal("5000000.00").compareTo(m1Net.getActualAmount()));
        assertEquals(0, new BigDecimal("105000000.00").compareTo(m1Close.getActualAmount()));

        // Kiểm tra Hàng tóm tắt số dư cuối kỳ ở đầu bảng bằng với hàng ở cuối bảng:
        CashflowPeriodAmountDTO m1CloseTop = closeTopRow.getValues().get("M01");
        assertEquals(m1Close.getForecastAmount(), m1CloseTop.getForecastAmount());
        assertEquals(m1Close.getActualAmount(), m1CloseTop.getActualAmount());

        // Tháng 2:
        // ĐẦU KỲ Tháng 2 PHẢI BẰNG CUỐI KỲ Tháng 1 (cả Dự báo và Thực tế)!
        CashflowPeriodAmountDTO m2Open = openRow.getValues().get("M02");
        CashflowPeriodAmountDTO m2In = inflowRow.getValues().get("M02");
        CashflowPeriodAmountDTO m2Out = outflowRow.getValues().get("M02");
        CashflowPeriodAmountDTO m2Net = netRow.getValues().get("M02");
        CashflowPeriodAmountDTO m2Close = closeRow.getValues().get("M02");

        assertEquals(m1Close.getForecastAmount(), m2Open.getForecastAmount(), "Số dư đầu kỳ Dự báo Tháng 2 phải bằng Cuối kỳ Tháng 1");
        assertEquals(m1Close.getActualAmount(), m2Open.getActualAmount(), "Số dư đầu kỳ Thực tế Tháng 2 phải bằng Cuối kỳ Tháng 1");

        // Dự báo Tháng 2: Đầu 110tr, Thu 60tr, Chi 20tr, Net 40tr, Cuối 150tr
        assertEquals(0, new BigDecimal("110000000.00").compareTo(m2Open.getForecastAmount()));
        assertEquals(0, new BigDecimal("60000000.00").compareTo(m2In.getForecastAmount()));
        assertEquals(0, new BigDecimal("20000000.00").compareTo(m2Out.getForecastAmount()));
        assertEquals(0, new BigDecimal("40000000.00").compareTo(m2Net.getForecastAmount()));
        assertEquals(0, new BigDecimal("150000000.00").compareTo(m2Close.getForecastAmount()));

        // Thực tế Tháng 2: Đầu 105tr, Thu 60tr, Chi 15tr, Net 45tr, Cuối 150tr
        assertEquals(0, new BigDecimal("105000000.00").compareTo(m2Open.getActualAmount()));
        assertEquals(0, new BigDecimal("60000000.00").compareTo(m2In.getActualAmount()));
        assertEquals(0, new BigDecimal("15000000.00").compareTo(m2Out.getActualAmount()));
        assertEquals(0, new BigDecimal("45000000.00").compareTo(m2Net.getActualAmount()));
        assertEquals(0, new BigDecimal("150000000.00").compareTo(m2Close.getActualAmount()));

        // Kiểm tra luân chuyển liên tục cho TOÀN BỘ 12 Tháng:
        for (int m = 1; m < 12; m++) {
            String curP = String.format("M%02d", m);
            String nextP = String.format("M%02d", m + 1);

            CashflowPeriodAmountDTO curC = closeRow.getValues().get(curP);
            CashflowPeriodAmountDTO nextO = openRow.getValues().get(nextP);

            assertEquals(curC.getForecastAmount(), nextO.getForecastAmount(),
                    "Tháng " + (m + 1) + " Đầu kỳ Dự báo phải bằng Tháng " + m + " Cuối kỳ Dự báo");
            assertEquals(curC.getActualAmount(), nextO.getActualAmount(),
                    "Tháng " + (m + 1) + " Đầu kỳ Thực tế phải bằng Tháng " + m + " Cuối kỳ Thực tế");

            // Đẳng thức cân đối: Cuối kỳ = Đầu kỳ + Thu - Chi
            CashflowPeriodAmountDTO nextI = inflowRow.getValues().get(nextP);
            CashflowPeriodAmountDTO nextOu = outflowRow.getValues().get(nextP);
            CashflowPeriodAmountDTO nextC = closeRow.getValues().get(nextP);

            assertEquals(nextC.getForecastAmount(),
                    nextO.getForecastAmount().add(nextI.getForecastAmount()).subtract(nextOu.getForecastAmount()));
            assertEquals(nextC.getActualAmount(),
                    nextO.getActualAmount().add(nextI.getActualAmount()).subtract(nextOu.getActualAmount()));
        }

        // Kiểm tra Cột Lũy kế đến 30/06/2026 (CURRENT_YTD):
        CashflowPeriodAmountDTO ytdIn = inflowRow.getValues().get("CURRENT_YTD");
        CashflowPeriodAmountDTO ytdOut = outflowRow.getValues().get("CURRENT_YTD");
        CashflowPeriodAmountDTO ytdClose = closeRow.getValues().get("CURRENT_YTD");

        // Thu lũy kế 6 tháng = Tháng 1 (50tr) + Tháng 2 (60tr) = 110tr dự báo
        assertEquals(0, new BigDecimal("110000000.00").compareTo(ytdIn.getForecastAmount()));
        // Thực tế thu lũy kế 6 tháng = 40tr + 60tr = 100tr
        assertEquals(0, new BigDecimal("100000000.00").compareTo(ytdIn.getActualAmount()));
        // Chi lũy kế 6 tháng = 40tr + 20tr = 60tr dự báo
        assertEquals(0, new BigDecimal("60000000.00").compareTo(ytdOut.getForecastAmount()));
        // Thực tế chi lũy kế = 35tr + 15tr = 50tr
        assertEquals(0, new BigDecimal("50000000.00").compareTo(ytdOut.getActualAmount()));

        // Cuối kỳ lũy kế 6 tháng phải bằng Cuối kỳ Tháng 6!
        CashflowPeriodAmountDTO m6Close = closeRow.getValues().get("M06");
        assertEquals(m6Close.getForecastAmount(), ytdClose.getForecastAmount());
        assertEquals(m6Close.getActualAmount(), ytdClose.getActualAmount());

        // Kiểm tra Cột Cả năm (FULL_YEAR):
        CashflowPeriodAmountDTO fullClose = closeRow.getValues().get("FULL_YEAR");
        CashflowPeriodAmountDTO m12Close = closeRow.getValues().get("M12");
        assertEquals(m12Close.getForecastAmount(), fullClose.getForecastAmount());
        assertEquals(m12Close.getActualAmount(), fullClose.getActualAmount());
    }

    @Test
    @DisplayName("Test Tính số thực tế: Chỉ lấy chứng từ đã phê duyệt và không bị hủy")
    void testCalculateActualAmounts_ApprovedAndNonCancelledOnly() throws Exception {
        int year = 2026;

        CashflowTypeDTO cfThu = CashflowTypeDTO.builder().id(101L).cashflowTypeCode("THU_01").nature("inflow").build();
        CashflowTypeDTO cfChi = CashflowTypeDTO.builder().id(201L).cashflowTypeCode("CHI_01").nature("outflow").build();
        when(erpMdModuleService.getAllCashflowTypes(eq(CID), eq(UID))).thenReturn(Arrays.asList(cfThu, cfChi));

        CashflowForecastHeader h1 = CashflowForecastHeader.builder()
                .id(1001L).companyId(CID).forecastPeriod("01/2026")
                .startDate(LocalDate.of(year, 1, 1).atStartOfDay(VN_ZONE).toInstant())
                .status(1).build();
        when(headerRepo.findHeadersInDateRangeAsc(eq(CID), any(Instant.class), any(Instant.class), anyString()))
                .thenReturn(Collections.singletonList(h1));

        // AR item 1: transStage = 2 (chưa duyệt) -> không tính thực tế
        CashflowForecastItemDTO arItemPending = CashflowForecastItemDTO.builder()
                .source("AR").documentNo("AR-PENDING").refDocumentId("111").amount(new BigDecimal("10000000.00")).build();
        // AR item 2: transStage = 3, cancelStatus = 1 (bị hủy) -> không tính thực tế
        CashflowForecastItemDTO arItemCancelled = CashflowForecastItemDTO.builder()
                .source("AR").documentNo("AR-CANCEL").refDocumentId("222").amount(new BigDecimal("20000000.00")).build();
        // AR item 3: transStage = 3, cancelStatus = 0 (hợp lệ) -> lấy paymentAmount
        CashflowForecastItemDTO arItemValid = CashflowForecastItemDTO.builder()
                .source("AR").documentNo("AR-VALID").refDocumentId("333").amount(new BigDecimal("30000000.00")).build();

        CashflowForecastDetail dThu = CashflowForecastDetail.builder()
                .id(3001L).forecastHeaderId(1001L).cashflowTypeId(101L).cashflowTypeCode("THU_01").nature("inflow")
                .forecastAmount(new BigDecimal("60000000.00"))
                .source(objectMapper.writeValueAsString(Arrays.asList(arItemPending, arItemCancelled, arItemValid)))
                .status(1).build();

        when(detailRepo.findByForecastHeaderIdInAndStatusOrderBySortAsc(anyCollection(), eq(1)))
                .thenReturn(Collections.singletonList(dThu));

        ArTransHeader arPending = ArTransHeader.builder().id(111L).documentNumber("AR-PENDING").paymentAmount(new BigDecimal("10000000.00")).transStage(2).cancelStatus(0).build();
        ArTransHeader arCancel = ArTransHeader.builder().id(222L).documentNumber("AR-CANCEL").paymentAmount(new BigDecimal("20000000.00")).transStage(3).cancelStatus(1).build();
        ArTransHeader arValid = ArTransHeader.builder().id(333L).documentNumber("AR-VALID").paymentAmount(new BigDecimal("28000000.00")).transStage(3).cancelStatus(0).build();

        when(arTransHeaderRepo.findAllById(anySet())).thenReturn(Arrays.asList(arPending, arCancel, arValid));

        CashflowReportFilterReq req = CashflowReportFilterReq.builder().year(year).build();
        CashflowReportMatrixResponse res = reportService.generateReport(CID, UID, req);

        CashflowReportMatrixRow thuRow = findRow(res.getRows(), "CF_THU_01");
        assertNotNull(thuRow);
        CashflowPeriodAmountDTO m1Val = thuRow.getValues().get("M01");
        assertNotNull(m1Val);
        assertEquals(0, new BigDecimal("60000000.00").compareTo(m1Val.getForecastAmount()));
        assertEquals(0, new BigDecimal("28000000.00").compareTo(m1Val.getActualAmount()),
                "Chỉ hóa đơn đã duyệt (transStage=3, cancelStatus=0) mới được tính vào số thực tế");
    }

    @Test
    @DisplayName("Test Xuất Excel Báo cáo Dòng tiền: Tạo file .xlsx hợp lệ và đủ cấu trúc")
    void testExportExcel_Success() throws Exception {
        int year = 2026;

        CashflowTypeDTO cfThu = CashflowTypeDTO.builder().id(101L).cashflowTypeCode("THU_01").cashflowTypeName("Thu KD").nature("inflow").build();
        when(erpMdModuleService.getAllCashflowTypes(eq(CID), eq(UID))).thenReturn(Collections.singletonList(cfThu));
        when(headerRepo.findHeadersInDateRangeAsc(eq(CID), any(Instant.class), any(Instant.class), anyString())).thenReturn(Collections.emptyList());

        CashflowReportFilterReq req = CashflowReportFilterReq.builder()
                .year(year)
                .displayType("ALL")
                .build();

        ResponseEntity<?> response = exportService.exportReportExcel(CID, UID, null, null, req);

        assertNotNull(response);
        assertEquals(200, response.getStatusCode().value());
        assertTrue(response.getBody() instanceof ByteArrayResource);

        ByteArrayResource resource = (ByteArrayResource) response.getBody();
        byte[] bytes = resource.getByteArray();
        assertTrue(bytes.length > 0, "File Excel phải có dữ liệu");

        // Đọc lại workbook bằng Apache POI để xác thực định dạng
        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
            assertEquals(1, wb.getNumberOfSheets());
            assertEquals("Báo cáo dòng tiền", wb.getSheetName(0));
            assertTrue(wb.getSheetAt(0).getPhysicalNumberOfRows() > 5);
        }
    }

    @Test
    @DisplayName("Test Chỉ tiêu Tổng hợp và Công thức SpEL: Không bị tính trùng (double counting) vào INFLOW_TOTAL")
    void testSummaryIndicatorsAndFormulas_NotDoubleCounted() throws Exception {
        int year = 2026;

        CashflowTypeDTO cfLeaf1 = CashflowTypeDTO.builder().id(101L).cashflowTypeCode("THU_01").cashflowTypeName("Thu 1").nature("inflow").type("detail").build();
        CashflowTypeDTO cfLeaf2 = CashflowTypeDTO.builder().id(102L).cashflowTypeCode("THU_02").cashflowTypeName("Thu 2").nature("inflow").type("detail").build();
        CashflowTypeDTO cfSummary = CashflowTypeDTO.builder().id(103L).cashflowTypeCode("TONG_THU").cashflowTypeName("Tổng hợp Thu").nature("inflow").type("summary").operation("[THU_01] + [THU_02]").build();

        when(erpMdModuleService.getAllCashflowTypes(eq(CID), eq(UID))).thenReturn(Arrays.asList(cfLeaf1, cfLeaf2, cfSummary));

        CashflowForecastHeader h1 = CashflowForecastHeader.builder()
                .id(1001L).companyId(CID).forecastPeriod("01/2026")
                .startDate(LocalDate.of(year, 1, 1).atStartOfDay(VN_ZONE).toInstant())
                .status(1).build();
        when(headerRepo.findHeadersInDateRangeAsc(eq(CID), any(Instant.class), any(Instant.class), anyString()))
                .thenReturn(Collections.singletonList(h1));

        CashflowForecastDetail d1 = CashflowForecastDetail.builder()
                .id(2001L).forecastHeaderId(1001L).cashflowTypeId(101L).cashflowTypeCode("THU_01").nature("inflow")
                .forecastAmount(new BigDecimal("100.00")).status(1).build();
        CashflowForecastDetail d2 = CashflowForecastDetail.builder()
                .id(2002L).forecastHeaderId(1001L).cashflowTypeId(102L).cashflowTypeCode("THU_02").nature("inflow")
                .forecastAmount(new BigDecimal("50.00")).status(1).build();

        when(detailRepo.findByForecastHeaderIdInAndStatusOrderBySortAsc(anyCollection(), eq(1)))
                .thenReturn(Arrays.asList(d1, d2));

        when(operationEvaluator.evaluate(eq("[THU_01] + [THU_02]"), anyMap()))
                .thenReturn(new BigDecimal("150.00"));

        CashflowReportFilterReq req = CashflowReportFilterReq.builder().year(year).build();
        CashflowReportMatrixResponse res = reportService.generateReport(CID, UID, req);

        CashflowReportMatrixRow inflowTotalRow = findRow(res.getRows(), "INFLOW_TOTAL");
        assertNotNull(inflowTotalRow);
        CashflowPeriodAmountDTO m1Inflow = inflowTotalRow.getValues().get("M01");
        assertNotNull(m1Inflow);

        // INFLOW_TOTAL phải là 100 + 50 = 150 (KHÔNG bị nhân đôi thành 300 do cộng dồn TONG_THU)
        assertEquals(0, new BigDecimal("150.00").compareTo(m1Inflow.getForecastAmount()),
                "INFLOW_TOTAL không được cộng dồn chỉ tiêu summary TONG_THU");

        CashflowReportMatrixRow summaryRow = findRow(res.getRows(), "CF_TONG_THU");
        assertNotNull(summaryRow);
        CashflowPeriodAmountDTO m1Summary = summaryRow.getValues().get("M01");
        assertEquals(0, new BigDecimal("150.00").compareTo(m1Summary.getForecastAmount()),
                "Chỉ tiêu summary TONG_THU phải có giá trị tính từ công thức là 150");
    }

    @Test
    @DisplayName("Test Báo cáo Dòng tiền theo dải ngày tùy biến fromDate và toDate (02/2025 -> 05/2026)")
    void testGenerateReport_CustomDateRange() throws Exception {
        CashflowTypeDTO cfThu = CashflowTypeDTO.builder().id(101L).cashflowTypeCode("THU_01").nature("inflow").sort(1).build();
        CashflowTypeDTO cfChi = CashflowTypeDTO.builder().id(201L).cashflowTypeCode("CHI_01").nature("outflow").sort(2).build();
        when(erpMdModuleService.getAllCashflowTypes(eq(CID), eq(UID))).thenReturn(Arrays.asList(cfThu, cfChi));

        // Mock Header Tháng 2/2025 và Tháng 3/2025
        CashflowForecastHeader hFeb25 = CashflowForecastHeader.builder()
                .id(1001L).companyId(CID).forecastPeriod("02/2025")
                .startDate(LocalDate.of(2025, 2, 1).atStartOfDay(VN_ZONE).toInstant())
                .openingBalance(new BigDecimal("200000000.00"))
                .status(1).build();

        CashflowForecastHeader hMar25 = CashflowForecastHeader.builder()
                .id(1002L).companyId(CID).forecastPeriod("03/2025")
                .startDate(LocalDate.of(2025, 3, 1).atStartOfDay(VN_ZONE).toInstant())
                .status(1).build();

        when(headerRepo.findHeadersInDateRange(eq(CID), any(Instant.class), any(Instant.class)))
                .thenReturn(Arrays.asList(hFeb25, hMar25));

        // Mock detail cho Feb 2025: Thu 50tr, Chi 20tr
        CashflowForecastDetail dFebThu = CashflowForecastDetail.builder()
                .id(2001L).forecastHeaderId(1001L).cashflowTypeId(101L).cashflowTypeCode("THU_01").nature("inflow")
                .forecastAmount(new BigDecimal("50000000.00")).status(1).build();
        CashflowForecastDetail dFebChi = CashflowForecastDetail.builder()
                .id(2002L).forecastHeaderId(1001L).cashflowTypeId(201L).cashflowTypeCode("CHI_01").nature("outflow")
                .forecastAmount(new BigDecimal("20000000.00")).status(1).build();

        // Mock detail cho Mar 2025: Thu 30tr, Chi 10tr
        CashflowForecastDetail dMarThu = CashflowForecastDetail.builder()
                .id(2003L).forecastHeaderId(1002L).cashflowTypeId(101L).cashflowTypeCode("THU_01").nature("inflow")
                .forecastAmount(new BigDecimal("30000000.00")).status(1).build();
        CashflowForecastDetail dMarChi = CashflowForecastDetail.builder()
                .id(2004L).forecastHeaderId(1002L).cashflowTypeId(201L).cashflowTypeCode("CHI_01").nature("outflow")
                .forecastAmount(new BigDecimal("10000000.00")).status(1).build();

        when(detailRepo.findByForecastHeaderIdInAndStatusOrderBySortAsc(anyCollection(), eq(1)))
                .thenReturn(Arrays.asList(dFebThu, dFebChi, dMarThu, dMarChi));

        CashflowReportFilterReq req = CashflowReportFilterReq.builder()
                .fromDate("02/2025")
                .toDate("05/2026")
                .build();

        CashflowReportMatrixResponse response = reportService.generateReport(CID, UID, req);

        assertNotNull(response);
        // Dải từ 02/2025 đến 05/2026 gồm 16 tháng:
        // 1 cột Lũy kế đến + 16 cột tháng + 1 cột Tổng cộng = 18 cột
        assertEquals(18, response.getPeriods().size());

        // Cột 1: Lũy kế đến 31/01/2025
        CashflowReportPeriodDTO prevCol = response.getPeriods().get(0);
        assertEquals("PREV_PERIOD", prevCol.getPeriodKey());
        assertEquals("Lũy kế đến 31/01/2025", prevCol.getPeriodName());

        // Cột 2: Tháng 02/2025
        CashflowReportPeriodDTO feb25Col = response.getPeriods().get(1);
        assertEquals("M_02_2025", feb25Col.getPeriodKey());
        assertEquals("Tháng 02/2025", feb25Col.getPeriodName());

        // Cột cuối cùng: Tổng cộng
        CashflowReportPeriodDTO totalCol = response.getPeriods().get(17);
        assertEquals("TOTAL", totalCol.getPeriodKey());
        assertEquals("Tổng cộng", totalCol.getPeriodName());

        // Kiểm tra số dư và luân chuyển:
        CashflowReportMatrixRow openRow = findRow(response.getRows(), "OPENING_BALANCE");
        CashflowReportMatrixRow inflowRow = findRow(response.getRows(), "INFLOW_TOTAL");
        CashflowReportMatrixRow outflowRow = findRow(response.getRows(), "OUTFLOW_TOTAL");
        CashflowReportMatrixRow netRow = findRow(response.getRows(), "NET_CASHFLOW");
        CashflowReportMatrixRow closeRow = findRow(response.getRows(), "CLOSING_BALANCE");

        assertNotNull(openRow);
        assertNotNull(closeRow);

        // Cuối kỳ của PREV_PERIOD phải bằng Đầu kỳ của Tháng 02/2025
        assertEquals(closeRow.getValues().get("PREV_PERIOD").getForecastAmount(),
                openRow.getValues().get("M_02_2025").getForecastAmount());

        // Tháng 02/2025: Đầu 200tr, Thu 50tr, Chi 20tr, Net 30tr, Cuối 230tr
        assertEquals(0, new BigDecimal("200000000.00").compareTo(openRow.getValues().get("M_02_2025").getForecastAmount()));
        assertEquals(0, new BigDecimal("50000000.00").compareTo(inflowRow.getValues().get("M_02_2025").getForecastAmount()));
        assertEquals(0, new BigDecimal("20000000.00").compareTo(outflowRow.getValues().get("M_02_2025").getForecastAmount()));
        assertEquals(0, new BigDecimal("30000000.00").compareTo(netRow.getValues().get("M_02_2025").getForecastAmount()));
        assertEquals(0, new BigDecimal("230000000.00").compareTo(closeRow.getValues().get("M_02_2025").getForecastAmount()));

        // Tháng 03/2025: Đầu kỳ phải bằng Cuối kỳ Tháng 02/2025 (230tr)
        assertEquals(closeRow.getValues().get("M_02_2025").getForecastAmount(),
                openRow.getValues().get("M_03_2025").getForecastAmount());

        // Cột Tổng cộng: Thu = 50 + 30 = 80tr; Chi = 20 + 10 = 30tr; Net = 50tr
        assertEquals(0, new BigDecimal("80000000.00").compareTo(inflowRow.getValues().get("TOTAL").getForecastAmount()));
        assertEquals(0, new BigDecimal("30000000.00").compareTo(outflowRow.getValues().get("TOTAL").getForecastAmount()));
        assertEquals(0, new BigDecimal("50000000.00").compareTo(netRow.getValues().get("TOTAL").getForecastAmount()));
        assertEquals(0, new BigDecimal("200000000.00").compareTo(openRow.getValues().get("TOTAL").getForecastAmount()));
    }

    private CashflowReportMatrixRow findRow(List<CashflowReportMatrixRow> rows, String rowKey) {
        for (CashflowReportMatrixRow r : rows) {
            if (rowKey.equals(r.getRowKey())) return r;
        }
        return null;
    }
}
