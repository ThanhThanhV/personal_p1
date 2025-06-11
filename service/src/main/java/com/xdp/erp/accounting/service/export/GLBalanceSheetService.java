package com.xdp.erp.accounting.service.export;

import com.xdp.document.utils.Constants;
import com.xdp.erp.accounting.dto.balanceSheet.BalanceSheetDTO;
import com.xdp.erp.accounting.process.ExcelHeader;
import com.xdp.erp.accounting.process.ExcelRow;
import com.xdp.erp.accounting.request.export.GLReportRequest;
import com.xdp.erp.accounting.service.BalanceSheetReportService;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.erp.accounting.utils.CommonUtils;
import com.xdp.erp.accounting.utils.ConstantsAccounting;
import com.xdp.erp.accounting.utils.DateTimeUtils;
import com.xdp.erp.accounting.utils.excel_helper.*;
import com.xdp.erp.accounting.utils.excel_helper.dto.ExcelHeaderChildDTO;
import com.xdp.erp.accounting.utils.excel_helper.dto.ExcelHeaderDTO;
import com.xdp.erp.accounting.utils.excel_helper.dto.ExcelRowDTO;
import com.xdp.erp.accounting.utils.excel_helper.dto.ExcelStyleDTO;
import com.xdp.erp.md.share.dto.CurrencyDTO;
import com.xdp.erp.md.share.dto.FiscalYearDTO;
import com.xdp.erp.md.share.dto.PeriodDTO;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.MapperUtils;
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
import java.text.DecimalFormat;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

import static com.xdp.erp.accounting.utils.FormatMoney.formatValue;

