package com.xdp.erp.accounting.service;

import com.aspose.cells.PageOrientationType;
import com.aspose.cells.SaveFormat;
import com.xdp.erp.accounting.dto.statementOfIncome.StatementIncomeDTO;
import com.xdp.erp.accounting.model.OffsettingAccountHistory;
import com.xdp.erp.accounting.model.GlTransDetails;
import com.xdp.erp.accounting.process.ExcelAccountingProcessor;
import com.xdp.erp.accounting.process.ExcelHeader;
import com.xdp.erp.accounting.process.ExcelRow;
import com.xdp.erp.accounting.process.ExcelSheet;
import com.xdp.erp.accounting.repo.OffsettingAccountHistoryRepo;
import com.xdp.erp.accounting.repo.GlTransDetailsRepo;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.erp.accounting.utils.ConstantsAccounting;
import com.xdp.md.sdk.dto.erp.*;

import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.MapperUtils;

import static com.xdp.erp.accounting.utils.ErrorUtil.errorMessage;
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
public class StatementIncomeReportService {
    private final OffsettingAccountHistoryRepo offsettingAccountHistoryRepo;
    private final GlTransDetailsRepo glTransDetailsRepo;
    private final ErpMdModuleService erpMdModuleService;

    private final Collator collator;

    private static final String LANGUAGE = "vi";
    public StatementIncomeReportService(OffsettingAccountHistoryRepo offsettingAccountHistoryRepo, GlTransDetailsRepo glTransDetailsRepo, ErpMdModuleService erpMdModuleService) {
        this.offsettingAccountHistoryRepo = offsettingAccountHistoryRepo;
        this.glTransDetailsRepo = glTransDetailsRepo;
        this.erpMdModuleService = erpMdModuleService;
        collator = Collator.getInstance(new Locale(LANGUAGE));
        collator.setStrength(Collator.TERTIARY);
    }

