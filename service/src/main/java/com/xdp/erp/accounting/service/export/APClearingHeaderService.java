package com.xdp.erp.accounting.service.export;

import tools.jackson.databind.ObjectMapper;
import com.xdp.document.utils.Constants;
import com.xdp.erp.accounting.dto.ClearingDocDTO;
import com.xdp.erp.accounting.process.ExcelHeader;
import com.xdp.erp.accounting.process.ExcelRow;
import com.xdp.erp.accounting.request.export.APClearingHeaderRequest;
import com.xdp.erp.accounting.service.ClearingHeaderService;
import com.xdp.erp.accounting.utils.CommonDataUtils;
import com.xdp.erp.accounting.utils.CommonUtils;
import com.xdp.erp.accounting.utils.excel_helper.dto.ExcelHeaderDTO;
import com.xdp.erp.accounting.utils.excel_helper.ExcelUtils;

import com.xdp.erp.accounting.share.dto.VendorDTO;
import com.xdp.md.sdk.dto.UnitDTO;import com.xdp.lib.exceptions.BusinessException;
import com.xdp.md.sdk.dto.crm.AccountDTO;
import com.xdp.md.sdk.dto.erp.ErpAccountDTO;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.*; 
import java.time.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class APClearingHeaderService {

    static Logger LOGGER = LoggerFactory.getLogger(APClearingHeaderService.class);

    ClearingHeaderService clearingHeaderService;

    public ResponseEntity<?> exportDataVendors(Long cid, String uid, MultipartFile file, String jsonData) throws Exception {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.not_input);
        }

        APClearingHeaderRequest request = convertJsonToRequest(jsonData);

        List<ClearingDocDTO> reportDTOs = clearingHeaderService.searchByVendors(cid, uid, request);

        if (ObjectUtils.isEmpty(reportDTOs)) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.common_export_not_found_data);
        }

        Set<Long> currencyIds = CommonUtils.extractSetValues(reportDTOs, ClearingDocDTO::getFromCurrencyId);

        // Lay du lieu Tai khoan Map theo ID
        Map<Long, ErpAccountDTO> accountDTOByMap = CommonDataUtils.getAccountDTOByMap(cid, uid);

        // Lay du lieu Nha cung cap Map theo ID
        Map<Long, VendorDTO> vendorDTOByMap = CommonDataUtils.getVendorDTOByMap(cid, uid);

        // Lay du lieu Loai tien te tu currencyIds va Map theo ID
        Map<Long, UnitDTO> currencyDTOByMap = CommonDataUtils.getCurrencyDTOByMap(cid, uid, currencyIds);

        // Custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY);

        AtomicReference<Double> totalBaseAmount = new AtomicReference<>(0D);
        AtomicReference<Double> totalLocalAmount = new AtomicReference<>(0D);

        List<ExcelRow> excelRows = reportDTOs
                .stream()
                .map(item -> {
                    ErpAccountDTO accountDTO = accountDTOByMap.getOrDefault(item.getAccountId(), null);
                    VendorDTO vendorDTO = vendorDTOByMap.getOrDefault(item.getVendorId(), null);
                    UnitDTO currencyDTO = currencyDTOByMap.getOrDefault(item.getFromCurrencyId(), null);

                    Map<String, Object> rowData = new LinkedHashMap<>();
                    rowData.put("clearingStatus", ExcelUtils.getClearingStatusName(item.getClearingStatus()));
                    rowData.put("documentNumber", item.getDocumentNumber());
                    rowData.put("postingDate", ExcelUtils.getDateString(item.getPostingDate()));
                    rowData.put("recordType", ExcelUtils.getRecordTypeName(item.getRecordType()));
                    rowData.put("accountCode", ObjectUtils.isNotEmpty(accountDTO)
                            ? accountDTO.getAccountCode()
                            : StringUtils.EMPTY);
                    rowData.put("documentNumberHeader", item.getDocumentNumberHeader());
                    rowData.put("vendor", ObjectUtils.isNotEmpty(vendorDTO)
                            ? (vendorDTO.getVendorCode() + " - " + vendorDTO.getVendorName())
                            : StringUtils.EMPTY);
                    rowData.put("dueDate", ExcelUtils.getDateString(item.getDueDate()));
                    rowData.put("description", item.getDescription());
                    rowData.put("currency", ObjectUtils.isNotEmpty(currencyDTO)
                            ? currencyDTO.getCode()
                            : StringUtils.EMPTY);
                    rowData.put("debitStatus", item.getClearingStatus() == 0 ? StringUtils.EMPTY : ExcelUtils.getDebitStatusName(item.getDebitStatus()));

                    BigDecimal baseAmount = item.getBaseAmount();
                    ExcelUtils.putAmountToRowData(rowData, "baseAmount", baseAmount);

                    BigDecimal localAmount = item.getLocalAmount();
                    ExcelUtils.putAmountToRowData(rowData, "localAmount", localAmount);

                    totalBaseAmount.updateAndGet(v -> v + baseAmount.doubleValue());
                    totalLocalAmount.updateAndGet(v -> v + localAmount.doubleValue());

                    ExcelRow excelRow = new ExcelRow();
                    excelRow.setStyle(styleAlignLeft);
                    excelRow.setData(rowData);

                    return excelRow;
                })
                .collect(Collectors.toList());

        Map<String, Object> sumRow = new LinkedHashMap<>();
        sumRow.put("clearingStatus", "Tổng cộng");

        ExcelUtils.putAmountToRowData(sumRow, "baseAmount", totalBaseAmount.get());
        ExcelUtils.putAmountToRowData(sumRow, "localAmount", totalLocalAmount.get());

        // Style Column Row Sum
        Map<String, Object> style = Map.of(
                "mergeColumn", 8, // Danh dau Merge tu Column 1 den Column 8 cua dong
                Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY,
                Constants.FONT_STYLE_KEY, List.of("") // B, U, I
        );

        ExcelRow excelRow = new ExcelRow();
        excelRow.setStyle(Map.of("clearingStatus", style));
        excelRow.setData(sumRow);
        excelRows.add(excelRow);

        // Style Width Header
        Map<String, Object> styleWidthRow = new LinkedHashMap<>();
        styleWidthRow.put("baseAmount", 22D);
        styleWidthRow.put("localAmount", 22D);

        List<ExcelHeader> excelHeaders = renderExcelHeader(styleWidthRow);

        Map<String, Object> listDataFieldsTemplate = new HashMap<>();

        return ExcelUtils.processExportData(file, listDataFieldsTemplate, excelHeaders, excelRows, request.getExportType());
    }

    private List<ExcelHeader> renderExcelHeader(Map<String, Object> styleWidthRow) {
        Map<String, ExcelHeaderDTO> renderHeaderExcel = new LinkedHashMap<>();

        // Custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY);

        // Custom style align phai
        Map<String, Object> styleWidthAlignRight = new HashMap<>();
        styleWidthAlignRight.put(Constants.ALIGN_KEY, Constants.ALIGN_RIGHT_KEY);
        styleWidthAlignRight.put("widthRow", styleWidthRow);

        renderHeaderExcel.put("clearingStatus", new ExcelHeaderDTO("Trạng thái cấn trừ", styleAlignLeft));
        renderHeaderExcel.put("documentNumber", new ExcelHeaderDTO("Số chứng từ", styleAlignLeft));
        renderHeaderExcel.put("postingDate", new ExcelHeaderDTO("Ngày hạch toán", styleAlignLeft));
        renderHeaderExcel.put("recordType", new ExcelHeaderDTO("Hạch toán", styleAlignLeft));
        renderHeaderExcel.put("accountCode", new ExcelHeaderDTO("Tài khoản hạch toán", styleAlignLeft));
        renderHeaderExcel.put("documentNumberHeader", new ExcelHeaderDTO("Số chứng từ gốc", styleAlignLeft));
        renderHeaderExcel.put("vendor", new ExcelHeaderDTO("Nhà cung cấp", styleAlignLeft));
        renderHeaderExcel.put("dueDate", new ExcelHeaderDTO("Ngày đến hạn", styleAlignLeft));
        renderHeaderExcel.put("baseAmount", new ExcelHeaderDTO("Số tiền nguyên tệ", styleWidthAlignRight));
        renderHeaderExcel.put("localAmount", new ExcelHeaderDTO("Số tiền quy đổi", styleWidthAlignRight));
        renderHeaderExcel.put("description", new ExcelHeaderDTO("Diễn giải", styleAlignLeft));
        renderHeaderExcel.put("currency", new ExcelHeaderDTO("Loại tiền tệ", styleAlignLeft));
        renderHeaderExcel.put("debitStatus", new ExcelHeaderDTO("Tình trạng nợ", styleAlignLeft));

        return ExcelUtils.convertToHeaders(renderHeaderExcel);
    }

    private APClearingHeaderRequest convertJsonToRequest(String jsonData) {
        APClearingHeaderRequest request;
        try {
            ObjectMapper objectMapper = new ObjectMapper();
            jsonData = jsonData.replace("\n", StringUtils.EMPTY).replace(" ", StringUtils.EMPTY);
            request = objectMapper.readValue(jsonData, APClearingHeaderRequest.class);
        } catch (Exception e) {
            LOGGER.error(e.getMessage());
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.error_convert_json);
        }

        if (ObjectUtils.isEmpty(request.getExportType()) || request.getExportType().equals(StringUtils.EMPTY)) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.common_export_not_found_file);
        }

        return request;
    }

}
