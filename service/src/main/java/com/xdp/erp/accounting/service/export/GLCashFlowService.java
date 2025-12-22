package com.xdp.erp.accounting.service.export;

import com.xdp.document.utils.Constants;
import com.xdp.erp.accounting.dto.ReportProfitAnalysisReqDTO;
import com.xdp.erp.accounting.dto.reportCashFlow.ReportCashFlowDTO;
import com.xdp.erp.accounting.model.GlTransHeader;
import com.xdp.erp.accounting.process.ExcelHeader;
import com.xdp.erp.accounting.process.ExcelRow;
import com.xdp.erp.accounting.repo.GlTransHeaderRepo;
import com.xdp.erp.accounting.request.export.GLReportRequest;
import com.xdp.erp.accounting.service.CoElementService;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.erp.accounting.service.ReportCashFlowService;
import com.xdp.erp.accounting.utils.CommonUtils;
import com.xdp.erp.accounting.utils.ConstantsAccounting;
import com.xdp.erp.accounting.utils.DateTimeUtils;
import com.xdp.erp.accounting.utils.excel_helper.*;
import com.xdp.erp.accounting.utils.excel_helper.dto.ExcelHeaderChildDTO;
import com.xdp.erp.accounting.utils.excel_helper.dto.ExcelHeaderDTO;
import com.xdp.erp.accounting.utils.excel_helper.dto.ExcelRowDTO;
import com.xdp.erp.accounting.utils.excel_helper.dto.ExcelStyleDTO;
import com.xdp.erp.inv.share.dto.response.ReportProfitAnalysisResp;
import com.xdp.erp.md.share.dto.*;
import com.xdp.fm.sdk.dto.other.UnitDTO;
import com.xdp.lib.exceptions.BusinessException;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class GLCashFlowService {

    ReportCashFlowService reportCashFlowService;
    ErpMdModuleService erpMdModuleService;
    GlTransHeaderRepo glTransHeaderRepo;
    CoElementService coElementService;

    /**
     * Báo cáo lưu chuyển tiền tệ phương pháp trực tiếp
     * Báo cáo lưu chuyển tiền tệ phương pháp gián tiếp
     */
    public ResponseEntity<?> exportDataReportCashFlow(Long cid, String uid, MultipartFile file, String jsonData) throws Exception {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException("not-input");
        }

        GLReportRequest reportRequest = convertJsonToDTO(jsonData);

        List<ReportCashFlowDTO> reportDTOs = reportCashFlowService.reportCashFlowService(
                cid, uid,
                reportRequest.getReportId(),
                reportRequest.getThisFiscalYearId(),
                reportRequest.getFromPeriodThisYear(),
                reportRequest.getToPeriodThisYear(),
                reportRequest.getPrevFiscalYearId(),
                reportRequest.getFromPeriodPrevYear(),
                reportRequest.getToPeriodPrevYear()
        );

        if (ObjectUtils.isEmpty(reportDTOs)) {
            throw new BusinessException("common.export.not_found.data");
        }

        List<ReportCashFlowDTO> newReportDTOs = new ArrayList<>();
        for (ReportCashFlowDTO dto : reportDTOs) {
            flatDataReportCashFlowDTO(dto, newReportDTOs);
        }

        // Sap xep theo thu tu So truoc Chu sau, theo dinh dang tang dan
        CommonUtils.sortListByField(newReportDTOs, ReportCashFlowDTO::getCriteriaCode, true);

        // Custom style field row
        List<ExcelRowDTO> excelRowDTOs = List.of(
                new ExcelRowDTO("criteriaName", new ExcelStyleDTO(Constants.ALIGN_LEFT_KEY, 0)),
                new ExcelRowDTO("criteriaCode", new ExcelStyleDTO(Constants.ALIGN_LEFT_KEY, 0)),
                new ExcelRowDTO("criteriaDisclosure", new ExcelStyleDTO(Constants.ALIGN_LEFT_KEY, 0)),
                new ExcelRowDTO("totalThisYear", new ExcelStyleDTO(Constants.ALIGN_RIGHT_KEY, 0)),
                new ExcelRowDTO("totalPreviousYear", new ExcelStyleDTO(Constants.ALIGN_RIGHT_KEY, 0))
        );

        AtomicReference<Double> lengthTotalThisYear = new AtomicReference<>(Constants.DEFAULT_COLUMN_WIDTH);
        AtomicReference<Double> lengthTotalPreviousYear = new AtomicReference<>(Constants.DEFAULT_COLUMN_WIDTH);

        AtomicInteger rowIndex = new AtomicInteger(1);
        List<ExcelRow> excelRows = newReportDTOs
                .stream()
                .map(dto -> {
                    BigDecimal totalThisYear = dto.getTotalThisYear();
                    String valueTotalThisYear = ExcelUtils.formatAmountWithParentheses1(totalThisYear);

                    BigDecimal totalPreviousYear = dto.getTotalPreviousYear();
                    String valueTotalPreviousYear = ExcelUtils.formatAmountWithParentheses1(totalPreviousYear);

                    Map<String, Object> rowData = new LinkedHashMap<>();
                    rowData.put("criteriaCode", dto.getCriteriaCode());
                    rowData.put("criteriaName", dto.getCriteriaName());
                    rowData.put("criteriaDisclosure", dto.getCriteriaDisclosure());

                    rowData.put("totalThisYear", ObjectUtils.isNotEmpty(totalThisYear) && !ExcelUtils.shouldDisplayBlank(totalThisYear) ? totalThisYear.abs() : null);
                    rowData.put("totalPreviousYear", ObjectUtils.isNotEmpty(totalPreviousYear) && !ExcelUtils.shouldDisplayBlank(totalPreviousYear) ? totalPreviousYear.abs() : null);

                    lengthTotalThisYear.updateAndGet(v -> Math.max(v, valueTotalThisYear.length()));
                    lengthTotalPreviousYear.updateAndGet(v -> Math.max(v, valueTotalPreviousYear.length()));

                    List<String> fontStyles = new ArrayList<>();
                    if (dto.getIsBold() != null && dto.getIsBold()) {
                        fontStyles.add(Constants.BOLD_STYLE_KEY);
                    }
                    if (dto.getIsItalic() != null && dto.getIsItalic()) {
                        fontStyles.add(Constants.ITALIC_STYLE_KEY);
                    }
                    Map<String, Object> styleCustomMap = ExcelUtils.customFontStyles(fontStyles, excelRowDTOs);

                    ExcelRow excelRow = new ExcelRow();
                    excelRow.setStyle(styleCustomMap);
                    excelRow.setData(rowData);

                    return excelRow;
                })
                .collect(Collectors.toList());

        // Style Width Header
        Map<String, Object> styleWidthRow = new LinkedHashMap<>();
        styleWidthRow.put("criteriaName", 40D);
        styleWidthRow.put("totalThisYear", lengthTotalThisYear.get());
        styleWidthRow.put("totalPreviousYear", lengthTotalPreviousYear.get());

        List<ExcelHeader> excelHeaders = renderExcelHeaderReportCashFlow(styleWidthRow);

        Map<String, Object> listDataFieldsTemplate = new HashMap<>();

        FiscalYearDTO fiscalYearDTO = erpMdModuleService.getFiscalYearDTO(cid, uid, reportRequest.getThisFiscalYearId());

        Map<String, Object> companyCodeDTO = erpMdModuleService.getCompanyById(cid, uid);
        String companyName = "", companyAddress = "", currencyName = "";

        if (companyCodeDTO != null) {
//            CurrencyDTO currencyDTO = erpMdModuleService.findCurrencyDTOById(cid, uid, (Long) companyCodeDTO.get("localCurrencyId"));
            UnitDTO unitDTO = erpMdModuleService.getUnitById(cid, uid, (Long) companyCodeDTO.get("localCurrencyId"));            companyName = (companyCodeDTO.get("companyName") == null) ? "" : (String) companyCodeDTO.get("companyName");
            companyAddress = (companyCodeDTO.get("address") == null) ? "" : (String) companyCodeDTO.get("address");
            currencyName = unitDTO.getName();

        }

        PeriodDTO period1 = erpMdModuleService.getPeriod(cid, uid, reportRequest.getFromPeriodThisYear());
        PeriodDTO period2 = erpMdModuleService.getPeriod(cid, uid, reportRequest.getToPeriodThisYear());

        String strPeriod1 = "", strPeriod2 = "";

        if(period1 != null) strPeriod1 = period1.getPeriodName();
        if(period2 != null) strPeriod2 = period2.getPeriodName();

        listDataFieldsTemplate.put("companyName", companyName);
        listDataFieldsTemplate.put("companyAddress", companyAddress);
        listDataFieldsTemplate.put("localCurrency", currencyName);
        listDataFieldsTemplate.put("reportName", ConstantsAccounting.getLocalisedText("statement-cashflow-rp"));
        listDataFieldsTemplate.put("fiscalYear", ((fiscalYearDTO == null) ? "" : fiscalYearDTO.getFiscalYear()));
        listDataFieldsTemplate.put("fromDate", strPeriod1);
        listDataFieldsTemplate.put("toDate", strPeriod2);

        listDataFieldsTemplate.put("createDate", DateTimeUtils.getDateTimeNow());

        return ExcelUtils.processExportData(file, listDataFieldsTemplate, excelHeaders, excelRows, reportRequest.getExportType());
    }

    private List<ExcelHeader> renderExcelHeaderReportCashFlow(Map<String, Object> styleWidthRow) {
        Map<String, ExcelHeaderDTO> renderHeaderExcel = new LinkedHashMap<>();

        // Custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY);

        Map<String, Object> styleAlignCenter = new HashMap<>();
        styleAlignCenter.put(Constants.ALIGN_KEY, Constants.ALIGN_CENTER_KEY);

        // Custom style align trai
        Map<String, Object> styleWithAlignLeft = new HashMap<>();
        styleWithAlignLeft.put(Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY);
        styleWithAlignLeft.put("widthRow", styleWidthRow);

        // Custom style align phai
        Map<String, Object> styleWidthAlignRight = new HashMap<>();
        styleWidthAlignRight.put(Constants.ALIGN_KEY, Constants.ALIGN_RIGHT_KEY);
        styleWidthAlignRight.put("widthRow", styleWidthRow);

        renderHeaderExcel.put("criteriaName", new ExcelHeaderDTO("Chỉ tiêu",
                List.of(new ExcelHeaderChildDTO("criteriaName", "1", styleWithAlignLeft)),
                styleAlignLeft
        ));

        renderHeaderExcel.put("criteriaCode", new ExcelHeaderDTO("Mã số",
                List.of(new ExcelHeaderChildDTO("criteriaCode", "2", styleAlignLeft)),
                styleAlignLeft
        ));

        renderHeaderExcel.put("criteriaDisclosure", new ExcelHeaderDTO("Thuyết minh",
                List.of(new ExcelHeaderChildDTO("criteriaDisclosure", "3", styleAlignLeft)),
                styleAlignLeft
        ));

        renderHeaderExcel.put("totalThisYear", new ExcelHeaderDTO("Kỳ này",
                List.of(new ExcelHeaderChildDTO("totalThisYear", "4", styleWidthAlignRight)),
                styleAlignLeft
        ));

        renderHeaderExcel.put("totalPreviousYear", new ExcelHeaderDTO("Kỳ trước",
                List.of(new ExcelHeaderChildDTO("totalPreviousYear", "5", styleWidthAlignRight)),
                styleAlignLeft
        ));

        return ExcelUtils.convertToHeaders(renderHeaderExcel);
    }

    private GLReportRequest convertJsonToDTO(String jsonData) {
        GLReportRequest reportRequest = ExcelUtils.convertJsonToDTO(jsonData, GLReportRequest.class);

        if (ObjectUtils.isEmpty(reportRequest.getExportType()) || reportRequest.getExportType().equals(StringUtils.EMPTY)) {
            throw new BusinessException("common.export.not_found.file");
        }

        return reportRequest;
    }

    private void flatDataReportCashFlowDTO(ReportCashFlowDTO dto, List<ReportCashFlowDTO> DTOs) {
        DTOs.add(dto);
        if (ObjectUtils.isNotEmpty(dto.getChildReportCashFlowDTO())) {
            for (ReportCashFlowDTO child : dto.getChildReportCashFlowDTO()) {
                flatDataReportCashFlowDTO(child, DTOs);
            }
        }
    }

    public List<ReportProfitAnalysisResp> reportProfitAnalysis(Long cid, String uid, ReportProfitAnalysisReqDTO payload) {
        Long reportId = payload.getReportId();
        Long segmentId = payload.getSegmentId();
        Long thisFiscalYearId = payload.getThisFiscalYearId();
        Long prevFiscalYearId = payload.getPrevFiscalYearId();
        Long fromPeriodThisYear = payload.getFromPeriodThisYear();
        Long toPeriodThisYear = payload.getToPeriodThisYear();
        Long fromPeriodPrevYear = payload.getFromPeriodPrevYear();
        Long toPeriodPrevYear = payload.getToPeriodPrevYear();

        List<ReportCriteriaDTO> reportCriteriaDTOS = erpMdModuleService.getReportCriteriaByReportId(uid, cid, reportId);
        reportCriteriaDTOS.sort(Comparator.comparing(ReportCriteriaDTO::getCriteriaCode));
        List<SegmentValueDTO> segmentValueList = erpMdModuleService.getAllSegmentValue(cid, uid);
        List<Long> segmentValueIds = segmentValueList.stream()
                .filter(e -> e.getSegmentId().equals(segmentId))
                .map(SegmentValueDTO::getId)
                .toList();

        List<Long> reportCriteriaIds = reportCriteriaDTOS.stream().map(ReportCriteriaDTO::getId).collect(Collectors.toList());
        //Get all account criteria by report criteria ids
        List<AccountCriteriaDTO> accountCriteriaDTOS = erpMdModuleService.getAccountCriteriaByCriteriaReportIds(cid, reportCriteriaIds);


        List<AccountDTO> accountDTOS = erpMdModuleService.getAllAccountByCid(cid, uid);
        List<CoElementDTO> coElementDTOS = coElementService.getAll(cid, 1);
        List<Long> transactionItemIds = coElementDTOS.stream().map(CoElementDTO::getTransactionItemId).filter(Objects::nonNull).collect(Collectors.toList());

        //Find period in fiscal year
        List<ExtendPeriodDTO> periodsThisYear = new ArrayList<>();
        if (Objects.nonNull(thisFiscalYearId)) {
            periodsThisYear = erpMdModuleService.getPeriodByFiscalYearId(cid, uid, thisFiscalYearId);
        }
        List<ExtendPeriodDTO> periodsPrevYear = new ArrayList<>();
        if (Objects.nonNull(prevFiscalYearId)) {
            periodsPrevYear = erpMdModuleService.getPeriodByFiscalYearId(cid, uid, prevFiscalYearId);
        }
        ExtendPeriodDTO fromPeriodDTOThisYear = periodsThisYear.stream().filter(p -> p.getId().equals(fromPeriodThisYear)).findFirst().orElse(null);
        ExtendPeriodDTO toPeriodDTOThisYear = periodsThisYear.stream().filter(p -> p.getId().equals(toPeriodThisYear)).findFirst().orElse(null);

        ExtendPeriodDTO fromPeriodDTOPrevYear = periodsPrevYear.stream().filter(p -> p.getId().equals(fromPeriodPrevYear)).findFirst().orElse(null);
        ExtendPeriodDTO toPeriodDTOPrevYear = periodsPrevYear.stream().filter(p -> p.getId().equals(toPeriodPrevYear)).findFirst().orElse(null);

        List<Long> periodIdsThisYear = periodsThisYear.stream()
                .filter(p -> p.getStartDate().getTime() >= fromPeriodDTOThisYear.getStartDate().getTime() && p.getEndDate().getTime() <= toPeriodDTOThisYear.getEndDate().getTime())
                .map(ExtendPeriodDTO::getId).collect(Collectors.toList());

        List<Long> periodIdsPrevYear = periodsPrevYear.stream()
                .filter(p -> p.getStartDate().getTime() >= fromPeriodDTOPrevYear.getStartDate().getTime() && p.getEndDate().getTime() <= toPeriodDTOPrevYear.getEndDate().getTime())
                .map(ExtendPeriodDTO::getId).collect(Collectors.toList());


        List<Map<String, Object>> transDetailByIdThisYears = glTransHeaderRepo.findApprovedTransactionHeader(3, transactionItemIds, periodIdsThisYear);
        List<Map<String, Object>> transDetailByIdPrevYears = glTransHeaderRepo.findApprovedTransactionHeader(3, transactionItemIds, periodIdsPrevYear);

        //Calculate criteria
        List<ReportProfitAnalysisResp> reportProfitAnalysisResps = new ArrayList<>();
        for (ReportCriteriaDTO reportCriteriaDTO : reportCriteriaDTOS) {
            ReportProfitAnalysisResp item = new ReportProfitAnalysisResp();
            item.setId(reportCriteriaDTO.getId());
            item.setParentId(reportCriteriaDTO.getParentId());
            item.setCriteriaId(reportCriteriaDTO.getId());
            item.setCriteriaName(reportCriteriaDTO.getCriteriaName());
            item.setCriteriaCode(reportCriteriaDTO.getCriteriaCode());
            reportProfitAnalysisResps.add(item);
        }
        for (ReportProfitAnalysisResp item : reportProfitAnalysisResps) {
            List<AccountCriteriaDTO> accountCriteria = accountCriteriaDTOS.stream()
                    .filter(ac -> ac.getCriteriaId().equals(item.getCriteriaId()))
                    .collect(Collectors.toList());

            List<Map<String, Object>> totalReality = calculateTotalAmountForCriteria(item, cid, accountDTOS, coElementDTOS, segmentValueIds, segmentId, transDetailByIdThisYears, accountCriteria);
            item.setThisTotalReality(totalReality);
            if (fromPeriodPrevYear != null && toPeriodPrevYear != null) {
                List<Map<String, Object>> totalPrevReality = calculateTotalAmountForCriteria(item, cid, accountDTOS, coElementDTOS, segmentValueIds, segmentId, transDetailByIdThisYears, accountCriteria);
                item.setPrevTotalReality(totalPrevReality);
            }
        }
        return reportProfitAnalysisResps;
    }

    private List<Map<String, Object>> calculateTotalAmountForCriteria(
            ReportProfitAnalysisResp item,
            Long cid,
            List<AccountDTO> accountDTOS,
            List<CoElementDTO> coElementDTOS,
            List<Long> segmentValueIds,
            Long segmentId,
            List<Map<String, Object>> transDetailByIdThisYears,
            List<AccountCriteriaDTO> accountCriteria
    ) {
        // Sử dụng Map để cộng dồn theo segmentValueId
        Map<Long, BigDecimal> totalBySegmentValueId = new HashMap<>();

        for (AccountCriteriaDTO accountCriteriaDTO : accountCriteria) {
            // Lấy mã tài khoản
            Long fromAccountCode = accountDTOS.stream()
                    .filter(acc -> Objects.nonNull(accountCriteriaDTO.getFromAccountId())
                            && acc.getId().equals(accountCriteriaDTO.getFromAccountId()))
                    .findFirst().orElse(new AccountDTO()).getRefAccountCode();

            if (fromAccountCode == null) {
                throw new BusinessException("Not-found-from-account-code");
            }

            Long toAccountCode = accountDTOS.stream()
                    .filter(acc -> Objects.nonNull(accountCriteriaDTO.getToAccountId())
                            && acc.getId().equals(accountCriteriaDTO.getToAccountId()))
                    .findFirst().orElse(new AccountDTO()).getRefAccountCode();

            List<Long> accountIds;
            if (toAccountCode != null) {
                accountIds = accountDTOS.stream()
                        .filter(acc -> fromAccountCode <= acc.getRefAccountCode()
                                && acc.getRefAccountCode() <= toAccountCode)
                        .map(AccountDTO::getId)
                        .collect(Collectors.toList());
            } else {
                accountIds = accountDTOS.stream()
                        .filter(acc -> fromAccountCode.equals(acc.getRefAccountCode()))
                        .map(AccountDTO::getId)
                        .collect(Collectors.toList());
            }

            // Lọc và gom theo segmentValueId
            Map<Long, List<CoElementDTO>> groupedBySegmentValue = coElementDTOS.stream()
                    .filter(acc -> {
                        Map<String, Object> itemTransDetail = transDetailByIdThisYears.stream()
                                .filter(row -> acc.getTransactionItemId() != null && acc.getTransactionItemId().equals(row.get("id")))
                                .findFirst()
                                .orElse(null);

                        Long segmentValue = getSegmentValue(acc, segmentId);
                        boolean matchedSegment = segmentValue != null && segmentValueIds.contains(segmentValue);
                        boolean matchedAccount = accountIds.contains(acc.getAccountId());
                        boolean hasTransactionDetail = itemTransDetail != null;

                        return matchedSegment && matchedAccount && hasTransactionDetail;
                    })
                    .collect(Collectors.groupingBy(acc -> getSegmentValue(acc, segmentId)));

            // Cộng dồn vào Map totalBySegmentValueId
            groupedBySegmentValue.forEach((segmentValueId, elements) -> {
                BigDecimal totalLocalAmount = elements.stream()
                        .map(CoElementDTO::getLocalAmount)
                        .filter(Objects::nonNull)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);

                totalBySegmentValueId.merge(segmentValueId, totalLocalAmount, BigDecimal::add);
            });
        }

        // Convert sang List<Map<String, Object>> như yêu cầu
        return totalBySegmentValueId.entrySet().stream()
                .map(entry -> {
                    Map<String, Object> map = new HashMap<>();
                    map.put("id", entry.getKey());
                    map.put("total", entry.getValue());
                    return map;
                })
                .collect(Collectors.toList());
    }

    private Long getSegmentValue(CoElementDTO acc, Long segmentId) {
        switch (segmentId.intValue()) {
            case 1:
                return acc.getSegment01();
            case 2:
                return acc.getSegment02();
            case 3:
                return acc.getSegment03();
            case 4:
                return acc.getSegment04();
            case 5:
                return acc.getSegment05();
            case 6:
                return acc.getSegment06();
            case 7:
                return acc.getSegment07();
            case 8:
                return acc.getSegment08();
            case 9:
                return acc.getSegment09();
            case 10:
                return acc.getSegment10();
            default:
                return null;
        }
    }

}
