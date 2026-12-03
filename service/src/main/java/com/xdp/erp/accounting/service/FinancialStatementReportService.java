package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.FinancialStatementRowDTO;
import com.xdp.erp.accounting.dto.OffsettingAccountBalanceSummaryDTO;
import com.xdp.erp.accounting.dto.reportDetailAccount.DetailAccountDTO;
import com.xdp.erp.accounting.dto.trialBalance.AccountTrialBalanceDTO;
import com.xdp.erp.accounting.model.GlTransHeader;
import com.xdp.erp.accounting.model.GlTransDetails;
import com.xdp.erp.accounting.model.OffsettingAccountHistory;
import com.xdp.erp.accounting.model.TaxReportConfig;
import com.xdp.erp.accounting.model.TaxReportFormula;
import com.xdp.erp.accounting.model.TaxReportFormulaLine;
import com.xdp.erp.accounting.model.TaxReportItem;
import com.xdp.erp.accounting.repo.*;
import com.xdp.erp.accounting.request.export.FinancialStatementReportRequest;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.erp.accounting.utils.ConstantsAccounting;
import com.xdp.erp.accounting.utils.DateTimeUtils;
import com.xdp.erp.accounting.utils.FormulaSymbol;
import com.xdp.erp.accounting.utils.ENumberUtils;
import com.xdp.erp.accounting.utils.GlSignedAmountResolver;
import com.xdp.erp.accounting.process.ExcelHeader;
import com.xdp.erp.accounting.process.ExcelRow;
import com.xdp.erp.accounting.utils.excel_helper.ExcelUtils;
import com.xdp.erp.accounting.utils.excel_helper.dto.ExcelHeaderChildDTO;
import com.xdp.erp.accounting.utils.excel_helper.dto.ExcelHeaderDTO;
import com.xdp.erp.accounting.utils.excel_helper.dto.ExcelRowDTO;
import com.xdp.erp.accounting.utils.excel_helper.dto.ExcelStyleDTO;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.md.sdk.dto.UnitDTO;
import com.xdp.md.sdk.dto.erp.ErpAccountDTO;
import com.xdp.md.sdk.dto.erp.FiscalYearDTO;

