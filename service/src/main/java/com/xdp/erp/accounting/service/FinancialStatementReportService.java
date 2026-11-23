package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.FinancialStatementRowDTO;
import com.xdp.erp.accounting.dto.OffsettingAccountBalanceSummaryDTO;
import com.xdp.erp.accounting.dto.reportDetailAccount.DetailAccountDTO;
import com.xdp.erp.accounting.model.GlTransHeader;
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
import com.xdp.md.sdk.dto.erp.ExtendPeriodDTO;
import com.xdp.md.sdk.dto.erp.PeriodDTO;
import lombok.RequiredArgsConstructor;
import org.apache.commons.collections.CollectionUtils;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.stream.Collectors;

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
    private final OffsettingItemRepo offsettingItemRepo;
    private final GlTransHeaderRepo glTransHeaderRepo;
    private final ArTransHeaderRepo arTransHeaderRepo;
    private final ApTransHeaderRepo apTransHeaderRepo;
    private final ErpMdModuleService erpMdModuleService;

    // =========================================================================
    // API 1 — tự động tính năm trước từ fiscal year
    // =========================================================================

    public List<FinancialStatementRowDTO> getReport(
            Long cid, String uid,
            String reportCode,
            Long fromPeriodId, Long toPeriodId,
            Long sobId) {

        ReportConfig cfg = loadConfig(cid, uid, reportCode, sobId);
        if (cfg == null) return Collections.emptyList();

        List<ExtendPeriodDTO> allPeriods = erpMdModuleService.getAllPeriod(cid, uid);

        ExtendPeriodDTO fromPeriod = findPeriodById(allPeriods, fromPeriodId, "fromPeriodId");
        ExtendPeriodDTO toPeriod   = findPeriodById(allPeriods, toPeriodId,   "toPeriodId");

        // ── Năm trước: toàn bộ kỳ của fiscal year liền trước ─────────────────
        Long currentFiscalYearId = fromPeriod.getFiscalYearId();
        ExtendPeriodDTO firstPeriodCurrentYear = allPeriods.stream()
                .filter(p -> currentFiscalYearId.equals(p.getFiscalYearId()))
                .min(Comparator.comparing(ExtendPeriodDTO::getStartDate))
                .orElseThrow(() -> new BusinessException(Constants.ValidationCode.first_period_of_fiscal_year_not_found));

        Long prevFiscalYearId = allPeriods.stream()
                .filter(p -> p.getEndDate() != null
                        && p.getStartDate() != null
                        && p.getEndDate().isBefore(firstPeriodCurrentYear.getStartDate()))
                .max(Comparator.comparing(ExtendPeriodDTO::getEndDate))
                .map(ExtendPeriodDTO::getFiscalYearId)
                .orElse(null);

        ExtendPeriodDTO prevFromPeriod = null;
        ExtendPeriodDTO prevToPeriod   = null;

        if (prevFiscalYearId != null) {
            List<ExtendPeriodDTO> prevYearPeriods = allPeriods.stream()
                    .filter(p -> prevFiscalYearId.equals(p.getFiscalYearId()))
                    .toList();
            prevFromPeriod = prevYearPeriods.stream()
                    .min(Comparator.comparing(ExtendPeriodDTO::getStartDate)).orElse(null);
            prevToPeriod   = prevYearPeriods.stream()
                    .max(Comparator.comparing(ExtendPeriodDTO::getEndDate)).orElse(null);
        }

        return computeRows(cid, uid, cfg, fromPeriod, toPeriod, prevFromPeriod, prevToPeriod);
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
                reportRequest.getSobId());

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

        ReportConfig cfg = loadConfig(cid, uid, reportCode, sobId);
        if (cfg == null) return Collections.emptyList();

        List<ExtendPeriodDTO> allPeriods = erpMdModuleService.getAllPeriod(cid, uid);

        ExtendPeriodDTO fromPeriod     = (fromPeriodId     != null && toPeriodId     != null) ? findPeriodById(allPeriods, fromPeriodId,     "fromPeriodId")     : null;
        ExtendPeriodDTO toPeriod       = (fromPeriodId     != null && toPeriodId     != null) ? findPeriodById(allPeriods, toPeriodId,       "toPeriodId")       : null;
        ExtendPeriodDTO prevFromPeriod = (prevFromPeriodId != null && prevToPeriodId != null) ? findPeriodById(allPeriods, prevFromPeriodId, "prevFromPeriodId") : null;
        ExtendPeriodDTO prevToPeriod   = (prevFromPeriodId != null && prevToPeriodId != null) ? findPeriodById(allPeriods, prevToPeriodId,   "prevToPeriodId")   : null;

        return computeRows(cid, uid, cfg, fromPeriod, toPeriod, prevFromPeriod, prevToPeriod);
    }

    // =========================================================================
    // Core: tính toán rows từ 2 khoảng kỳ đã biết
    // =========================================================================

    private List<FinancialStatementRowDTO> computeRows(
            Long cid, String uid,
            ReportConfig cfg,
            ExtendPeriodDTO fromPeriod,     ExtendPeriodDTO toPeriod,
            ExtendPeriodDTO prevFromPeriod, ExtendPeriodDTO prevToPeriod) {

        final boolean hasCurrent = fromPeriod != null && toPeriod != null;
        final boolean hasPrev    = prevFromPeriod != null && prevToPeriod != null;

        // Current period range: opening của fromPeriod, closing của toPeriod
        // Hiển thị theo tính chất tài khoản (đồng nhất với computeClosing() ở job):
        //   đầu '1','2','6','8' → debit - credit;  đầu '3','4','5','7' → credit - debit
        Map<Long, BigDecimal> currentOpeningMap = new HashMap<>();
        Map<Long, BigDecimal> currentClosingMap = new HashMap<>();
        if (hasCurrent) {
            List<Long> currentPeriodIds = erpMdModuleService
                    .getBetweenPeriod(cid, uid, fromPeriod.getStartDate(), DateTimeUtils.getEndOfDate(toPeriod.getEndDate())).stream()
                    .sorted(Comparator.comparing(PeriodDTO::getStartDate))
                    .map(PeriodDTO::getId)
                    .collect(Collectors.toList());
            List<OffsettingAccountBalanceSummaryDTO> currentSummaries =
                    historyQueryService.getBalanceByPeriodRange(
                            cid, uid, cfg.accountIdList, currentPeriodIds);
            for (OffsettingAccountBalanceSummaryDTO s : currentSummaries) {
                char nature = resolveNature(s.getAccountId(), cfg.idToCodeMap);
                currentOpeningMap.put(s.getAccountId(),
                        displayBalance(nature, s.getOpeningDebitBalance(), s.getOpeningCreditBalance()));
                currentClosingMap.put(s.getAccountId(),
                        displayBalance(nature, s.getClosingDebitBalance(), s.getClosingCreditBalance()));
            }
        }

        // Previous period range: opening của prevFromPeriod, closing của prevToPeriod
        Map<Long, BigDecimal> prevOpeningMap = new HashMap<>();
        Map<Long, BigDecimal> prevClosingMap = new HashMap<>();
        if (hasPrev) {
            List<Long> prevPeriodIds = erpMdModuleService
                    .getBetweenPeriod(cid, uid, prevFromPeriod.getStartDate(), DateTimeUtils.getEndOfDate(prevToPeriod.getEndDate())).stream()
                    .sorted(Comparator.comparing(PeriodDTO::getStartDate))
                    .map(PeriodDTO::getId)
                    .collect(Collectors.toList());
            List<OffsettingAccountBalanceSummaryDTO> prevSummaries =
                    historyQueryService.getBalanceByPeriodRange(
                            cid, uid, cfg.accountIdList, prevPeriodIds);
            for (OffsettingAccountBalanceSummaryDTO s : prevSummaries) {
                char nature = resolveNature(s.getAccountId(), cfg.idToCodeMap);
                prevOpeningMap.put(s.getAccountId(),
                        displayBalance(nature, s.getOpeningDebitBalance(), s.getOpeningCreditBalance()));
                prevClosingMap.put(s.getAccountId(),
                        displayBalance(nature, s.getClosingDebitBalance(), s.getClosingCreditBalance()));
            }
        }

        // Transaction details
        List<DetailAccountDTO> currentDetails = hasCurrent
                ? filterValidHeaders(cid, offsettingItemRepo.findForReportDetailInAccount(
                        cid, fromPeriod.getStartDate(), DateTimeUtils.getEndOfDate(toPeriod.getEndDate()), cfg.accountIdList))
                : Collections.emptyList();
        List<DetailAccountDTO> prevDetails = hasPrev
                ? filterValidHeaders(cid, offsettingItemRepo.findForReportDetailInAccount(
                        cid, prevFromPeriod.getStartDate(), DateTimeUtils.getEndOfDate(prevToPeriod.getEndDate()), cfg.accountIdList))
                : Collections.emptyList();

        final Map<Long, BigDecimal> finalCurrentOpeningMap = currentOpeningMap;
        final Map<Long, BigDecimal> finalPrevOpeningMap    = prevOpeningMap;
        final Map<Long, BigDecimal> finalCurrentClosingMap = currentClosingMap;
        final Map<Long, BigDecimal> finalPrevClosingMap    = prevClosingMap;
        final List<DetailAccountDTO> finalPrevDetails      = prevDetails;

        Map<String, FinancialStatementRowDTO> resultMap = new LinkedHashMap<>();

        // Pass 1: CHI_TIET
        for (TaxReportItem item : cfg.items) {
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
                TaxReportFormula formula = cfg.formulaByItemId.get(item.getId());

                row.setCurrentYearAmount(hasCurrent
                        ? evalFormula(formula, cfg.linesByFormulaId, finalCurrentOpeningMap, finalCurrentClosingMap, currentDetails, cfg.codeToIdMap)
                        : BigDecimal.ZERO);
                row.setPreviousYearAmount(hasPrev
                        ? evalFormula(formula, cfg.linesByFormulaId, finalPrevOpeningMap, finalPrevClosingMap, finalPrevDetails, cfg.codeToIdMap)
                        : BigDecimal.ZERO);
            }

            resultMap.put(rowKey(item), row);
        }

        // Pass 2: TONG_HOP — topological sort để 1 pass duy nhất, đúng thứ tự phụ thuộc
        for (TaxReportItem item : topoSortTonghop(cfg)) {
            TaxReportFormula formula = cfg.formulaByItemId.get(item.getId());
            FinancialStatementRowDTO row = resultMap.get(rowKey(item));
            if (row == null) continue;
            row.setCurrentYearAmount(sumRefItems(formula, cfg.linesByFormulaId, resultMap, r -> r.getCurrentYearAmount()));
            row.setPreviousYearAmount(sumRefItems(formula, cfg.linesByFormulaId, resultMap, r -> r.getPreviousYearAmount()));
        }

        return new ArrayList<>(resultMap.values());
    }

    // =========================================================================
    // Load config chung (items, formulas, accounts)
    // =========================================================================

    private ReportConfig loadConfig(Long cid, String uid, String reportCode, Long sobId) {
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

        List<ErpAccountDTO> allAccounts = erpMdModuleService.listAccountBySobId(cid, uid, sobId);
        Map<String, Long> codeToIdMap = allAccounts.stream()
                .filter(a -> a.getAccountCode() != null)
                .collect(Collectors.toMap(ErpAccountDTO::getAccountCode, ErpAccountDTO::getId, (a, b) -> a));
        // id → accountCode: dùng để xác định tính chất tài khoản khi hiển thị số dư
        Map<Long, String> idToCodeMap = allAccounts.stream()
                .filter(a -> a.getId() != null && a.getAccountCode() != null)
                .collect(Collectors.toMap(ErpAccountDTO::getId, ErpAccountDTO::getAccountCode, (a, b) -> a));

        Set<Long> allAccountIds = lines.stream()
                .filter(l -> !CollectionUtils.isEmpty(l.getAccountCodes()))
                .flatMap(l -> l.getAccountCodes().stream())
                .filter(Objects::nonNull)
                .map(codeToIdMap::get)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        if (allAccountIds.isEmpty()) return null;

        return new ReportConfig(items, formulaByItemId, linesByFormulaId, codeToIdMap, idToCodeMap,
                new ArrayList<>(allAccountIds));
    }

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
            List<DetailAccountDTO> details,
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
                            .map(codeToIdMap::get)
                            .filter(Objects::nonNull)
                            .collect(Collectors.toList());

            BigDecimal lineValue = BigDecimal.ZERO;
            for (String code : fl.getAccountCodes()) {
                Long accountId = codeToIdMap.get(code);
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
            List<DetailAccountDTO> details) {

        String sym = symbol != null ? symbol.trim() : "";
        if (FormulaSymbol.SDDK.getCode().equals(sym)) {
            return openingMap.getOrDefault(accountId, BigDecimal.ZERO);
        }
        if (FormulaSymbol.SDCK.getCode().equals(sym)) {
            return closingMap.getOrDefault(accountId, BigDecimal.ZERO);
        }
        if (FormulaSymbol.PSNO.getCode().equals(sym)) {
            return sumDetails(details, accountId, offsetAccountIds, transactionTypeIds, true);
        }
        if (FormulaSymbol.PSCO.getCode().equals(sym)) {
            return sumDetails(details, accountId, offsetAccountIds, transactionTypeIds, false);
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

    private ExtendPeriodDTO findPeriodById(List<ExtendPeriodDTO> allPeriods, Long periodId, String fieldName) {
        return allPeriods.stream()
                .filter(p -> p.getId().equals(periodId))
                .findFirst()
                .orElseThrow(() -> new BusinessException(errorMessage("period-not-found-for-field", fieldName, periodId)));
    }

    /**
     * Tính số dư hiển thị theo tính chất gốc của tài khoản — đồng nhất với computeClosing() ở job.
     * Nhóm Nợ (1,2,6,8): debit - credit  → dương = số dư Nợ, âm = số dư Có.
     * Nhóm Có (3,4,5,7): credit - debit  → dương = số dư Có, âm = số dư Nợ.
     */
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
