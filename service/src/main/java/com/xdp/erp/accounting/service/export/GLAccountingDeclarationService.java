package com.xdp.erp.accounting.service.export;

import com.xdp.document.utils.Constants;
import com.xdp.erp.accounting.model.EREAccount;
import com.xdp.erp.accounting.model.EREAccountingDeclaration;
import com.xdp.erp.accounting.process.ExcelHeader;
import com.xdp.erp.accounting.process.ExcelRow;
import com.xdp.erp.accounting.repo.EREAccountRepo;
import com.xdp.erp.accounting.repo.EREAccountingDeclarationRepo;
import com.xdp.erp.accounting.request.export.GLReportRequest;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.erp.accounting.utils.CommonUtils;
import com.xdp.erp.accounting.utils.excel_helper.ExcelHeaderDTO;
import com.xdp.erp.accounting.utils.excel_helper.ExcelUtils;
import com.xdp.erp.md.share.dto.AccountChartDTO;
import com.xdp.erp.md.share.dto.AccountDTO;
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
public class GLAccountingDeclarationService {

    EREAccountingDeclarationRepo repo;
    EREAccountRepo ereAccountRepo;
    ErpMdModuleService erpMdModuleService;

    /**
     * Đánh giá tỷ giá cuối kỳ ---> Khai báo bút toán
     */
    public ResponseEntity<?> exportDataAccountingDeclaration(Long cid, String uid, MultipartFile file, String jsonData) throws Exception {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException("not-input");
        }

        GLReportRequest reportRequest = convertJsonToDTO(jsonData);

        List<EREAccountingDeclaration> listData = repo.findAllByCompanyIdAndIdIn(cid, reportRequest.getGlAccountingDeclarationIds())
                .orElse(Collections.emptyList());

        if (ObjectUtils.isEmpty(listData)) {
            throw new BusinessException("common.export.not_found.data");
        }

        // Lay du lieu Tai khoan Map theo ID
        Map<Long, AccountDTO> accountDTOByMap = getAccountDTOByMap(cid);

        // Lay du lieu Tai khoan Map theo ID
        Map<Long, EREAccount> ereAccountByMap = getEREAccountByMap(cid);

        // Lay du lieu Tai khoan Map theo ID
        Map<Long, AccountChartDTO> accountChartDTOMap = getAccountChartDTOByMap(cid, uid);

        // Custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY);

        AtomicInteger rowIndex = new AtomicInteger(1);
        List<ExcelRow> excelRows = listData
                .stream()
                .map(item -> {
                    AccountDTO postingAccountDTO = accountDTOByMap.getOrDefault(item.getPostingAccountId(), new AccountDTO());
                    AccountDTO reEvaluateAccountDTO = accountDTOByMap.getOrDefault(item.getReEvaluateAccountId(), new AccountDTO());

                    EREAccount ereAccount = ereAccountByMap.getOrDefault(item.getId(), new EREAccount());
                    AccountDTO accountDTO = accountDTOByMap.getOrDefault(ereAccount.getAccountId(), new AccountDTO());

                    AccountChartDTO accountChartDTO = accountChartDTOMap.getOrDefault(item.getCoaId(), new AccountChartDTO());

                    ExcelRow excelRow = new ExcelRow();

                    Map<String, Object> rowData = new LinkedHashMap<>();
                    rowData.put("stt", rowIndex.getAndIncrement());
                    rowData.put("accDeclarationCode", item.getAccDeclarationCode());
                    rowData.put("accDeclarationName", item.getAccDeclarationName());
                    rowData.put("accountChart", accountChartDTO.getCoaCode() + " - " + accountChartDTO.getCoaName());
                    rowData.put("accountCode", accountDTO.getAccountCode());
                    rowData.put("postingAccountCode", postingAccountDTO.getAccountCode());
                    rowData.put("reEvaluateAccountCode", reEvaluateAccountDTO.getAccountCode());
                    rowData.put("exchangeRateTypeName", getExchangeRateTypeName(item.getExchangeRateTypeId().intValue()));
                    rowData.put("description", item.getDescription());
                    rowData.put("statusName", getStatusName(item.getStatus()));

                    excelRow.setStyle(styleAlignLeft);
                    excelRow.setData(rowData);
                    return excelRow;
                })
                .collect(Collectors.toList());

        // Style Width Header
        Map<String, Object> styleWidthRow = new LinkedHashMap<>();
        List<ExcelHeader> excelHeaders = renderExcelHeaderAccountingDeclaration(styleWidthRow);