import static com.xdp.erp.accounting.utils.ErrorUtil.errorMessage;
import com.xdp.md.sdk.dto.erp.PeriodDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections.CollectionUtils;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class FinancialStatementReportService {

    private static final String TONG_HOP = "TONGHOP";
    private static final String CHI_TIET = "CHITIET";

    /** columnType duy nhất dùng chung cho cả hai cột giá trị */
    private static final String COL_AMOUNT = "COMMON";

    private final TaxReportConfigRepo taxReportConfigRepo;
    private final TaxReportItemRepo taxReportItemRepo;
    private final TaxReportFormulaRepo taxReportFormulaRepo;
    private final TaxReportFormulaLineRepo taxReportFormulaLineRepo;
    private final OffsettingHistoryQueryService historyQueryService;
    private final OffsettingAccountHistoryRepo historyRepo;
    private final OffsettingItemRepo offsettingItemRepo;
    private final GlTransHeaderRepo glTransHeaderRepo;
    private final FinancialStatementQueryRepo financialStatementQueryRepo;
    private final FinancialStatementHistoryBalanceService financialStatementHistoryBalanceService;
    private final ArTransHeaderRepo arTransHeaderRepo;
    private final ApTransHeaderRepo apTransHeaderRepo;
    private final ErpMdModuleService erpMdModuleService;
    private final FinancialStatementParallelExecutor financialStatementParallelExecutor;

    // =========================================================================
    // API 1 — tự động tính năm trước từ fiscal year
    // =========================================================================

    public List<FinancialStatementRowDTO> getReport(
            Long cid, String uid,
            String reportCode,
            Long fromPeriodId, Long toPeriodId,
            Long sobId) {

        long started = System.nanoTime();

        log.info("[BCTHTC] >>> getReport called: cid={}, uid={}, reportCode={}, fromPeriodId={}, toPeriodId={}, sobId={}",
                cid, uid, reportCode, fromPeriodId, toPeriodId, sobId);

        ReportConfig cfg = loadConfig(cid, uid, reportCode, sobId);
        long configLoaded = System.nanoTime();
        if (cfg == null) {
            log.warn("[BCTHTC] loadConfig returned null for reportCode={}, sobId={}", reportCode, sobId);
            return Collections.emptyList();
        }

        List<PeriodDTO> allPeriods = erpMdModuleService.getAllPeriodDTO(cid, uid);
        long periodsLoaded = System.nanoTime();

        PeriodDTO fromPeriod = findPeriodById(allPeriods, fromPeriodId, "fromPeriodId");
        PeriodDTO toPeriod   = findPeriodById(allPeriods, toPeriodId,   "toPeriodId");

        // ── Năm trước: toàn bộ kỳ của fiscal year liền trước ─────────────────
        Long currentFiscalYearId = fromPeriod.getFiscalYearId();
        PeriodDTO firstPeriodCurrentYear = allPeriods.stream()
                .filter(p -> currentFiscalYearId.equals(p.getFiscalYearId()))
                .min(Comparator.comparing(PeriodDTO::getStartDate))
                .orElseThrow(() -> new BusinessException(Constants.ValidationCode.first_period_of_fiscal_year_not_found));

        Long prevFiscalYearId = allPeriods.stream()
                .filter(p -> p.getEndDate() != null
                        && p.getStartDate() != null
                        && p.getEndDate().isBefore(firstPeriodCurrentYear.getStartDate()))
                .max(Comparator.comparing(PeriodDTO::getEndDate))
                .map(PeriodDTO::getFiscalYearId)
                .orElse(null);

        PeriodDTO prevFromPeriod = null;
        PeriodDTO prevToPeriod   = null;

        if (prevFiscalYearId != null) {
            List<PeriodDTO> prevYearPeriods = allPeriods.stream()
                    .filter(p -> prevFiscalYearId.equals(p.getFiscalYearId()))
                    .toList();
            prevFromPeriod = prevYearPeriods.stream()
                    .min(Comparator.comparing(PeriodDTO::getStartDate)).orElse(null);
            prevToPeriod   = prevYearPeriods.stream()
                    .max(Comparator.comparing(PeriodDTO::getEndDate)).orElse(null);
        }

        List<FinancialStatementRowDTO> rows = computeRows(
                cid, uid, cfg, cfg, fromPeriod, toPeriod, prevFromPeriod, prevToPeriod, allPeriods, true);
        log.info("[BCTHTC] Completed reportCode={}: configMs={}, periodsMs={}, computeMs={}, totalMs={}",
                reportCode, elapsedMillis(started, configLoaded), elapsedMillis(configLoaded, periodsLoaded),
                elapsedMillis(periodsLoaded, System.nanoTime()), elapsedMillis(started, System.nanoTime()));
        return rows;
    }

    /** Separate history-backed API; the realtime and export APIs keep their existing behavior. */
    public List<FinancialStatementRowDTO> getReportFromHistory(
            Long cid, String uid, String reportCode, Long fromPeriodId, Long toPeriodId, Long sobId) {
        long started = System.nanoTime();
        ReportConfig cfg = loadConfig(cid, uid, reportCode, sobId);
        if (cfg == null) return Collections.emptyList();
        validateHistoryFormulas(cfg);
        List<PeriodDTO> periods = erpMdModuleService.getAllPeriodDTO(cid, uid);
        PeriodDTO from = findPeriodById(periods, fromPeriodId, "fromPeriodId");
        PeriodDTO to = findPeriodById(periods, toPeriodId, "toPeriodId");
        if (!Objects.equals(from.getFiscalYearId(), to.getFiscalYearId())
                || from.getStartDate().isAfter(to.getStartDate())) {
            throw new IllegalArgumentException("Khoảng kỳ phải cùng năm tài chính và từ kỳ không được sau đến kỳ.");
        }
        PeriodDTO firstYearPeriod = periods.stream()
                .filter(p -> Objects.equals(from.getFiscalYearId(), p.getFiscalYearId()))
                .min(Comparator.comparing(PeriodDTO::getStartDate)).orElse(from);
        Long previousYear = periods.stream()
                .filter(p -> p.getEndDate() != null && p.getStartDate() != null
                        && p.getEndDate().isBefore(firstYearPeriod.getStartDate()))
                .max(Comparator.comparing(PeriodDTO::getEndDate))
                .map(PeriodDTO::getFiscalYearId).orElse(null);
        PeriodDTO previousFrom = previousYear == null ? null : periods.stream()
                .filter(p -> previousYear.equals(p.getFiscalYearId()))
                .min(Comparator.comparing(PeriodDTO::getStartDate)).orElse(null);
        PeriodDTO previousTo = previousYear == null ? null : periods.stream()
                .filter(p -> previousYear.equals(p.getFiscalYearId()))
                .max(Comparator.comparing(PeriodDTO::getEndDate)).orElse(null);
        Map<Long, FinancialStatementHistoryBalanceService.Amounts> current = financialStatementHistoryBalanceService
                .getBalances(cid, uid, cfg.accountIdList, from, to);
        boolean hasPrevious = previousFrom != null && previousTo != null;
        Map<Long, FinancialStatementHistoryBalanceService.Amounts> previous = hasPrevious
                ? financialStatementHistoryBalanceService.getBalances(cid, uid, cfg.accountIdList, previousFrom, previousTo)
                : Collections.emptyMap();
        Map<String, FinancialStatementRowDTO> result = new LinkedHashMap<>();
        for (TaxReportItem item : cfg.items) {
            TaxReportFormula formula = cfg.formulaByItemId.get(item.getId());
            FinancialStatementRowDTO row = FinancialStatementRowDTO.builder()
                    .itemCode(item.getItemCode()).itemName(item.getItemName())
                    .bold(Boolean.TRUE.equals(item.getBold())).italic(Boolean.TRUE.equals(item.getItalic()))
                    .hidden(item.getHidden()).disclosure(null)
                    .currentYearAmount(CHI_TIET.equals(item.getItemType())
                            ? evalHistoryFormula(formula, cfg, current, false) : BigDecimal.ZERO)
                    .previousYearAmount(CHI_TIET.equals(item.getItemType())
                            ? evalHistoryFormula(formula, cfg, hasPrevious ? previous : current, !hasPrevious) : BigDecimal.ZERO)
                    .build();
            result.put(rowKey(item), row);
        }
        for (TaxReportItem item : topoSortTonghop(cfg)) {
            TaxReportFormula formula = cfg.formulaByItemId.get(item.getId());
            FinancialStatementRowDTO row = result.get(rowKey(item));
            if (row == null) continue;
            row.setCurrentYearAmount(sumRefItems(formula, cfg.linesByFormulaId, result, FinancialStatementRowDTO::getCurrentYearAmount));
            row.setPreviousYearAmount(sumRefItems(formula, cfg.linesByFormulaId, result, FinancialStatementRowDTO::getPreviousYearAmount));
        }
        log.info("[BCTHTC-HISTORY] Completed reportCode={}, accounts={}, rows={}, totalMs={}",
                reportCode, cfg.accountIdList.size(), result.size(), elapsedMillis(started, System.nanoTime()));
        return new ArrayList<>(result.values());
    }

    private void validateHistoryFormulas(ReportConfig cfg) {
        for (TaxReportItem item : cfg.items) {
            if (!CHI_TIET.equals(item.getItemType())) continue;
            TaxReportFormula formula = cfg.formulaByItemId.get(item.getId());
            if (formula == null) continue;
            for (TaxReportFormulaLine line : cfg.linesByFormulaId.getOrDefault(formula.getId(), Collections.emptyList())) {
                String symbol = line.getFormulaSymbol() == null ? "" : line.getFormulaSymbol().trim();
                if ((FormulaSymbol.PSNO.getCode().equals(symbol) || FormulaSymbol.PSCO.getCode().equals(symbol))
                        && (!CollectionUtils.isEmpty(line.getOffsetAccountCodes())
                        || !CollectionUtils.isEmpty(line.getTransactionTypeIds())
                        || !CollectionUtils.isEmpty(line.getCustomerIds())
                        || !CollectionUtils.isEmpty(line.getVendorIds()))) {
                    throw new IllegalArgumentException("Chỉ tiêu " + item.getItemCode()
                            + ": history không có chi tiết đối ứng, loại giao dịch hoặc đối tượng để lọc " + symbol + ".");
                }
            }
        }
    }

    private BigDecimal evalHistoryFormula(TaxReportFormula formula, ReportConfig cfg,
            Map<Long, FinancialStatementHistoryBalanceService.Amounts> balances, boolean openingOnly) {
        if (formula == null) return BigDecimal.ZERO;
        BigDecimal total = BigDecimal.ZERO;
        for (TaxReportFormulaLine line : cfg.linesByFormulaId.getOrDefault(formula.getId(), Collections.emptyList())) {
            if (CollectionUtils.isEmpty(line.getAccountCodes())) continue;
            String symbol = line.getFormulaSymbol() == null ? "" : line.getFormulaSymbol().trim();
            BigDecimal value = BigDecimal.ZERO;
            for (String code : line.getAccountCodes()) {
                if (code == null) continue;
                Long accountId = cfg.codeToIdMap.get(code.trim());
                if (accountId == null) continue;
                FinancialStatementHistoryBalanceService.Amounts amounts = balances.getOrDefault(
                        accountId, FinancialStatementHistoryBalanceService.Amounts.zero());
                BigDecimal accountValue;
                if (FormulaSymbol.SDDK.getCode().equals(symbol) || FormulaSymbol.SDCK.getCode().equals(symbol)) {
                    BigDecimal net = openingOnly || FormulaSymbol.SDDK.getCode().equals(symbol)
                            ? amounts.opening() : amounts.closing();
                    char nature = resolveNature(accountId, cfg.idToCodeMap);
                    accountValue = displayBalance(nature, net.max(BigDecimal.ZERO), net.min(BigDecimal.ZERO).negate());
                } else if (!openingOnly && FormulaSymbol.PSNO.getCode().equals(symbol)) {
                    accountValue = amounts.debit();
                } else if (!openingOnly && FormulaSymbol.PSCO.getCode().equals(symbol)) {
                    accountValue = amounts.credit();
                } else {
                    accountValue = BigDecimal.ZERO;
                }
                value = value.add(accountValue);
            }
            total = isPlusOperation(line.getOperation()) ? total.add(value) : total.subtract(value);
        }
        return total;
    }

    // Export excel — Bảng cân đối kế toán (Balance Sheet) theo reportCode
    public ResponseEntity<?> exportBalanceSheet(Long cid, String uid, String reportCode,
                                                MultipartFile file, String jsonData) throws Exception {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException(Constants.ValidationCode.not_input);
        }

        FinancialStatementReportRequest reportRequest = convertJsonToDTO(jsonData);

        List<FinancialStatementRowDTO> rows = getReport(cid, uid, reportCode,
                reportRequest.getFromPeriodId(), reportRequest.getToPeriodId(), reportRequest.getSobId());

        List<FinancialStatementRowDTO> visibleRows = filterVisibleRows(rows);

        ExcelTableDTO table = buildExcelTable(visibleRows);

        List<ExcelHeader> excelHeaders = renderExcelHeaderFinancialStatement(
                table.styleWidthRow, "TÀI SẢN", "Số cuối năm (3)", "Số đầu năm (3)");

        Map<String, Object> listDataFieldsTemplate = buildReportHeaderInfo(
                cid, uid, reportCode, reportRequest.getFromPeriodId(), reportRequest.getToPeriodId());
        listDataFieldsTemplate.put("isBalanceSheet", true);
        listDataFieldsTemplate.put("reportCode", reportCode);

        return ExcelUtils.processExportDataV2(file, listDataFieldsTemplate, excelHeaders, table.excelRows, reportRequest.getExportType());
    }

    // Export excel — Báo cáo kết quả hoạt động kinh doanh (Income Statement) theo reportCode
    public ResponseEntity<?> exportIncomeStatement(Long cid, String uid, String reportCode,
                                                   MultipartFile file, String jsonData) throws Exception {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException(Constants.ValidationCode.not_input);
        }

        FinancialStatementReportRequest reportRequest = convertJsonToDTO(jsonData);

        List<FinancialStatementRowDTO> rows = getReportV2(cid, uid, reportCode,
                reportRequest.getFromPeriodId(), reportRequest.getToPeriodId(),
                reportRequest.getPrevFromPeriodId(), reportRequest.getPrevToPeriodId(),
                reportRequest.getSobId(), reportRequest.getPrevSobId());

        List<FinancialStatementRowDTO> visibleRows = filterVisibleRows(rows);

        ExcelTableDTO table = buildExcelTable(visibleRows);

        List<ExcelHeader> excelHeaders = renderExcelHeaderFinancialStatement(
                table.styleWidthRow, "Chỉ tiêu", "Năm nay", "Năm trước");

        Map<String, Object> listDataFieldsTemplate = buildReportHeaderInfo(
                cid, uid, reportCode, reportRequest.getFromPeriodId(), reportRequest.getToPeriodId());
        listDataFieldsTemplate.put("isIncomeStatement", true);
        listDataFieldsTemplate.put("reportCode", reportCode);

        return ExcelUtils.processExportDataV2(file, listDataFieldsTemplate, excelHeaders, table.excelRows, reportRequest.getExportType());
    }

    private List<FinancialStatementRowDTO> filterVisibleRows(List<FinancialStatementRowDTO> rows) {
        List<FinancialStatementRowDTO> visibleRows = rows.stream()
                .filter(row -> !Boolean.TRUE.equals(row.getHidden()))
                .collect(Collectors.toList());

        if (CollectionUtils.isEmpty(visibleRows)) {
            throw new BusinessException(Constants.ValidationCode.common_export_not_found_data);
        }

        return visibleRows;
    }

    private record ExcelTableDTO(List<ExcelRow> excelRows, Map<String, Object> styleWidthRow) {}

    // Dựng dữ liệu bảng excel dùng chung cho cả Balance Sheet và Income Statement (cùng cấu trúc cột)
    private ExcelTableDTO buildExcelTable(List<FinancialStatementRowDTO> visibleRows) {
        List<ExcelRowDTO> excelRowDTOs = List.of(
                new ExcelRowDTO("itemCode", new ExcelStyleDTO(com.xdp.document.utils.Constants.ALIGN_LEFT_KEY, 0)),
                new ExcelRowDTO("itemName", new ExcelStyleDTO(com.xdp.document.utils.Constants.ALIGN_LEFT_KEY, 0)),
                new ExcelRowDTO("disclosure", new ExcelStyleDTO(com.xdp.document.utils.Constants.ALIGN_LEFT_KEY, 0)),
                new ExcelRowDTO("currentYearAmount", new ExcelStyleDTO(com.xdp.document.utils.Constants.ALIGN_RIGHT_KEY, 0)),
                new ExcelRowDTO("previousYearAmount", new ExcelStyleDTO(com.xdp.document.utils.Constants.ALIGN_RIGHT_KEY, 0))
        );

        AtomicReference<Double> lengthPreviousYear = new AtomicReference<>(com.xdp.document.utils.Constants.DEFAULT_COLUMN_WIDTH);
        AtomicReference<Double> lengthCurrentYear = new AtomicReference<>(com.xdp.document.utils.Constants.DEFAULT_COLUMN_WIDTH);

        List<ExcelRow> excelRows = visibleRows.stream()
                .map(dto -> {
                    BigDecimal previousYearAmount = dto.getPreviousYearAmount();
                    BigDecimal currentYearAmount = dto.getCurrentYearAmount();

                    String valuePreviousYear = ExcelUtils.shouldDisplayBlank(previousYearAmount)
                            ? StringUtils.EMPTY : ExcelUtils.formatAmountWithParentheses1(previousYearAmount);
                    String valueCurrentYear = ExcelUtils.shouldDisplayBlank(currentYearAmount)
                            ? StringUtils.EMPTY : ExcelUtils.formatAmountWithParentheses1(currentYearAmount);

                    Map<String, Object> rowData = new LinkedHashMap<>();
                    rowData.put("itemCode", dto.getItemCode());
                    rowData.put("itemName", dto.getItemName());
                    rowData.put("disclosure", dto.getDisclosure());
                    rowData.put("previousYearAmount", ExcelUtils.shouldDisplayBlank(previousYearAmount) ? null : previousYearAmount);
                    rowData.put("currentYearAmount", ExcelUtils.shouldDisplayBlank(currentYearAmount) ? null : currentYearAmount);

                    lengthPreviousYear.updateAndGet(v -> Math.max(v, valuePreviousYear.length()));
                    lengthCurrentYear.updateAndGet(v -> Math.max(v, valueCurrentYear.length()));

                    List<String> fontStyles = new ArrayList<>();
                    if (Boolean.TRUE.equals(dto.getBold())) {
                        fontStyles.add(com.xdp.document.utils.Constants.BOLD_STYLE_KEY);
                    }
                    if (Boolean.TRUE.equals(dto.getItalic())) {
                        fontStyles.add(com.xdp.document.utils.Constants.ITALIC_STYLE_KEY);
                    }
                    Map<String, Object> styleCustomMap = ExcelUtils.customFontStyles(fontStyles, excelRowDTOs);

                    ExcelRow excelRow = new ExcelRow();
                    excelRow.setStyle(styleCustomMap);
                    excelRow.setData(rowData);
                    return excelRow;
                })
                .collect(Collectors.toList());

        Map<String, Object> styleWidthRow = new LinkedHashMap<>();
        styleWidthRow.put("itemName", 80D);
        styleWidthRow.put("previousYearAmount", lengthPreviousYear.get());
        styleWidthRow.put("currentYearAmount", lengthCurrentYear.get());

        return new ExcelTableDTO(excelRows, styleWidthRow);
    }

    private Map<String, Object> buildReportHeaderInfo(Long cid, String uid, String reportCode,
                                                       Long fromPeriodId, Long toPeriodId) {
        Map<String, Object> listDataFieldsTemplate = new HashMap<>();

        String companyName = "", companyAddress = "", currencyName = "";
        Map<String, Object> companyCodeDTO = erpMdModuleService.getCompanyById(cid, uid);
        if (companyCodeDTO != null) {
            UnitDTO unitDTO = erpMdModuleService.getUnitById(cid, uid, (Long) companyCodeDTO.get("localCurrencyId"));
            companyName = (companyCodeDTO.get("companyName") == null) ? "" : (String) companyCodeDTO.get("companyName");
            companyAddress = (companyCodeDTO.get("address") == null) ? "" : (String) companyCodeDTO.get("address");
            currencyName = unitDTO.getName();
        }

        String dbReportName = taxReportConfigRepo.findByReportCodeAndCompanyId(reportCode, cid)
                .map(TaxReportConfig::getReportName)
                .orElse(reportCode);
        String reportName = ConstantsAccounting.TaxReportTitle.resolve(reportCode, dbReportName);

        String strFromPeriod = "", strToPeriod = "";
        if (fromPeriodId != null) {
            PeriodDTO fromPeriod = erpMdModuleService.getPeriod(cid, uid, fromPeriodId);
            if (fromPeriod != null) strFromPeriod = ExcelUtils.getDateString(fromPeriod.getStartDate());
        }
        if (toPeriodId != null) {
            PeriodDTO toPeriod = erpMdModuleService.getPeriod(cid, uid, toPeriodId);
            if (toPeriod != null) strToPeriod = ExcelUtils.getDateString(toPeriod.getEndDate());
        }

        String upperReportName = reportName == null ? "" : reportName.toUpperCase();

        listDataFieldsTemplate.put("companyName", companyName);
        listDataFieldsTemplate.put("companyAddress", companyAddress);
        listDataFieldsTemplate.put("address", companyAddress);
        listDataFieldsTemplate.put("localCurrency", currencyName);
        listDataFieldsTemplate.put("reportName", upperReportName);
        listDataFieldsTemplate.put("reportTitle", upperReportName);
        listDataFieldsTemplate.put("fromDate", strFromPeriod == null ? "" : strFromPeriod);
        listDataFieldsTemplate.put("toDate", strToPeriod == null ? "" : strToPeriod);
        listDataFieldsTemplate.put("createDate", DateTimeUtils.getDateTimeNow());
        listDataFieldsTemplate.put("signDate", DateTimeUtils.getDateTimeNow());

        return listDataFieldsTemplate;
    }

    private List<ExcelHeader> renderExcelHeaderFinancialStatement(Map<String, Object> styleWidthRow,
                                                                   String itemColumnLabel,
                                                                   String currentColumnLabel,
                                                                   String previousColumnLabel) {
        Map<String, ExcelHeaderDTO> renderHeaderExcel = new LinkedHashMap<>();

        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(com.xdp.document.utils.Constants.ALIGN_KEY, com.xdp.document.utils.Constants.ALIGN_LEFT_KEY);

        Map<String, Object> styleWithAlign = new HashMap<>();
        styleWithAlign.put("widthRow", styleWidthRow);

        renderHeaderExcel.put("itemName", new ExcelHeaderDTO(itemColumnLabel,
                List.of(new ExcelHeaderChildDTO("itemName", "1", styleWithAlign)),
                styleAlignLeft
        ));

        renderHeaderExcel.put("itemCode", new ExcelHeaderDTO("Mã số",
                List.of(new ExcelHeaderChildDTO("itemCode", "2", styleAlignLeft)),
                styleAlignLeft
        ));

        renderHeaderExcel.put("disclosure", new ExcelHeaderDTO("Thuyết minh",
                List.of(new ExcelHeaderChildDTO("disclosure", "3", styleAlignLeft)),
                styleAlignLeft
        ));

        renderHeaderExcel.put("currentYearAmount", new ExcelHeaderDTO(currentColumnLabel,
                List.of(new ExcelHeaderChildDTO("currentYearAmount", "4", styleWithAlign)),
                styleAlignLeft
        ));

        renderHeaderExcel.put("previousYearAmount", new ExcelHeaderDTO(previousColumnLabel,
                List.of(new ExcelHeaderChildDTO("previousYearAmount", "5", styleWithAlign)),
                styleAlignLeft
        ));

        return ExcelUtils.convertToHeaders(renderHeaderExcel);
    }

    private FinancialStatementReportRequest convertJsonToDTO(String jsonData) {
        FinancialStatementReportRequest reportRequest =
                ExcelUtils.convertJsonToDTO(jsonData, FinancialStatementReportRequest.class);

        if (ObjectUtils.isEmpty(reportRequest.getExportType()) || reportRequest.getExportType().equals(StringUtils.EMPTY)) {
            throw new BusinessException(Constants.ValidationCode.common_export_not_found_file);
        }

        return reportRequest;
    }

    // API 2 — truyền rõ ràng fromPeriodId/toPeriodId cho cả 2 năm
    public List<FinancialStatementRowDTO> getReportV2(
            Long cid, String uid,
            String reportCode,
            Long fromPeriodId,     Long toPeriodId,
            Long prevFromPeriodId, Long prevToPeriodId,
            Long sobId) {
        return getReportV2(cid, uid, reportCode, fromPeriodId, toPeriodId, prevFromPeriodId, prevToPeriodId, sobId, null);
    }

    public List<FinancialStatementRowDTO> getReportV2(
            Long cid, String uid,
            String reportCode,
            Long fromPeriodId,     Long toPeriodId,
            Long prevFromPeriodId, Long prevToPeriodId,
            Long sobId,            Long prevSobId) {

        ReportStructure structure = loadReportStructure(cid, reportCode);
        if (structure == null) return Collections.emptyList();

        List<PeriodDTO> allPeriods = erpMdModuleService.getAllPeriodDTO(cid, uid);

        PeriodDTO fromPeriod     = (fromPeriodId     != null && toPeriodId     != null) ? findPeriodById(allPeriods, fromPeriodId,     "fromPeriodId")     : null;
        PeriodDTO toPeriod       = (fromPeriodId     != null && toPeriodId     != null) ? findPeriodById(allPeriods, toPeriodId,       "toPeriodId")       : null;
        PeriodDTO prevFromPeriod = (prevFromPeriodId != null && prevToPeriodId != null) ? findPeriodById(allPeriods, prevFromPeriodId, "prevFromPeriodId") : null;
        PeriodDTO prevToPeriod   = (prevFromPeriodId != null && prevToPeriodId != null) ? findPeriodById(allPeriods, prevToPeriodId,   "prevToPeriodId")   : null;

        AccountMapping curMapping = resolveAccountMapping(cid, uid, sobId, structure.allLines());
        Long effectivePrevSobId = prevSobId != null ? prevSobId : sobId;
        AccountMapping prevMapping;
        if (prevFromPeriod == null || prevToPeriod == null) {
            prevMapping = AccountMapping.empty();
        } else if (Objects.equals(effectivePrevSobId, sobId)) {
            prevMapping = curMapping;
        } else {
            prevMapping = resolveAccountMapping(cid, uid, effectivePrevSobId, structure.allLines());
        }

        if (curMapping.accountIdList().isEmpty() && prevMapping.accountIdList().isEmpty()) {
            return Collections.emptyList();
        }

        ReportConfig curCfg = buildReportConfig(structure, curMapping);
        ReportConfig prevCfg = Objects.equals(prevMapping, curMapping)
                ? curCfg
                : buildReportConfig(structure, prevMapping);

        return computeRows(cid, uid, curCfg, prevCfg, fromPeriod, toPeriod, prevFromPeriod, prevToPeriod, allPeriods, false);
    }

    // =========================================================================
    // Core: tính toán rows từ 2 khoảng kỳ đã biết
    // =========================================================================

    private List<FinancialStatementRowDTO> computeRows(
            Long cid, String uid,
            ReportConfig curCfg,
            ReportConfig prevCfg,
            PeriodDTO fromPeriod,     PeriodDTO toPeriod,
            PeriodDTO prevFromPeriod, PeriodDTO prevToPeriod,
            List<PeriodDTO> allPeriods,
            boolean isBalanceSheet) {

        final boolean hasCurrent = fromPeriod != null && toPeriod != null;
        final boolean hasPrev    = prevFromPeriod != null && prevToPeriod != null;

        FinancialStatementYearData currentYear = FinancialStatementYearData.empty();
        FinancialStatementYearData previousYear = FinancialStatementYearData.empty();
        if (isBalanceSheet) {
            if (hasCurrent && hasPrev) {
                List<FinancialStatementYearData> years = financialStatementParallelExecutor.runPair(
                        () -> computeFinancialStatementYear(cid, uid, fromPeriod, toPeriod, curCfg, allPeriods),
                        () -> computeFinancialStatementYear(cid, uid, prevFromPeriod, prevToPeriod, prevCfg, allPeriods));
                currentYear = years.get(0);
                previousYear = years.get(1);
            } else {
                if (hasCurrent) currentYear = computeFinancialStatementYear(cid, uid, fromPeriod, toPeriod, curCfg, allPeriods);
                if (hasPrev) previousYear = computeFinancialStatementYear(cid, uid, prevFromPeriod, prevToPeriod, prevCfg, allPeriods);
            }
        }

        // Current period range: opening của fromPeriod, closing của toPeriod
        // BCTHTC computes each configured account independently, using the original trial-balance
        // opening, document eligibility and signed amount rules without changing that report's API.
        Map<Long, BigDecimal> currentOpeningMap = currentYear.opening();
        Map<Long, BigDecimal> currentClosingMap = currentYear.closing();
        if (hasCurrent && !isBalanceSheet && !curCfg.accountIdList().isEmpty()) {
            List<Long> currentPeriodIds = erpMdModuleService
                    .getBetweenPeriod(cid, uid, fromPeriod.getStartDate(), DateTimeUtils.getEndOfDate(toPeriod.getEndDate())).stream()
                    .sorted(Comparator.comparing(PeriodDTO::getStartDate))
                    .map(PeriodDTO::getId)
                    .collect(Collectors.toList());
            List<OffsettingAccountBalanceSummaryDTO> currentSummaries =
                    historyQueryService.getBalanceByPeriodRange(
                            cid, uid, curCfg.accountIdList, currentPeriodIds);
            for (OffsettingAccountBalanceSummaryDTO s : currentSummaries) {
                char nature = resolveNature(s.getAccountId(), curCfg.idToCodeMap);
                currentOpeningMap.put(s.getAccountId(),
                        displayBalance(nature, s.getOpeningDebitBalance(), s.getOpeningCreditBalance()));
                currentClosingMap.put(s.getAccountId(),
                        displayBalance(nature, s.getClosingDebitBalance(), s.getClosingCreditBalance()));
            }
        }

        // Previous period range: opening của prevFromPeriod, closing của prevToPeriod
        Map<Long, BigDecimal> prevOpeningMap = previousYear.opening();
        Map<Long, BigDecimal> prevClosingMap = previousYear.closing();
        if (hasPrev && !isBalanceSheet && !prevCfg.accountIdList().isEmpty()) {
            List<Long> prevPeriodIds = erpMdModuleService
                    .getBetweenPeriod(cid, uid, prevFromPeriod.getStartDate(), DateTimeUtils.getEndOfDate(prevToPeriod.getEndDate())).stream()
                    .sorted(Comparator.comparing(PeriodDTO::getStartDate))
                    .map(PeriodDTO::getId)
                    .collect(Collectors.toList());
            List<OffsettingAccountBalanceSummaryDTO> prevSummaries =
                    historyQueryService.getBalanceByPeriodRange(
                            cid, uid, prevCfg.accountIdList, prevPeriodIds);
            for (OffsettingAccountBalanceSummaryDTO s : prevSummaries) {
                char nature = resolveNature(s.getAccountId(), prevCfg.idToCodeMap);
                prevOpeningMap.put(s.getAccountId(),
                        displayBalance(nature, s.getOpeningDebitBalance(), s.getOpeningCreditBalance()));
                prevClosingMap.put(s.getAccountId(),
                        displayBalance(nature, s.getClosingDebitBalance(), s.getClosingCreditBalance()));
            }
        }

        // Transaction details
        ReportDetailsIndex currentDetails = new ReportDetailsIndex(isBalanceSheet
                ? currentYear.formulaDetails() : (hasCurrent && !curCfg.accountIdList().isEmpty())
                ? filterValidHeaders(cid, offsettingItemRepo.findForReportDetailInAccount(
                        cid, fromPeriod.getStartDate(), DateTimeUtils.getEndOfDate(toPeriod.getEndDate()), curCfg.accountIdList))
                : Collections.emptyList());
        ReportDetailsIndex prevDetails = new ReportDetailsIndex(isBalanceSheet
                ? previousYear.formulaDetails() : (hasPrev && !prevCfg.accountIdList().isEmpty())
                ? filterValidHeaders(cid, offsettingItemRepo.findForReportDetailInAccount(
                        cid, prevFromPeriod.getStartDate(), DateTimeUtils.getEndOfDate(prevToPeriod.getEndDate()), prevCfg.accountIdList))
                : Collections.emptyList());

        final Map<Long, BigDecimal> finalCurrentOpeningMap = currentOpeningMap;
        final Map<Long, BigDecimal> finalPrevOpeningMap    = prevOpeningMap;
        final Map<Long, BigDecimal> finalCurrentClosingMap = currentClosingMap;
        final Map<Long, BigDecimal> finalPrevClosingMap    = prevClosingMap;
        final ReportDetailsIndex finalPrevDetails = prevDetails;

        Map<String, FinancialStatementRowDTO> resultMap = new LinkedHashMap<>();

        // Pass 1: CHI_TIET
        for (TaxReportItem item : curCfg.items) {
            FinancialStatementRowDTO row = FinancialStatementRowDTO.builder()
                    .itemCode(item.getItemCode())
                    .itemName(item.getItemName())
                    .bold(Boolean.TRUE.equals(item.getBold()))
                    .italic(Boolean.TRUE.equals(item.getItalic()))
                    .hidden(item.getHidden())
                    .disclosure(null)
                    .currentYearAmount(BigDecimal.ZERO)
                    .previousYearAmount(BigDecimal.ZERO)
                    .build();

            if (CHI_TIET.equals(item.getItemType())) {
                TaxReportFormula formula = curCfg.formulaByItemId.get(item.getId());

                BigDecimal cur = (hasCurrent && !curCfg.accountIdList().isEmpty())
                        ? evalFormula(formula, curCfg.linesByFormulaId, finalCurrentOpeningMap, finalCurrentClosingMap, currentDetails, curCfg.codeToIdMap)
                        : BigDecimal.ZERO;
                BigDecimal prev = (hasPrev && !prevCfg.accountIdList().isEmpty())
                        ? evalFormula(formula, prevCfg.linesByFormulaId, finalPrevOpeningMap, finalPrevClosingMap, finalPrevDetails, prevCfg.codeToIdMap)
                        : (isBalanceSheet
                                ? evalFormula(formula, curCfg.linesByFormulaId, finalCurrentOpeningMap, finalCurrentOpeningMap, finalPrevDetails, curCfg.codeToIdMap)
                                : BigDecimal.ZERO);

                row.setCurrentYearAmount(cur);
                row.setPreviousYearAmount(prev);

                if ("222".equals(item.getItemCode()) || "441".equals(item.getItemCode())) {
                    log.info("[BCTHTC] Chỉ tiêu {} ({}): formulaId={}, formulaText={}, cur={}, prev={}",
                            item.getItemCode(), item.getItemName(),
                            formula != null ? formula.getId() : null,
                            formula != null ? formula.getFormulaText() : null,
                            cur, prev);
                }
            }

            resultMap.put(rowKey(item), row);
        }

        // Pass 2: TONG_HOP — topological sort để 1 pass duy nhất, đúng thứ tự phụ thuộc
        for (TaxReportItem item : topoSortTonghop(curCfg)) {
            TaxReportFormula formula = curCfg.formulaByItemId.get(item.getId());
            FinancialStatementRowDTO row = resultMap.get(rowKey(item));
            if (row == null) continue;
            row.setCurrentYearAmount(sumRefItems(formula, curCfg.linesByFormulaId, resultMap, r -> r.getCurrentYearAmount()));
            row.setPreviousYearAmount(sumRefItems(formula, curCfg.linesByFormulaId, resultMap, r -> r.getPreviousYearAmount()));
        }

        return new ArrayList<>(resultMap.values());
    }

    // =========================================================================
    // Load config chung (items, formulas, accounts)
    // =========================================================================

    private ReportConfig loadConfig(Long cid, String uid, String reportCode, Long sobId) {
        ReportStructure structure = loadReportStructure(cid, reportCode);
        if (structure == null) return null;
        AccountMapping mapping = resolveAccountMapping(cid, uid, sobId, structure.allLines());
        if (mapping.accountIdList().isEmpty()) return null;
        return buildReportConfig(structure, mapping);
    }

    private ReportStructure loadReportStructure(Long cid, String reportCode) {
        List<TaxReportItem> items = taxReportItemRepo
                .findByReportCodeAndCompanyIdOrderBySortOrderAsc(reportCode, cid);
        if (CollectionUtils.isEmpty(items)) return null;

        List<TaxReportFormula> formulas = taxReportFormulaRepo.findByReportCodeAndCompanyId(reportCode, cid);
        List<TaxReportFormulaLine> lines = taxReportFormulaLineRepo
                .findByReportCodeAndCompanyIdOrderBySortOrderAsc(reportCode, cid);

        Map<Long, List<TaxReportFormulaLine>> linesByFormulaId = lines.stream()
                .collect(Collectors.groupingBy(TaxReportFormulaLine::getFormulaId));

        Map<Long, TaxReportFormula> formulaByItemId = formulas.stream()
                .filter(f -> COL_AMOUNT.equals(f.getColumnType()))
                .collect(Collectors.toMap(TaxReportFormula::getItemId, f -> f, (a, b) -> a));

        return new ReportStructure(items, formulaByItemId, linesByFormulaId, lines);
    }

    private AccountMapping resolveAccountMapping(
            Long cid, String uid, Long sobId, List<TaxReportFormulaLine> lines) {
        List<ErpAccountDTO> allAccounts = erpMdModuleService.listAccountBySobId(cid, uid, sobId);
        if (CollectionUtils.isEmpty(allAccounts)) {
            return AccountMapping.empty();
        }
        Map<String, Long> codeToIdMap = allAccounts.stream()
                .filter(a -> a.getAccountCode() != null)
                .collect(Collectors.toMap(a -> a.getAccountCode().trim(), ErpAccountDTO::getId, (a, b) -> a));
        // id → accountCode: dùng để xác định tính chất tài khoản khi hiển thị số dư
        Map<Long, String> idToCodeMap = allAccounts.stream()
                .filter(a -> a.getId() != null && a.getAccountCode() != null)
                .collect(Collectors.toMap(ErpAccountDTO::getId, a -> a.getAccountCode().trim(), (a, b) -> a));

        Set<Long> allAccountIds = lines.stream()
                .filter(l -> !CollectionUtils.isEmpty(l.getAccountCodes()))
                .flatMap(l -> l.getAccountCodes().stream())
                .filter(Objects::nonNull)
                .map(code -> codeToIdMap.get(code.trim()))
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        return new AccountMapping(codeToIdMap, idToCodeMap, new ArrayList<>(allAccountIds));
    }

    private ReportConfig buildReportConfig(ReportStructure structure, AccountMapping mapping) {
        return new ReportConfig(
                structure.items(),
                structure.formulaByItemId(),
                structure.linesByFormulaId(),
                mapping.codeToIdMap(),
                mapping.idToCodeMap(),
                mapping.accountIdList());
    }

    private record AccountMapping(
            Map<String, Long> codeToIdMap,
            Map<Long, String> idToCodeMap,
            List<Long> accountIdList) {
        private static AccountMapping empty() {
            return new AccountMapping(Collections.emptyMap(), Collections.emptyMap(), Collections.emptyList());
        }
    }

    private record ReportStructure(
            List<TaxReportItem> items,
            Map<Long, TaxReportFormula> formulaByItemId,
            Map<Long, List<TaxReportFormulaLine>> linesByFormulaId,
            List<TaxReportFormulaLine> allLines) {}

    private record ReportConfig(
            List<TaxReportItem> items,
            Map<Long, TaxReportFormula> formulaByItemId,
            Map<Long, List<TaxReportFormulaLine>> linesByFormulaId,
            Map<String, Long> codeToIdMap,
            Map<Long, String> idToCodeMap,
            List<Long> accountIdList) {}


    // ── Tính giá trị 1 cột từ formula CHI_TIET ───────────────────────────────
    private BigDecimal evalFormula(
            TaxReportFormula formula,
            Map<Long, List<TaxReportFormulaLine>> linesByFormulaId,
            Map<Long, BigDecimal> openingMap,
            Map<Long, BigDecimal> closingMap,
            ReportDetailsIndex details,
            Map<String, Long> codeToIdMap) {

        if (formula == null) return BigDecimal.ZERO;
        List<TaxReportFormulaLine> fLines = linesByFormulaId.getOrDefault(formula.getId(), Collections.emptyList());
        if (CollectionUtils.isEmpty(fLines)) return BigDecimal.ZERO;

        BigDecimal total = BigDecimal.ZERO;
        for (TaxReportFormulaLine fl : fLines) {
            if (CollectionUtils.isEmpty(fl.getAccountCodes())) continue;

            List<Long> offsetAccountIds = CollectionUtils.isEmpty(fl.getOffsetAccountCodes())
                    ? Collections.emptyList()
                    : fl.getOffsetAccountCodes().stream()
                            .filter(Objects::nonNull)
                            .map(c -> codeToIdMap.get(c.trim()))
                            .filter(Objects::nonNull)
                            .collect(Collectors.toList());

            BigDecimal lineValue = BigDecimal.ZERO;
            for (String code : fl.getAccountCodes()) {
                if (code == null) continue;
                Long accountId = codeToIdMap.get(code.trim());
                if (accountId == null) continue;
                lineValue = lineValue.add(computeSymbol(
                        fl.getFormulaSymbol(), accountId,
                        offsetAccountIds, fl.getTransactionTypeIds(),
                        openingMap, closingMap, details));
            }

            total = isPlusOperation(fl.getOperation()) ? total.add(lineValue) : total.subtract(lineValue);
        }
        return total;
    }

    private BigDecimal computeSymbol(
            String symbol, Long accountId,
            List<Long> offsetAccountIds, List<Long> transactionTypeIds,
            Map<Long, BigDecimal> openingMap,
            Map<Long, BigDecimal> closingMap,
            ReportDetailsIndex details) {

        String sym = symbol != null ? symbol.trim() : "";
        if (FormulaSymbol.SDDK.getCode().equals(sym)) {
            return openingMap.getOrDefault(accountId, BigDecimal.ZERO);
        }
        if (FormulaSymbol.SDCK.getCode().equals(sym)) {
            return closingMap.getOrDefault(accountId, BigDecimal.ZERO);
        }
        if (FormulaSymbol.PSNO.getCode().equals(sym)) {
            return details.sum(accountId, offsetAccountIds, transactionTypeIds, true);
        }
        if (FormulaSymbol.PSCO.getCode().equals(sym)) {
            return details.sum(accountId, offsetAccountIds, transactionTypeIds, false);
        }
        return BigDecimal.ZERO;
    }

    private BigDecimal sumDetails(
            List<DetailAccountDTO> details,
            Long accountId, List<Long> offsetAccountIds, List<Long> transactionTypeIds,
            boolean isDebitSide) {

        BigDecimal sum = BigDecimal.ZERO;
        for (DetailAccountDTO d : details) {
            boolean match = isDebitSide
                    ? accountId.equals(d.getDebitAccountId())
                    : accountId.equals(d.getCreditAccountId());
            if (!match) continue;

            if (!CollectionUtils.isEmpty(offsetAccountIds)) {
                Long otherSide = isDebitSide ? d.getCreditAccountId() : d.getDebitAccountId();
                if (!offsetAccountIds.contains(otherSide)) continue;
            }

            if (!CollectionUtils.isEmpty(transactionTypeIds)
                    && !transactionTypeIds.contains(d.getTransactionTypeId())) continue;

            BigDecimal amount = d.getLocalAmount() != null ? d.getLocalAmount().abs() : BigDecimal.ZERO;
            if (Constants.TRANSACTION_POSTING_TYPE.negative.v().equals(d.getPostingType())) {
                amount = amount.negate();
            }
            sum = sum.add(amount);
        }
        return sum;
    }

    // ── Key dùng cho resultMap ────────────────────────────────────────────────
    /** A request-local index avoids rescanning every transaction for each formula line. */
    private final class ReportDetailsIndex {
        private final Map<Long, List<DetailAccountDTO>> debit = new HashMap<>();
        private final Map<Long, List<DetailAccountDTO>> credit = new HashMap<>();
        private final Map<DetailSumKey, BigDecimal> sums = new HashMap<>();

        private ReportDetailsIndex(List<DetailAccountDTO> details) {
            for (DetailAccountDTO detail : details) {
                if (detail.getDebitAccountId() != null) {
                    debit.computeIfAbsent(detail.getDebitAccountId(), id -> new ArrayList<>()).add(detail);
                }
                if (detail.getCreditAccountId() != null) {
                    credit.computeIfAbsent(detail.getCreditAccountId(), id -> new ArrayList<>()).add(detail);
                }
            }
        }

        private BigDecimal sum(Long accountId, List<Long> offsets, List<Long> types, boolean debitSide) {
            DetailSumKey key = new DetailSumKey(accountId, copyFilter(offsets), copyFilter(types), debitSide);
            return sums.computeIfAbsent(key, k -> sumDetails(
                    (debitSide ? debit : credit).getOrDefault(accountId, Collections.emptyList()),
                    accountId, k.offsets, k.types, debitSide));
        }

        private List<Long> copyFilter(List<Long> values) {
            return CollectionUtils.isEmpty(values) ? Collections.emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(values));
        }
    }

    private record DetailSumKey(Long accountId, List<Long> offsets, List<Long> types, boolean debitSide) {}

    private String rowKey(TaxReportItem item) {
        return (item.getItemCode() != null && !item.getItemCode().isBlank())
                ? item.getItemCode().trim()
                : "__NULL__" + item.getId();
    }

    private List<TaxReportItem> topoSortTonghop(ReportConfig cfg) {
        Map<String, TaxReportItem> itemByCode = new LinkedHashMap<>();
        for (TaxReportItem item : cfg.items) {
            // TONG_HOP phải có itemCode để refItemCode trỏ vào được
            if (TONG_HOP.equals(item.getItemType()) && item.getItemCode() != null && !item.getItemCode().isBlank())
                itemByCode.put(item.getItemCode().trim(), item);
        }
        Set<String> tonghopCodes = itemByCode.keySet();

        Map<String, List<String>> dependents = new HashMap<>();
        Map<String, Integer> inDegree = new HashMap<>();
        for (String code : tonghopCodes) {
            dependents.put(code, new ArrayList<>());
            inDegree.put(code, 0);
        }

        for (Map.Entry<String, TaxReportItem> entry : itemByCode.entrySet()) {
            String code = entry.getKey();
            TaxReportFormula formula = cfg.formulaByItemId.get(entry.getValue().getId());
            if (formula == null) continue;
            for (TaxReportFormulaLine fl : cfg.linesByFormulaId.getOrDefault(formula.getId(), Collections.emptyList())) {
                String dep = fl.getRefItemCode() != null ? fl.getRefItemCode().trim() : null;
                if (dep != null && tonghopCodes.contains(dep)) {
                    dependents.get(dep).add(code);
                    inDegree.merge(code, 1, Integer::sum);
                }
            }
        }

        Queue<String> queue = new ArrayDeque<>();
        inDegree.forEach((code, deg) -> { if (deg == 0) queue.offer(code); });

        List<TaxReportItem> sorted = new ArrayList<>();
        while (!queue.isEmpty()) {
            String code = queue.poll();
            sorted.add(itemByCode.get(code));
            dependents.get(code).forEach(dep -> {
                if (inDegree.merge(dep, -1, Integer::sum) == 0) queue.offer(dep);
            });
        }
        return sorted;
    }

    private BigDecimal sumRefItems(
            TaxReportFormula formula,
            Map<Long, List<TaxReportFormulaLine>> linesByFormulaId,
            Map<String, FinancialStatementRowDTO> resultMap,
            Function<FinancialStatementRowDTO, BigDecimal> getter) {

        if (formula == null) return BigDecimal.ZERO;
        List<TaxReportFormulaLine> fLines = linesByFormulaId.getOrDefault(formula.getId(), Collections.emptyList());

        BigDecimal total = BigDecimal.ZERO;
        for (TaxReportFormulaLine fl : fLines) {
            if (fl.getRefItemCode() == null || fl.getRefItemCode().isBlank()) continue;
            try {
                String refItemCode = fl.getRefItemCode().trim();
                FinancialStatementRowDTO refRow = resultMap.get(refItemCode);
                if (refRow == null) continue;
                BigDecimal val = getter.apply(refRow);
                if (val == null) val = BigDecimal.ZERO;
                total = isPlusOperation(fl.getOperation()) ? total.add(val) : total.subtract(val);
            } catch (NumberFormatException ignored) { }
        }
        return total;
    }

    private boolean isPlusOperation(String operation) {
        if (operation == null) {
            return true;
        }
        return !"-".equals(operation.trim());
    }

    // ── Helper: filter bỏ chứng từ đã hủy ───────────────────────────────────
    private List<DetailAccountDTO> filterValidHeaders(Long cid, List<DetailAccountDTO> details) {
        if (CollectionUtils.isEmpty(details)) return Collections.emptyList();

        // 1. Lọc GL header
        List<Long> headerIds = details.stream()
                .map(DetailAccountDTO::getTransHeaderId)
                .distinct().toList();
        Set<Long> canCancelIds = glTransHeaderRepo
                .findByIdInAndCancelStatusInAndStatus(
                        headerIds,
                        List.of(Constants.CANCEL_STATUS_OPEN,Constants.CANCEL_STATUS_CANCEL),
                        Constants.STATUS_ACTIVE)
                .stream().map(GlTransHeader::getId)
                .collect(Collectors.toSet());
        return details.stream()
                .filter(d -> !canCancelIds.contains(d.getTransHeaderId()))
                .toList();
    }

    private PeriodDTO findPeriodById(List<PeriodDTO> allPeriods, Long periodId, String fieldName) {
        return allPeriods.stream()
                .filter(p -> p.getId().equals(periodId))
                .findFirst()
                .orElseThrow(() -> new BusinessException(errorMessage("period-not-found-for-field", fieldName, periodId)));
    }

    /**
     * Computes direct account balances for configured financial statement formulas.
     * Mirrors the original trial-balance API with an explicit accountIds filter: no child rollup.
     * History supplies opening balances only; eligible offsetting details supply period movements.
     */
    private record FinancialStatementYearData(
            Map<Long, BigDecimal> opening, Map<Long, BigDecimal> closing,
            List<DetailAccountDTO> formulaDetails) {
        private static FinancialStatementYearData empty() {
            return new FinancialStatementYearData(new HashMap<>(), new HashMap<>(), Collections.emptyList());
        }
    }

    private FinancialStatementYearData computeFinancialStatementYear(
            Long cid, String uid, PeriodDTO fromPeriod, PeriodDTO toPeriod, ReportConfig cfg,
            List<PeriodDTO> allPeriods) {
        long started = System.nanoTime();
        FinancialStatementPeriodData periodData = loadFinancialStatementPeriodData(
                cid, fromPeriod, toPeriod, cfg.accountIdList);
        Map<Long, AccountTrialBalanceDTO> balances = computeFinancialStatementBalances(
                cid, uid, fromPeriod, toPeriod, cfg.accountIdList, periodData, allPeriods);
        Map<Long, BigDecimal> opening = new HashMap<>();
        Map<Long, BigDecimal> closing = new HashMap<>();
        for (Long accountId : cfg.accountIdList) {
            AccountTrialBalanceDTO dto = balances.get(accountId);
            if (dto != null) {
                char nature = resolveNature(accountId, cfg.idToCodeMap);
                opening.put(accountId, displayBalance(nature, dto.getPtdDebitAmount(), dto.getPtdCreditAmount().abs()));
                closing.put(accountId, displayBalance(nature, dto.getEndDebitAmount(), dto.getEndCreditAmount().abs()));
            }
        }
        log.info("[BCTHTC-P1] Computed period {}..{}: accounts={}, totalMs={}",
                fromPeriod.getId(), toPeriod.getId(), balances.size(), elapsedMillis(started, System.nanoTime()));
        return new FinancialStatementYearData(opening, closing, periodData.formulaDetails);
    }

    private record FinancialStatementPeriodData(
            List<DetailAccountDTO> details, List<DetailAccountDTO> formulaDetails,
            Set<Long> validHeaderIds) {
        private static FinancialStatementPeriodData empty() {
            return new FinancialStatementPeriodData(Collections.emptyList(), Collections.emptyList(), Collections.emptySet());
        }
    }

    private FinancialStatementPeriodData loadFinancialStatementPeriodData(
            Long cid, PeriodDTO fromPeriod, PeriodDTO toPeriod, List<Long> accountIds) {
        if (accountIds.isEmpty()) return FinancialStatementPeriodData.empty();
        long started = System.nanoTime();
        List<FinancialStatementQueryRepo.Posting> postings = financialStatementQueryRepo.findPostings(
                cid, fromPeriod.getStartDate(), DateTimeUtils.getEndOfDate(toPeriod.getEndDate()), accountIds);
        long detailsLoaded = System.nanoTime();
        List<DetailAccountDTO> details = new ArrayList<>(postings.size());
        List<DetailAccountDTO> formulaDetails = new ArrayList<>(postings.size());
        Set<Long> validHeaderIds = new HashSet<>();
        for (FinancialStatementQueryRepo.Posting posting : postings) {
            DetailAccountDTO detail = new DetailAccountDTO();
            detail.setTransHeaderId(posting.getTransHeaderId());
            detail.setLocalAmount(posting.getLocalAmount());
            detail.setCreditAccountId(posting.getCreditAccountId());
            detail.setDebitAccountId(posting.getDebitAccountId());
            detail.setPostingType(posting.getPostingType());
            detail.setReferenceCreditId(posting.getReferenceCreditId());
            detail.setReferenceDebitId(posting.getReferenceDebitId());
            detail.setFuncId(posting.getFuncId());
            details.add(detail);
            boolean active = Constants.STATUS_ACTIVE.equals(posting.getHeaderStatus());
            Integer cancelStatus = posting.getCancelStatus();
            if (active && (Constants.CANCEL_STATUS_NORMAL.equals(cancelStatus)
                    || Constants.CANCEL_STATUS_ADJUSTED.equals(cancelStatus))) {
                validHeaderIds.add(posting.getTransHeaderId());
            }
            if (!(active && (Constants.CANCEL_STATUS_OPEN.equals(cancelStatus)
                    || Constants.CANCEL_STATUS_CANCEL.equals(cancelStatus)))) {
                formulaDetails.add(detail);
            }
        }
        log.info("[BCTHTC] Loaded period {}..{}: details={}, validHeaders={}, detailsMs={}, preparationMs={}",
                fromPeriod.getId(), toPeriod.getId(), details.size(), validHeaderIds.size(),
                elapsedMillis(started, detailsLoaded), elapsedMillis(detailsLoaded, System.nanoTime()));
        return new FinancialStatementPeriodData(details, formulaDetails, validHeaderIds);
    }

    private Map<Long, AccountTrialBalanceDTO> computeFinancialStatementBalances(
            Long cid, String uid, PeriodDTO fromPeriod, PeriodDTO toPeriod,
            List<Long> configuredAccountIds, FinancialStatementPeriodData periodData, List<PeriodDTO> allPeriods) {
        List<Long> accountIds = configuredAccountIds.stream().filter(Objects::nonNull).distinct().toList();
        if (accountIds.isEmpty()) return Collections.emptyMap();

        List<OffsettingAccountHistory> openingHistory = historyRepo
                .findByCompanyIdAndAccountIdInAndPeriodIdInAndStatus(
                        cid, accountIds, List.of(fromPeriod.getId()), Constants.ENTITY_ACTIVE);
        Map<Long, OffsettingAccountHistory> openingByAccount = openingHistory.stream()
                .collect(Collectors.toMap(OffsettingAccountHistory::getAccountId, h -> h, (a, b) -> a));

        List<Long> missingOpeningIds = accountIds.stream().filter(id -> !openingByAccount.containsKey(id)).toList();
        Map<Long, Instant> pastPeriodDates = missingOpeningIds.isEmpty() ? Collections.emptyMap()
                : allPeriods.stream()
                .filter(p -> p.getId() != null && p.getStartDate() != null
                        && p.getStartDate().isBefore(fromPeriod.getStartDate()))
                .collect(Collectors.toMap(PeriodDTO::getId, PeriodDTO::getStartDate, (a, b) -> a));
        Map<Long, OffsettingAccountHistory> nearestPast = new HashMap<>();
        if (!pastPeriodDates.isEmpty()) {
            List<OffsettingAccountHistory> pastHistory = historyRepo
                    .findByCompanyIdAndAccountIdInAndPeriodIdInAndStatus(
                            cid, missingOpeningIds, new ArrayList<>(pastPeriodDates.keySet()), Constants.ENTITY_ACTIVE);
            for (OffsettingAccountHistory history : pastHistory) {
                if (!pastPeriodDates.containsKey(history.getPeriodId())) continue;
                OffsettingAccountHistory previous = nearestPast.get(history.getAccountId());
                if (previous == null || pastPeriodDates.get(history.getPeriodId())
                        .isAfter(pastPeriodDates.get(previous.getPeriodId()))) {
                    nearestPast.put(history.getAccountId(), history);
                }
            }
        }

        List<DetailAccountDTO> details = periodData.details;
        Map<Long, BigDecimal> debitByAccount = new HashMap<>();
        Map<Long, BigDecimal> creditByAccount = new HashMap<>();
        if (!details.isEmpty()) {
            List<Long> headerIds = details.stream().map(DetailAccountDTO::getTransHeaderId)
                    .filter(Objects::nonNull).distinct().toList();
            Set<Long> validHeaderIds = periodData.validHeaderIds;
            List<Long> funcIds = details.stream().map(DetailAccountDTO::getFuncId)
                    .filter(Objects::nonNull).distinct().toList();
            Map<Long, FinancialStatementQueryRepo.HeaderState> arHeaders = funcIds.isEmpty() ? Collections.emptyMap()
                    : financialStatementQueryRepo.findArStates(cid, Constants.ENTITY_ACTIVE, funcIds)
                            .stream().collect(Collectors.toMap(FinancialStatementQueryRepo.HeaderState::getId, h -> h));
            Map<Long, FinancialStatementQueryRepo.HeaderState> apHeaders = funcIds.isEmpty() ? Collections.emptyMap()
                    : financialStatementQueryRepo.findApStates(cid, Constants.ENTITY_ACTIVE, funcIds)
                            .stream().collect(Collectors.toMap(FinancialStatementQueryRepo.HeaderState::getId, h -> h));
            Set<Long> referenceIds = new LinkedHashSet<>();
            for (DetailAccountDTO detail : details) {
                if (detail.getReferenceDebitId() != null) referenceIds.add(detail.getReferenceDebitId());
                if (detail.getReferenceCreditId() != null) referenceIds.add(detail.getReferenceCreditId());
            }
            List<GlTransDetails> sourceDetails = new ArrayList<>();
            if (!referenceIds.isEmpty()) {
                for (FinancialStatementQueryRepo.SourceDetail source : financialStatementQueryRepo.findSourceDetails(
                        cid, Constants.STATUS_ACTIVE, headerIds, new ArrayList<>(referenceIds))) {
                    GlTransDetails detail = new GlTransDetails();
                    detail.setId(source.getId());
                    detail.setReferenceItemId(source.getReferenceItemId());
                    detail.setRecordType(source.getRecordType());
                    detail.setLocalAmount(source.getLocalAmount());
                    sourceDetails.add(detail);
                }
            }
            Map<Long, Map<Integer, GlTransDetails>> referenceMap =
                    GlSignedAmountResolver.buildRefItemIdRecordTypeMap(sourceDetails);
            Map<Long, GlTransDetails> sourceById = GlSignedAmountResolver.buildGlDetailsByIdMap(sourceDetails);

            for (DetailAccountDTO detail : details) {
                if (!validHeaderIds.contains(detail.getTransHeaderId())) continue;
                Long funcId = detail.getFuncId();
                if (arHeaders.containsKey(funcId)) {
                    if (!Constants.CANCEL_STATUS_NORMAL.equals(arHeaders.get(funcId).getCancelStatus())) continue;
                } else if (apHeaders.containsKey(funcId)) {
                    if (!Constants.CANCEL_STATUS_NORMAL.equals(apHeaders.get(funcId).getCancelStatus())) continue;
                }
                BigDecimal amount = financialStatementSignedAmount(detail, referenceMap, sourceById);
                if (detail.getDebitAccountId() != null) {
                    debitByAccount.merge(detail.getDebitAccountId(), amount, BigDecimal::add);
                }
                if (detail.getCreditAccountId() != null) {
                    creditByAccount.merge(detail.getCreditAccountId(), amount, BigDecimal::add);
                }
            }
        }

        Map<Long, AccountTrialBalanceDTO> result = new HashMap<>();
        for (Long accountId : accountIds) {
            OffsettingAccountHistory openingRow = openingByAccount.get(accountId);
            OffsettingAccountHistory pastRow = nearestPast.get(accountId);
            BigDecimal opening = openingRow != null
                    ? financialStatementAmount(openingRow.getOpeningDebitBalance())
                            .subtract(financialStatementAmount(openingRow.getOpeningCreditBalance()))
                    : pastRow != null
                            ? financialStatementAmount(pastRow.getClosingDebitBalance())
                                    .subtract(financialStatementAmount(pastRow.getClosingCreditBalance()))
                            : BigDecimal.ZERO;
            BigDecimal debit = debitByAccount.getOrDefault(accountId, BigDecimal.ZERO);
            BigDecimal credit = creditByAccount.getOrDefault(accountId, BigDecimal.ZERO);
            // Preserve the original API's credit sign handling and VND rounding exactly.
            BigDecimal closing = opening.add(debit).add(credit.signum() > 0 ? credit.negate() : credit);
            AccountTrialBalanceDTO dto = new AccountTrialBalanceDTO();
            dto.setAccountId(accountId);
            dto.setPtdDebitAmount(ENumberUtils.roundUp(0, opening.max(BigDecimal.ZERO)));
            dto.setPtdCreditAmount(ENumberUtils.roundUp(0, opening.min(BigDecimal.ZERO)));
            dto.setEndDebitAmount(ENumberUtils.roundUp(0, closing.max(BigDecimal.ZERO)));
            dto.setEndCreditAmount(ENumberUtils.roundUp(0, closing.min(BigDecimal.ZERO)));
            result.put(accountId, dto);
        }
        return result;
    }

    private BigDecimal financialStatementSignedAmount(
            DetailAccountDTO detail, Map<Long, Map<Integer, GlTransDetails>> referenceMap,
            Map<Long, GlTransDetails> sourceById) {
        Integer postingType = detail.getPostingType();
        boolean negative = Constants.TRANSACTION_POSTING_TYPE.negative.v().equals(postingType);
        if (!negative && !Constants.TRANSACTION_POSTING_TYPE.common.v().equals(postingType)
                && !Constants.TRANSACTION_POSTING_TYPE.invert.v().equals(postingType)) {
            return BigDecimal.ZERO;
        }
        boolean reversed = GlSignedAmountResolver.resolvePair(referenceMap, sourceById,
                detail.getReferenceDebitId(), detail.getReferenceCreditId(), detail.getLocalAmount(), negative).reversed();
        BigDecimal magnitude = financialStatementAmount(detail.getLocalAmount()).abs();
        return reversed ? magnitude.negate() : magnitude;
    }

    private BigDecimal financialStatementAmount(BigDecimal amount) {
        return amount != null ? amount : BigDecimal.ZERO;
    }

    private long elapsedMillis(long started, long finished) {
        return (finished - started) / 1_000_000;
    }

    /** Displays debit/credit balances using the account's normal balance side. */
    private BigDecimal displayBalance(char nature, BigDecimal debit, BigDecimal credit) {
        BigDecimal d = debit  != null ? debit  : BigDecimal.ZERO;
        BigDecimal c = credit != null ? credit : BigDecimal.ZERO;
        return switch (nature) {
            case '1', '2', '6', '8' -> d.subtract(c);
            default                  -> c.subtract(d);   // 3,4,5,7 và fallback
        };
    }

    /** Lấy ký tự đầu của số hiệu tài khoản để xác định tính chất gốc. */
    private char resolveNature(Long accountId, Map<Long, String> idToCodeMap) {
        String code = idToCodeMap.get(accountId);
        return (code != null && !code.isEmpty()) ? code.charAt(0) : '3'; // fallback: Có
    }
}
