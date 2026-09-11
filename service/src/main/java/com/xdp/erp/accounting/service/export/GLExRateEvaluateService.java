package com.xdp.erp.accounting.service.export;

import com.xdp.document.utils.Constants;
import com.xdp.erp.accounting.model.ExRateEvaluate;
import com.xdp.erp.accounting.process.ExcelHeader;
import com.xdp.erp.accounting.process.ExcelRow;
import com.xdp.erp.accounting.repo.ExRateEvaluateRepo;
import com.xdp.erp.accounting.request.export.GLReportRequest;
import com.xdp.erp.accounting.utils.CommonDataUtils;
import com.xdp.erp.accounting.utils.excel_helper.dto.ExcelHeaderDTO;
import com.xdp.erp.accounting.utils.excel_helper.ExcelUtils;

import com.xdp.md.sdk.dto.erp.*;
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

import java.util.*; 
import java.time.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class GLExRateEvaluateService {

    ExRateEvaluateRepo repo;

    /**
     * Quản lý giao dịch kế toán tổng hợp ---> Đánh giá tỷ giá cuối kỳ ---> Danh sách đánh giá tỷ giá
     */
    public ResponseEntity<?> exportDataExchangeRateEvaluate(Long cid, String uid, MultipartFile file, String jsonData) throws Exception {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.not_input);
        }

        GLReportRequest reportRequest = convertJsonToDTO(jsonData);

        List<ExRateEvaluate> listEntities = repo.findAllByCompanyIdAndIds(cid, reportRequest.getGlExRateEvaluateIds())
                .orElse(Collections.emptyList());

        if (ObjectUtils.isEmpty(listEntities)) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.common_export_not_found_data);
        }

        // Sap xep theo thu tu So truoc Chu sau, theo dinh dang giam dan
        // CommonUtils.sortListByField(listEntities, ExRateEvaluate::getExRateEvaluateNumber, false);

        // Lay du lieu So ke toan Map theo ID
        Map<Long, SetOfBookDTO> setOfBookDTOByMap = CommonDataUtils.getSetOfBookDTOByMap(cid, uid);

        // Lay du lieu Ky hach toan Map theo ID
        Map<Long, PeriodDTO> periodDTOByMap = CommonDataUtils.getPeriodDTOByMap(cid, uid);

        // Custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY);

        AtomicInteger rowIndex = new AtomicInteger(1);
        List<ExcelRow> excelRows = listEntities
                .stream()
                .map(item -> {
                    SetOfBookDTO setOfBookDTO = setOfBookDTOByMap.getOrDefault(item.getSobId(), null);
                    PeriodDTO periodDTO = periodDTOByMap.getOrDefault(item.getPeriodId(), null);

                    Map<String, Object> rowData = new LinkedHashMap<>();
                    rowData.put("stt", rowIndex.getAndIncrement());
                    rowData.put("exRateEvaluateStage", ExcelUtils.getStateName(item.getExRateEvaluateStage()));
                    rowData.put("exRateEvaluateNumber", item.getExRateEvaluateNumber());
                    rowData.put("description", item.getDescription());
                    rowData.put("periodName", ObjectUtils.isNotEmpty(periodDTO)
                            ? periodDTO.getPeriodName()
                            : StringUtils.EMPTY);
                    rowData.put("setOfBook", ObjectUtils.isNotEmpty(setOfBookDTO)
                            ? (setOfBookDTO.getSobCode() + " - " + setOfBookDTO.getSobName())
                            : StringUtils.EMPTY);
                    rowData.put("postingDate", ExcelUtils.getDateString(item.getPostingDate()));
                    rowData.put("docDate", ExcelUtils.getDateString(item.getDocDate()));

                    ExcelRow excelRow = new ExcelRow();
                    excelRow.setStyle(styleAlignLeft);
                    excelRow.setData(rowData);

                    return excelRow;
                })
                .collect(Collectors.toList());

        // Style Width Header
        Map<String, Object> styleWidthRow = new LinkedHashMap<>();
        styleWidthRow.put("setOfBook", 25D);
        styleWidthRow.put("description", 40D);

        List<ExcelHeader> excelHeaders = renderExcelHeaderExchangeRateEvaluate(styleWidthRow);

        Map<String, Object> listDataFieldsTemplate = new HashMap<>();

        return ExcelUtils.processExportData(file, listDataFieldsTemplate, excelHeaders, excelRows, reportRequest.getExportType());
    }

    private List<ExcelHeader> renderExcelHeaderExchangeRateEvaluate(Map<String, Object> styleWidthRow) {
        Map<String, ExcelHeaderDTO> renderHeaderExcel = new LinkedHashMap<>();

        // Custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY);

        // Custom style align trai
        Map<String, Object> styleWidthAlignLeft = new HashMap<>();
        styleWidthAlignLeft.put(Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY);
        styleWidthAlignLeft.put("widthRow", styleWidthRow);

        renderHeaderExcel.put("stt", new ExcelHeaderDTO("index", styleAlignLeft));
        renderHeaderExcel.put("exRateEvaluateStage", new ExcelHeaderDTO("Trạng thái", styleAlignLeft));
        renderHeaderExcel.put("exRateEvaluateNumber", new ExcelHeaderDTO("Đánh giá tỷ giá", styleAlignLeft));
        renderHeaderExcel.put("description", new ExcelHeaderDTO("Diễn giải", styleWidthAlignLeft));
        renderHeaderExcel.put("periodName", new ExcelHeaderDTO("Kỳ", styleAlignLeft));
        renderHeaderExcel.put("setOfBook", new ExcelHeaderDTO("Sổ kế toán", styleWidthAlignLeft));
        renderHeaderExcel.put("postingDate", new ExcelHeaderDTO("Ngày hạch toán", styleAlignLeft));
        renderHeaderExcel.put("docDate", new ExcelHeaderDTO("Ngày chứng từ", styleAlignLeft));

        return ExcelUtils.convertToHeaders(renderHeaderExcel);
    }

    private GLReportRequest convertJsonToDTO(String jsonData) {
        GLReportRequest reportRequest = ExcelUtils.convertJsonToDTO(jsonData, GLReportRequest.class);

        if (ObjectUtils.isEmpty(reportRequest.getExportType()) || reportRequest.getExportType().equals(StringUtils.EMPTY)) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.common_export_not_found_file);
        }

        return reportRequest;
    }

}
