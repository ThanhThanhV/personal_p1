package com.xdp.erp.accounting.new_feature.e2e;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.xdp.erp.accounting.model.ApTransHeader;
import com.xdp.erp.accounting.model.ArTransHeader;
import com.xdp.erp.accounting.model.GlTransHeader;
import com.xdp.erp.accounting.new_feature.api.CashflowForecastApi;
import com.xdp.erp.accounting.new_feature.api.CashflowReportApi;
import com.xdp.erp.accounting.new_feature.dto.CashflowForecastItemDTO;
import com.xdp.erp.accounting.new_feature.model.CashflowForecastDetail;
import com.xdp.erp.accounting.new_feature.model.CashflowForecastHeader;
import com.xdp.erp.accounting.new_feature.model.ForecastingIndicator;
import com.xdp.erp.accounting.new_feature.model.TreasuryPayment;
import com.xdp.erp.accounting.new_feature.provider.ForecastDocumentSourceRegistry;
import com.xdp.erp.accounting.new_feature.repo.CashflowForecastDetailRepo;
import com.xdp.erp.accounting.new_feature.repo.CashflowForecastHeaderRepo;
import com.xdp.erp.accounting.new_feature.repo.ForecastingIndicatorRepo;
import com.xdp.erp.accounting.new_feature.repo.TreasuryPaymentRepo;
import com.xdp.erp.accounting.new_feature.service.*;
import com.xdp.erp.accounting.new_feature.strategy.ForecastStrategyRegistry;
import com.xdp.erp.accounting.repo.*;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.md.sdk.dto.erp.CashflowTypeDTO;
import com.xdp.md.sdk.dto.erp.FiscalYearDTO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
public abstract class CashflowE2ETestBase {

    @Mock
    protected CashflowForecastHeaderRepo headerRepo;

    @Mock
    protected CashflowForecastDetailRepo detailRepo;

    @Mock
    protected ForecastingIndicatorRepo indicatorRepo;

    @Mock
    protected GlTransDetailsRepo glTransDetailsRepo;

    @Mock
    protected ErpMdModuleService erpMdModuleService;

    @Mock
    protected ForecastStrategyRegistry strategyRegistry;

    @Mock
    protected ForecastDocumentSourceRegistry documentSourceRegistry;

    @Mock
    protected ArTransHeaderRepo arTransHeaderRepo;

    @Mock
    protected ArTransDetailsRepo arTransDetailsRepo;

    @Mock
    protected ApTransHeaderRepo apTransHeaderRepo;

    @Mock
    protected ApTransDetailsRepo apTransDetailsRepo;

    @Mock
    protected GlTransHeaderRepo glTransHeaderRepo;

    @Mock
    protected TreasuryPaymentRepo treasuryPaymentRepo;

    protected ObjectMapper objectMapper;
    protected OperationExpressionEvaluator operationEvaluator;
    protected CashflowActualAmountService actualAmountService;
    protected CashflowForecastService forecastService;
    protected CashflowReportService reportService;
    protected CashflowForecastExportService forecastExportService;
    protected CashflowReportExcelExportService reportExportService;
    protected CashflowForecastApi forecastApi;
    protected CashflowReportApi reportApi;

    protected static final Long CID = 137L;
    protected static final String UID = "test-user-e2e";
    protected static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    @BeforeEach
    public void baseSetUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        operationEvaluator = new OperationExpressionEvaluator();

        actualAmountService = new CashflowActualAmountService(
                arTransHeaderRepo,
                apTransHeaderRepo,
                glTransHeaderRepo,
                treasuryPaymentRepo,
                objectMapper,
                apTransDetailsRepo,
                arTransDetailsRepo
        );

        forecastService = new CashflowForecastService(
                headerRepo,
                detailRepo,
                indicatorRepo,
                glTransDetailsRepo,
                erpMdModuleService,
                strategyRegistry,
                documentSourceRegistry,
                operationEvaluator,
                objectMapper,
                actualAmountService
        );

        reportService = new CashflowReportService(
                headerRepo,
                detailRepo,
                erpMdModuleService,
                glTransDetailsRepo,
                actualAmountService,
                operationEvaluator
        );

        forecastExportService = new CashflowForecastExportService(forecastService, objectMapper);
        reportExportService = new CashflowReportExcelExportService(reportService, objectMapper, erpMdModuleService);

