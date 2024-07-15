package com.xdp.erp.accounting.service.export;

import com.xdp.document.utils.Constants;
import com.xdp.erp.accounting.dto.reportCashFlow.ReportCashFlowDTO;
import com.xdp.erp.accounting.process.ExcelHeader;
import com.xdp.erp.accounting.process.ExcelRow;
import com.xdp.erp.accounting.request.export.GLReportRequest;
import com.xdp.erp.accounting.service.ReportCashFlowService;
import com.xdp.erp.accounting.utils.CommonUtils;
import com.xdp.erp.accounting.utils.excel_helper.ExcelHeaderChildDTO;
import com.xdp.erp.accounting.utils.excel_helper.ExcelHeaderDTO;
import com.xdp.erp.accounting.utils.excel_helper.ExcelUtils;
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
@Log4j2
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class GLCashFlowService {

    ReportCashFlowService reportCashFlowService;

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
        newReportDTOs.sort(Comparator.comparing(ReportCashFlowDTO::getCriteriaCode, (s1, s2) -> {
            boolean isS1Numeric = CommonUtils.isNumeric(s1);
            boolean isS2Numeric = CommonUtils.isNumeric(s2);

            if (isS1Numeric && isS2Numeric) {
                return Integer.compare(Integer.parseInt(s1), Integer.parseInt(s2));
            }
            return isS1Numeric ? -1 : (isS2Numeric ? 1 : s1.compareTo(s2));
        }));

        // Custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY);

        AtomicReference<Double> lengthTotalThisYear = new AtomicReference<>(Constants.DEFAULT_COLUMN_WIDTH);
        AtomicReference<Double> lengthTotalPreviousYear = new AtomicReference<>(Constants.DEFAULT_COLUMN_WIDTH);

        AtomicInteger rowIndex = new AtomicInteger(1);
        List<ExcelRow> excelRows = newReportDTOs
                .stream()
                .map(dto -> {
                    BigDecimal totalThisYear = dto.getTotalThisYear();
                    String valueTotalThisYear = CommonUtils.formatAmount(totalThisYear.abs());

                    BigDecimal totalPreviousYear = dto.getTotalPreviousYear();
                    String valueTotalPreviousYear = CommonUtils.formatAmount(totalPreviousYear.abs());

                    Map<String, Object> rowData = new LinkedHashMap<>();
                    rowData.put("stt", rowIndex.getAndIncrement());
                    rowData.put("criteriaCode", dto.getCriteriaCode());
                    rowData.put("criteriaName", dto.getCriteriaName());
                    rowData.put("criteriaDisclosure", dto.getCriteriaDisclosure());

                    rowData.put("totalThisYear", valueTotalThisYear);
                    rowData.put("totalPreviousYear", valueTotalPreviousYear);

                    lengthTotalThisYear.updateAndGet(v -> Math.max(v, valueTotalThisYear.length()));
                    lengthTotalPreviousYear.updateAndGet(v -> Math.max(v, valueTotalPreviousYear.length()));

                    ExcelRow excelRow = new ExcelRow();
                    excelRow.setStyle(styleAlignLeft);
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

        return ExcelUtils.processExportData(file, listDataFieldsTemplate, excelHeaders, excelRows, reportRequest.getExportType());
    }

    private List<ExcelHeader> renderExcelHeaderReportCashFlow(Map<String, Object> styleWidthRow) {
        Map<String, ExcelHeaderDTO> renderHeaderExcel = new LinkedHashMap<>();

        // Custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY);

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

}