        Map<String, Object> listDataFieldsTemplate = new HashMap<>();

        return ExcelUtils.processExportData(file, listDataFieldsTemplate, excelHeaders, excelRows, reportRequest.getExportType());
    }

    private List<ExcelHeader> renderExcelHeaderAccountingDeclaration(Map<String, Object> styleWidthRow) {
        Map<String, ExcelHeaderDTO> renderHeaderExcel = new LinkedHashMap<>();

        // Custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY);

        renderHeaderExcel.put("stt", new ExcelHeaderDTO("index", styleAlignLeft));
        renderHeaderExcel.put("accDeclarationCode", new ExcelHeaderDTO("Mã bút toán", styleAlignLeft));
        renderHeaderExcel.put("accDeclarationName", new ExcelHeaderDTO("Tên bút toán", styleAlignLeft));
        renderHeaderExcel.put("accountChart", new ExcelHeaderDTO("Hệ thống tài khoản", styleAlignLeft));
        renderHeaderExcel.put("accountCode", new ExcelHeaderDTO("Tài khoản được đánh giá", styleAlignLeft));
        renderHeaderExcel.put("postingAccountCode", new ExcelHeaderDTO("Tài khoản hạch toán", styleAlignLeft));
        renderHeaderExcel.put("reEvaluateAccountCode", new ExcelHeaderDTO("Tài khoản đánh giá lại", styleAlignLeft));
        renderHeaderExcel.put("exchangeRateTypeName", new ExcelHeaderDTO("Loại tỷ giá", styleAlignLeft));
        renderHeaderExcel.put("description", new ExcelHeaderDTO("Mô tả", styleAlignLeft));
        renderHeaderExcel.put("statusName", new ExcelHeaderDTO("Trạng thái", styleAlignLeft));

        return ExcelUtils.convertToHeaders(renderHeaderExcel);
    }

    private GLReportRequest convertJsonToDTO(String jsonData) {
        GLReportRequest reportRequest = ExcelUtils.convertJsonToDTO(jsonData, GLReportRequest.class);

        if (ObjectUtils.isEmpty(reportRequest.getExportType()) || reportRequest.getExportType().equals(StringUtils.EMPTY)) {
            throw new BusinessException("common.export.not_found.file");
        }

        return reportRequest;
    }

    private Map<Long, AccountDTO> getAccountDTOByMap(Long cid) {
        List<AccountDTO> accountDTOs = erpMdModuleService.getAllAccountByCid(cid);
        return CommonUtils.collectToMap(
                accountDTOs,
                AccountDTO::getId,
                Function.identity(),
                Comparator.comparing(AccountDTO::getCreateDate).reversed()
        );
    }

    private Map<Long, EREAccount> getEREAccountByMap(Long cid) {
        List<EREAccount> ereAccounts = ereAccountRepo.getDataByCompanyId(cid).orElse(Collections.emptyList());
        return CommonUtils.collectToMap(
                ereAccounts,
                EREAccount::getAccountingDeclarationId,
                Function.identity(),
                Comparator.comparing(EREAccount::getCreateDate).reversed()
        );
    }

    private Map<Long, AccountChartDTO> getAccountChartDTOByMap(Long cid, String uid) {
        List<AccountChartDTO> accountChartDTOs = erpMdModuleService.getAccountChartDTOs(cid, uid);
        return CommonUtils.collectToMap(
                accountChartDTOs,
                AccountChartDTO::getId,
                Function.identity(),
                Comparator.comparing(AccountChartDTO::getCreateDate).reversed()
        );
    }

    private String getExchangeRateTypeName(Integer value) {
        String name = StringUtils.EMPTY;
        if (ObjectUtils.isEmpty(value)) {
            return name;
        }
        switch (value) {
            case 1:
                name = "Tỉ giá mua vào";
                break;
            case 2:
                name = "Tỉ giá bán ra";
                break;
            case 3:
                name = "Tỉ giá bình quân";
                break;
            case 4:
                name = "Tỉ giá tham chiếu";
                break;
            default:
                break;
        }
        return name;
    }

    private String getStatusName(Integer value) {
        String name = StringUtils.EMPTY;
        if (ObjectUtils.isEmpty(value)) {
            return name;
        }
        switch (value) {
            case 0:
                name = "Không hoạt động";
                break;
            case 1:
                name = "Hoạt động";
                break;
            default:
                break;
        }
        return name;
    }

}
