package com.xdp.erp.accounting.service;

import com.aspose.cells.PageOrientationType;
import com.aspose.cells.SaveFormat;
import com.xdp.erp.accounting.dto.balanceSheet.BalanceSheetDTO;
import com.xdp.erp.accounting.model.OffsettingAccountHistory;
import com.xdp.erp.accounting.process.ExcelAccountingProcessor;
import com.xdp.erp.accounting.process.ExcelHeader;
import com.xdp.erp.accounting.process.ExcelRow;
import com.xdp.erp.accounting.process.ExcelSheet;
import com.xdp.erp.accounting.repo.OffsettingAccountHistoryRepo;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.erp.accounting.utils.ConstantsAccounting;


import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.MapperUtils;
import com.xdp.md.sdk.dto.erp.ErpAccountDTO;
import com.xdp.md.sdk.dto.erp.*;
import com.xdp.md.sdk.dto.erp.ErpAccountDTO;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.math.BigDecimal;
import java.text.Collator;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.*; 
import java.time.*;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class BalanceSheetReportService {

    private final OffsettingAccountHistoryRepo offsettingAccountHistoryRepo;
    private final ErpMdModuleService erpMdModuleService;

    private final Collator collator;


    private static final String LANGUAGE = "vi";

    public BalanceSheetReportService(OffsettingAccountHistoryRepo offsettingAccountHistoryRepo, ErpMdModuleService erpMdModuleService) {
        this.offsettingAccountHistoryRepo = offsettingAccountHistoryRepo;
        this.erpMdModuleService = erpMdModuleService;
        collator = Collator.getInstance(new Locale(LANGUAGE));
        collator.setStrength(Collator.TERTIARY);
    }

    public Map<String, Object> reportBalanceSheet(Long cid, String uid, Long fiscalYearId, Long fromPeriod, Long toPeriod, Long reportId) {
        //Get all account with cid
        List<ErpAccountDTO> ErpAccountDTOS = erpMdModuleService.getAllAccountByCid(cid, uid);
        if (ObjectUtils.isEmpty(ErpAccountDTOS)) {
            return new HashMap<>();
        }
        //Get all report criteria by reportId and cid
        List<ReportCriteriaDTO> reportCriteriaDTOS = erpMdModuleService.getReportCriteriaByReportId(uid, cid, reportId);
        reportCriteriaDTOS.sort(Comparator.comparing(ReportCriteriaDTO::getCriteriaCode, collator));
        List<Long> reportCriteriaIds = reportCriteriaDTOS.stream().map(ReportCriteriaDTO::getId).collect(Collectors.toList());

        if (ObjectUtils.isEmpty(reportCriteriaIds)) {
            return new HashMap<>();
        }
        //Get all account criteria by report criteria ids
        List<AccountCriteriaDTO> accountCriteriaDTOS = erpMdModuleService.getAccountCriteriaByCriteriaReportIds(cid, reportCriteriaIds);

        //Find period in fiscal year
        List<ExtendPeriodDTO> periodDTOS = new ArrayList<>();
        if (Objects.nonNull(fiscalYearId)) {
            periodDTOS = erpMdModuleService.getPeriodByFiscalYearId(cid, uid, fiscalYearId);
        }
        ExtendPeriodDTO fromPeriodDTO = periodDTOS.stream().filter(p -> p.getId().equals(fromPeriod)).findFirst().orElse(null);
        ExtendPeriodDTO toPeriodDTO = periodDTOS.stream().filter(p -> p.getId().equals(toPeriod)).findFirst().orElse(null);
        if (Objects.isNull(fromPeriodDTO) || Objects.isNull(toPeriodDTO)) {
            throw new BusinessException(Constants.ValidationCode.not_found_period_in_fiscal_year);
        }

        List<PeriodDTO> listBeforeToPeriod = erpMdModuleService.getBeforePeriod(cid, uid, toPeriodDTO.getId());
        //sort Date desc in array
        listBeforeToPeriod.sort(Comparator.comparing(PeriodDTO::getStartDate).reversed());

        List<PeriodDTO> listBeforeFromPeriod = listBeforeToPeriod.stream()
                .filter(p -> p.getStartDate().compareTo(fromPeriodDTO.getStartDate()) <= 0)
                .sorted(Comparator.comparing(PeriodDTO::getStartDate).reversed()).collect(Collectors.toList());

        //Calculate criteria
        List<BalanceSheetDTO> balanceSheetDTOList = new ArrayList<>();
        //Find parent-child criteria
        Map<Long, Long> mapCompare = new LinkedHashMap<>();
        Map<Long, BalanceSheetDTO> mapBalanceSheetDTO = new LinkedHashMap<>();
        for (ReportCriteriaDTO reportCriteriaDTO : reportCriteriaDTOS) {
            if (reportCriteriaDTO.getCompareWith() != null)
                mapCompare.put(reportCriteriaDTO.getId(), reportCriteriaDTO.getCompareWith());
            BalanceSheetDTO balanceSheetDTO = new BalanceSheetDTO();
            if (reportCriteriaDTO.getParentId() == null) {
                balanceSheetDTO.setCriteriaId(reportCriteriaDTO.getId());
                balanceSheetDTO.setCriteriaCode(reportCriteriaDTO.getCriteriaCode());
                balanceSheetDTO.setCriteriaName(reportCriteriaDTO.getCriteriaName());
                balanceSheetDTO.setCriteriaDisclosure(reportCriteriaDTO.getDisclosure());
                balanceSheetDTO.setIsBold(reportCriteriaDTO.getIsBold());
                balanceSheetDTO.setIsItalic(reportCriteriaDTO.getIsItalic());
                balanceSheetDTO.setBsType(reportCriteriaDTO.getBsType());
                balanceSheetDTO.setPnlType(reportCriteriaDTO.getPnlType());
                setChildrenBalanceSheetDTO(balanceSheetDTO, reportCriteriaDTOS);

                if (ObjectUtils.isEmpty(balanceSheetDTO.getChildBalanceSheetDTO())) {
                    List<AccountCriteriaDTO> accountCriteria = accountCriteriaDTOS.stream()
                            .filter(ac -> ac.getCriteriaId().equals(balanceSheetDTO.getCriteriaId()))
                            .collect(Collectors.toList());
                    //calculate open balance
                    BigDecimal openBalance = calculateTotalAmountForCriteria(cid, ErpAccountDTOS, fromPeriodDTO.getId(),
                            accountCriteria, Constants.TYPE.openingBalance.v(), listBeforeFromPeriod);
                    balanceSheetDTO.setOpenBalance(openBalance);
                    //calculate end balance
                    BigDecimal endBalance = calculateTotalAmountForCriteria(cid, ErpAccountDTOS, toPeriodDTO.getId(),
                            accountCriteria, Constants.TYPE.closingBalance.v(), listBeforeToPeriod);
                    balanceSheetDTO.setEndBalance(endBalance);
                } else {
                    getChildrenBalanceSheet(balanceSheetDTO, accountCriteriaDTOS, cid,
                            ErpAccountDTOS, fromPeriodDTO.getId(), toPeriodDTO.getId(), listBeforeFromPeriod, listBeforeToPeriod, mapBalanceSheetDTO);
                    balanceSheetDTO.calculateOpenBalancesRecursive();
                    balanceSheetDTO.calculateEndBalancesRecursive();
                }
                mapBalanceSheetDTO.put(balanceSheetDTO.getCriteriaId(), balanceSheetDTO);
                balanceSheetDTOList.add(balanceSheetDTO);
            }
        }
//        for (BalanceSheetDTO balanceSheetDTO : balanceSheetDTOList) {
//            //no child -> calculate by its account criteria
//            if (ObjectUtils.isEmpty(balanceSheetDTO.getChildBalanceSheetDTO())) {
//                List<AccountCriteriaDTO> accountCriteria = accountCriteriaDTOS.stream()
//                        .filter(ac -> ac.getCriteriaId().equals(balanceSheetDTO.getCriteriaId()))
//                        .collect(Collectors.toList());
//                //calculate open balance
//                BigDecimal openBalance = calculateTotalAmountForCriteria(cid, ErpAccountDTOS, fromPeriodDTO.getId(),
//                        accountCriteria, Constants.TYPE.openingBalance.v(), listBeforeFromPeriod);
//
//                balanceSheetDTO.setOpenBalance(openBalance);
//
//                //calculate end balance
//                BigDecimal endBalance = calculateTotalAmountForCriteria(cid, ErpAccountDTOS, toPeriodDTO.getId(),
//                        accountCriteria, Constants.TYPE.closingBalance.v(), listBeforeToPeriod);
//                balanceSheetDTO.setEndBalance(endBalance);
//            } else {
//                getChildrenBalanceSheet(balanceSheetDTO, accountCriteriaDTOS, cid,
//                        ErpAccountDTOS, fromPeriodDTO.getId(), toPeriodDTO.getId(), listBeforeFromPeriod, listBeforeToPeriod);
//                balanceSheetDTO.calculateOpenBalancesRecursive();
//                balanceSheetDTO.calculateEndBalancesRecursive();
//            }
//        }
        Map<String, Object> result = new HashMap<>();
        result.put("list", balanceSheetDTOList);
        List<String> listWarning = new ArrayList<>();
        mapCompare.forEach((k, v) -> {
            BalanceSheetDTO balanceSheetOne = mapBalanceSheetDTO.get(k);
            BalanceSheetDTO balanceSheetTwo = mapBalanceSheetDTO.get(v);
            if (balanceSheetOne != null && balanceSheetTwo != null) {
                StringBuilder stringMessage = new StringBuilder();
                Boolean check = Boolean.TRUE;
                if(!balanceSheetOne.getOpenBalance().equals(balanceSheetTwo.getOpenBalance())) {
                    check = Boolean.FALSE;
                    stringMessage.append(ConstantsAccounting.getLocalisedText("begin-year-number"));
                }
                if(!balanceSheetOne.getEndBalance().equals(balanceSheetTwo.getEndBalance())) {
                    if(check.equals(Boolean.FALSE)) stringMessage.append(" ").append(ConstantsAccounting.getLocalisedText("and")).append(" ");
                    check = Boolean.FALSE;
                    stringMessage.append(ConstantsAccounting.getLocalisedText("end-year-number"));
                }
                if(check.equals(Boolean.FALSE)){
                    stringMessage.append(" ").append(ConstantsAccounting.getLocalisedText("belong-to-account-not-equal",new Object[]{balanceSheetOne.getCriteriaName(),balanceSheetTwo.getCriteriaName()})).append(" ");
                    listWarning.add(stringMessage.toString());
                }
            }
        });
        result.put("warning", listWarning);
        return result;
    }

    private BigDecimal calculateTotalAmountForCriteria(Long cid, List<ErpAccountDTO> ErpAccountDTOS,
                                                       Long currentPeriodId,
                                                       List<AccountCriteriaDTO> accountCriteria, Integer type,
                                                       List<PeriodDTO> listBeforePeriod) {
        BigDecimal totalAmount = BigDecimal.ZERO;
        for (AccountCriteriaDTO accountCriteriaDTO : accountCriteria) {
            //get account code from list all account
            List<Long> accountIds = getAccountIdsInCriteria(ErpAccountDTOS, accountCriteriaDTO);
            List<OffsettingAccountHistory> accountHistories = new ArrayList<>();
            for (Long id : accountIds) {
                OffsettingAccountHistory accountHistoryFromPeriod = getAccountHistoryInBeforePeriod(id, cid, listBeforePeriod);
                if (accountHistoryFromPeriod != null) {
                    accountHistories.add(accountHistoryFromPeriod);
                }
            }
            BigDecimal totalPerCriteria = sumBalanceAccountHistory(type, accountHistories, currentPeriodId);
            totalAmount = totalAmount.add(totalPerCriteria);
        }
        return totalAmount;
    }

    private OffsettingAccountHistory getAccountHistoryInBeforePeriod(Long accountId, Long cid,
                                                           List<PeriodDTO> listBeforePeriod) {
        for (PeriodDTO periodDTO : listBeforePeriod) {
            List<OffsettingAccountHistory> histories = offsettingAccountHistoryRepo
                    .findByCompanyIdAndAccountIdInAndPeriodIdInAndStatus(cid, List.of(accountId), List.of(periodDTO.getId()), Constants.ENTITY_ACTIVE);
            if (!histories.isEmpty()) {
                return histories.get(0);
            }
        }
        return null;
    }

    private List<Long> getAccountIdsInCriteria(List<ErpAccountDTO> ErpAccountDTOS, AccountCriteriaDTO accountCriteriaDTO) {
        //get account code from list all account
        Long fromAccountCode = ErpAccountDTOS.stream()
                .filter(acc -> Objects.nonNull(accountCriteriaDTO.getFromAccountId())
                        && acc.getId().equals(accountCriteriaDTO.getFromAccountId()))
                .findFirst().orElse(new ErpAccountDTO()).getRefAccountCode();

        if (Objects.isNull(fromAccountCode)) {
            throw new BusinessException(Constants.ValidationCode.not_found_from_account_code_in_criteria);
        }
        Long toAccountCode = ErpAccountDTOS.stream()
                .filter(acc -> Objects.nonNull(accountCriteriaDTO.getToAccountId())
                        && acc.getId().equals(accountCriteriaDTO.getToAccountId()))
                .findFirst().orElse(new ErpAccountDTO()).getRefAccountCode();

        //Get List accountIds in range from - to
        List<Long> accountIds;
        if (!Objects.isNull(toAccountCode)) {
            accountIds = ErpAccountDTOS.stream()
                    .filter(acc -> (fromAccountCode <= acc.getRefAccountCode()
                            && acc.getRefAccountCode() <= toAccountCode))
                    .map(ErpAccountDTO::getId)
                    .collect(Collectors.toList());
        } else {
            accountIds = ErpAccountDTOS.stream()
                    .filter(acc -> fromAccountCode.equals(acc.getRefAccountCode()))
                    .map(ErpAccountDTO::getId)
                    .collect(Collectors.toList());
        }
        return accountIds;
    }

    private BigDecimal sumBalanceAccountHistory(int type, List<OffsettingAccountHistory> accountHistories, Long currentPeriodId) {
        BigDecimal totalBalance = BigDecimal.ZERO;
        for (OffsettingAccountHistory ah : accountHistories) {
            // openingDebitBalance/openingCreditBalance và closingDebitBalance/closingCreditBalance của
            // offsetting_account_history đều lưu không âm (2 cột tách biệt) — khác ptdDebitBalance/
            // ptdCreditBalance bên AccountHistory (cột Có mang dấu âm) — nên quy về số dư ròng có dấu
            // (dương = dư Nợ, âm = dư Có) bằng debit - credit thay vì cộng trực tiếp.
            if (type == Constants.TYPE.openingBalance.v()) {
                if (ah.getPeriodId().equals(currentPeriodId)) {
                    totalBalance = totalBalance.add(nullSafe(ah.getOpeningDebitBalance()).subtract(nullSafe(ah.getOpeningCreditBalance())));
                } else {
                    totalBalance = totalBalance.add(nullSafe(ah.getClosingDebitBalance()).subtract(nullSafe(ah.getClosingCreditBalance())));
                }
            } else if (type == Constants.TYPE.closingBalance.v()) {
                totalBalance = totalBalance.add(nullSafe(ah.getClosingDebitBalance()).subtract(nullSafe(ah.getClosingCreditBalance())));
            }
        }
        return totalBalance;
    }

    private static BigDecimal nullSafe(BigDecimal value) {
        return value != null ? value : BigDecimal.ZERO;
    }

    private void setChildrenBalanceSheetDTO(BalanceSheetDTO balanceSheetDTO, List<ReportCriteriaDTO> reportCriteriaDTOS) {
        List<BalanceSheetDTO> childBalanceSheet = reportCriteriaDTOS.stream()
                .filter(rc -> Objects.nonNull(rc.getParentId()) && rc.getParentId().equals(balanceSheetDTO.getCriteriaId()))
                .map(rc2 -> {
                    BalanceSheetDTO child = new BalanceSheetDTO();
                    child.setCriteriaId(rc2.getId());
                    child.setCriteriaCode(rc2.getCriteriaCode());
                    child.setCriteriaName(rc2.getCriteriaName());
                    child.setCriteriaDisclosure(rc2.getDisclosure());
                    child.setIsBold(rc2.getIsBold());
                    child.setIsItalic(rc2.getIsItalic());
                    child.setBsType(rc2.getBsType());
                    child.setPnlType(rc2.getPnlType());
                    return child;
                }).collect(Collectors.toList());
        balanceSheetDTO.setChildBalanceSheetDTO(childBalanceSheet);
        for (BalanceSheetDTO child : childBalanceSheet) {
            setChildrenBalanceSheetDTO(child, reportCriteriaDTOS);
        }
    }

    private BalanceSheetDTO getChildrenBalanceSheet(BalanceSheetDTO balanceSheetDTO, List<AccountCriteriaDTO> accountCriteriaDTOS,
                                                    Long cid, List<ErpAccountDTO> erpAccountDTOS,
                                                    Long fromPeriodId,
                                                    Long toPeriodId,
                                                    List<PeriodDTO> listBeforeFromPeriod,
                                                    List<PeriodDTO> listBeforeToPeriod, Map<Long, BalanceSheetDTO> mapBalanceSheetDTO) {
        List<BalanceSheetDTO> childBalanceSheet = balanceSheetDTO.getChildBalanceSheetDTO();
        for (BalanceSheetDTO child : childBalanceSheet) {
            List<AccountCriteriaDTO> accountCriteriaEachChild = accountCriteriaDTOS.stream()
                    .filter(ac -> ac.getCriteriaId().equals(child.getCriteriaId()))
                    .collect(Collectors.toList());
            BigDecimal openBalance = calculateTotalAmountForCriteria(cid, erpAccountDTOS, fromPeriodId,
                    accountCriteriaEachChild, Constants.TYPE.openingBalance.v(), listBeforeFromPeriod);
            child.setOpenBalance(openBalance);
            BigDecimal endBalance = calculateTotalAmountForCriteria(cid, erpAccountDTOS, toPeriodId,
                    accountCriteriaEachChild, Constants.TYPE.closingBalance.v(), listBeforeToPeriod);
            child.setEndBalance(endBalance);
            mapBalanceSheetDTO.put(child.getCriteriaId(), child);
            getChildrenBalanceSheet(child, accountCriteriaDTOS, cid, erpAccountDTOS, fromPeriodId,
                    toPeriodId, listBeforeFromPeriod, listBeforeToPeriod, mapBalanceSheetDTO);
        }
        return balanceSheetDTO;
    }


    public Object exportBalanceSheetReport(Long cid, String uid, Long fiscalYearId, Long fromPeriod, Long toPeriod, Long reportId, MultipartFile file, String type) throws Exception {
     var  result = reportBalanceSheet(cid, uid, fiscalYearId, fromPeriod, toPeriod, reportId);
        List<Map<String, Object>> resultList = (List<Map<String, Object>>) result.get("list");

        Map<String,Object> listDataFieldsTemplate = new HashMap<>();

        List<BalanceSheetDTO> data = (List<BalanceSheetDTO>) MapperUtils.map(resultList,BalanceSheetDTO.class);

        data.sort((a1, a2) -> a1.getCriteriaCode().compareTo(a2.getCriteriaCode()));

        List<BalanceSheetDTO> flatList = new ArrayList<>();

        for (BalanceSheetDTO dto : data) {
            flattenBalanceSheetDTO(dto, flatList);
        }

        List<Map<String, Object>> resultMapList = flatList.stream()
                .map(dto -> {
                    Map<String, Object> map = new HashMap<>();
                    map.put("criteriaCode", dto.getCriteriaCode());
                    map.put("criteriaName", dto.getCriteriaName());
                    map.put("criteriaDisclosure",dto.getCriteriaDisclosure());
                    if(dto.getOpenBalance().compareTo(BigDecimal.ZERO)>=0){
                        map.put("openBalance",formatAmount( dto.getOpenBalance().abs()));
                    }
                    else if(dto.getOpenBalance().compareTo(BigDecimal.ZERO)<0){
                        map.put("openBalance","("+formatAmount( dto.getOpenBalance().abs())+")");
                    }

                    if(dto.getEndBalance().compareTo(BigDecimal.ZERO)>=0){
                        map.put("endBalance",formatAmount( dto.getEndBalance().abs()));
                    }
                    else if(dto.getEndBalance().compareTo(BigDecimal.ZERO)<0){
                        map.put("endBalance","("+formatAmount( dto.getEndBalance().abs())+")");
                    }

                    return map;
                })
                .collect(Collectors.toList());


//        listDataFieldsTemplate.put("fromDate",fromDate);
//        listDataFieldsTemplate.put("toDate",toDate);

        return  BalanceSheetReportExport(cid,uid,file,resultMapList,listDataFieldsTemplate,type);
    }

    private static void flattenBalanceSheetDTO(BalanceSheetDTO dto, List<BalanceSheetDTO> flatList) {
        flatList.add(dto);
        if (dto.getChildBalanceSheetDTO() != null) {
            for (BalanceSheetDTO child : dto.getChildBalanceSheetDTO()) {
                flattenBalanceSheetDTO(child, flatList);
            }
        }
    }


    public ResponseEntity BalanceSheetReportExport(Long cid, String uid, MultipartFile file, List<Map<String, Object>> resultMapList, Map<String, Object> listDataFieldsTemplate, String type) throws Exception {
        InputStream inputStream = null;
        if (file != null) {
            try {
                inputStream = file.getInputStream();
            } catch (Exception ex) {
                System.out.println(ex);
            }
        }

        if (inputStream != null) {
            Workbook workbook = new XSSFWorkbook(inputStream);
            Sheet sheet = workbook.getSheetAt(0); // Lấy sheet đầu tiên, bạn có thể thay đổi nếu cần
            for (Row row : sheet) {
                for (Cell cell : row) {
                    if (cell.getCellType() == CellType.STRING) {
                        String cellValue = cell.getStringCellValue();
                        for (Map.Entry<String, Object> entry : listDataFieldsTemplate.entrySet()) {
                            String placeholder = "${" + entry.getKey() + "}";
                            if (cellValue.contains(placeholder)) {
                                cellValue = cellValue.replace(placeholder, entry.getValue().toString());
                            }
                        }
                        cell.setCellValue(cellValue);
                    }
                }
            }

            // Ghi workbook đã cập nhật vào một ByteArrayOutputStream
            ByteArrayOutputStream updatedInputStream = new ByteArrayOutputStream();
            workbook.write(updatedInputStream);
            workbook.close();
            inputStream.close();

            // Đổi inputStream thành updatedInputStream
            inputStream = new ByteArrayInputStream(updatedInputStream.toByteArray());
        }

        List<Map<String, Object>> listResult = resultMapList;
        //tao format ListExcelSheet
        ExcelSheet excelSheet = new ExcelSheet();
        //ten trung voi ten sheet trong template hoac de trong
        excelSheet.setName("Sheet1");
        excelSheet.setCode("Sheet1");
        //tao style cho sheet
        Map<String, Object> styleExcelSheet = new HashMap<>();
        Map<String, Object> paperSetup = new HashMap<>();
        paperSetup.put("orientation", PageOrientationType.LANDSCAPE);
        styleExcelSheet.put("paperSetup", paperSetup);
        excelSheet.setStyle(styleExcelSheet);
        // tao cac cot
        // cai nay tu tao kieu gi ra List<ExcelColumn> tuong ung voi cac cot trong file excel
        List<ExcelHeader> listHeader = new LinkedList<>();

        //custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(com.xdp.document.utils.Constants.ALIGN_KEY, com.xdp.document.utils.Constants.ALIGN_LEFT_KEY);
        //custom style align giua
        Map<String, Object> styleAlignCenter = new HashMap<>();
        styleAlignCenter.put(com.xdp.document.utils.Constants.ALIGN_KEY, com.xdp.document.utils.Constants.ALIGN_CENTER_KEY);

        ExcelHeader cellDocument1 = new ExcelHeader("criteriaName", ConstantsAccounting.getLocalisedText("target"), styleAlignLeft);
        cellDocument1.setChildren(List.of(new ExcelHeader("criteriaName", ConstantsAccounting.getLocalisedText("1"), styleAlignLeft)));
        listHeader.add(cellDocument1);

        ExcelHeader cellDocument2 = new ExcelHeader("criteriaCode", ConstantsAccounting.getLocalisedText("criteria-code"), styleAlignLeft);
        cellDocument2.setChildren(List.of(new ExcelHeader("criteriaCode", ConstantsAccounting.getLocalisedText("2"), styleAlignLeft)));
        listHeader.add(cellDocument2);

        ExcelHeader cellDocument3 = new ExcelHeader("criteriaDisclosure", ConstantsAccounting.getLocalisedText("criteria-disclosure"), styleAlignLeft);
        cellDocument3.setChildren(List.of(new ExcelHeader("criteriaDisclosure", ConstantsAccounting.getLocalisedText("3"), styleAlignLeft)));
        listHeader.add(cellDocument3);

        ExcelHeader cellDocument4 = new ExcelHeader("openBalance", ConstantsAccounting.getLocalisedText("open-balance"), styleAlignLeft);
        cellDocument4.setChildren(List.of(new ExcelHeader("openBalance", ConstantsAccounting.getLocalisedText("4"), styleAlignLeft)));
        listHeader.add(cellDocument4);

        ExcelHeader cellDocument5 = new ExcelHeader("endBalance", ConstantsAccounting.getLocalisedText("end-balance"), styleAlignLeft);
        cellDocument5.setChildren(List.of(new ExcelHeader("endBalance", ConstantsAccounting.getLocalisedText("5"), styleAlignLeft)));
        listHeader.add(cellDocument5);

        excelSheet.setHeaders(listHeader);
        excelSheet.setBody(listResult.stream().map(r -> {
            ExcelRow row = new ExcelRow();
            row.setData(r);
            return row;
        }).collect(Collectors.toList()));

        List<ExcelSheet> excelSheets = List.of(excelSheet);
        //goi ham xu ly export
        ExcelAccountingProcessor processor = new ExcelAccountingProcessor();
        ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();

        if(type.trim().equals("pdf")){
            processor.createTemplateToPdf(inputStream, excelSheets, byteArrayOutputStream);
        }
        else if(type.trim().equals("excel")){
            processor.createTemplate(inputStream, excelSheets, byteArrayOutputStream, SaveFormat.XLSX);
        }
        else {
            throw  new BusinessException(Constants.ValidationCode.type_not_found);
        }
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        if(type.trim().equals("pdf")){
            headers.setContentDispositionFormData("attachment", "example.pdf");
        }
        else if(type.trim().equals("excel")){
            headers.setContentDispositionFormData("attachment", "example.xlsx");
        }
        return new ResponseEntity<>(byteArrayOutputStream.toByteArray(), headers, HttpStatus.OK);
    }

    private  String formatAmount(BigDecimal amount) {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols();
        symbols.setGroupingSeparator(',');
        symbols.setDecimalSeparator('.');

        String pattern = "#,##0";
        DecimalFormat decimalFormat = new DecimalFormat(pattern, symbols);

        String result = decimalFormat.format(amount);
        return result;
    }

}