    public List<StatementIncomeDTO> reportStatementIncome(Long cid, String uid, Long reportId,
                                                          Long thisFiscalYearId, Long fromPeriodThisYear, Long toPeriodThisYear,
                                                          Long prevFiscalYearId, Long fromPeriodPrevYear, Long toPeriodPrevYear) {
        //Get all account with cid
        List<ErpAccountDTO> ErpAccountDTOS = erpMdModuleService.getAllAccountByCid(cid, uid);
        if(ObjectUtils.isEmpty(ErpAccountDTOS)) {
            return new ArrayList<>();
        }
        //Get all report criteria by reportId and cid
        List<ReportCriteriaDTO> reportCriteriaDTOS = erpMdModuleService.getReportCriteriaByReportId(uid, cid, reportId);
        reportCriteriaDTOS.sort(Comparator.comparing(ReportCriteriaDTO::getCriteriaCode, collator));
        List<Long> reportCriteriaIds = reportCriteriaDTOS.stream().map(ReportCriteriaDTO::getId).collect(Collectors.toList());

        if(ObjectUtils.isEmpty(reportCriteriaIds)) {
            return new ArrayList<>();
        }
        //Get all account criteria by report criteria ids
        List<AccountCriteriaDTO> accountCriteriaDTOS = erpMdModuleService.getAccountCriteriaByCriteriaReportIds(cid, reportCriteriaIds);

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

        if (Objects.isNull(fromPeriodDTOThisYear) || Objects.isNull(toPeriodDTOThisYear)) {
            throw new BusinessException(Constants.ValidationCode.not_found_period_in_fiscal_year);
        }
        List<Long> periodIdsThisYear = periodsThisYear.stream()
                .filter(p -> !p.getStartDate().isBefore(fromPeriodDTOThisYear.getStartDate()) && !p.getEndDate().isAfter(toPeriodDTOThisYear.getEndDate()))
                .map(ExtendPeriodDTO::getId)
                .collect(Collectors.toList());

        List<Long> periodIdsPrevYear = periodsPrevYear.stream()
                .filter(p -> !p.getStartDate().isBefore(fromPeriodDTOPrevYear.getStartDate()) && !p.getEndDate().isAfter(toPeriodDTOPrevYear.getEndDate()))
                .map(ExtendPeriodDTO::getId)
                .collect(Collectors.toList());

        //Calculate criteria
        List<StatementIncomeDTO> statementIncomeDTOS = new ArrayList<>();
        //Find parent-child criteria
        for (ReportCriteriaDTO reportCriteriaDTO : reportCriteriaDTOS) {
            StatementIncomeDTO statementIncomeDTO = new StatementIncomeDTO();
            if (reportCriteriaDTO.getParentId() == null) {
                statementIncomeDTO.setCriteriaId(reportCriteriaDTO.getId());
                statementIncomeDTO.setCriteriaCode(reportCriteriaDTO.getCriteriaCode());
                statementIncomeDTO.setCriteriaName(reportCriteriaDTO.getCriteriaName());
                statementIncomeDTO.setCriteriaDisclosure(reportCriteriaDTO.getDisclosure());

                statementIncomeDTO.setIsBold(reportCriteriaDTO.getIsBold());
                statementIncomeDTO.setIsItalic(reportCriteriaDTO.getIsItalic());
                statementIncomeDTO.setBsType(reportCriteriaDTO.getBsType());
                statementIncomeDTO.setPnlType(reportCriteriaDTO.getPnlType());
                setChildrenStatementIncomeDTO(statementIncomeDTO, reportCriteriaDTOS);
                statementIncomeDTOS.add(statementIncomeDTO);
            }
        }

        for (StatementIncomeDTO statementIncomeDTO : statementIncomeDTOS) {
            //no child -> calculate by its account criteria
            if (ObjectUtils.isEmpty(statementIncomeDTO.getChildStatementIncomeDTO())) {
                List<AccountCriteriaDTO> accountCriteria = new ArrayList<>();
                accountCriteria = accountCriteriaDTOS.stream()
                        .filter(ac -> ac.getCriteriaId().equals(statementIncomeDTO.getCriteriaId()))
                        .collect(Collectors.toList());
                //calculate totalThisYear
                BigDecimal totalThisYear = calculateTotalAmountForCriteria(cid, ErpAccountDTOS, periodIdsThisYear, accountCriteria);
                statementIncomeDTO.setTotalThisYear(totalThisYear);

                //calculate totalPrevYear
                BigDecimal totalPrevYear = calculateTotalAmountForCriteria(cid, ErpAccountDTOS, periodIdsPrevYear, accountCriteria);
                statementIncomeDTO.setTotalPreviousYear(totalPrevYear);
            } else {
                //have children -> calculate by child account criteria
                getChildrenStatementIncome(statementIncomeDTO, accountCriteriaDTOS, cid, ErpAccountDTOS, periodIdsThisYear, periodIdsPrevYear);
                statementIncomeDTO.calculateTotalThisYearRecursive();
                statementIncomeDTO.calculateTotalPrevYearRecursive();
            }

        }
//        for (StatementIncomeDTO root : statementIncomeDTOS) {
//            normalizeSignByPnlType(root);
//        }
        List<StatementIncomeDTO> flatList = new ArrayList<>();

        for (StatementIncomeDTO root : statementIncomeDTOS) {
            flattenStatementIncome(flatList, root);
        }
        flatList.sort((a, b) -> {
            String[] aParts = a.getCriteriaCode().split("(?<=\\D)(?=\\d)|(?<=\\d)(?=\\D)");
            String[] bParts = b.getCriteriaCode().split("(?<=\\D)(?=\\d)|(?<=\\d)(?=\\D)");

            int len = Math.min(aParts.length, bParts.length);

            for (int i = 0; i < len; i++) {
                String p1 = aParts[i];
                String p2 = bParts[i];

                if (p1.matches("\\d+") && p2.matches("\\d+")) {
                    int cmp = Integer.compare(Integer.parseInt(p1), Integer.parseInt(p2));
                    if (cmp != 0) return cmp;
                } else {
                    int cmp = p1.compareTo(p2);
                    if (cmp != 0) return cmp;
                }
            }

            return Integer.compare(aParts.length, bParts.length);
        });
        return flatList;
//        return statementIncomeDTOS;
    }

    private void flattenStatementIncome(List<StatementIncomeDTO> result, StatementIncomeDTO node) {
        result.add(node);

        if (node.getChildStatementIncomeDTO() != null && !node.getChildStatementIncomeDTO().isEmpty()) {
            for (StatementIncomeDTO child : node.getChildStatementIncomeDTO()) {
                flattenStatementIncome(result, child);
            }
        }

        // optional: xoá children để trả về đúng "phẳng"
        node.setChildStatementIncomeDTO(null);
    }

