package com.xdp.erp.accounting.new_feature.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.erp.accounting.model.ApTransHeader;
import com.xdp.erp.accounting.model.ArTransHeader;
import com.xdp.erp.accounting.model.GlTransHeader;
import com.xdp.erp.accounting.new_feature.dto.CashflowForecastItemDTO;
import com.xdp.erp.accounting.new_feature.dto.SnapshotReportDataContainer;
import com.xdp.erp.accounting.new_feature.dto.request.CashflowReportFilterReq;
import com.xdp.erp.accounting.new_feature.dto.response.*;
import com.xdp.erp.accounting.new_feature.model.CashflowForecastDetail;
import com.xdp.erp.accounting.new_feature.model.CashflowForecastHeader;
import com.xdp.erp.accounting.new_feature.model.TreasuryPayment;
import com.xdp.erp.accounting.new_feature.repo.CashflowForecastDetailRepo;
import com.xdp.erp.accounting.new_feature.repo.CashflowForecastHeaderRepo;
import com.xdp.erp.accounting.new_feature.repo.TreasuryPaymentRepo;
import com.xdp.erp.accounting.repo.ApTransDetailsRepo;
import com.xdp.erp.accounting.repo.ApTransHeaderRepo;
import com.xdp.erp.accounting.repo.ArTransDetailsRepo;
import com.xdp.erp.accounting.repo.ArTransHeaderRepo;
import com.xdp.erp.accounting.repo.GlTransDetailsRepo;
import com.xdp.erp.accounting.repo.GlTransHeaderRepo;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.md.sdk.dto.erp.CashflowTypeDTO;
import com.xdp.erp.accounting.new_feature.model.CashflowForecastHistory;
import com.xdp.erp.accounting.new_feature.repo.CashflowForecastHistoryRepo;
import org.springframework.test.util.ReflectionTestUtils;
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
import java.time.YearMonth;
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
    private CashflowForecastHistoryRepo historyRepo;

    @Mock
    private GlTransDetailsRepo glTransDetailsRepo;

    @Mock
    private ArTransHeaderRepo arTransHeaderRepo;

    @Mock
    private ArTransDetailsRepo arTransDetailsRepo;

    @Mock
    private ApTransHeaderRepo apTransHeaderRepo;

    @Mock
    private ApTransDetailsRepo apTransDetailsRepo;

    @Mock
    private GlTransHeaderRepo glTransHeaderRepo;

    @Mock
    private TreasuryPaymentRepo treasuryPaymentRepo;

    @Mock
    private OperationExpressionEvaluator operationEvaluator;

    @Spy
    private ObjectMapper objectMapper = new ObjectMapper();

    private CashflowActualAmountService actualAmountService;

    private CashflowReportService reportService;

    private CashflowReportExcelExportService exportService;

    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private final Long CID = 137L;
    private final String UID = "user-test";

    @BeforeEach
    void setUp() {
        actualAmountService = new CashflowActualAmountService(
                arTransHeaderRepo, apTransHeaderRepo, glTransHeaderRepo,
                treasuryPaymentRepo, objectMapper, apTransDetailsRepo, arTransDetailsRepo
        );
        reportService = new CashflowReportService(headerRepo, detailRepo, erpMdModuleService, glTransDetailsRepo, actualAmountService, operationEvaluator);
        ReflectionTestUtils.setField(reportService, "historyRepo", historyRepo);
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

        // Cột: PREV_YEAR, M01 .. M12, TOTAL = 14 cột
        assertEquals(14, response.getPeriods().size());
        assertEquals("PREV_YEAR", response.getPeriods().get(0).getPeriodKey());
        assertEquals(String.format("M_01_%d", year), response.getPeriods().get(1).getPeriodKey());
        assertEquals(String.format("M_12_%d", year), response.getPeriods().get(12).getPeriodKey());
        assertEquals("TOTAL", response.getPeriods().get(13).getPeriodKey());
        assertEquals("Tổng cộng", response.getPeriods().get(13).getPeriodName());

        // Kiểm tra số liệu Tháng 1:
        CashflowReportMatrixRow openRow = findRow(response.getRows(), "OPENING_BALANCE");
        CashflowReportMatrixRow inflowRow = findRow(response.getRows(), "INFLOW_TOTAL");
        CashflowReportMatrixRow outflowRow = findRow(response.getRows(), "OUTFLOW_TOTAL");
        CashflowReportMatrixRow netRow = findRow(response.getRows(), "NET_CASHFLOW");
        CashflowReportMatrixRow closeRow = findRow(response.getRows(), "CLOSING_BALANCE");

        assertNotNull(openRow);
        assertNotNull(inflowRow);
        assertNotNull(outflowRow);
        assertNotNull(netRow);
        assertNotNull(closeRow);
        assertNull(findRow(response.getRows(), "CLOSING_BALANCE_TOP"), "Không còn dòng tóm tắt SỐ DƯ CUỐI KỲ ở đầu bảng");

        // Tháng 1:
        // Dự báo: Đầu kỳ 100tr, Thu 50tr, Chi (30 + 10 = 40tr), Net 10tr, Cuối kỳ 110tr
        // Thực tế: Đầu kỳ 100tr, Thu 40tr (thực tế khách trả), Chi (25 + 10 = 35tr), Net 5tr, Cuối kỳ 105tr
        String m1Key = String.format("M_01_%d", year);
        CashflowPeriodAmountDTO m1Open = openRow.getValues().get(m1Key);
        CashflowPeriodAmountDTO m1In = inflowRow.getValues().get(m1Key);
        CashflowPeriodAmountDTO m1Out = outflowRow.getValues().get(m1Key);
        CashflowPeriodAmountDTO m1Net = netRow.getValues().get(m1Key);
        CashflowPeriodAmountDTO m1Close = closeRow.getValues().get(m1Key);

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

        // Tháng 2:
        // ĐẦU KỲ Tháng 2 PHẢI BẰNG CUỐI KỲ Tháng 1 (cả Dự báo và Thực tế)!
        String m2Key = String.format("M_02_%d", year);
        CashflowPeriodAmountDTO m2Open = openRow.getValues().get(m2Key);
        CashflowPeriodAmountDTO m2In = inflowRow.getValues().get(m2Key);
        CashflowPeriodAmountDTO m2Out = outflowRow.getValues().get(m2Key);
        CashflowPeriodAmountDTO m2Net = netRow.getValues().get(m2Key);
        CashflowPeriodAmountDTO m2Close = closeRow.getValues().get(m2Key);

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
            String curP = String.format("M_%02d_%d", m, year);
            String nextP = String.format("M_%02d_%d", m + 1, year);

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

        // Kiểm tra Cột Tổng cộng (TOTAL) - Tổng hợp tất cả các tháng trong dải lọc:
        CashflowPeriodAmountDTO totalIn = inflowRow.getValues().get("TOTAL");
        CashflowPeriodAmountDTO totalOut = outflowRow.getValues().get("TOTAL");
        CashflowPeriodAmountDTO totalNet = netRow.getValues().get("TOTAL");
        CashflowPeriodAmountDTO totalOpen = openRow.getValues().get("TOTAL");
        CashflowPeriodAmountDTO totalClose = closeRow.getValues().get("TOTAL");

        // Thu tổng cộng = Tháng 1 (50tr) + Tháng 2 (60tr) = 110tr dự báo
        assertEquals(0, new BigDecimal("110000000.00").compareTo(totalIn.getForecastAmount()));
        // Thực tế thu tổng cộng = 40tr + 60tr = 100tr
        assertEquals(0, new BigDecimal("100000000.00").compareTo(totalIn.getActualAmount()));
        // Chi tổng cộng = 40tr + 20tr = 60tr dự báo
        assertEquals(0, new BigDecimal("60000000.00").compareTo(totalOut.getForecastAmount()));
        // Thực tế chi tổng cộng = 35tr + 15tr = 50tr
        assertEquals(0, new BigDecimal("50000000.00").compareTo(totalOut.getActualAmount()));

        // Đầu kỳ Tổng cộng = Đầu kỳ Tháng 1
        assertEquals(m1Open.getForecastAmount(), totalOpen.getForecastAmount());
        assertEquals(m1Open.getActualAmount(), totalOpen.getActualAmount());

        // Cuối kỳ Tổng cộng = Cuối kỳ Tháng cuối cùng (Tháng 12)!
        CashflowPeriodAmountDTO m12Close = closeRow.getValues().get(String.format("M_12_%d", year));
        assertEquals(m12Close.getForecastAmount(), totalClose.getForecastAmount());
        assertEquals(m12Close.getActualAmount(), totalClose.getActualAmount());

        // Đẳng thức cân đối: Cuối kỳ = Đầu kỳ + Net
        assertEquals(totalClose.getForecastAmount(), totalOpen.getForecastAmount().add(totalNet.getForecastAmount()));
        assertEquals(totalClose.getActualAmount(), totalOpen.getActualAmount().add(totalNet.getActualAmount()));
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
        CashflowPeriodAmountDTO m1Val = thuRow.getValues().get(String.format("M_01_%d", year));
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
        CashflowPeriodAmountDTO m1Inflow = inflowTotalRow.getValues().get(String.format("M_01_%d", year));
        assertNotNull(m1Inflow);

        // INFLOW_TOTAL phải là 100 + 50 = 150 (KHÔNG bị nhân đôi thành 300 do cộng dồn TONG_THU)
        assertEquals(0, new BigDecimal("150.00").compareTo(m1Inflow.getForecastAmount()),
                "INFLOW_TOTAL không được cộng dồn chỉ tiêu summary TONG_THU");

        CashflowReportMatrixRow summaryRow = findRow(res.getRows(), "CF_TONG_THU");
        assertNotNull(summaryRow);
        CashflowPeriodAmountDTO m1Summary = summaryRow.getValues().get(String.format("M_01_%d", year));
        assertEquals(0, new BigDecimal("150.00").compareTo(m1Summary.getForecastAmount()),
                "Chỉ tiêu summary TONG_THU phải có giá trị tính từ công thức là 150");
    }

    @Test
    @DisplayName("Test Chỉ tiêu Tổng hợp theo cây cha-con (parentId) và công thức đa tầng ngược thứ tự")
    void testSummaryIndicators_ParentChildAndOutOfOrderFormula() throws Exception {
        int year = 2026;

        // Parent summary at sort=1 without operation, aggregating children via parentId
        CashflowTypeDTO cfParent = CashflowTypeDTO.builder()
                .id(100L).cashflowTypeCode("TONG_HDKD").cashflowTypeName("Tổng HĐKD")
                .nature("inflow").type("SUMMARY").sort(1).build();
        // Child summary at sort=2 with operation referencing leaf
        CashflowTypeDTO cfSubSummary = CashflowTypeDTO.builder()
                .id(101L).parentId(100L).cashflowTypeCode("SUB_THU").cashflowTypeName("Tổng thu con")
                .nature("inflow").type("SUMMARY").operation("[THU_01]").sort(2).build();
        // Top-level summary at sort=0 referencing TONG_HDKD (out of order!)
        CashflowTypeDTO cfTopFormula = CashflowTypeDTO.builder()
                .id(99L).cashflowTypeCode("TOP_THU").cashflowTypeName("Tổng hợp cấp 1")
                .nature("inflow").type("SUMMARY").operation("[TONG_HDKD]").sort(0).build();
        // Leaf
        CashflowTypeDTO cfLeaf = CashflowTypeDTO.builder()
                .id(102L).parentId(100L).cashflowTypeCode("THU_01").cashflowTypeName("Thu 1")
                .nature("inflow").type("DETAIL").sort(3).build();

        when(erpMdModuleService.getAllCashflowTypes(eq(CID), eq(UID)))
                .thenReturn(Arrays.asList(cfTopFormula, cfParent, cfSubSummary, cfLeaf));

        CashflowForecastHeader h1 = CashflowForecastHeader.builder()
                .id(1001L).companyId(CID).forecastPeriod("01/2026")
                .startDate(LocalDate.of(year, 1, 1).atStartOfDay(VN_ZONE).toInstant())
                .status(1).build();
        when(headerRepo.findHeadersInDateRangeAsc(eq(CID), any(Instant.class), any(Instant.class), anyString()))
                .thenReturn(Collections.singletonList(h1));

        CashflowForecastDetail dLeaf = CashflowForecastDetail.builder()
                .id(2001L).forecastHeaderId(1001L).cashflowTypeId(102L).cashflowTypeCode("THU_01").nature("inflow")
                .forecastAmount(new BigDecimal("200.00")).status(1).build();
        when(detailRepo.findByForecastHeaderIdInAndStatusOrderBySortAsc(anyCollection(), eq(1)))
                .thenReturn(Collections.singletonList(dLeaf));

        when(operationEvaluator.evaluate(eq("[THU_01]"), anyMap()))
                .thenAnswer(inv -> {
                    Map<String, BigDecimal> map = inv.getArgument(1);
                    return map.getOrDefault("THU_01", BigDecimal.ZERO);
                });
        when(operationEvaluator.evaluate(eq("[TONG_HDKD]"), anyMap()))
                .thenAnswer(inv -> {
                    Map<String, BigDecimal> map = inv.getArgument(1);
                    return map.getOrDefault("TONG_HDKD", BigDecimal.ZERO);
                });

        CashflowReportFilterReq req = CashflowReportFilterReq.builder().year(year).build();
        CashflowReportMatrixResponse res = reportService.generateReport(CID, UID, req);

        String m1Key = String.format("M_01_%d", year);

        CashflowReportMatrixRow parentRow = findRow(res.getRows(), "CF_TONG_HDKD");
        assertNotNull(parentRow);
        // TONG_HDKD sums direct children: SUB_THU (200) + THU_01 (200) = 400
        assertEquals(0, new BigDecimal("400.00").compareTo(parentRow.getValues().get(m1Key).getForecastAmount()));

        CashflowReportMatrixRow topRow = findRow(res.getRows(), "CF_TOP_THU");
        assertNotNull(topRow);
        assertEquals(0, new BigDecimal("400.00").compareTo(topRow.getValues().get(m1Key).getForecastAmount()));

        // INFLOW_TOTAL must still be 200 (only leaf THU_01, no double counting!)
        CashflowReportMatrixRow inflowTotal = findRow(res.getRows(), "INFLOW_TOTAL");
        assertEquals(0, new BigDecimal("200.00").compareTo(inflowTotal.getValues().get(m1Key).getForecastAmount()));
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

        List<CashflowForecastHeader> headers = new ArrayList<>(Arrays.asList(hFeb25, hMar25));
        YearMonth ym = YearMonth.of(2025, 4);
        YearMonth ymEnd = YearMonth.of(2026, 5);
        long hid = 1003L;
        while (!ym.isAfter(ymEnd)) {
            CashflowForecastHeader hm = CashflowForecastHeader.builder()
                    .id(hid++)
                    .companyId(CID)
                    .forecastPeriod(String.format("%02d/%d", ym.getMonthValue(), ym.getYear()))
                    .startDate(ym.atDay(1).atStartOfDay(VN_ZONE).toInstant())
                    .status(1).build();
            headers.add(hm);
            ym = ym.plusMonths(1);
        }
        when(headerRepo.findHeadersInDateRange(eq(CID), any(Instant.class), any(Instant.class)))
                .thenReturn(headers);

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

    @Test
    @DisplayName("CashflowActualAmountService - Should calculate actual amounts from real-time payments and linked PO/SO invoices")
    void testActualAmountService_RealTimePaymentAndPoSoSettlement() {
        // AR Header 101
        ArTransHeader ar101 = new ArTransHeader();
        ar101.setId(101L);
        ar101.setDocumentNumber("HD-AR-101");
        ar101.setTransStage(3);
        ar101.setCancelStatus(0);
        ar101.setDebitAmount(BigDecimal.valueOf(50000000));
        ar101.setPaymentAmount(BigDecimal.valueOf(10000000)); // Header paid 10M

        // AR Details for 101
        com.xdp.erp.accounting.model.ArTransDetails arDetail101 = new com.xdp.erp.accounting.model.ArTransDetails();
        arDetail101.setId(1001L);
        arDetail101.setArTransHeaderId(101L);

        // AP Header 201
        ApTransHeader ap201 = new ApTransHeader();
        ap201.setId(201L);
        ap201.setDocumentNumber("HD-AP-201");
        ap201.setTransStage(3);
        ap201.setCancelStatus(0);
        ap201.setCreditAmount(BigDecimal.valueOf(40000000));
        ap201.setPaymentAmount(BigDecimal.ZERO);

        // AP Details for 201
        com.xdp.erp.accounting.model.ApTransDetails apDetail201 = new com.xdp.erp.accounting.model.ApTransDetails();
        apDetail201.setId(2001L);
        apDetail201.setApTransHeaderId(201L);

        // PO Header AP invoice 3001 linked to PO-301
        ApTransHeader apForPo = new ApTransHeader();
        apForPo.setId(3001L);
        apForPo.setDocumentNumber("AP-FOR-PO");
        apForPo.setReferenceDocument("PO-301");
        apForPo.setTransStage(3);
        apForPo.setCancelStatus(0);
        apForPo.setCreditAmount(BigDecimal.valueOf(30000000));
        apForPo.setPaymentAmount(BigDecimal.ZERO);

        com.xdp.erp.accounting.model.ApTransDetails apDetailForPo = new com.xdp.erp.accounting.model.ApTransDetails();
        apDetailForPo.setId(30001L);
        apDetailForPo.setApTransHeaderId(3001L);

        // SO Header AR invoice 4001 linked to SO-401
        ArTransHeader arForSo = new ArTransHeader();
        arForSo.setId(4001L);
        arForSo.setDocumentNumber("AR-FOR-SO");
        arForSo.setReferenceDocument("SO-401");
        arForSo.setTransStage(3);
        arForSo.setCancelStatus(0);
        arForSo.setDebitAmount(BigDecimal.valueOf(50000000));
        arForSo.setPaymentAmount(BigDecimal.ZERO);

        com.xdp.erp.accounting.model.ArTransDetails arDetailForSo = new com.xdp.erp.accounting.model.ArTransDetails();
        arDetailForSo.setId(40001L);
        arDetailForSo.setArTransHeaderId(4001L);

        when(arTransHeaderRepo.findAllById(anyCollection())).thenReturn(List.of(ar101));
        when(apTransHeaderRepo.findAllById(anyCollection())).thenReturn(List.of(ap201));

        // PO/SO search queries
        when(apTransHeaderRepo.findApprovedInvoicesForForecast(eq(CID), any(), any())).thenReturn(List.of(apForPo));
        when(arTransHeaderRepo.findApprovedInvoicesForForecast(eq(CID), any(), any())).thenReturn(List.of(arForSo));

        // Details mocks
        when(arTransDetailsRepo.findAllByCompanyIdAndArTransHeaderIdInAndStatus(eq(CID), anyList(), eq(1)))
                .thenReturn(List.of(arDetail101, arDetailForSo));
        when(apTransDetailsRepo.findAllByCompanyIdAndApTransHeaderIdInAndStatus(eq(CID), anyList(), eq(1)))
                .thenReturn(List.of(apDetail201, apDetailForPo));

        // Real-time receipts/payments
        // AR: 1001 has 35M real-time receipt (greater than 10M header paid); 40001 has 25M
        when(arTransDetailsRepo.sumPaidAmountByReferenceItemIds(eq(CID), anyCollection()))
                .thenReturn(List.of(
                        new Object[]{1001L, BigDecimal.valueOf(35000000)},
                        new Object[]{40001L, BigDecimal.valueOf(25000000)}
                ));

        // AP: 2001 has 18M real-time payment; 30001 has 12M
        when(apTransDetailsRepo.sumPaidAmountByReferenceItemIds(eq(CID), anyCollection()))
                .thenReturn(List.of(
                        new Object[]{2001L, BigDecimal.valueOf(18000000)},
                        new Object[]{30001L, BigDecimal.valueOf(12000000)}
                ));

        CashflowForecastItemDTO itemAr = CashflowForecastItemDTO.builder()
                .source("AR")
                .refDocumentId("101")
                .documentNo("HD-AR-101")
                .amount(BigDecimal.valueOf(50000000))
                .build();

        CashflowForecastItemDTO itemSo = CashflowForecastItemDTO.builder()
                .source("SO")
                .refDocumentId("SO-401")
                .documentNo("SO-401")
                .amount(BigDecimal.valueOf(50000000))
                .build();

        CashflowForecastItemDTO itemAp = CashflowForecastItemDTO.builder()
                .source("AP")
                .refDocumentId("201")
                .documentNo("HD-AP-201")
                .amount(BigDecimal.valueOf(40000000))
                .build();

        CashflowForecastItemDTO itemPo = CashflowForecastItemDTO.builder()
                .source("PO")
                .refDocumentId("PO-301")
                .documentNo("PO-301")
                .amount(BigDecimal.valueOf(30000000))
                .build();

        CashflowForecastDetail detailInflow = CashflowForecastDetail.builder()
                .id(1L)
                .source(com.xdp.erp.accounting.new_feature.utils.CashflowCommonUtils.writeItemsJson(objectMapper, List.of(itemAr, itemSo)))
                .build();

        CashflowForecastDetail detailOutflow = CashflowForecastDetail.builder()
                .id(2L)
                .source(com.xdp.erp.accounting.new_feature.utils.CashflowCommonUtils.writeItemsJson(objectMapper, List.of(itemAp, itemPo)))
                .build();

        Map<Long, BigDecimal> actualMap = actualAmountService.calculateActualAmountsForDetails(CID, List.of(detailInflow, detailOutflow));

        assertNotNull(actualMap);
        // Detail 1 actual = 35M (AR) + 25M (SO) = 60M
        assertEquals(0, BigDecimal.valueOf(60000000).compareTo(actualMap.get(1L)));
        // Detail 2 actual = 18M (AP) + 12M (PO) = 30M
        assertEquals(0, BigDecimal.valueOf(30000000).compareTo(actualMap.get(2L)));
    }

    @Test
    @DisplayName("CashflowActualAmountService - Should properly subtract negative decrease adjustments from total actual")
    void testActualAmountService_NegativeDecreaseAdjustmentsProperlySubtracted() {
        // 1. Positive item: AR invoice 101 with real-time payment of 50M
        ArTransHeader ar101 = new ArTransHeader();
        ar101.setId(101L);
        ar101.setDocumentNumber("HD-AR-101");
        ar101.setTransStage(3);
        ar101.setCancelStatus(0);
        ar101.setDebitAmount(BigDecimal.valueOf(50000000));
        ar101.setPaymentAmount(BigDecimal.ZERO);

        com.xdp.erp.accounting.model.ArTransDetails arDetail101 = new com.xdp.erp.accounting.model.ArTransDetails();
        arDetail101.setId(1001L);
        arDetail101.setArTransHeaderId(101L);

        when(arTransHeaderRepo.findAllById(anyCollection())).thenReturn(List.of(ar101));
        when(arTransDetailsRepo.findAllByCompanyIdAndArTransHeaderIdInAndStatus(eq(CID), anyList(), eq(1)))
                .thenReturn(List.of(arDetail101));
        when(arTransDetailsRepo.sumPaidAmountByReferenceItemIds(eq(CID), anyCollection()))
                .thenReturn(Collections.singletonList(new Object[]{1001L, BigDecimal.valueOf(50000000)}));

        CashflowForecastItemDTO positiveItem = CashflowForecastItemDTO.builder()
                .source("AR")
                .refDocumentId("101")
                .documentNo("HD-AR-101")
                .amount(BigDecimal.valueOf(50000000))
                .build();

        // 2. Negative decrease adjustment item (e.g. GL refund / decrease adjustment of -15M)
        GlTransHeader gl201 = new GlTransHeader();
        gl201.setId(201L);
        gl201.setDocumentNumber("GL-ADJUST-DECR");
        gl201.setTransactionStage(3);
        gl201.setCancelStatus(0);
        when(glTransHeaderRepo.findAllById(anyCollection())).thenReturn(List.of(gl201));

        CashflowForecastItemDTO negativeItem = CashflowForecastItemDTO.builder()
                .source("GL")
                .refDocumentId("201")
                .documentNo("GL-ADJUST-DECR")
                .amount(BigDecimal.valueOf(-15000000))
                .build();

        CashflowForecastDetail detail = CashflowForecastDetail.builder()
                .id(999L)
                .source(com.xdp.erp.accounting.new_feature.utils.CashflowCommonUtils.writeItemsJson(objectMapper, List.of(positiveItem, negativeItem)))
                .build();

        Map<Long, BigDecimal> actualMap = actualAmountService.calculateActualAmountsForDetails(CID, List.of(detail));

        assertNotNull(actualMap);
        // Total Actual must be 50M + (-15M) = 35M, verifying negative adjustment is subtracted, NOT ignored
        BigDecimal actualAmount = actualMap.get(999L);
        assertNotNull(actualAmount);
        assertEquals(0, new BigDecimal("35000000").compareTo(actualAmount),
                "Negative decrease adjustment (-15M) must be properly subtracted from 50M to yield 35M actual");
    }

    @Test
    @DisplayName("Test Chuẩn hóa Cột: Dải tùy chọn fromDate-toDate, 1 Cột Lũy kế đến tháng trước và Cột Tổng cộng chính xác")
    void testStandardizedReport_CustomDateRange_SingleCumulativeAndTotal() {
        // Dải thời gian: 07/2026 đến 09/2026 (3 tháng)
        CashflowTypeDTO cfThu = CashflowTypeDTO.builder().id(101L).cashflowTypeCode("THU_01").nature("inflow").build();
        CashflowTypeDTO cfChi = CashflowTypeDTO.builder().id(201L).cashflowTypeCode("CHI_01").nature("outflow").build();
        when(erpMdModuleService.getAllCashflowTypes(eq(CID), eq(UID))).thenReturn(Arrays.asList(cfThu, cfChi));

        Instant julStart = LocalDate.of(2026, 7, 1).atStartOfDay(VN_ZONE).toInstant();
        Instant sepEnd = LocalDate.of(2026, 9, 30).atTime(23, 59, 59, 999999999).atZone(VN_ZONE).toInstant();

        // 1. Quá khứ: Có 1 header tháng 06/2026 (trước kỳ 07/2026) với actualAmount đã chốt trong DB
        CashflowForecastHeader hPrev = CashflowForecastHeader.builder()
                .id(901L).companyId(CID).forecastPeriod("06/2026")
                .startDate(LocalDate.of(2026, 6, 1).atStartOfDay(VN_ZONE).toInstant())
                .openingBalance(new BigDecimal("80000000.00"))
                .closingBalance(new BigDecimal("100000000.00"))
                .status(1).build();
        Instant fiscalYearStart = LocalDate.of(2026, 1, 1).atStartOfDay(VN_ZONE).toInstant();
        when(headerRepo.findHeadersInDateRange(eq(CID), eq(fiscalYearStart), any(Instant.class)))
                .thenReturn(Collections.singletonList(hPrev));

        CashflowForecastDetail dPrevThu = CashflowForecastDetail.builder()
                .id(801L).forecastHeaderId(901L).cashflowTypeId(101L).cashflowTypeCode("THU_01").nature("inflow")
                .forecastAmount(new BigDecimal("30000000.00"))
                .actualAmount(new BigDecimal("25000000.00")) // Đã lưu sẵn trong DB
                .status(1).build();
        CashflowForecastDetail dPrevChi = CashflowForecastDetail.builder()
                .id(802L).forecastHeaderId(901L).cashflowTypeId(201L).cashflowTypeCode("CHI_01").nature("outflow")
                .forecastAmount(new BigDecimal("10000000.00"))
                .actualAmount(new BigDecimal("5000000.00"))  // Đã lưu sẵn trong DB
                .status(1).build();
        when(detailRepo.findByForecastHeaderIdInAndStatusOrderBySortAsc(eq(Collections.singletonList(901L)), eq(1)))
                .thenReturn(Arrays.asList(dPrevThu, dPrevChi));

        // 2. Các headers trong dải 07/2026 - 09/2026
        CashflowForecastHeader hJul = CashflowForecastHeader.builder()
                .id(1007L).companyId(CID).forecastPeriod("07/2026")
                .startDate(julStart).openingBalance(new BigDecimal("100000000.00")).status(1).build();
        CashflowForecastHeader hAug = CashflowForecastHeader.builder()
                .id(1008L).companyId(CID).forecastPeriod("08/2026")
                .startDate(LocalDate.of(2026, 8, 1).atStartOfDay(VN_ZONE).toInstant()).status(1).build();
        CashflowForecastHeader hSep = CashflowForecastHeader.builder()
                .id(1009L).companyId(CID).forecastPeriod("09/2026")
                .startDate(LocalDate.of(2026, 9, 1).atStartOfDay(VN_ZONE).toInstant()).status(1).build();

        when(headerRepo.findHeadersInDateRange(eq(CID), eq(julStart), any(Instant.class)))
                .thenReturn(Arrays.asList(hJul, hAug, hSep));

        // Chi tiết từng tháng:
        // M07: Thu F=50M, A=40M; Chi F=20M, A=15M
        CashflowForecastDetail dJulThu = CashflowForecastDetail.builder().id(2001L).forecastHeaderId(1007L).cashflowTypeId(101L).cashflowTypeCode("THU_01").nature("inflow").forecastAmount(new BigDecimal("50000000.00")).actualAmount(new BigDecimal("40000000.00")).status(1).build();
        CashflowForecastDetail dJulChi = CashflowForecastDetail.builder().id(2002L).forecastHeaderId(1007L).cashflowTypeId(201L).cashflowTypeCode("CHI_01").nature("outflow").forecastAmount(new BigDecimal("20000000.00")).actualAmount(new BigDecimal("15000000.00")).status(1).build();
        // M08: Thu F=60M, A=50M; Chi F=30M, A=25M
        CashflowForecastDetail dAugThu = CashflowForecastDetail.builder().id(2003L).forecastHeaderId(1008L).cashflowTypeId(101L).cashflowTypeCode("THU_01").nature("inflow").forecastAmount(new BigDecimal("60000000.00")).actualAmount(new BigDecimal("50000000.00")).status(1).build();
        CashflowForecastDetail dAugChi = CashflowForecastDetail.builder().id(2004L).forecastHeaderId(1008L).cashflowTypeId(201L).cashflowTypeCode("CHI_01").nature("outflow").forecastAmount(new BigDecimal("30000000.00")).actualAmount(new BigDecimal("25000000.00")).status(1).build();
        // M09: Thu F=70M, A=65M; Chi F=40M, A=35M
        CashflowForecastDetail dSepThu = CashflowForecastDetail.builder().id(2005L).forecastHeaderId(1009L).cashflowTypeId(101L).cashflowTypeCode("THU_01").nature("inflow").forecastAmount(new BigDecimal("70000000.00")).actualAmount(new BigDecimal("65000000.00")).status(1).build();
        CashflowForecastDetail dSepChi = CashflowForecastDetail.builder().id(2006L).forecastHeaderId(1009L).cashflowTypeId(201L).cashflowTypeCode("CHI_01").nature("outflow").forecastAmount(new BigDecimal("40000000.00")).actualAmount(new BigDecimal("35000000.00")).status(1).build();

        when(detailRepo.findByForecastHeaderIdInAndStatusOrderBySortAsc(eq(Arrays.asList(1007L, 1008L, 1009L)), eq(1)))
                .thenReturn(Arrays.asList(dJulThu, dJulChi, dAugThu, dAugChi, dSepThu, dSepChi));

        CashflowReportFilterReq req = CashflowReportFilterReq.builder()
                .fromDate("07/2026")
                .toDate("09/2026")
                .displayType("ALL")
                .build();

        CashflowReportMatrixResponse response = reportService.generateReport(CID, UID, req);

        assertNotNull(response);
        List<CashflowReportPeriodDTO> periods = response.getPeriods();
        // 5 cột: PREV_PERIOD, M_07_2026, M_08_2026, M_09_2026, TOTAL
        assertEquals(5, periods.size());
        assertEquals("PREV_PERIOD", periods.get(0).getPeriodKey());
        assertEquals("Lũy kế đến 30/06/2026", periods.get(0).getPeriodName());
        assertEquals("M_07_2026", periods.get(1).getPeriodKey());
        assertEquals("Tháng 07/2026", periods.get(1).getPeriodName());
        assertEquals("M_08_2026", periods.get(2).getPeriodKey());
        assertEquals("Tháng 08/2026", periods.get(2).getPeriodName());
        assertEquals("M_09_2026", periods.get(3).getPeriodKey());
        assertEquals("Tháng 09/2026", periods.get(3).getPeriodName());
        assertEquals("TOTAL", periods.get(4).getPeriodKey());
        assertEquals("Tổng cộng", periods.get(4).getPeriodName());

        CashflowReportMatrixRow openRow = findRow(response.getRows(), "OPENING_BALANCE");
        CashflowReportMatrixRow inflowRow = findRow(response.getRows(), "INFLOW_TOTAL");
        CashflowReportMatrixRow outflowRow = findRow(response.getRows(), "OUTFLOW_TOTAL");
        CashflowReportMatrixRow netRow = findRow(response.getRows(), "NET_CASHFLOW");
        CashflowReportMatrixRow closeRow = findRow(response.getRows(), "CLOSING_BALANCE");

        // 1. Kiểm tra Cột Lũy kế đến 30/06/2026 (PREV_PERIOD):
        CashflowPeriodAmountDTO prevIn = inflowRow.getValues().get("PREV_PERIOD");
        CashflowPeriodAmountDTO prevOut = outflowRow.getValues().get("PREV_PERIOD");
        CashflowPeriodAmountDTO prevClose = closeRow.getValues().get("PREV_PERIOD");
        assertEquals(0, new BigDecimal("30000000.00").compareTo(prevIn.getForecastAmount()));
        assertEquals(0, new BigDecimal("25000000.00").compareTo(prevIn.getActualAmount()));
        assertEquals(0, new BigDecimal("10000000.00").compareTo(prevOut.getForecastAmount()));
        assertEquals(0, new BigDecimal("5000000.00").compareTo(prevOut.getActualAmount()));
        // Số dư cuối kỳ của PREV_PERIOD phải bằng Số dư đầu kỳ của Tháng 7 (100tr)
        assertEquals(0, new BigDecimal("100000000.00").compareTo(prevClose.getForecastAmount()));
        assertEquals(openRow.getValues().get("M_07_2026").getForecastAmount(), prevClose.getForecastAmount());

        // 2. Kiểm tra Cột Tổng cộng (TOTAL): Tổng của chính xác 3 tháng 7, 8, 9
        CashflowPeriodAmountDTO totalIn = inflowRow.getValues().get("TOTAL");
        CashflowPeriodAmountDTO totalOut = outflowRow.getValues().get("TOTAL");
        CashflowPeriodAmountDTO totalNet = netRow.getValues().get("TOTAL");
        CashflowPeriodAmountDTO totalOpen = openRow.getValues().get("TOTAL");
        CashflowPeriodAmountDTO totalClose = closeRow.getValues().get("TOTAL");

        // Tổng Thu = 50 + 60 + 70 = 180M (Forecast), 40 + 50 + 65 = 155M (Actual)
        assertEquals(0, new BigDecimal("180000000.00").compareTo(totalIn.getForecastAmount()));
        assertEquals(0, new BigDecimal("155000000.00").compareTo(totalIn.getActualAmount()));

        // Tổng Chi = 20 + 30 + 40 = 90M (Forecast), 15 + 25 + 35 = 75M (Actual)
        assertEquals(0, new BigDecimal("90000000.00").compareTo(totalOut.getForecastAmount()));
        assertEquals(0, new BigDecimal("75000000.00").compareTo(totalOut.getActualAmount()));

        // Tổng Dòng tiền thuần = 180 - 90 = 90M (Forecast), 155 - 75 = 80M (Actual)
        assertEquals(0, new BigDecimal("90000000.00").compareTo(totalNet.getForecastAmount()));
        assertEquals(0, new BigDecimal("80000000.00").compareTo(totalNet.getActualAmount()));

        // Đầu kỳ Tổng cộng = Đầu kỳ Tháng 7 (100M)
        assertEquals(0, new BigDecimal("100000000.00").compareTo(totalOpen.getForecastAmount()));

        // Cuối kỳ Tổng cộng = Cuối kỳ Tháng 9 (100M + 90M = 190M Forecast, 100M + 80M = 180M Actual)
        CashflowPeriodAmountDTO m9Close = closeRow.getValues().get("M_09_2026");
        assertEquals(m9Close.getForecastAmount(), totalClose.getForecastAmount());
        assertEquals(m9Close.getActualAmount(), totalClose.getActualAmount());
        assertEquals(0, new BigDecimal("190000000.00").compareTo(totalClose.getForecastAmount()));
        assertEquals(0, new BigDecimal("180000000.00").compareTo(totalClose.getActualAmount()));

        // Đẳng thức cân đối: Cuối kỳ = Đầu kỳ + Thuần
        assertEquals(totalClose.getForecastAmount(), totalOpen.getForecastAmount().add(totalNet.getForecastAmount()));
        assertEquals(totalClose.getActualAmount(), totalOpen.getActualAmount().add(totalNet.getActualAmount()));
    }

    @Test
    @DisplayName("Test Chuẩn hóa Cột: Chưa có header dự báo quá khứ thì số dư lũy kế trước khớp với Số dư tiền GL")
    void testStandardizedReport_NoPastHeaders_GlCashBalanceFallback() {
        Instant janStart = LocalDate.of(2026, 1, 1).atStartOfDay(VN_ZONE).toInstant();

        // Không có header nào trong quá khứ
        when(headerRepo.findAllBeforeStartDate(eq(CID), eq(janStart))).thenReturn(Collections.emptyList());

        // Header tháng 1/2026 có openingBalance = 50M
        CashflowForecastHeader h1 = CashflowForecastHeader.builder()
                .id(1001L).companyId(CID).forecastPeriod("01/2026")
                .startDate(janStart).openingBalance(new BigDecimal("50000000.00")).status(1).build();
        when(headerRepo.findHeadersInDateRangeAsc(eq(CID), any(Instant.class), any(Instant.class), anyString()))
                .thenReturn(Collections.singletonList(h1));

        CashflowReportFilterReq req = CashflowReportFilterReq.builder().year(2026).build();
        CashflowReportMatrixResponse response = reportService.generateReport(CID, UID, req);

        assertNotNull(response);
        CashflowReportMatrixRow openRow = findRow(response.getRows(), "OPENING_BALANCE");
        CashflowReportMatrixRow closeRow = findRow(response.getRows(), "CLOSING_BALANCE");

        // Cột Lũy kế trước (PREV_YEAR / PREV_PERIOD) có số dư cuối kỳ bằng chính số dư đầu kỳ của Tháng 1
        CashflowPeriodAmountDTO prevClose = closeRow.getValues().get("PREV_YEAR");
        CashflowPeriodAmountDTO m1Open = openRow.getValues().get("M_01_2026");

        assertNotNull(prevClose);
        assertNotNull(m1Open);
        assertEquals(m1Open.getForecastAmount(), prevClose.getForecastAmount(),
                "Số dư cuối kỳ của Cột Lũy kế trước phải liên tục liền mạch với Số dư đầu kỳ của Tháng đầu tiên");
    }

    @Test
    @DisplayName("Test Luân chuyển Số dư Đa kỳ: Luân chuyển số dư liên tục qua 4 kỳ liên tiếp (Multi-period cascade roll-forward across 3+ consecutive periods)")
    void testGenerateReport_MultiPeriodCascadeRollForward_ConsecutivePeriods() throws Exception {
        int year = 2026;

        CashflowTypeDTO cfInflow = CashflowTypeDTO.builder()
                .id(101L)
                .cashflowTypeCode("THU_BANHANG")
                .cashflowTypeName("Thu bán hàng")
                .nature("inflow")
                .sort(1)
                .isBold(0)
                .build();

        CashflowTypeDTO cfOutflow = CashflowTypeDTO.builder()
                .id(201L)
                .cashflowTypeCode("CHI_HOATDONG")
                .cashflowTypeName("Chi hoạt động")
                .nature("outflow")
                .sort(2)
                .isBold(0)
                .build();

        when(erpMdModuleService.getAllCashflowTypes(eq(CID), eq(UID))).thenReturn(List.of(cfInflow, cfOutflow));

        // Setup 4 consecutive periods (M01, M02, M03, M04)
        // Initial opening balance: 10,000,000
        // Month 1: Inflow 50M, Outflow 30M -> Net +20M -> Closing = 10M + 20M = 30M
        // Month 2: Inflow 40M, Outflow 70M -> Net -30M -> Opening = 30M (cascaded!) -> Closing = 30M - 30M = 0M
        // Month 3: Inflow 80M, Outflow 20M -> Net +60M -> Opening = 0M (cascaded!) -> Closing = 0M + 60M = 60M
        // Month 4: Inflow 20M, Outflow 50M -> Net -30M -> Opening = 60M (cascaded!) -> Closing = 60M - 30M = 30M

        List<CashflowForecastHeader> headers = new ArrayList<>();
        List<CashflowForecastDetail> allDetails = new ArrayList<>();

        long[][] amounts = {
                {50000000L, 30000000L}, // M01: in 50M, out 30M
                {40000000L, 70000000L}, // M02: in 40M, out 70M
                {80000000L, 20000000L}, // M03: in 80M, out 20M
                {20000000L, 50000000L}  // M04: in 20M, out 50M
        };

        for (int m = 1; m <= 4; m++) {
            String period = String.format("%02d/%d", m, year);
            Instant start = LocalDate.of(year, m, 1).atStartOfDay(VN_ZONE).toInstant();
            Instant end = LocalDate.of(year, m, LocalDate.of(year, m, 1).lengthOfMonth()).atTime(23, 59, 59).atZone(VN_ZONE).toInstant();

            CashflowForecastHeader h = CashflowForecastHeader.builder()
                    .id(2000L + m)
                    .companyId(CID)
                    .forecastPeriod(period)
                    .startDate(start)
                    .endDate(end)
                    .openingBalance(m == 1 ? new BigDecimal("10000000.00") : null)
                    .status(1)
                    .build();
            headers.add(h);

            CashflowForecastDetail dIn = CashflowForecastDetail.builder()
                    .id(3000L + (m * 2))
                    .forecastHeaderId(h.getId())
                    .cashflowTypeId(101L)
                    .cashflowTypeCode("THU_BANHANG")
                    .nature("inflow")
                    .forecastAmount(BigDecimal.valueOf(amounts[m - 1][0]))
                    .status(1)
                    .build();

            CashflowForecastDetail dOut = CashflowForecastDetail.builder()
                    .id(3000L + (m * 2) + 1)
                    .forecastHeaderId(h.getId())
                    .cashflowTypeId(201L)
                    .cashflowTypeCode("CHI_HOATDONG")
                    .nature("outflow")
                    .forecastAmount(BigDecimal.valueOf(amounts[m - 1][1]))
                    .status(1)
                    .build();

            allDetails.add(dIn);
            allDetails.add(dOut);
        }

        when(headerRepo.findHeadersInDateRangeAsc(eq(CID), any(Instant.class), any(Instant.class), anyString()))
                .thenReturn(headers);
        when(detailRepo.findByForecastHeaderIdInAndStatusOrderBySortAsc(anyCollection(), eq(1)))
                .thenReturn(allDetails);

        CashflowReportFilterReq req = CashflowReportFilterReq.builder().year(year).build();
        CashflowReportMatrixResponse response = reportService.generateReport(CID, UID, req);

        assertNotNull(response);
        CashflowReportMatrixRow openRow = findRow(response.getRows(), "OPENING_BALANCE");
        CashflowReportMatrixRow netRow = findRow(response.getRows(), "NET_CASHFLOW");
        CashflowReportMatrixRow closeRow = findRow(response.getRows(), "CLOSING_BALANCE");

        assertNotNull(openRow);
        assertNotNull(netRow);
        assertNotNull(closeRow);

        // Period 1 (M_01_2026): Opening 10M, Net +20M, Closing 30M
        String p1Key = String.format("M_01_%d", year);
        String p2Key = String.format("M_02_%d", year);
        String p3Key = String.format("M_03_%d", year);
        String p4Key = String.format("M_04_%d", year);

        assertEquals(0, new BigDecimal("10000000.00").compareTo(openRow.getValues().get(p1Key).getForecastAmount()));
        assertEquals(0, new BigDecimal("20000000.00").compareTo(netRow.getValues().get(p1Key).getForecastAmount()));
        assertEquals(0, new BigDecimal("30000000.00").compareTo(closeRow.getValues().get(p1Key).getForecastAmount()));

        // Period 2 (M_02_2026): Cascaded Opening = P1 Closing = 30M, Net -30M, Closing = 0M
        assertEquals(0, new BigDecimal("30000000.00").compareTo(openRow.getValues().get(p2Key).getForecastAmount()));
        assertEquals(0, new BigDecimal("-30000000.00").compareTo(netRow.getValues().get(p2Key).getForecastAmount()));
        assertEquals(0, BigDecimal.ZERO.compareTo(closeRow.getValues().get(p2Key).getForecastAmount()));

        // Period 3 (M_03_2026): Cascaded Opening = P2 Closing = 0M, Net +60M, Closing = 60M
        assertEquals(0, BigDecimal.ZERO.compareTo(openRow.getValues().get(p3Key).getForecastAmount()));
        assertEquals(0, new BigDecimal("60000000.00").compareTo(netRow.getValues().get(p3Key).getForecastAmount()));
        assertEquals(0, new BigDecimal("60000000.00").compareTo(closeRow.getValues().get(p3Key).getForecastAmount()));

        // Period 4 (M_04_2026): Cascaded Opening = P3 Closing = 60M, Net -30M, Closing = 30M
        assertEquals(0, new BigDecimal("60000000.00").compareTo(openRow.getValues().get(p4Key).getForecastAmount()));
        assertEquals(0, new BigDecimal("-30000000.00").compareTo(netRow.getValues().get(p4Key).getForecastAmount()));
        assertEquals(0, new BigDecimal("30000000.00").compareTo(closeRow.getValues().get(p4Key).getForecastAmount()));

        // Invariant check across all 4 consecutive periods: Closing[i] == Opening[i+1]
        for (int i = 1; i <= 3; i++) {
            String currentKey = String.format("M_%02d_%d", i, year);
            String nextKey = String.format("M_%02d_%d", i + 1, year);
            assertEquals(closeRow.getValues().get(currentKey).getForecastAmount(),
                    openRow.getValues().get(nextKey).getForecastAmount(),
                    "Multi-period cascade invariant violated: Period " + nextKey + " Opening must equal Period " + currentKey + " Closing");
        }
    }

    @Test
    @DisplayName("Test Báo cáo Dòng tiền: Hiển thị số thực tế cho các tháng không có Header dự báo hoặc chứng từ thực tế chưa được dự báo")
    void testGenerateReport_DisplaysDirectActualAmountsWhenNoForecastHeaderOrUnforecastedPaidDocs() {
        int year = 2026;

        CashflowTypeDTO cfThu = CashflowTypeDTO.builder()
                .id(101L)
                .cashflowTypeCode("THU_01")
                .cashflowTypeName("Thu tiền bán hàng")
                .nature("inflow")
                .sort(1)
                .build();

        CashflowTypeDTO cfChiHdmh = CashflowTypeDTO.builder()
                .id(686690993303808L)
                .cashflowTypeCode("CHI_TU_HDMH")
                .cashflowTypeName("Chi tiền từ hợp đồng mua hàng")
                .nature("outflow")
                .cashflowTypeGroup("HD")
                .cashflowTypeGroupName("Chi hoạt động mua hàng")
                .sort(2)
                .build();

        when(erpMdModuleService.getAllCashflowTypes(eq(CID), eq(UID))).thenReturn(Arrays.asList(cfThu, cfChiHdmh));

        // Giả sử chỉ có header cho Tháng 07/2026, các tháng 1..6, 8, 9, 10..12 không có Header
        CashflowForecastHeader h7 = CashflowForecastHeader.builder()
                .id(1007L)
                .companyId(CID)
                .forecastPeriod("07/2026")
                .startDate(LocalDate.of(year, 7, 1).atStartOfDay(VN_ZONE).toInstant())
                .endDate(LocalDate.of(year, 7, 31).atTime(23, 59, 59).atZone(VN_ZONE).toInstant())
                .openingBalance(new BigDecimal("10000000.00"))
                .status(1)
                .build();

        CashflowForecastHeader h8 = CashflowForecastHeader.builder()
                .id(1008L)
                .companyId(CID)
                .forecastPeriod("08/2026")
                .startDate(LocalDate.of(year, 8, 1).atStartOfDay(VN_ZONE).toInstant())
                .endDate(LocalDate.of(year, 8, 31).atTime(23, 59, 59).atZone(VN_ZONE).toInstant())
                .status(1)
                .build();

        CashflowForecastHeader h9 = CashflowForecastHeader.builder()
                .id(1009L)
                .companyId(CID)
                .forecastPeriod("09/2026")
                .startDate(LocalDate.of(year, 9, 1).atStartOfDay(VN_ZONE).toInstant())
                .endDate(LocalDate.of(year, 9, 30).atTime(23, 59, 59).atZone(VN_ZONE).toInstant())
                .status(1)
                .build();

        when(headerRepo.findHeadersInDateRangeAsc(eq(CID), any(Instant.class), any(Instant.class), anyString()))
                .thenReturn(Arrays.asList(h7, h8, h9));
        when(detailRepo.findByForecastHeaderIdInAndStatusOrderBySortAsc(anyCollection(), eq(1)))
                .thenReturn(Collections.emptyList());

        // Mock chứng từ AP thanh toán thực tế trong Tháng 9 (PKT-202609-000029) với số tiền 37,800,000 cho CHI_TU_HDMH
        ApTransHeader apSep = ApTransHeader.builder()
                .id(9029L)
                .documentNumber("PKT-202609-000029")
                .companyId(CID)
                .cashflowTypeId(686690993303808L)
                .paymentAmount(new BigDecimal("37800000.00"))
                .transStage(3)
                .status(1)
                .cancelStatus(0)
                .postingDate(LocalDate.of(year, 9, 15).atStartOfDay(VN_ZONE).toInstant())
                .build();

        // Mock chứng từ AR thu tiền thực tế trong Tháng 8 (chưa có header dự báo) với số tiền 50,000,000 cho THU_01
        ArTransHeader arAug = ArTransHeader.builder()
                .id(8001L)
                .documentNumber("PT-202608-000001")
                .companyId(CID)
                .cashflowTypeId(101L)
                .paymentAmount(new BigDecimal("50000000.00"))
                .transStage(3)
                .status(1)
                .cancelStatus(0)
                .postingDate(LocalDate.of(year, 8, 10).atStartOfDay(VN_ZONE).toInstant())
                .build();

        when(apTransHeaderRepo.findApprovedInvoicesForForecast(eq(CID), any(Instant.class), any(Instant.class)))
                .thenAnswer(inv -> {
                    Instant from = inv.getArgument(1);
                    Instant to = inv.getArgument(2);
                    Instant sepStart = LocalDate.of(year, 9, 1).atStartOfDay(VN_ZONE).toInstant();
                    Instant sepEnd = LocalDate.of(year, 9, 30).atTime(23, 59, 59, 999999999).atZone(VN_ZONE).toInstant();
                    if (from != null && to != null && !from.isAfter(sepEnd) && !sepStart.isAfter(to)) {
                        return Collections.singletonList(apSep);
                    }
                    return Collections.emptyList();
                });

        when(arTransHeaderRepo.findApprovedInvoicesForForecast(eq(CID), any(Instant.class), any(Instant.class)))
                .thenAnswer(inv -> {
                    Instant from = inv.getArgument(1);
                    Instant to = inv.getArgument(2);
                    Instant augStart = LocalDate.of(year, 8, 1).atStartOfDay(VN_ZONE).toInstant();
                    Instant augEnd = LocalDate.of(year, 8, 31).atTime(23, 59, 59, 999999999).atZone(VN_ZONE).toInstant();
                    if (from != null && to != null && !from.isAfter(augEnd) && !augStart.isAfter(to)) {
                        return Collections.singletonList(arAug);
                    }
                    return Collections.emptyList();
                });

        CashflowReportFilterReq req = CashflowReportFilterReq.builder().year(year).build();
        CashflowReportMatrixResponse response = reportService.generateReport(CID, UID, req);

        assertNotNull(response);

        // Kiểm tra dòng CHI_TU_HDMH trong Tháng 9
        CashflowReportMatrixRow chiHdmhRow = findRow(response.getRows(), "CF_CHI_TU_HDMH");
        assertNotNull(chiHdmhRow);
        CashflowPeriodAmountDTO m9ChiHdmh = chiHdmhRow.getValues().get(String.format("M_09_%d", year));
        assertNotNull(m9ChiHdmh);
        assertEquals(0, new BigDecimal("37800000.00").compareTo(m9ChiHdmh.getActualAmount()),
                "Số thực tế cột Tháng 9 của CHI_TU_HDMH phải là 37,800,000");

        // Kiểm tra dòng DÒNG TIỀN CHI (OUTFLOW_TOTAL) trong Tháng 9
        CashflowReportMatrixRow outflowRow = findRow(response.getRows(), "OUTFLOW_TOTAL");
        assertNotNull(outflowRow);
        CashflowPeriodAmountDTO m9Outflow = outflowRow.getValues().get(String.format("M_09_%d", year));
        assertEquals(0, new BigDecimal("37800000.00").compareTo(m9Outflow.getActualAmount()));

        // Kiểm tra dòng THU_01 trong Tháng 8 dù tháng 8 không có Header dự báo
        CashflowReportMatrixRow thuRow = findRow(response.getRows(), "CF_THU_01");
        assertNotNull(thuRow);
        CashflowPeriodAmountDTO m8Thu = thuRow.getValues().get(String.format("M_08_%d", year));
        assertNotNull(m8Thu);
        assertEquals(0, new BigDecimal("50000000.00").compareTo(m8Thu.getActualAmount()),
                "Số thực tế cột Tháng 8 của THU_01 phải là 50,000,000 dù không có header dự báo");

        // Kiểm tra cột Tổng cộng (TOTAL)
        CashflowPeriodAmountDTO totalChiHdmh = chiHdmhRow.getValues().get("TOTAL");
        assertNotNull(totalChiHdmh);
        assertEquals(0, new BigDecimal("37800000.00").compareTo(totalChiHdmh.getActualAmount()),
                "Cột Tổng cộng Thực tế phải bao gồm số thực tế của CHI_TU_HDMH");

        CashflowPeriodAmountDTO totalThu = thuRow.getValues().get("TOTAL");
        assertNotNull(totalThu);
        assertEquals(0, new BigDecimal("50000000.00").compareTo(totalThu.getActualAmount()),
                "Cột Tổng cộng Thực tế phải bao gồm số thực tế của THU_01");
    }

    @Test
    @DisplayName("Test Báo cáo Dòng tiền gom nhóm Dòng tiền thu theo cashflowTypeGroup")
    void testGenerateReport_InflowGroupingByCashflowTypeGroup() {
        int year = 2026;
        CashflowTypeDTO cfThu1 = CashflowTypeDTO.builder()
                .id(101L).cashflowTypeCode("THU_01").cashflowTypeName("Thu KD")
                .cashflowTypeGroup("OCF").cashflowTypeGroupName("Hoạt động kinh doanh")
                .nature("inflow").sort(1).build();
        CashflowTypeDTO cfThu2 = CashflowTypeDTO.builder()
                .id(102L).cashflowTypeCode("THU_02").cashflowTypeName("Thu tài chính")
                .cashflowTypeGroup("CFF").cashflowTypeGroupName("Hoạt động tài chính")
                .nature("inflow").sort(2).build();

        CashflowTypeDTO cfChi1 = CashflowTypeDTO.builder()
                .id(201L).cashflowTypeCode("CHI_01").cashflowTypeName("Chi KD")
                .cashflowTypeGroup("OCF").cashflowTypeGroupName("Hoạt động kinh doanh")
                .nature("outflow").sort(3).build();

        when(erpMdModuleService.getAllCashflowTypes(eq(CID), eq(UID))).thenReturn(Arrays.asList(cfThu1, cfThu2, cfChi1));

        CashflowForecastHeader h1 = CashflowForecastHeader.builder()
                .id(1001L).companyId(CID).forecastPeriod("01/2026")
                .startDate(LocalDate.of(year, 1, 1).atStartOfDay(VN_ZONE).toInstant())
                .openingBalance(new BigDecimal("100000000.00"))
                .status(1).build();

        when(headerRepo.findHeadersInDateRangeAsc(eq(CID), any(Instant.class), any(Instant.class), anyString()))
                .thenReturn(Collections.singletonList(h1));

        CashflowForecastDetail dThu1 = CashflowForecastDetail.builder()
                .id(2001L).forecastHeaderId(1001L).cashflowTypeId(101L).cashflowTypeCode("THU_01")
                .cashflowTypeGroup("OCF").cashflowTypeGroupName("Hoạt động kinh doanh")
                .nature("inflow").forecastAmount(new BigDecimal("40000000.00")).actualAmount(new BigDecimal("35000000.00")).status(1).build();

        CashflowForecastDetail dThu2 = CashflowForecastDetail.builder()
                .id(2002L).forecastHeaderId(1001L).cashflowTypeId(102L).cashflowTypeCode("THU_02")
                .cashflowTypeGroup("CFF").cashflowTypeGroupName("Hoạt động tài chính")
                .nature("inflow").forecastAmount(new BigDecimal("20000000.00")).actualAmount(new BigDecimal("15000000.00")).status(1).build();

        CashflowForecastDetail dChi1 = CashflowForecastDetail.builder()
                .id(2003L).forecastHeaderId(1001L).cashflowTypeId(201L).cashflowTypeCode("CHI_01")
                .cashflowTypeGroup("OCF").cashflowTypeGroupName("Hoạt động kinh doanh")
                .nature("outflow").forecastAmount(new BigDecimal("10000000.00")).actualAmount(new BigDecimal("10000000.00")).status(1).build();

        when(detailRepo.findByForecastHeaderIdInAndStatusOrderBySortAsc(anyCollection(), eq(1)))
                .thenReturn(Arrays.asList(dThu1, dThu2, dChi1));

        CashflowReportFilterReq req = CashflowReportFilterReq.builder().year(year).build();
        CashflowReportMatrixResponse response = reportService.generateReport(CID, UID, req);

        assertNotNull(response);

        // Kiểm tra DÒNG TIỀN THU (Parent level 1)
        CashflowReportMatrixRow inflowTotalRow = findRow(response.getRows(), "INFLOW_TOTAL");
        assertNotNull(inflowTotalRow);
        assertEquals(1, inflowTotalRow.getLevel());
        assertTrue(inflowTotalRow.getIsGroup());

        // Kiểm tra nhóm con của Thu: Hoạt động kinh doanh (level 2, isGroup = true)
        CashflowReportMatrixRow grpThuKd = findRow(response.getRows(), "GRP_INFLOW_HO_T___NG_KINH_DOANH");
        assertNotNull(grpThuKd, "Nhóm Thu 'Hoạt động kinh doanh' phải được tạo");
        assertEquals(2, grpThuKd.getLevel());
        assertTrue(grpThuKd.getIsGroup());
        String m1Key = String.format("M_01_%d", year);
        assertEquals("inflow", grpThuKd.getNature());
        assertEquals(0, new BigDecimal("40000000.00").compareTo(grpThuKd.getValues().get(m1Key).getForecastAmount()));
        assertEquals(0, new BigDecimal("35000000.00").compareTo(grpThuKd.getValues().get(m1Key).getActualAmount()));

        // Kiểm tra nhóm con của Thu: Hoạt động tài chính (level 2, isGroup = true)
        CashflowReportMatrixRow grpThuTc = findRow(response.getRows(), "GRP_INFLOW_HO_T___NG_T_I_CH_NH");
        assertNotNull(grpThuTc, "Nhóm Thu 'Hoạt động tài chính' phải được tạo");
        assertEquals(2, grpThuTc.getLevel());
        assertTrue(grpThuTc.getIsGroup());
        assertEquals("inflow", grpThuTc.getNature());
        assertEquals(0, new BigDecimal("20000000.00").compareTo(grpThuTc.getValues().get(m1Key).getForecastAmount()));
        assertEquals(0, new BigDecimal("15000000.00").compareTo(grpThuTc.getValues().get(m1Key).getActualAmount()));

        // Kiểm tra dòng chi tiết THU_01 và THU_02 (level 3, isGroup = false)
        CashflowReportMatrixRow leafThu1 = findRow(response.getRows(), "CF_THU_01");
        assertNotNull(leafThu1);
        assertEquals(3, leafThu1.getLevel());
        assertFalse(leafThu1.getIsGroup());

        CashflowReportMatrixRow leafThu2 = findRow(response.getRows(), "CF_THU_02");
        assertNotNull(leafThu2);
        assertEquals(3, leafThu2.getLevel());
        assertFalse(leafThu2.getIsGroup());

        // Tổng DÒNG TIỀN THU tháng 1 = 40tr + 20tr = 60tr
        assertEquals(0, new BigDecimal("60000000.00").compareTo(inflowTotalRow.getValues().get(m1Key).getForecastAmount()));
        assertEquals(0, new BigDecimal("50000000.00").compareTo(inflowTotalRow.getValues().get(m1Key).getActualAmount()));

        // Kiểm tra nhóm Chi: Hoạt động kinh doanh (GRP_HO_T___NG_KINH_DOANH)
        CashflowReportMatrixRow grpChiKd = findRow(response.getRows(), "GRP_HO_T___NG_KINH_DOANH");
        assertNotNull(grpChiKd, "Nhóm Chi 'Hoạt động kinh doanh' phải tồn tại");
        assertEquals("outflow", grpChiKd.getNature());
    }

    @Test
    @DisplayName("Test Báo cáo Dòng tiền: Không đồng bộ ép Dự báo bằng Thực tế khi Thực tế vượt Dự báo, tính đúng cột Chênh lệch")
    void testGenerateReport_DoesNotCapForecastAtActual_ComputesVarianceCorrectly() {
        int year = 2026;
        CashflowTypeDTO cfThu = CashflowTypeDTO.builder()
                .id(101L).cashflowTypeCode("THU_01").cashflowTypeName("Thu bán hàng")
                .nature("inflow").sort(1).build();
        CashflowTypeDTO cfChi = CashflowTypeDTO.builder()
                .id(201L).cashflowTypeCode("CHI_01").cashflowTypeName("Chi mua hàng")
                .nature("outflow").sort(2).build();

        when(erpMdModuleService.getAllCashflowTypes(eq(CID), eq(UID))).thenReturn(Arrays.asList(cfThu, cfChi));

        CashflowForecastHeader h1 = CashflowForecastHeader.builder()
                .id(1001L).companyId(CID).forecastPeriod("01/2026")
                .startDate(LocalDate.of(year, 1, 1).atStartOfDay(VN_ZONE).toInstant())
                .endDate(LocalDate.of(year, 1, 31).atTime(23, 59, 59).atZone(VN_ZONE).toInstant())
                .openingBalance(new BigDecimal("100000000.00"))
                .status(1).build();

        when(headerRepo.findHeadersInDateRangeAsc(eq(CID), any(Instant.class), any(Instant.class), anyString()))
                .thenReturn(Collections.singletonList(h1));

        // THU_01: Dự báo 40M, Thực tế 60M (Thực tế vượt Dự báo 20M)
        CashflowForecastDetail dThu = CashflowForecastDetail.builder()
                .id(3001L).forecastHeaderId(1001L).cashflowTypeId(101L).cashflowTypeCode("THU_01")
                .nature("inflow").forecastAmount(new BigDecimal("40000000.00"))
                .actualAmount(new BigDecimal("60000000.00")).status(1).build();

        // CHI_01: Dự báo 50M, Thực tế 30M (Thực tế thấp hơn Dự báo 20M)
        CashflowForecastDetail dChi = CashflowForecastDetail.builder()
                .id(3002L).forecastHeaderId(1001L).cashflowTypeId(201L).cashflowTypeCode("CHI_01")
                .nature("outflow").forecastAmount(new BigDecimal("50000000.00"))
                .actualAmount(new BigDecimal("30000000.00")).status(1).build();

        when(detailRepo.findByForecastHeaderIdInAndStatusOrderBySortAsc(eq(Collections.singletonList(1001L)), eq(1)))
                .thenReturn(Arrays.asList(dThu, dChi));

        CashflowReportFilterReq req = CashflowReportFilterReq.builder().year(year).displayType("ALL").build();
        CashflowReportMatrixResponse response = reportService.generateReport(CID, UID, req);

        assertNotNull(response);

        // 1. Kiểm tra dòng THU_01: Dự báo giữ nguyên 40M (không bị ép thành 60M), Thực tế 60M, Chênh lệch = +20M
        String m1Key = String.format("M_01_%d", year);
        CashflowReportMatrixRow rowThu = findRow(response.getRows(), "CF_THU_01");
        assertNotNull(rowThu);
        CashflowPeriodAmountDTO valThu = rowThu.getValues().get(m1Key);
        assertNotNull(valThu);
        assertEquals(0, new BigDecimal("40000000.00").compareTo(valThu.getForecastAmount()),
                "Dự báo của THU_01 phải giữ nguyên 40M, không bị ép lên bằng 60M thực tế");
        assertEquals(0, new BigDecimal("60000000.00").compareTo(valThu.getActualAmount()));
        assertEquals(0, new BigDecimal("20000000.00").compareTo(valThu.getVariance()),
                "Chênh lệch của THU_01 phải là +20M (60M - 40M)");

        // 2. Kiểm tra dòng CHI_01: Dự báo 50M, Thực tế 30M, Chênh lệch = -20M
        CashflowReportMatrixRow rowChi = findRow(response.getRows(), "CF_CHI_01");
        assertNotNull(rowChi);
        CashflowPeriodAmountDTO valChi = rowChi.getValues().get(m1Key);
        assertNotNull(valChi);
        assertEquals(0, new BigDecimal("50000000.00").compareTo(valChi.getForecastAmount()));
        assertEquals(0, new BigDecimal("30000000.00").compareTo(valChi.getActualAmount()));
        assertEquals(0, new BigDecimal("-20000000.00").compareTo(valChi.getVariance()),
                "Chênh lệch của CHI_01 phải là -20M (30M - 50M)");

        // 3. Kiểm tra DÒNG TIỀN THU (INFLOW_TOTAL)
        CashflowReportMatrixRow inflowRow = findRow(response.getRows(), "INFLOW_TOTAL");
        assertNotNull(inflowRow);
        CashflowPeriodAmountDTO valInflow = inflowRow.getValues().get(m1Key);
        assertEquals(0, new BigDecimal("40000000.00").compareTo(valInflow.getForecastAmount()));
        assertEquals(0, new BigDecimal("60000000.00").compareTo(valInflow.getActualAmount()));
        assertEquals(0, new BigDecimal("20000000.00").compareTo(valInflow.getVariance()));

        // 4. Kiểm tra DÒNG TIỀN CHI (OUTFLOW_TOTAL)
        CashflowReportMatrixRow outflowRow = findRow(response.getRows(), "OUTFLOW_TOTAL");
        assertNotNull(outflowRow);
        CashflowPeriodAmountDTO valOutflow = outflowRow.getValues().get(m1Key);
        assertEquals(0, new BigDecimal("50000000.00").compareTo(valOutflow.getForecastAmount()));
        assertEquals(0, new BigDecimal("30000000.00").compareTo(valOutflow.getActualAmount()));
        assertEquals(0, new BigDecimal("-20000000.00").compareTo(valOutflow.getVariance()));

        // 5. Kiểm tra DÒNG TIỀN TRONG KỲ (NET_CASHFLOW)
        CashflowReportMatrixRow netRow = findRow(response.getRows(), "NET_CASHFLOW");
        assertNotNull(netRow);
        CashflowPeriodAmountDTO valNet = netRow.getValues().get(m1Key);
        // Net F = 40M - 50M = -10M
        assertEquals(0, new BigDecimal("-10000000.00").compareTo(valNet.getForecastAmount()));
        // Net A = 60M - 30M = +30M
        assertEquals(0, new BigDecimal("30000000.00").compareTo(valNet.getActualAmount()));
        // Net Variance = 30M - (-10M) = 40M
        assertEquals(0, new BigDecimal("40000000.00").compareTo(valNet.getVariance()));
    }

    @Test
    @DisplayName("Test Báo cáo Dòng tiền từ Snapshot: Đọc đầy đủ các dòng phân rã Tiền mặt, Tiền gửi NH, Kỳ phiếu / TGTK")
    void testGenerateReportFromSnapshot_Success() {
        int year = 2026;
        CashflowReportFilterReq req = CashflowReportFilterReq.builder()
                .year(year)
                .displayType("ALL")
                .build();

        when(erpMdModuleService.getAllCashflowTypes(CID, UID)).thenReturn(Collections.emptyList());

        List<CashflowForecastHistory> mockHistories = new ArrayList<>();
        // M01 Snapshots
        mockHistories.add(CashflowForecastHistory.builder()
                .month(1).year(year).rowKey("OPENING_BALANCE").forecastAmount(new BigDecimal("100000000.00")).actualAmount(new BigDecimal("100000000.00")).build());
        mockHistories.add(CashflowForecastHistory.builder()
                .month(1).year(year).rowKey("OPENING_CASH").forecastAmount(new BigDecimal("20000000.00")).actualAmount(new BigDecimal("20000000.00")).build());
        mockHistories.add(CashflowForecastHistory.builder()
                .month(1).year(year).rowKey("OPENING_BANK").forecastAmount(new BigDecimal("70000000.00")).actualAmount(new BigDecimal("70000000.00")).build());
        mockHistories.add(CashflowForecastHistory.builder()
                .month(1).year(year).rowKey("OPENING_DEPOSIT").forecastAmount(new BigDecimal("10000000.00")).actualAmount(new BigDecimal("10000000.00")).build());

        mockHistories.add(CashflowForecastHistory.builder()
                .month(1).year(year).rowKey("INFLOW_TOTAL").forecastAmount(new BigDecimal("50000000.00")).actualAmount(new BigDecimal("60000000.00")).build());
        mockHistories.add(CashflowForecastHistory.builder()
                .month(1).year(year).rowKey("OUTFLOW_TOTAL").forecastAmount(new BigDecimal("30000000.00")).actualAmount(new BigDecimal("40000000.00")).build());
        mockHistories.add(CashflowForecastHistory.builder()
                .month(1).year(year).rowKey("NET_CASHFLOW").forecastAmount(new BigDecimal("20000000.00")).actualAmount(new BigDecimal("20000000.00")).build());

        mockHistories.add(CashflowForecastHistory.builder()
                .month(1).year(year).rowKey("CLOSING_BALANCE").forecastAmount(new BigDecimal("120000000.00")).actualAmount(new BigDecimal("120000000.00")).build());
        mockHistories.add(CashflowForecastHistory.builder()
                .month(1).year(year).rowKey("CLOSING_CASH").forecastAmount(new BigDecimal("20000000.00")).actualAmount(new BigDecimal("20000000.00")).build());
        mockHistories.add(CashflowForecastHistory.builder()
                .month(1).year(year).rowKey("CLOSING_BANK").forecastAmount(new BigDecimal("90000000.00")).actualAmount(new BigDecimal("90000000.00")).build());
        mockHistories.add(CashflowForecastHistory.builder()
                .month(1).year(year).rowKey("CLOSING_DEPOSIT").forecastAmount(new BigDecimal("10000000.00")).actualAmount(new BigDecimal("10000000.00")).build());

        lenient().when(historyRepo.findAllActiveUpToPeriod(any(), any(), any(), any())).thenReturn(mockHistories);
        lenient().when(historyRepo.findByCompanyIdAndYearAndStatus(any(), any(), any())).thenReturn(mockHistories);

        CashflowReportMatrixResponse response = reportService.generateReportFromSnapshot(CID, UID, req);
        assertNotNull(response);
        assertEquals(year, response.getYear());

        // Kiểm tra tồn tại các dòng phân rã đầu kỳ và cuối kỳ
        assertNotNull(findRow(response.getRows(), "OPENING_BALANCE"));
        assertNotNull(findRow(response.getRows(), "OPENING_CASH"));
        assertNotNull(findRow(response.getRows(), "OPENING_BANK"));
        assertNotNull(findRow(response.getRows(), "OPENING_DEPOSIT"));

        assertNotNull(findRow(response.getRows(), "CLOSING_BALANCE"));
        assertNotNull(findRow(response.getRows(), "CLOSING_CASH"));
        assertNotNull(findRow(response.getRows(), "CLOSING_BANK"));
        assertNotNull(findRow(response.getRows(), "CLOSING_DEPOSIT"));

        // Kiểm tra giá trị Tháng 1
        CashflowReportMatrixRow openBankRow = findRow(response.getRows(), "OPENING_BANK");
        CashflowPeriodAmountDTO valOpenBank = openBankRow.getValues().get(String.format("M_01_%d", year));
        assertNotNull(valOpenBank);
        assertEquals(0, new BigDecimal("70000000.00").compareTo(valOpenBank.getForecastAmount()));

        CashflowReportMatrixRow closeBankRow = findRow(response.getRows(), "CLOSING_BANK");
        CashflowPeriodAmountDTO valCloseBank = closeBankRow.getValues().get(String.format("M_01_%d", year));
        assertNotNull(valCloseBank);
        assertEquals(0, new BigDecimal("90000000.00").compareTo(valCloseBank.getForecastAmount()));
    }

    @Test
    @DisplayName("Test Xuất Excel Báo cáo Dòng tiền từ Snapshot: Trả về file Excel hợp lệ")
    void testExportReportSnapshotExcel_Success() throws Exception {
        int year = 2026;
        CashflowReportFilterReq req = CashflowReportFilterReq.builder()
                .year(year)
                .displayType("ALL")
                .build();

        lenient().when(erpMdModuleService.getAllCashflowTypes(eq(CID), eq(UID))).thenReturn(Collections.emptyList());
        lenient().when(historyRepo.findAllActiveUpToPeriod(any(), any(), any(), any())).thenReturn(Collections.emptyList());
        lenient().when(historyRepo.findByCompanyIdAndYearAndStatus(eq(CID), eq(year), eq(1))).thenReturn(Collections.emptyList());

        ResponseEntity<?> response = exportService.exportReportSnapshotExcel(CID, UID, null, null, req);

        assertNotNull(response);
        assertEquals(200, response.getStatusCode().value());
        assertTrue(response.getBody() instanceof ByteArrayResource);

        ByteArrayResource resource = (ByteArrayResource) response.getBody();
        byte[] bytes = resource.getByteArray();
        assertTrue(bytes.length > 0, "File Excel phải có dữ liệu");

        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
            assertEquals(1, wb.getNumberOfSheets());
            assertEquals("Báo cáo dòng tiền", wb.getSheetName(0));
            assertTrue(wb.getSheetAt(0).getPhysicalNumberOfRows() > 5);
        }
    }

    @Test
    @DisplayName("Test Tách biệt Logic Snapshot: fetchSnapshotReportData và fillCumulativeSnapshotData")
    void testSnapshotSeparatedFunctions_DataFetchingAndPutting_Success() {
        int year = 2026;
        List<CashflowForecastHistory> mockHistories = new ArrayList<>();

        // Tháng 4/2026: Tháng đầu tiên trong quá khứ (earliest month)
        mockHistories.add(CashflowForecastHistory.builder().month(4).year(year).rowKey("OPENING_BALANCE").forecastAmount(new BigDecimal("100000000")).actualAmount(new BigDecimal("100000000")).build());
        mockHistories.add(CashflowForecastHistory.builder().month(4).year(year).rowKey("OPENING_CASH").forecastAmount(new BigDecimal("20000000")).actualAmount(new BigDecimal("20000000")).build());
        mockHistories.add(CashflowForecastHistory.builder().month(4).year(year).rowKey("OPENING_BANK").forecastAmount(new BigDecimal("70000000")).actualAmount(new BigDecimal("70000000")).build());
        mockHistories.add(CashflowForecastHistory.builder().month(4).year(year).rowKey("OPENING_DEPOSIT").forecastAmount(new BigDecimal("10000000")).actualAmount(new BigDecimal("10000000")).build());
        mockHistories.add(CashflowForecastHistory.builder().month(4).year(year).rowKey("INFLOW_TOTAL").forecastAmount(new BigDecimal("30000000")).actualAmount(new BigDecimal("30000000")).build());
        mockHistories.add(CashflowForecastHistory.builder().month(4).year(year).rowKey("OUTFLOW_TOTAL").forecastAmount(new BigDecimal("10000000")).actualAmount(new BigDecimal("10000000")).build());
        mockHistories.add(CashflowForecastHistory.builder().month(4).year(year).rowKey("NET_CASHFLOW").forecastAmount(new BigDecimal("20000000")).actualAmount(new BigDecimal("20000000")).build());
        mockHistories.add(CashflowForecastHistory.builder().month(4).year(year).rowKey("CLOSING_BALANCE").forecastAmount(new BigDecimal("120000000")).actualAmount(new BigDecimal("120000000")).build());
        mockHistories.add(CashflowForecastHistory.builder().month(4).year(year).rowKey("CLOSING_CASH").forecastAmount(new BigDecimal("20000000")).actualAmount(new BigDecimal("20000000")).build());
        mockHistories.add(CashflowForecastHistory.builder().month(4).year(year).rowKey("CLOSING_BANK").forecastAmount(new BigDecimal("90000000")).actualAmount(new BigDecimal("90000000")).build());
        mockHistories.add(CashflowForecastHistory.builder().month(4).year(year).rowKey("CLOSING_DEPOSIT").forecastAmount(new BigDecimal("10000000")).actualAmount(new BigDecimal("10000000")).build());

        // Tháng 5/2026: Tháng liền trước kỳ báo cáo (prevMonthSnapshot - ngày cuối cùng tháng trước fromDate)
        mockHistories.add(CashflowForecastHistory.builder().month(5).year(year).rowKey("OPENING_BALANCE").forecastAmount(new BigDecimal("120000000")).actualAmount(new BigDecimal("120000000")).build());
        mockHistories.add(CashflowForecastHistory.builder().month(5).year(year).rowKey("OPENING_CASH").forecastAmount(new BigDecimal("20000000")).actualAmount(new BigDecimal("20000000")).build());
        mockHistories.add(CashflowForecastHistory.builder().month(5).year(year).rowKey("OPENING_BANK").forecastAmount(new BigDecimal("90000000")).actualAmount(new BigDecimal("90000000")).build());
        mockHistories.add(CashflowForecastHistory.builder().month(5).year(year).rowKey("OPENING_DEPOSIT").forecastAmount(new BigDecimal("10000000")).actualAmount(new BigDecimal("10000000")).build());
        mockHistories.add(CashflowForecastHistory.builder().month(5).year(year).rowKey("INFLOW_TOTAL").forecastAmount(new BigDecimal("50000000")).actualAmount(new BigDecimal("50000000")).build());
        mockHistories.add(CashflowForecastHistory.builder().month(5).year(year).rowKey("OUTFLOW_TOTAL").forecastAmount(new BigDecimal("20000000")).actualAmount(new BigDecimal("20000000")).build());
        mockHistories.add(CashflowForecastHistory.builder().month(5).year(year).rowKey("NET_CASHFLOW").forecastAmount(new BigDecimal("30000000")).actualAmount(new BigDecimal("30000000")).build());
        mockHistories.add(CashflowForecastHistory.builder().month(5).year(year).rowKey("CLOSING_BALANCE").forecastAmount(new BigDecimal("150000000")).actualAmount(new BigDecimal("150000000")).build());
        mockHistories.add(CashflowForecastHistory.builder().month(5).year(year).rowKey("CLOSING_CASH").forecastAmount(new BigDecimal("30000000")).actualAmount(new BigDecimal("30000000")).build());
        mockHistories.add(CashflowForecastHistory.builder().month(5).year(year).rowKey("CLOSING_BANK").forecastAmount(new BigDecimal("110000000")).actualAmount(new BigDecimal("110000000")).build());
        mockHistories.add(CashflowForecastHistory.builder().month(5).year(year).rowKey("CLOSING_DEPOSIT").forecastAmount(new BigDecimal("10000000")).actualAmount(new BigDecimal("10000000")).build());

        // Tháng 6/2026: Kỳ báo cáo bắt đầu (fromDate = 06/2026)
        mockHistories.add(CashflowForecastHistory.builder().month(6).year(year).rowKey("OPENING_BALANCE").forecastAmount(new BigDecimal("150000000")).actualAmount(new BigDecimal("150000000")).build());
        mockHistories.add(CashflowForecastHistory.builder().month(6).year(year).rowKey("OPENING_CASH").forecastAmount(new BigDecimal("30000000")).actualAmount(new BigDecimal("30000000")).build());
        mockHistories.add(CashflowForecastHistory.builder().month(6).year(year).rowKey("OPENING_BANK").forecastAmount(new BigDecimal("110000000")).actualAmount(new BigDecimal("110000000")).build());
        mockHistories.add(CashflowForecastHistory.builder().month(6).year(year).rowKey("OPENING_DEPOSIT").forecastAmount(new BigDecimal("10000000")).actualAmount(new BigDecimal("10000000")).build());
        mockHistories.add(CashflowForecastHistory.builder().month(6).year(year).rowKey("INFLOW_TOTAL").forecastAmount(new BigDecimal("40000000")).actualAmount(new BigDecimal("40000000")).build());
        mockHistories.add(CashflowForecastHistory.builder().month(6).year(year).rowKey("OUTFLOW_TOTAL").forecastAmount(new BigDecimal("15000000")).actualAmount(new BigDecimal("15000000")).build());
        mockHistories.add(CashflowForecastHistory.builder().month(6).year(year).rowKey("NET_CASHFLOW").forecastAmount(new BigDecimal("25000000")).actualAmount(new BigDecimal("25000000")).build());
        mockHistories.add(CashflowForecastHistory.builder().month(6).year(year).rowKey("CLOSING_BALANCE").forecastAmount(new BigDecimal("175000000")).actualAmount(new BigDecimal("175000000")).build());
        mockHistories.add(CashflowForecastHistory.builder().month(6).year(year).rowKey("CLOSING_CASH").forecastAmount(new BigDecimal("30000000")).actualAmount(new BigDecimal("30000000")).build());
        mockHistories.add(CashflowForecastHistory.builder().month(6).year(year).rowKey("CLOSING_BANK").forecastAmount(new BigDecimal("135000000")).actualAmount(new BigDecimal("135000000")).build());
        mockHistories.add(CashflowForecastHistory.builder().month(6).year(year).rowKey("CLOSING_DEPOSIT").forecastAmount(new BigDecimal("10000000")).actualAmount(new BigDecimal("10000000")).build());

        lenient().when(historyRepo.findAllActiveUpToPeriod(any(), any(), any(), any())).thenReturn(mockHistories);
        lenient().when(historyRepo.findByCompanyIdAndYearAndStatus(any(), any(), any())).thenReturn(mockHistories);

        YearMonth startYm = YearMonth.of(year, 6);
        YearMonth endYm = YearMonth.of(year, 6);

        // 1. Kiểm tra fetchSnapshotReportData tách biệt
        SnapshotReportDataContainer container = reportService.fetchSnapshotReportData(CID, startYm, endYm);
        assertNotNull(container);
        assertNotNull(container.getMonthlyDataMap());
        assertEquals(1, container.getMonthlyDataMap().size());
        assertTrue(container.getMonthlyDataMap().containsKey(startYm));
        assertNotNull(container.getPrevMonthSnapshot());
        assertEquals("150000000", container.getPrevMonthSnapshot().get("CLOSING_BALANCE").getActualAmount().toPlainString());
        assertEquals("110000000", container.getPrevMonthSnapshot().get("CLOSING_BANK").getActualAmount().toPlainString());
        assertNotNull(container.getEarliestMonthSnapshot());
        assertEquals("100000000", container.getEarliestMonthSnapshot().get("OPENING_BALANCE").getActualAmount().toPlainString());

        // 2. Kiểm tra generateReportFromSnapshot tổng thể
        CashflowReportFilterReq req = CashflowReportFilterReq.builder()
                .year(year)
                .fromDate("06/2026")
                .toDate("06/2026")
                .displayType("ALL")
                .build();
        CashflowReportMatrixResponse response = reportService.generateReportFromSnapshot(CID, UID, req);
        assertNotNull(response);

        // Cột Lũy kế trước (PREV_PERIOD)
        // - Tồn đầu: lấy từ tháng đầu tiên (Tháng 4) = 100M
        CashflowReportMatrixRow openTotalRow = findRow(response.getRows(), "OPENING_BALANCE");
        assertEquals(0, new BigDecimal("100000000").compareTo(openTotalRow.getValues().get("PREV_PERIOD").getActualAmount()));

        // - Tồn cuối: lấy từ tháng trước đó (Tháng 5) = 150M (và chi tiết 3 loại tiền: 30M, 110M, 10M)
        CashflowReportMatrixRow closeTotalRow = findRow(response.getRows(), "CLOSING_BALANCE");
        assertEquals(0, new BigDecimal("150000000").compareTo(closeTotalRow.getValues().get("PREV_PERIOD").getActualAmount()));

        CashflowReportMatrixRow closeCashRow = findRow(response.getRows(), "CLOSING_CASH");
        assertEquals(0, new BigDecimal("30000000").compareTo(closeCashRow.getValues().get("PREV_PERIOD").getActualAmount()));

        CashflowReportMatrixRow closeBankRow = findRow(response.getRows(), "CLOSING_BANK");
        assertEquals(0, new BigDecimal("110000000").compareTo(closeBankRow.getValues().get("PREV_PERIOD").getActualAmount()));

        CashflowReportMatrixRow closeDepositRow = findRow(response.getRows(), "CLOSING_DEPOSIT");
        assertEquals(0, new BigDecimal("10000000").compareTo(closeDepositRow.getValues().get("PREV_PERIOD").getActualAmount()));

        // - Thu / Chi / Dòng tiền lũy kế = (30M + 50M) - (10M + 20M) = 80M - 30M = 50M
        CashflowReportMatrixRow inflowRow = findRow(response.getRows(), "INFLOW_TOTAL");
        assertEquals(0, new BigDecimal("80000000").compareTo(inflowRow.getValues().get("PREV_PERIOD").getActualAmount()));

        CashflowReportMatrixRow outflowRow = findRow(response.getRows(), "OUTFLOW_TOTAL");
        assertEquals(0, new BigDecimal("30000000").compareTo(outflowRow.getValues().get("PREV_PERIOD").getActualAmount()));

        CashflowReportMatrixRow netRow = findRow(response.getRows(), "NET_CASHFLOW");
        assertEquals(0, new BigDecimal("50000000").compareTo(netRow.getValues().get("PREV_PERIOD").getActualAmount()));
    }

    @Test
    @DisplayName("Test displayType = VARIANCE trong Báo cáo Dòng tiền & Xuất Excel")
    void testGenerateReport_DisplayTypeVariance() throws Exception {
        int year = 2026;
        CashflowTypeDTO cfThu = CashflowTypeDTO.builder().id(101L).cashflowTypeCode("THU_01").cashflowTypeName("Thu KD").nature("inflow").sort(1).build();
        when(erpMdModuleService.getAllCashflowTypes(eq(CID), eq(UID))).thenReturn(Collections.singletonList(cfThu));

        CashflowForecastHeader h1 = CashflowForecastHeader.builder()
                .id(1001L).companyId(CID).forecastPeriod("01/2026")
                .startDate(LocalDate.of(year, 1, 1).atStartOfDay(VN_ZONE).toInstant())
                .endDate(LocalDate.of(year, 1, 31).atTime(23, 59, 59).atZone(VN_ZONE).toInstant())
                .openingBalance(new BigDecimal("100000000.00")).status(1).build();

        when(headerRepo.findHeadersInDateRangeAsc(eq(CID), any(Instant.class), any(Instant.class), anyString()))
                .thenReturn(Collections.singletonList(h1));

        CashflowForecastDetail d1 = CashflowForecastDetail.builder()
                .id(2001L).forecastHeaderId(1001L).cashflowTypeId(101L).cashflowTypeCode("THU_01")
                .forecastAmount(new BigDecimal("50000000.00")).actualAmount(new BigDecimal("70000000.00")).status(1).build();
        when(detailRepo.findByForecastHeaderIdInAndStatusOrderBySortAsc(anyCollection(), eq(1)))
                .thenReturn(Collections.singletonList(d1));

        CashflowReportFilterReq req = CashflowReportFilterReq.builder()
                .year(year)
                .displayType("VARIANCE")
                .build();

        CashflowReportMatrixResponse response = reportService.generateReport(CID, UID, req);
        assertNotNull(response);
        assertEquals("VARIANCE", response.getDisplayType());

        // Kiểm tra xuất Excel với displayType VARIANCE
        ResponseEntity<?> excelRes = exportService.exportReportExcel(CID, UID, null, null, req);
        assertNotNull(excelRes);
        assertEquals(200, excelRes.getStatusCode().value());
        ByteArrayResource resBody = (ByteArrayResource) excelRes.getBody();
        assertNotNull(resBody);

        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(resBody.getByteArray()))) {
            org.apache.poi.ss.usermodel.Sheet sheet = wb.getSheetAt(0);
            assertNotNull(sheet);
            // Header phụ đề có "Chỉ Chênh lệch"
            boolean hasSubTitle = false;
            for (int r = 0; r < 5; r++) {
                org.apache.poi.ss.usermodel.Row row = sheet.getRow(r);
                if (row != null && row.getCell(0) != null && row.getCell(0).getStringCellValue().contains("Chỉ Chênh lệch")) {
                    hasSubTitle = true;
                    break;
                }
            }
            assertTrue(hasSubTitle, "Excel phải có phụ đề 'Chỉ Chênh lệch'");
        }
    }

    @Test
    @DisplayName("Test Báo cáo Dòng tiền: Có bao nhiêu dự báo thì mới lên bấy nhiêu tháng trong báo cáo, không có thì để trống")
    void testGenerateReport_PeriodsFollowForecastHeadersStrictly() {
        int year = 2026;
        CashflowTypeDTO cfThu = CashflowTypeDTO.builder().id(101L).cashflowTypeCode("THU_01").cashflowTypeName("Thu KD").nature("inflow").sort(1).build();
        when(erpMdModuleService.getAllCashflowTypes(eq(CID), eq(UID))).thenReturn(Collections.singletonList(cfThu));

        // Trường hợp 1: Quét không có dự báo nào -> để trống báo cáo
        when(headerRepo.findHeadersInDateRangeAsc(eq(CID), any(Instant.class), any(Instant.class), anyString()))
                .thenReturn(Collections.emptyList());

        CashflowReportFilterReq emptyReq = CashflowReportFilterReq.builder().year(year).build();
        CashflowReportMatrixResponse emptyResponse = reportService.generateReport(CID, UID, emptyReq);
        assertNotNull(emptyResponse);
        assertTrue(emptyResponse.getPeriods().isEmpty(), "Khi không có dự báo nào, periods phải rỗng (để trống)");

        // Trường hợp 2: Quét được đúng 2 dự báo (Tháng 01 và Tháng 02) -> báo cáo chỉ có đúng 2 tháng đó
        CashflowForecastHeader h1 = CashflowForecastHeader.builder()
                .id(1001L).companyId(CID).forecastPeriod("01/2026")
                .startDate(LocalDate.of(year, 1, 1).atStartOfDay(VN_ZONE).toInstant())
                .endDate(LocalDate.of(year, 1, 31).atTime(23, 59, 59).atZone(VN_ZONE).toInstant())
                .openingBalance(new BigDecimal("100000000.00")).status(1).build();

        CashflowForecastHeader h2 = CashflowForecastHeader.builder()
                .id(1002L).companyId(CID).forecastPeriod("02/2026")
                .startDate(LocalDate.of(year, 2, 1).atStartOfDay(VN_ZONE).toInstant())
                .endDate(LocalDate.of(year, 2, 28).atTime(23, 59, 59).atZone(VN_ZONE).toInstant())
                .status(1).build();

        when(headerRepo.findHeadersInDateRangeAsc(eq(CID), any(Instant.class), any(Instant.class), anyString()))
                .thenReturn(Arrays.asList(h1, h2));
        when(detailRepo.findByForecastHeaderIdInAndStatusOrderBySortAsc(anyCollection(), eq(1)))
                .thenReturn(Collections.emptyList());

        CashflowReportMatrixResponse response2 = reportService.generateReport(CID, UID, emptyReq);
        assertNotNull(response2);
        // Có 1 cột Lũy kế trước + 2 cột tháng (M01, M02) + 1 cột Tổng cộng = 4 cột
        assertEquals(4, response2.getPeriods().size());
        List<CashflowReportPeriodDTO> monthCols = response2.getPeriods().stream()
                .filter(p -> !Boolean.TRUE.equals(p.getIsCumulative()))
                .toList();
        assertEquals(2, monthCols.size(), "Có 2 dự báo dòng tiền thì chỉ có đúng 2 tháng trong báo cáo");
        assertEquals(String.format("M_01_%d", year), monthCols.get(0).getPeriodKey());
        assertEquals(String.format("M_02_%d", year), monthCols.get(1).getPeriodKey());
    }
}

