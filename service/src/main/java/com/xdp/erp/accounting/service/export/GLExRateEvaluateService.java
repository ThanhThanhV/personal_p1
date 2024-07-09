package com.xdp.erp.accounting.service.export;

import com.xdp.document.utils.Constants;
import com.xdp.erp.accounting.model.ExRateEvaluate;
import com.xdp.erp.accounting.process.ExcelHeader;
import com.xdp.erp.accounting.process.ExcelRow;
import com.xdp.erp.accounting.repo.ExRateEvaluateRepo;
import com.xdp.erp.accounting.request.export.GLReportRequest;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.erp.accounting.utils.CommonUtils;
import com.xdp.erp.accounting.utils.DateTimeUtils;
import com.xdp.erp.accounting.utils.excel_helper.ExcelHeaderDTO;
import com.xdp.erp.accounting.utils.excel_helper.ExcelUtils;
import com.xdp.erp.md.share.dto.PeriodDTO;
import com.xdp.erp.md.share.dto.SetOfBookDTO;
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
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
@Log4j2
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class GLExRateEvaluateService {

    ExRateEvaluateRepo repo;
    ErpMdModuleService erpMdModuleService;

    /**
     * Đánh giá tỷ giá cuối kỳ ---> Danh sách đánh giá tỷ giá
     */
    public ResponseEntity<?> exportDataExchangeRateEvaluate(Long cid, String uid, MultipartFile file, String jsonData) throws Exception {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException("not-input");
        }

        GLReportRequest reportRequest = convertJsonToDTO(jsonData);

        List<ExRateEvaluate> listData = repo.findAllByCompanyIdAndIdIn(cid, reportRequest.getGlExRateEvaluateIds())
                .orElse(Collections.emptyList());

        if (ObjectUtils.isEmpty(listData)) {
            throw new BusinessException("common.export.not_found.data");
        }

        // Lay du lieu So ke toan Map theo ID
        Map<Long, SetOfBookDTO> setOfBookDTOByMap = getSetOfBookDTOByMap(cid, uid);

        // Lay du lieu Ky hach toan Map theo ID
        Map<Long, PeriodDTO> periodDTOByMap = getPeriodDTOByMap(cid, uid);

        // Custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY);

        AtomicInteger rowIndex = new AtomicInteger(1);
        List<ExcelRow> excelRows = listData
                .stream()
                .map(item -> {
                    SetOfBookDTO setOfBookDTO = setOfBookDTOByMap
                            .getOrDefault(item.getSobId(), new SetOfBookDTO());

                    PeriodDTO periodDTO = periodDTOByMap
                            .getOrDefault(item.getPeriodId(), new PeriodDTO());

                    ExcelRow excelRow = new ExcelRow();

                    Map<String, Object> rowData = new LinkedHashMap<>();
                    rowData.put("stt", rowIndex.getAndIncrement());
                    rowData.put("exRateEvaluateStage", getExRateEvaluateStage(item.getExRateEvaluateStage()));
                    rowData.put("exRateEvaluateNumber", item.getExRateEvaluateNumber());
                    rowData.put("description", item.getDescription());
                    rowData.put("periodName", periodDTO.getPeriodName());
                    rowData.put("setOfBook", setOfBookDTO.getSobCode() + " - " + setOfBookDTO.getSobName());
                    rowData.put("postingDate", getDateString(item.getPostingDate()));
                    rowData.put("docDate", getDateString(item.getDocDate()));

                    excelRow.setStyle(styleAlignLeft);
                    excelRow.setData(rowData);
                    return excelRow;
                })
                .collect(Collectors.toList());

        // Style Width Header
        Map<String, Object> styleWidthRow = new LinkedHashMap<>();
        styleWidthRow.put("setOfBook", 25D);
        styleWidthRow.put("description", 45D);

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
            throw new BusinessException("common.export.not_found.file");
        }

        return reportRequest;
    }

    private Map<Long, SetOfBookDTO> getSetOfBookDTOByMap(Long cid, String uid) {
        List<SetOfBookDTO> setOfBookDTOs = erpMdModuleService.getSetOfBookDTOs(cid, uid);
        return CommonUtils.collectToMap(
                setOfBookDTOs,
                SetOfBookDTO::getId,
                Function.identity(),
                Comparator.comparing(SetOfBookDTO::getCreateDate).reversed()
        );
    }

    private Map<Long, PeriodDTO> getPeriodDTOByMap(Long cid, String uid) {
        List<PeriodDTO> periodDTOs = erpMdModuleService.getAllPeriodDTO(cid, uid);
        return CommonUtils.collectToMap(
                periodDTOs,
                PeriodDTO::getId,
                Function.identity(),
                Comparator.comparing(PeriodDTO::getCreateDate).reversed()
        );
    }

    private String getExRateEvaluateStage(Integer value) {
        String name = StringUtils.EMPTY;
        if (ObjectUtils.isEmpty(value)) {
            return name;
        }
        switch (value) {
            case 1:
                name = "Nháp";
                break;
            case 2:
                name = "Chờ phê duyệt";
                break;
            case 3:
                name = "Duyệt";
                break;
            case 4:
                name = "Từ chối";
                break;
            default:
                break;
        }
        return name;
    }

    private String getDateString(Date date) {
        return ObjectUtils.isNotEmpty(date)
                ? DateTimeUtils.formatDate(date, DateTimeUtils.FORMAT_4)
                : null;
    }

}