    public void normalizeSignByPnlType(StatementIncomeDTO node) {

        if (ObjectUtils.isEmpty(node.getChildStatementIncomeDTO())) {
            Integer pnl = node.getPnlType();
            if (pnl != null && pnl == 2) {
                // Chi phí → phải âm
                node.setTotalThisYear(node.getTotalThisYear().abs().negate());
                node.setTotalPreviousYear(node.getTotalPreviousYear().abs().negate());
            } else if (pnl != null && pnl == 1) {
                // Doanh thu → phải dương
                node.setTotalThisYear(node.getTotalThisYear().abs());
                node.setTotalPreviousYear(node.getTotalPreviousYear().abs());
            }
            return;
        }

        for (var child : node.getChildStatementIncomeDTO()) {
            normalizeSignByPnlType(child);
        }

        BigDecimal sumThis = BigDecimal.ZERO;
        BigDecimal sumPrev = BigDecimal.ZERO;
        for (var child : node.getChildStatementIncomeDTO()) {
            sumThis = sumThis.add(
                    child.getTotalThisYear() != null
                            ? child.getTotalThisYear()
                            : BigDecimal.ZERO
            );
            sumPrev = sumPrev.add(
                    child.getTotalPreviousYear() != null
                            ? child.getTotalPreviousYear()
                            : BigDecimal.ZERO
            );
        }
        node.setTotalThisYear(sumThis);
        node.setTotalPreviousYear(sumPrev);
    }

//    private BigDecimal calculateTotalAmountForCriteria(
//            Long cid,
//            List<ErpAccountDTO> ErpAccountDTOS,
//            List<Long> periodIds,
//            List<AccountCriteriaDTO> accountCriteria) {
//
//        BigDecimal totalAmount = BigDecimal.ZERO;
//        Set<Long> usedHeaderIds = new HashSet<>();
//        for (AccountCriteriaDTO c : accountCriteria) {
//
//            List<Long> accountIds = resolveAccountRange(
//                    c.getFromAccountId(),
//                    c.getToAccountId(),
//                    ErpAccountDTOS
//            );
//            List<Long> refAccountIds = resolveAccountRange(
//                    c.getFromRefaccountId(),
//                    c.getToRefaccountId(),
//                    ErpAccountDTOS
//            );
//            List<GlTransDetails> gls =
//                    glTransDetailsRepo.findByAccountAndCounter(
//                            cid,
//                            periodIds,
//                            accountIds,
//                            refAccountIds.isEmpty() ? null : refAccountIds
//                    );
//            List<GlTransDetails> glsFiltered = gls.stream()
//                    .filter(g -> !usedHeaderIds.contains(g.getGlTransHeaderId()))
//                    .toList();
//            glsFiltered.forEach(g ->
//                    usedHeaderIds.add(g.getGlTransHeaderId())
//            );
//            BigDecimal totalPerCriteria =
//                    sumFromGlDetails(c.getType(), glsFiltered);
//            totalAmount = totalAmount.add(totalPerCriteria);
//        }
//
//        return totalAmount;
//    }

