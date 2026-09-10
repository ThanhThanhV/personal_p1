package com.xdp.erp.accounting.service;

import com.aspose.cells.PageOrientationType;
import com.aspose.cells.SaveFormat;
import com.xdp.erp.accounting.dto.reportCashFlow.ReportCashFlowDTO;
import com.xdp.erp.accounting.dto.statementOfIncome.StatementIncomeDTO;
import com.xdp.erp.accounting.model.OffsettingAccountHistory;
import com.xdp.erp.accounting.model.OffsettingAccountItem;
import com.xdp.erp.accounting.process.ExcelAccountingProcessor;
import com.xdp.erp.accounting.process.ExcelHeader;
import com.xdp.erp.accounting.process.ExcelRow;
import com.xdp.erp.accounting.process.ExcelSheet;
import com.xdp.erp.accounting.repo.OffsettingAccountHistoryRepo;
import com.xdp.erp.accounting.repo.OffsettingItemRepo;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.erp.accounting.utils.ConstantsAccounting;


import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.MapperUtils;
import com.xdp.md.sdk.dto.erp.*;
import com.xdp.md.sdk.dto.erp.ExtendPeriodDTO;
import com.xdp.md.sdk.dto.erp.PeriodDTO;
import com.xdp.md.sdk.dto.erp.ReportCriteriaDTO;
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
public class ReportCashFlowService {

    private final OffsettingAccountHistoryRepo offsettingAccountHistoryRepo;
    private final ErpMdModuleService erpMdModuleService;

    private final OffsettingItemRepo offsettingItemRepo;
    private final Collator collator;

    private static final String LANGUAGE = "vi";

    public ReportCashFlowService(OffsettingAccountHistoryRepo offsettingAccountHistoryRepo, ErpMdModuleService erpMdModuleService, OffsettingItemRepo offsettingItemRepo) {
        this.offsettingAccountHistoryRepo = offsettingAccountHistoryRepo;
        this.erpMdModuleService = erpMdModuleService;
        this.offsettingItemRepo = offsettingItemRepo;
        collator = Collator.getInstance(new Locale(LANGUAGE));
        collator.setStrength(Collator.TERTIARY);
    }