@Service
@RequiredArgsConstructor
@Transactional
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class GLBalanceSheetService {

    BalanceSheetReportService balanceSheetReportService;

    final ErpMdModuleService erpMdModuleService;
    DecimalFormat formatter = new DecimalFormat("#,###.##");

    /**
     * Bảng cân đối kế toán
     */
    public ResponseEntity<?> exportDataReportBalanceSheet(Long cid, String uid, MultipartFile file, String jsonData) throws Exception {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException("not-input");
        }

        GLReportRequest reportRequest = convertJsonToDTO(jsonData);

        Map<String, Object> dataMap = balanceSheetReportService.reportBalanceSheet(
                cid, uid,
                reportRequest.getFiscalYearId(),
                reportRequest.getFromPeriod(),
                reportRequest.getToPeriod(),
                reportRequest.getReportId()
        );

        List<?> mapList = ObjectUtils.isNotEmpty(dataMap.get("list")) ? (List<?>) dataMap.get("list") : Collections.emptyList();

        List<BalanceSheetDTO> reportDTOs = MapperUtils.map(mapList, BalanceSheetDTO.class);

        if (ObjectUtils.isEmpty(reportDTOs)) {
            throw new BusinessException("common.export.not_found.data");
        }

        List<BalanceSheetDTO> newReportDTOs = new ArrayList<>();
        for (BalanceSheetDTO dto : reportDTOs) {
            flatDataBalanceSheetDTO(dto, newReportDTOs);
        }

        // Sap xep theo thu tu So truoc Chu sau, theo dinh dang tang dan
        CommonUtils.sortListByField(newReportDTOs, BalanceSheetDTO::getCriteriaCode, true);

        // Custom style field row
        List<ExcelRowDTO> excelRowDTOs = List.of(
                new ExcelRowDTO("criteriaName", new ExcelStyleDTO(Constants.ALIGN_LEFT_KEY, 0)),
                new ExcelRowDTO("criteriaCode", new ExcelStyleDTO(Constants.ALIGN_LEFT_KEY, 0)),
                new ExcelRowDTO("criteriaDisclosure", new ExcelStyleDTO(Constants.ALIGN_LEFT_KEY, 0)),
                new ExcelRowDTO("openBalance", new ExcelStyleDTO(Constants.ALIGN_RIGHT_KEY, 0)),
                new ExcelRowDTO("endBalance", new ExcelStyleDTO(Constants.ALIGN_RIGHT_KEY, 0))
        );

        AtomicReference<Double> lengthOpenBalance = new AtomicReference<>(Constants.DEFAULT_COLUMN_WIDTH);
        AtomicReference<Double> lengthEndBalance = new AtomicReference<>(Constants.DEFAULT_COLUMN_WIDTH);

        AtomicInteger rowIndex = new AtomicInteger(1);
        List<ExcelRow> excelRows = newReportDTOs
                .stream()
                .map(dto -> {
                    BigDecimal openBalance = dto.getOpenBalance();
                    String valueOpenBalance = StringUtils.EMPTY;

                    BigDecimal endBalance = dto.getEndBalance();
                    String valueEndBalance = StringUtils.EMPTY;

                    Map<String, Object> rowData = new LinkedHashMap<>();

                    rowData.put("criteriaCode", dto.getCriteriaCode());
                    rowData.put("criteriaName", dto.getCriteriaName());
                    rowData.put("criteriaDisclosure", dto.getCriteriaDisclosure());

                    if (ObjectUtils.isNotEmpty(dto.getBsType())) {
                        switch (dto.getBsType()) {
                            case 1: // Tai san
                                valueOpenBalance = ExcelUtils.formatAmountWithParentheses1(openBalance);
                                rowData.put("openBalance", ObjectUtils.isNotEmpty(openBalance) && !ExcelUtils.shouldDisplayBlank(openBalance) ? formatter.format(openBalance.abs().stripTrailingZeros()) : null);

                                valueEndBalance = ExcelUtils.formatAmountWithParentheses1(endBalance);
                                rowData.put("endBalance", ObjectUtils.isNotEmpty(endBalance) && !ExcelUtils.shouldDisplayBlank(endBalance) ? formatter.format(endBalance.abs().stripTrailingZeros()) : null);
                                break;

                            case 2: // Nguon von
                                // Neu la loai Nguon von thi so am chuyen thanh duong, so duong chuyen thanh am
                                valueOpenBalance = ExcelUtils.formatAmountWithParentheses2(openBalance);
                                rowData.put("openBalance", ObjectUtils.isNotEmpty(openBalance) && !ExcelUtils.shouldDisplayBlank(openBalance) ? formatter.format(openBalance.abs().stripTrailingZeros()) : null);

                                valueEndBalance = ExcelUtils.formatAmountWithParentheses2(endBalance);
                                rowData.put("endBalance", ObjectUtils.isNotEmpty(endBalance) && !ExcelUtils.shouldDisplayBlank(endBalance) ? formatter.format(endBalance.abs().stripTrailingZeros()) : null);
                                break;
                        }
                    } else {
                        rowData.put("openBalance", null);
                        rowData.put("endBalance", null);
                    }

                    String finalValueOpenBalance = valueOpenBalance;
                    lengthOpenBalance.updateAndGet(v -> Math.max(v, finalValueOpenBalance.length()));
                    String finalValueTotalPreviousYear = valueEndBalance;
                    lengthEndBalance.updateAndGet(v -> Math.max(v, finalValueTotalPreviousYear.length()));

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
        styleWidthRow.put("openBalance", lengthOpenBalance.get());
        styleWidthRow.put("endBalance", lengthEndBalance.get());

        List<ExcelHeader> excelHeaders = renderExcelHeaderReportBalanceSheet(styleWidthRow);

        Map<String, Object> listDataFieldsTemplate = new HashMap<>();

        FiscalYearDTO fiscalYearDTO = erpMdModuleService.getFiscalYearDTO(cid, uid, reportRequest.getFiscalYearId());

        String companyName = "", companyAddress = "", currencyName = "";

        Map<String, Object> companyCodeDTO = erpMdModuleService.getCompanyById(cid, uid);

        if(companyCodeDTO != null) {
            CurrencyDTO currencyDTO = erpMdModuleService.findCurrencyDTOById(cid, uid, (Long) companyCodeDTO.get("localCurrencyId"));
            companyName = (companyCodeDTO.get("companyName") == null) ? "" : (String) companyCodeDTO.get("companyName");
            companyAddress = (companyCodeDTO.get("address") == null) ? "" : (String) companyCodeDTO.get("address");
            currencyName = currencyDTO.getCurrencyName();

        }

        PeriodDTO period1 = erpMdModuleService.getPeriod(cid, uid, reportRequest.getFromPeriod());
        PeriodDTO period2 = erpMdModuleService.getPeriod(cid, uid, reportRequest.getToPeriod());

        String strPeriod1 = "", strPeriod2 = "";

        if(period1 != null) strPeriod1 = period1.getPeriodName();
        if(period2 != null) strPeriod2 = period2.getPeriodName();

        listDataFieldsTemplate.put("companyName", companyName);
        listDataFieldsTemplate.put("companyAddress", companyAddress);
        listDataFieldsTemplate.put("localCurrency", currencyName);
        listDataFieldsTemplate.put("reportName", ConstantsAccounting.getLocalisedText("statement-financial-position-rp").toUpperCase());
//        listDataFieldsTemplate.put("reportId", "Báo cáo: " + erpMdModuleService.getReportById(cid, uid, reportRequest.getReportId()).getReportName());
        listDataFieldsTemplate.put("fiscalYear", (fiscalYearDTO == null) ? "" : fiscalYearDTO.getFiscalYear());
        listDataFieldsTemplate.put("fromDate", strPeriod1);
        listDataFieldsTemplate.put("toDate", strPeriod2);
            listDataFieldsTemplate.put("createDate", DateTimeUtils.getDateTimeNow());
//        listDataFieldsTemplate.put("sobId", erpMdModuleService.getSetOfBookDTO(cid, uid, reportRequest.getSobId()).getSobCode());

        return ExcelUtils.processExportData(file, listDataFieldsTemplate, excelHeaders, excelRows, reportRequest.getExportType());
    }

    private List<ExcelHeader> renderExcelHeaderReportBalanceSheet(Map<String, Object> styleWidthRow) {
        Map<String, ExcelHeaderDTO> renderHeaderExcel = new LinkedHashMap<>();

        Map<String, Object> styleAlignCenter = new HashMap<>();
        styleAlignCenter.put(Constants.ALIGN_KEY, Constants.ALIGN_CENTER_KEY);

        // Custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY);

        // Custom style align
        Map<String, Object> styleWithAlign = new HashMap<>();
        styleWithAlign.put("widthRow", styleWidthRow);


        renderHeaderExcel.put("criteriaName", new ExcelHeaderDTO("Chỉ tiêu",
                List.of(new ExcelHeaderChildDTO("criteriaName", "1", styleWithAlign)),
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

        renderHeaderExcel.put("openBalance", new ExcelHeaderDTO("Số đầu năm",
                List.of(new ExcelHeaderChildDTO("openBalance", "4", styleWithAlign)),
                styleAlignLeft
        ));

        renderHeaderExcel.put("endBalance", new ExcelHeaderDTO("Số cuối năm",
                List.of(new ExcelHeaderChildDTO("endBalance", "5", styleWithAlign)),
                styleAlignLeft
        ));

        return ExcelUtils.convertToHeaders(renderHeaderExcel);
    }

    private void flatDataBalanceSheetDTO(BalanceSheetDTO dto, List<BalanceSheetDTO> DTOs) {
        DTOs.add(dto);
        if (ObjectUtils.isNotEmpty(dto.getChildBalanceSheetDTO())) {
            for (BalanceSheetDTO child : dto.getChildBalanceSheetDTO()) {
                flatDataBalanceSheetDTO(child, DTOs);
            }
        }
    }

    private GLReportRequest convertJsonToDTO(String jsonData) {
        GLReportRequest reportRequest = ExcelUtils.convertJsonToDTO(jsonData, GLReportRequest.class);

        if (ObjectUtils.isEmpty(reportRequest.getExportType()) || reportRequest.getExportType().equals(StringUtils.EMPTY)) {
            throw new BusinessException("common.export.not_found.file");
        }

        return reportRequest;
    }

}