        forecastApi = new CashflowForecastApi(forecastService, forecastExportService);
        reportApi = new CashflowReportApi(reportService, reportExportService);
    }

    // Helper Factory Methods
    protected FiscalYearDTO buildFiscalYear(Long id, String year, Instant start, Instant end) {
        return FiscalYearDTO.builder()
                .id(id)
                .fiscalYear(year)
                .startDate(start)
                .endDate(end)
                .build();
    }

    protected List<FiscalYearDTO> buildStandardFiscalYears() {
        List<FiscalYearDTO> years = new ArrayList<>();
        for (int y = 2024; y <= 2028; y++) {
            Instant start = LocalDate.of(y, 1, 1).atStartOfDay(VN_ZONE).toInstant();
            Instant end = LocalDate.of(y, 12, 31).atTime(23, 59, 59).atZone(VN_ZONE).toInstant();
            years.add(buildFiscalYear((long) y, String.valueOf(y), start, end));
        }
        return years;
    }

    protected CashflowTypeDTO buildCashflowType(Long id, String code, String name, String nature, int sort) {
        return CashflowTypeDTO.builder()
                .id(id)
                .cashflowTypeCode(code)
                .cashflowTypeName(name)
                .nature(nature)
                .sort(sort)
                .isBold(0)
                .build();
    }

    protected List<CashflowTypeDTO> buildStandardCashflowTypes() {
        return List.of(
                buildCashflowType(101L, "THU_01", "Doanh thu bán hàng", "inflow", 1),
                buildCashflowType(102L, "THU_02", "Thu hồi công nợ AR", "inflow", 2),
                buildCashflowType(201L, "CHI_01", "Chi mua nguyên vật liệu AP", "outflow", 3),
                buildCashflowType(202L, "CHI_02", "Chi phí hoạt động lương", "outflow", 4),
                buildCashflowType(203L, "CHI_03", "Chi trả nợ vay ngân hàng", "outflow", 5)
        );
    }

    protected CashflowForecastHeader buildForecastHeader(Long id, Long cid, String period, String periodType,
                                                         Instant start, Instant end, BigDecimal opening,
                                                         BigDecimal net, BigDecimal closing, String desc, int status) {
        return CashflowForecastHeader.builder()
                .id(id)
                .companyId(cid)
                .forecastPeriod(period)
                .periodType(periodType)
                .startDate(start)
                .endDate(end)
                .openingBalance(opening)
                .netCashflow(net)
                .closingBalance(closing)
                .description(desc)
                .status(status)
                .createBy(UID)
                .updateBy(UID)
                .createDate(Instant.now())
                .modifiedDate(Instant.now())
                .build();
    }

    protected CashflowForecastDetail buildForecastDetail(Long id, Long headerId, Long typeId, String code,
                                                         String name, String nature, BigDecimal forecast,
                                                         BigDecimal actual, BigDecimal variance,
                                                         String itemsJson, int sort) {
        return CashflowForecastDetail.builder()
                .id(id)
                .companyId(CID)
                .forecastHeaderId(headerId)
                .cashflowTypeId(typeId)
                .cashflowTypeCode(code)
                .cashflowTypeName(name)
                .nature(nature)
                .forecastAmount(forecast)
                .actualAmount(actual)
                .source(itemsJson)
                .sort(sort)
                .status(1)
                .build();
    }

    protected CashflowForecastItemDTO buildForecastItem(Long id, String code, String docNo, BigDecimal amount,
                                                        Instant date, String source, int status) {
        CashflowForecastItemDTO item = new CashflowForecastItemDTO();
        item.setId(id);
        item.setCashflowTypeCode(code);
        item.setDocumentNo(docNo);
        item.setAmount(amount);
        item.setForecastDate(date);
        item.setSource(source);
        item.setStatus(status);
        item.setDescription("Dự báo " + docNo);
        return item;
    }

    protected ForecastingIndicator buildIndicator(Long id, Long headerId, String code, String name,
                                                  String nature, String formula, int sort) {
        return ForecastingIndicator.builder()
                .id(id)
                .forecastHeaderId(headerId)
                .code(code)
                .name(name)
                .nature(nature)
                .operation(formula)
                .sort(sort)
                .status(1)
                .build();
    }

    protected String serializeItems(List<CashflowForecastItemDTO> items) {
        try {
            return objectMapper.writeValueAsString(items);
        } catch (JsonProcessingException e) {
            throw new RuntimeException(e);
        }
    }
}