    private BigDecimal calculateTotalAmountForCriteria(Long cid, List<ErpAccountDTO> ErpAccountDTOS, List<Long> periodIds, List<AccountCriteriaDTO> accountCriteria) {
        BigDecimal totalAmount = BigDecimal.ZERO;
        for (AccountCriteriaDTO accountCriteriaDTO : accountCriteria) {
            //get account code from list all account
            Long fromAccountCode = ErpAccountDTOS.stream()
                    .filter(acc -> Objects.nonNull(accountCriteriaDTO.getFromAccountId())
                            && acc.getId().equals(accountCriteriaDTO.getFromAccountId()))
                    .findFirst().orElse(new ErpAccountDTO()).getRefAccountCode();
            if (fromAccountCode == null) {
                throw new BusinessException(Constants.ValidationCode.not_found_from_account_code);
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
            List<OffsettingAccountHistory> accountHistories = offsettingAccountHistoryRepo
                    .findByCompanyIdAndAccountIdInAndPeriodIdInAndStatus(cid, accountIds, periodIds, Constants.ENTITY_ACTIVE);
            BigDecimal totalPerCriteria = sumBalanceAccountHistory(accountCriteriaDTO.getType(), accountHistories);
            totalAmount = totalAmount.add(totalPerCriteria);
        }
        return totalAmount;
    }

    private List<Long> resolveAccountRange(
            Long fromId,
            Long toId,
            List<ErpAccountDTO> ErpAccountDTOS) {

        if (fromId == null) return new ArrayList<>();

        Long fromCode = ErpAccountDTOS.stream()
                .filter(a -> a.getId().equals(fromId))
                .map(ErpAccountDTO::getRefAccountCode)
                .findFirst()
                .orElseThrow(() ->
                        new BusinessException(Constants.ValidationCode.not_found_from_account_code));

        Long toCode = null;
        if (toId != null) {
            toCode = ErpAccountDTOS.stream()
                    .filter(a -> a.getId().equals(toId))
                    .map(ErpAccountDTO::getRefAccountCode)
                    .findFirst()
                    .orElse(null);
        }

        final Long fCode = fromCode;
        final Long tCode = toCode;

        return ErpAccountDTOS.stream()
                .filter(acc -> {
                    if (tCode != null) {
                        return fCode <= acc.getRefAccountCode()
                                && acc.getRefAccountCode() <= tCode;
                    }
                    return fCode.equals(acc.getRefAccountCode());
                })
                .map(ErpAccountDTO::getId)
                .toList();
    }

    private BigDecimal sumFromGlDetails(
            Integer criteriaType,
            List<GlTransDetails> gls) {
        BigDecimal debit = BigDecimal.ZERO;
        BigDecimal credit = BigDecimal.ZERO;
        for (GlTransDetails d : gls) {

            if (d.getLocalAmount() == null) continue;
            if (d.getRecordType() == 1) {
                debit = debit.add(d.getLocalAmount());
            } else {
                credit = credit.add(d.getLocalAmount());
            }
        }
        return switch (criteriaType) {
            case 4 -> credit.add(debit);   // creIncurred
            case 3 -> debit.add(credit);   // debtIncurred

            default -> throw new BusinessException(errorMessage("invalid-criteria-type-for-pl", criteriaType));
        };
    }

    private BigDecimal sumBalanceAccountHistory(int criteriaType, List<OffsettingAccountHistory> accountHistories){
        BigDecimal totalBalance = BigDecimal.ZERO;
        for (OffsettingAccountHistory ah : accountHistories) {
            // openingDebitBalance/openingCreditBalance và closingDebitBalance/closingCreditBalance của
            // offsetting_account_history đều lưu không âm (2 cột tách biệt) — khác ptdDebitBalance/
            // ptdCreditBalance bên AccountHistory (cột Có mang dấu âm) — nên quy về số dư ròng có dấu
            // (dương = dư Nợ, âm = dư Có) bằng debit - credit thay vì cộng trực tiếp.
            if (criteriaType == Constants.TYPE.openingBalance.v()) {
                totalBalance = totalBalance.add(nullSafe(ah.getOpeningDebitBalance()).subtract(nullSafe(ah.getOpeningCreditBalance())));
            } else if (criteriaType == Constants.TYPE.closingBalance.v()) {
                totalBalance = totalBalance.add(nullSafe(ah.getClosingDebitBalance()).subtract(nullSafe(ah.getClosingCreditBalance())));
            } else if (criteriaType == Constants.TYPE.debtIncurred.v()) {
                totalBalance = totalBalance.add(nullSafe(ah.getPeriodDebitAmount()));
            } else if (criteriaType == Constants.TYPE.creIncurred.v()) {
                totalBalance = totalBalance.add(nullSafe(ah.getPeriodCreditAmount()));
            }
        }
        return totalBalance;
    }

    private static BigDecimal nullSafe(BigDecimal value) {
        return value != null ? value : BigDecimal.ZERO;
    }

    private void setChildrenStatementIncomeDTO(StatementIncomeDTO statementIncomeDTO, List<ReportCriteriaDTO> reportCriteriaDTOS) {
        List<StatementIncomeDTO> childStatementDTO = reportCriteriaDTOS.stream()
                .filter(rc -> Objects.nonNull(rc.getParentId()) && rc.getParentId().equals(statementIncomeDTO.getCriteriaId()))
                .map(rc2 -> {
                    StatementIncomeDTO child = new StatementIncomeDTO();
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
        statementIncomeDTO.setChildStatementIncomeDTO(childStatementDTO);
        for (StatementIncomeDTO child : childStatementDTO) {
            setChildrenStatementIncomeDTO(child, reportCriteriaDTOS);
        }
    }

    private StatementIncomeDTO getChildrenStatementIncome(StatementIncomeDTO statementIncomeDTO, List<AccountCriteriaDTO> accountCriteriaDTOS,
                                                    Long cid, List<ErpAccountDTO> ErpAccountDTOS,
                                                    List<Long> periodIdsThisYear, List<Long> periodIdsPrevYear) {
        List<StatementIncomeDTO> childStatementIncomeDTO = statementIncomeDTO.getChildStatementIncomeDTO();
        for (StatementIncomeDTO si : childStatementIncomeDTO) {
            List<AccountCriteriaDTO> accountCriteriaEachChild = accountCriteriaDTOS.stream()
                    .filter(ac -> ac.getCriteriaId().equals(si.getCriteriaId()))
                    .collect(Collectors.toList());

            //calculate totalThisYear
            BigDecimal totalThisYear = calculateTotalAmountForCriteria(cid, ErpAccountDTOS, periodIdsThisYear, accountCriteriaEachChild);
            si.setTotalThisYear(totalThisYear);

            //calculate totalPrevYear
            BigDecimal totalPrevYear = calculateTotalAmountForCriteria(cid, ErpAccountDTOS, periodIdsPrevYear, accountCriteriaEachChild);
            si.setTotalPreviousYear(totalPrevYear);

            getChildrenStatementIncome(si, accountCriteriaDTOS, cid, ErpAccountDTOS, periodIdsThisYear,
                    periodIdsPrevYear);
        }
        return statementIncomeDTO;
    }


    public Object exportStatementIncomeReport(Long cid, String uid, Long reportId, Long thisFiscalYearId, Long fromPeriodThisYear, Long toPeriodThisYear, Long prevFiscalYearId, Long fromPeriodPrevYear, Long toPeriodPrevYear, MultipartFile file, String type) throws Exception {
        var result = reportStatementIncome(cid,uid,reportId,thisFiscalYearId,fromPeriodThisYear,toPeriodThisYear,prevFiscalYearId,fromPeriodPrevYear,toPeriodPrevYear);

        Map<String,Object> listDataFieldsTemplate = new HashMap<>();

        List<StatementIncomeDTO> data = MapperUtils.map(result,StatementIncomeDTO.class);

        data.sort((a1, a2) -> a1.getCriteriaCode().compareTo(a2.getCriteriaCode()));


        List<StatementIncomeDTO> flatList = new ArrayList<>();

        for (StatementIncomeDTO dto : data) {
            flattenStatementIncomeDTO(dto, flatList);
        }

        List<Map<String, Object>> resultMapList = flatList.stream()
                .map(dto -> {
                    Map<String, Object> map = new HashMap<>();
                    map.put("criteriaId", dto.getCriteriaId());
                    map.put("criteriaName", dto.getCriteriaName());
                    map.put("criteriaCode", dto.getCriteriaCode());
                    map.put("criteriaDisclosure", dto.getCriteriaDisclosure());

                    if(dto.getTotalThisYear().compareTo(BigDecimal.ZERO)>=0){
                        map.put("totalThisYear",formatAmount( dto.getTotalThisYear().abs()));
                    }
                    else if(dto.getTotalThisYear().compareTo(BigDecimal.ZERO)<0){
                        map.put("totalThisYear","("+formatAmount( dto.getTotalThisYear().abs())+")");
                    }
                    if(dto.getTotalPreviousYear().compareTo(BigDecimal.ZERO)>=0){
                        map.put("totalPreviousYear",formatAmount( dto.getTotalPreviousYear().abs()));
                    }
                    else if(dto.getTotalPreviousYear().compareTo(BigDecimal.ZERO)<0){
                        map.put("totalPreviousYear","("+formatAmount( dto.getTotalPreviousYear().abs())+")");
                    }

                    map.put("bsType", dto.getBsType());
                    map.put("pnlType", dto.getPnlType());
                    map.put("isBold",dto.getIsBold());
                    map.put("isItalic",dto.getIsItalic());

                    return map;
                })
                .collect(Collectors.toList());

//        listDataFieldsTemplate.put("fromDate",fromDate);
//        listDataFieldsTemplate.put("toDate",toDate);

        return  BalanceSheetReportExport(cid,uid,file,resultMapList,listDataFieldsTemplate,type);
    }



private static void flattenStatementIncomeDTO(StatementIncomeDTO dto, List<StatementIncomeDTO> flatList) {
    flatList.add(dto);
    if (dto.getChildStatementIncomeDTO() != null) {
        for (StatementIncomeDTO child : dto.getChildStatementIncomeDTO()) {
            flattenStatementIncomeDTO(child, flatList);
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
            Sheet sheet = workbook.getSheetAt(0);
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

            ByteArrayOutputStream updatedInputStream = new ByteArrayOutputStream();
            workbook.write(updatedInputStream);
            workbook.close();
            inputStream.close();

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

        ExcelHeader cellDocument4 = new ExcelHeader("totalThisYear", ConstantsAccounting.getLocalisedText("this-period"), styleAlignLeft);
        cellDocument4.setChildren(List.of(new ExcelHeader("totalThisYear", ConstantsAccounting.getLocalisedText("4"), styleAlignLeft)));
        listHeader.add(cellDocument4);

        ExcelHeader cellDocument5 = new ExcelHeader("totalPreviousYear", ConstantsAccounting.getLocalisedText("previous-period"), styleAlignLeft);
        cellDocument5.setChildren(List.of(new ExcelHeader("totalPreviousYear", ConstantsAccounting.getLocalisedText("5"), styleAlignLeft)));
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