    public List<ReportCashFlowDTO> reportCashFlowService(Long cid, String uid, Long reportId, Long thisFiscalYearId,
                                                         Long fromPeriodThisYear, Long toPeriodThisYear,
                                                         Long prevFiscalYearId, Long fromPeriodPrevYear,
                                                         Long toPeriodPrevYear) {
        //Get all account with cid
        List<ErpAccountDTO> ErpAccountDTOS = erpMdModuleService.getAllAccountByCid(cid, uid);
        if (ObjectUtils.isEmpty(ErpAccountDTOS)) {
            return new ArrayList<>();
        }
        //Get all report criteria by reportId and cid
        List<ReportCriteriaDTO> reportCriteriaDTOS = erpMdModuleService.getReportCriteriaByReportId(uid, cid, reportId);
        reportCriteriaDTOS.sort(Comparator.comparing(ReportCriteriaDTO::getCriteriaCode, collator));
        List<Long> reportCriteriaIds = reportCriteriaDTOS.stream().map(ReportCriteriaDTO::getId).collect(Collectors.toList());

        if (ObjectUtils.isEmpty(reportCriteriaIds)) {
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

        ExtendPeriodDTO fromPeriodDTOPrevYear = new ExtendPeriodDTO();
        ExtendPeriodDTO toPeriodDTOPrevYear = new ExtendPeriodDTO();
        if(fromPeriodPrevYear!= null){
            fromPeriodDTOPrevYear  = periodsPrevYear.stream().filter(p -> p.getId().equals(fromPeriodPrevYear)).findFirst().orElse(null);
        }
        if(toPeriodPrevYear!= null){
            toPeriodDTOPrevYear = periodsPrevYear.stream().filter(p -> p.getId().equals(toPeriodPrevYear)).findFirst().orElse(null);
        }

        if (Objects.isNull(fromPeriodDTOThisYear) || Objects.isNull(toPeriodDTOThisYear)){
            throw new BusinessException(Constants.ValidationCode.not_found_period_in_fiscal_year);
        }

        List<OffsettingAccountItem> offsettingAccountItemsThisYear = offsettingItemRepo
                .findOffsettingAccountInRange(cid, fromPeriodDTOThisYear.getStartDate(), toPeriodDTOThisYear.getEndDate());

        List<OffsettingAccountItem> offsettingAccountItemsPrevYear = new ArrayList<>();
        if(fromPeriodPrevYear!= null && toPeriodPrevYear!= null){
            offsettingAccountItemsPrevYear = offsettingItemRepo
                    .findOffsettingAccountInRange(cid, fromPeriodDTOPrevYear.getStartDate(), toPeriodDTOPrevYear.getEndDate());
        }

        List<PeriodDTO> listBeforeToPeriodThisYear = erpMdModuleService.getBeforePeriod(cid, uid, toPeriodDTOThisYear.getId());
        //sort Date desc in array
        listBeforeToPeriodThisYear.sort(Comparator.comparing(PeriodDTO::getStartDate).reversed());

        List<PeriodDTO> listBeforeFromPeriodThisYear = listBeforeToPeriodThisYear.stream()
                .filter(p -> p.getStartDate().compareTo(fromPeriodDTOThisYear.getStartDate()) <= 0)
                .sorted(Comparator.comparing(PeriodDTO::getStartDate).reversed()).collect(Collectors.toList());


        List<PeriodDTO> listBeforeToPeriodPrevYear = erpMdModuleService.getBeforePeriod(cid, uid, toPeriodDTOPrevYear.getId());
        //sort Date desc in array
        listBeforeToPeriodThisYear.sort(Comparator.comparing(PeriodDTO::getStartDate).reversed());

        ExtendPeriodDTO finalFromPeriodDTOPrevYear = fromPeriodDTOPrevYear;
        List<PeriodDTO> listBeforeFromPeriodPrevYear = listBeforeToPeriodPrevYear.stream()
                .filter(p -> p.getStartDate().compareTo(finalFromPeriodDTOPrevYear.getStartDate()) <= 0)
                .sorted(Comparator.comparing(PeriodDTO::getStartDate).reversed()).collect(Collectors.toList());

        //Calculate criteria
        List<ReportCashFlowDTO> reportCashFlowDTOs = new ArrayList<>();
        //Find parent-child criteria
        for (ReportCriteriaDTO reportCriteriaDTO : reportCriteriaDTOS) {
            ReportCashFlowDTO reportCashFlowDTO = new ReportCashFlowDTO();
            if (reportCriteriaDTO.getParentId() == null) {
                reportCashFlowDTO.setCriteriaId(reportCriteriaDTO.getId());
                reportCashFlowDTO.setCriteriaCode(reportCriteriaDTO.getCriteriaCode());
                reportCashFlowDTO.setCriteriaName(reportCriteriaDTO.getCriteriaName());
                reportCashFlowDTO.setCriteriaDisclosure(reportCriteriaDTO.getDisclosure());

                reportCashFlowDTO.setIsBold(reportCriteriaDTO.getIsBold());
                reportCashFlowDTO.setIsItalic(reportCriteriaDTO.getIsItalic());
                reportCashFlowDTO.setBsType(reportCriteriaDTO.getBsType());
                reportCashFlowDTO.setPnlType(reportCriteriaDTO.getPnlType());
                setChildrenReportCashFlowDTO(reportCashFlowDTO, reportCriteriaDTOS);
                reportCashFlowDTOs.add(reportCashFlowDTO);
            }
        }

        for (ReportCashFlowDTO reportCashFlowDTO : reportCashFlowDTOs) {
            //no child -> calculate by its account criteria
            if (ObjectUtils.isEmpty(reportCashFlowDTO.getChildReportCashFlowDTO())) {
                List<AccountCriteriaDTO> accountCriteria = accountCriteriaDTOS.stream()
                        .filter(ac -> ac.getCriteriaId().equals(reportCashFlowDTO.getCriteriaId()))
                        .collect(Collectors.toList());
                //calculate totalThisYear
                BigDecimal totalThisYear = calculateTotalAmountForCriteria(cid, ErpAccountDTOS,
                        listBeforeFromPeriodThisYear, listBeforeToPeriodThisYear, accountCriteria, offsettingAccountItemsThisYear);
                reportCashFlowDTO.setTotalThisYear(totalThisYear);

                //calculate totalPrevYear
                BigDecimal totalPrevYear = BigDecimal.ZERO;
                if(fromPeriodPrevYear!= null && toPeriodPrevYear!= null){
                    totalPrevYear = calculateTotalAmountForCriteria(cid, ErpAccountDTOS,
                            listBeforeFromPeriodPrevYear,
                            listBeforeToPeriodPrevYear, accountCriteria, offsettingAccountItemsPrevYear);
                    reportCashFlowDTO.setTotalPreviousYear(totalPrevYear);
                }

            } else {
                //have children -> calculate by child account criteria
                getChildrenReportCashFlow(reportCashFlowDTO, accountCriteriaDTOS, cid, ErpAccountDTOS, listBeforeFromPeriodThisYear,
                        listBeforeToPeriodThisYear, listBeforeFromPeriodPrevYear, listBeforeToPeriodPrevYear, offsettingAccountItemsThisYear, offsettingAccountItemsPrevYear);
                reportCashFlowDTO.calculateTotalThisYearRecursive();
                reportCashFlowDTO.calculateTotalPrevYearRecursive();
            }

        }
        return reportCashFlowDTOs;
    }


    private BigDecimal calculateTotalAmountForCriteria(Long cid, List<ErpAccountDTO> erpAccountDTOS,
                                                       List<PeriodDTO> beforeFromPeriods,
                                                       List<PeriodDTO> beforeToPeriods,
                                                       List<AccountCriteriaDTO> accountCriteria,
                                                       List<OffsettingAccountItem> offsettingAccountItems) {
        BigDecimal totalAmount = BigDecimal.ZERO;
        BigDecimal totalOpenBalance = BigDecimal.ZERO;
        BigDecimal totalEndBalance = BigDecimal.ZERO;
        for (AccountCriteriaDTO accountCriteriaDTO : accountCriteria) {
            //get accountId from list all account
            Long fromAccountCode = erpAccountDTOS.stream().filter(acc -> acc.getId().equals(accountCriteriaDTO.getFromAccountId()))
                    .findFirst().orElse(new ErpAccountDTO()).getRefAccountCode();
            Long toAccountCode = erpAccountDTOS.stream().filter(acc -> acc.getId().equals(accountCriteriaDTO.getToAccountId()))
                    .findFirst().orElse(new ErpAccountDTO()).getRefAccountCode();
            Long fromRefAccountCode = erpAccountDTOS.stream().filter(acc -> acc.getId().equals(accountCriteriaDTO.getFromRefaccountId()))
                    .findFirst().orElse(new ErpAccountDTO()).getRefAccountCode();
            Long toRefAccountCode = erpAccountDTOS.stream().filter(acc -> acc.getId().equals(accountCriteriaDTO.getToRefaccountId()))
                    .findFirst().orElse(new ErpAccountDTO()).getRefAccountCode();

            if (fromAccountCode == null) {
                throw new BusinessException(Constants.ValidationCode.from_account_code_required_non_null);
            }
            //Get List accountIds in range from - to
            List<Long> accountIds;
            if (!Objects.isNull(toAccountCode)) {
                accountIds = erpAccountDTOS.stream()
                        .filter(acc -> (fromAccountCode <= acc.getRefAccountCode()
                                && acc.getRefAccountCode() <= toAccountCode))
                        .map(ErpAccountDTO::getId)
                        .collect(Collectors.toList());
            } else {
                accountIds = erpAccountDTOS.stream().filter(acc -> acc.getRefAccountCode().equals(fromAccountCode))
                        .map(ErpAccountDTO::getId)
                        .collect(Collectors.toList());
            }
            //Get List accountIds in range from - to
            List<Long> refAccountIds;
            if (!Objects.isNull(toRefAccountCode)) {
                refAccountIds = erpAccountDTOS.stream()
                        .filter(acc -> (fromRefAccountCode <= acc.getRefAccountCode()
                                && acc.getRefAccountCode() <= toRefAccountCode))
                        .map(ErpAccountDTO::getId)
                        .collect(Collectors.toList());
            } else {
                refAccountIds = erpAccountDTOS.stream().filter(acc -> acc.getRefAccountCode().equals(fromRefAccountCode))
                        .map(ErpAccountDTO::getId)
                        .collect(Collectors.toList());
            }

            List<OffsettingAccountItem> validOffsettingItem = new ArrayList<>();
            if (accountCriteriaDTO.getType().equals(Constants.TYPE.debtIncurred.v())) {
                //debit
                for (OffsettingAccountItem item : offsettingAccountItems) {
                    boolean isValid = accountIds.contains(item.getDebitAcct());
                    if (isValid && !ObjectUtils.isEmpty(refAccountIds)) {
                        if (!refAccountIds.contains(item.getCreditAcct())) {
                            isValid = false;
                        }
                    }
                    if (isValid) {
                        validOffsettingItem.add(item);
                    }
                }
            } else if (accountCriteriaDTO.getType().equals(Constants.TYPE.creIncurred.v())) {
                //credit
                for (OffsettingAccountItem item : offsettingAccountItems) {
                    boolean isValid = accountIds.contains(item.getCreditAcct());
                    if (!ObjectUtils.isEmpty(refAccountIds)) {
                        if (!refAccountIds.contains(item.getDebitAcct())) {
                            isValid = false;
                        }
                    }
                    if (isValid) {
                        validOffsettingItem.add(item);
                    }
                }
            } else if (accountCriteriaDTO.getType().equals(Constants.TYPE.openingBalance.v())) {
                totalOpenBalance = calculateTotalAmountForCriteria(cid, accountIds, Constants.TYPE.openingBalance.v(), beforeFromPeriods);
            } else if (accountCriteriaDTO.getType().equals(Constants.TYPE.closingBalance.v())) {
                totalEndBalance = calculateTotalAmountForCriteria(cid, accountIds, Constants.TYPE.closingBalance.v(), beforeToPeriods);
            }
            BigDecimal totalPerDebitOrCredit = sumDebitCreditOffset(accountCriteriaDTO.getType(), validOffsettingItem);

            totalAmount = totalAmount.add(totalPerDebitOrCredit).add(totalOpenBalance).add(totalEndBalance);
        }
        return totalAmount;
    }

    private BigDecimal sumDebitCreditOffset(int type, List<OffsettingAccountItem> validOffsettingItem) {
        BigDecimal total = BigDecimal.ZERO;
        for (OffsettingAccountItem item : validOffsettingItem) {
            BigDecimal localAmount = item.getLocalAmount();
            if (type == Constants.TYPE.debtIncurred.v()) {
                localAmount = negateValue(localAmount, item.getPostingType());
                total = total.add(localAmount);
            } else if (type == Constants.TYPE.creIncurred.v()) {
                localAmount = localAmount.negate();
                localAmount = negateValue(localAmount, item.getPostingType());
                total = total.add(localAmount);
            }
        }
        return total;
    }

    private BigDecimal sumBalanceAccountHistory(int criteriaType, List<OffsettingAccountHistory> accountHistories, Long periodId) {
        BigDecimal totalBalance = BigDecimal.ZERO;
        for (OffsettingAccountHistory ah : accountHistories) {
            if (criteriaType == Constants.TYPE.openingBalance.v()) {
                // openingDebitBalance/openingCreditBalance và closingDebitBalance/closingCreditBalance của
                // offsetting_account_history đều lưu không âm (2 cột tách biệt) — khác ptdDebitBalance/
                // ptdCreditBalance bên AccountHistory (cột Có mang dấu âm) — nên quy về số dư ròng có dấu
                // (dương = dư Nợ, âm = dư Có) bằng debit - credit thay vì cộng trực tiếp.
                if (ah.getPeriodId().equals(periodId)) {
                    totalBalance = totalBalance.add(nullSafe(ah.getOpeningDebitBalance()).subtract(nullSafe(ah.getOpeningCreditBalance())));
                } else {
                    totalBalance = totalBalance.add(nullSafe(ah.getClosingDebitBalance()).subtract(nullSafe(ah.getClosingCreditBalance())));
                }
            } else if (criteriaType == Constants.TYPE.closingBalance.v()) {
                totalBalance = totalBalance.add(nullSafe(ah.getClosingDebitBalance()).subtract(nullSafe(ah.getClosingCreditBalance())));
            }
        }
        return totalBalance;
    }

    private BigDecimal calculateTotalAmountForCriteria(Long cid, List<Long> accountIds,
                                                       Integer type,
                                                       List<PeriodDTO> listBeforePeriod) {
        BigDecimal totalAmount = BigDecimal.ZERO;
        //Current period
        Long periodDTOId =null;
        if(!listBeforePeriod.isEmpty()){
            periodDTOId=listBeforePeriod.get(0).getId();
        }

        //get account code from list all account
        List<OffsettingAccountHistory> accountHistories = new ArrayList<>();
        for (Long id : accountIds) {
            OffsettingAccountHistory accountHistoryFromPeriod = getAccountHistoryInBeforePeriod(id, cid, listBeforePeriod);
            if (accountHistoryFromPeriod != null) {
                accountHistories.add(accountHistoryFromPeriod);
            }
        }
        BigDecimal totalPerCriteria = sumBalanceAccountHistory(type, accountHistories, periodDTOId);
        totalAmount = totalAmount.add(totalPerCriteria);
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

    private static BigDecimal nullSafe(BigDecimal value) {
        return value != null ? value : BigDecimal.ZERO;
    }

    private void setChildrenReportCashFlowDTO(ReportCashFlowDTO reportCashFlowDTO, List<ReportCriteriaDTO> reportCriteriaDTOS) {
        List<ReportCashFlowDTO> childReportCashFlow = reportCriteriaDTOS.stream()
                .filter(rc -> Objects.nonNull(rc.getParentId()) && rc.getParentId().equals(reportCashFlowDTO.getCriteriaId()))
                .map(rc2 -> {
                    ReportCashFlowDTO child = new ReportCashFlowDTO();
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
        reportCashFlowDTO.setChildReportCashFlowDTO(childReportCashFlow);
        for (ReportCashFlowDTO child : childReportCashFlow) {
            setChildrenReportCashFlowDTO(child, reportCriteriaDTOS);
        }
    }

    private ReportCashFlowDTO getChildrenReportCashFlow(ReportCashFlowDTO reportCashFlowDTO,
                                                        List<AccountCriteriaDTO> accountCriteriaDTOS,
                                                        Long cid, List<ErpAccountDTO> erpAccountDTOS,
                                                        List<PeriodDTO> listBeforeFromPeriodThisYear,
                                                        List<PeriodDTO> listBeforeToPeriodThisYear,
                                                        List<PeriodDTO> listBeforeFromPeriodPrevYear,
                                                        List<PeriodDTO> listBeforeToPeriodPrevYear,
                                                        List<OffsettingAccountItem> offsettingAccountItemsThisYear,
                                                        List<OffsettingAccountItem> offsettingAccountItemsPrevYear) {

        List<ReportCashFlowDTO> childCashFlowDTO = reportCashFlowDTO.getChildReportCashFlowDTO();
        for (ReportCashFlowDTO cf : childCashFlowDTO) {
            List<AccountCriteriaDTO> accountCriteriaEachChild = accountCriteriaDTOS.stream()
                    .filter(ac -> ac.getCriteriaId().equals(cf.getCriteriaId()))
                    .collect(Collectors.toList());

            //calculate totalThisYear
            BigDecimal totalThisYear = calculateTotalAmountForCriteria(cid, erpAccountDTOS,
                    listBeforeFromPeriodThisYear, listBeforeToPeriodThisYear, accountCriteriaEachChild, offsettingAccountItemsThisYear);
            if (cf.getPnlType() != null && cf.getPnlType() == 2) {
                totalThisYear = totalThisYear.negate();
            }
            cf.setTotalThisYear(totalThisYear);

            //calculate totalPrevYear
            BigDecimal totalPrevYear = calculateTotalAmountForCriteria(cid, erpAccountDTOS,
                    listBeforeFromPeriodPrevYear,
                    listBeforeToPeriodPrevYear, accountCriteriaEachChild, offsettingAccountItemsPrevYear);
            cf.setTotalPreviousYear(totalPrevYear);

            getChildrenReportCashFlow(cf, accountCriteriaDTOS, cid, erpAccountDTOS, listBeforeFromPeriodThisYear,
                    listBeforeToPeriodThisYear, listBeforeFromPeriodPrevYear, listBeforeToPeriodPrevYear, offsettingAccountItemsThisYear, offsettingAccountItemsPrevYear);
        }
        return reportCashFlowDTO;
    }

    private BigDecimal negateValue(BigDecimal value, int postingType) {
        if (postingType == Constants.TRANSACTION_POSTING_TYPE.negative.v()) {
            return value.negate();
        }
        return value;
    }


    public Object exportCashFlow(Long cid, String uid, Long reportId, Long thisFiscalYearId, Long fromPeriodThisYear, Long toPeriodThisYear, Long prevFiscalYearId, Long fromPeriodPrevYear, Long toPeriodPrevYear, MultipartFile file, String type) throws Exception {
        var result = reportCashFlowService(cid,uid,reportId,thisFiscalYearId,fromPeriodThisYear,toPeriodThisYear,prevFiscalYearId,fromPeriodPrevYear,toPeriodPrevYear);

        Map<String,Object> listDataFieldsTemplate = new HashMap<>();

        List<ReportCashFlowDTO> data = MapperUtils.map(result,ReportCashFlowDTO.class);

        List<ReportCashFlowDTO> flatList = new ArrayList<>();

        for (ReportCashFlowDTO dto : data) {
            flattenReportCashFlowDTO(dto, flatList);
        }

        flatList.sort((a1, a2) -> {
            String criteria1 = a1.getCriteriaCode();
            String criteria2 = a2.getCriteriaCode();
            Integer num1;
            Integer num2;
            try {
                num1= Integer.parseInt(criteria1);
            }
            catch (Exception exception){
                num1=null;
            }
            try {
                num2= Integer.parseInt(criteria2);
            }
            catch (Exception exception){
               num2=null;
            }

            if (num1 != null && num2 != null) {
                return num1.compareTo(num2);
            } else if (num1 != null) {
                return -1;
            } else if (num2 != null) {
                return 1;
            } else {
                return criteria1.compareTo(criteria2);
            }
        });


        List<Map<String, Object>> resultMapList = flatList.stream()
                .map(dto -> {
                    Map<String, Object> map = new HashMap<>();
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



//        listDataFieldsTemplate.put("totalThisYear",d);
//        listDataFieldsTemplate.put("toDate",toDate);

        return  cashFlowExport(cid,uid,file,resultMapList,listDataFieldsTemplate,type);
    }
    private static void flattenReportCashFlowDTO(ReportCashFlowDTO dto, List<ReportCashFlowDTO> flatList) {
        flatList.add(dto);
        if (dto.getChildReportCashFlowDTO() != null) {
            for (ReportCashFlowDTO child : dto.getChildReportCashFlowDTO()) {
                flattenReportCashFlowDTO(child, flatList);
            }
        }
    }


    public ResponseEntity cashFlowExport(Long cid, String uid, MultipartFile file, List<Map<String, Object>> resultMapList, Map<String, Object> listDataFieldsTemplate, String type) throws Exception {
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
