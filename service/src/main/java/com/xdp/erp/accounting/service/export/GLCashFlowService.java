package com.xdp.erp.accounting.service.export;

import com.xdp.document.utils.Constants;
import com.xdp.erp.accounting.dto.reportCashFlow.ReportCashFlowDTO;
import com.xdp.erp.accounting.process.ExcelHeader;
import com.xdp.erp.accounting.process.ExcelRow;
import com.xdp.erp.accounting.request.export.GLReportRequest;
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
import com.xdp.erp.md.share.dto.FiscalYearDTO;
import com.xdp.lib.exceptions.BusinessException;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.log4j.Log4j2;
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
                    rowData.put("stt", rowIndex.getAndIncrement());
                    rowData.put("criteriaCode", dto.getCriteriaCode());
                    rowData.put("criteriaName", dto.getCriteriaName());
                    rowData.put("criteriaDisclosure", dto.getCriteriaDisclosure());

                    rowData.put("totalThisYear", ObjectUtils.isNotEmpty(totalThisYear) ? totalThisYear.abs() : BigDecimal.ZERO);
                    rowData.put("totalPreviousYear", ObjectUtils.isNotEmpty(totalPreviousYear) ? totalPreviousYear.abs() : BigDecimal.ZERO);

                    lengthTotalThisYear.updateAndGet(v -> Math.max(v, valueTotalThisYear.length()));
                    lengthTotalPreviousYear.updateAndGet(v -> Math.max(v, valueTotalPreviousYear.length()));

                    List<String> fontStyles = new ArrayList<>();
                    if (dto.getIsBold()) {
                        fontStyles.add(Constants.BOLD_STYLE_KEY);
                    }
                    if (dto.getIsItalic()) {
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

        FiscalYearDTO thisFiscalYearDTO = erpMdModuleService.getFiscalYearDTOs(cid, uid).stream()
                .filter(dto -> dto.getId().equals(reportRequest.getThisFiscalYearId()))
                .findFirst().orElse(null);

        listDataFieldsTemplate.put("reportName", ConstantsAccounting.getLocalisedText("statement-cashflow-rp"));
        listDataFieldsTemplate.put("reportId", "Báo cáo: " + erpMdModuleService.getReportById(cid, uid, reportRequest.getReportId()).getReportName());

        listDataFieldsTemplate.put("fiscalYear", "Năm nay: " + ((thisFiscalYearDTO == null) ? "" : thisFiscalYearDTO.getFiscalYear()));
        listDataFieldsTemplate.put("fromDate-Period", "Từ kỳ: " + erpMdModuleService.getPeriod(cid, uid, reportRequest.getFromPeriodThisYear()).getPeriodName());
        listDataFieldsTemplate.put("toDate-Period", "Đến kỳ: " + erpMdModuleService.getPeriod(cid, uid, reportRequest.getToPeriodThisYear()).getPeriodName());

        FiscalYearDTO prevFiscalYearDTO = erpMdModuleService.getFiscalYearDTOs(cid, uid).stream()
                .filter(dto -> dto.getId().equals(reportRequest.getPrevFiscalYearId()))
                .findFirst().orElse(null);

        Long fromPeriodPrevYearId = reportRequest.getFromPeriodPrevYear();
        Long toPeriodPrevYearId = reportRequest.getToPeriodPrevYear();

        String fromPeriodPrevYear = (fromPeriodPrevYearId != null && fromPeriodPrevYearId != 0) ? erpMdModuleService.getPeriod(cid, uid, fromPeriodPrevYearId).getPeriodName() : "";
        String toPeriodPrevYear = (toPeriodPrevYearId != null && toPeriodPrevYearId != 0) ? erpMdModuleService.getPeriod(cid, uid, toPeriodPrevYearId).getPeriodName() : "";

        listDataFieldsTemplate.put("prevFiscalYear", "Năm trước: " + ((prevFiscalYearDTO == null) ? "" : prevFiscalYearDTO.getFiscalYear()));
        listDataFieldsTemplate.put("prevFromDate-Period", "Từ kỳ: " + fromPeriodPrevYear);
        listDataFieldsTemplate.put("prevToDate-Period", "Đến kỳ: " + toPeriodPrevYear);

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

        renderHeaderExcel.put("stt", new ExcelHeaderDTO("STT", styleAlignCenter));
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

}
