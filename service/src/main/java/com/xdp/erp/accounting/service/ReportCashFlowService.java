package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.reportCashFlow.ReportCashFlowDTO;
import com.xdp.erp.accounting.model.AccountHistory;
import com.xdp.erp.accounting.model.OffsettingAccountItem;
import com.xdp.erp.accounting.repo.AccountHistoryRepo;
import com.xdp.erp.accounting.repo.OffsettingItemRepo;
import com.xdp.erp.md.share.dto.*;
import com.xdp.erp.md.share.utils.Constants;
import com.xdp.lib.exceptions.BusinessException;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.text.Collator;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class ReportCashFlowService {

    private final AccountHistoryRepo accountHistoryRepo;
    private final ErpMdModuleService erpMdModuleService;

    private final OffsettingItemRepo offsettingItemRepo;
    private final Collator collator;

    private static final String LANGUAGE = "vi";

    public ReportCashFlowService(AccountHistoryRepo accountHistoryRepo, ErpMdModuleService erpMdModuleService, OffsettingItemRepo offsettingItemRepo) {
        this.accountHistoryRepo = accountHistoryRepo;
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
        List<AccountDTO> accountDTOS = erpMdModuleService.getAllAccountByCid(cid);
        if (ObjectUtils.isEmpty(accountDTOS)) {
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
            throw new BusinessException("Not-found-period-in-fiscal-year");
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
                BigDecimal totalThisYear = calculateTotalAmountForCriteria(cid, accountDTOS,
                        listBeforeFromPeriodThisYear, listBeforeToPeriodThisYear, accountCriteria, offsettingAccountItemsThisYear);
                reportCashFlowDTO.setTotalThisYear(totalThisYear);

                //calculate totalPrevYear
                BigDecimal totalPrevYear = BigDecimal.ZERO;
                if(fromPeriodPrevYear!= null && toPeriodPrevYear!= null){
                    totalPrevYear = calculateTotalAmountForCriteria(cid, accountDTOS,
                            listBeforeFromPeriodPrevYear,
                            listBeforeToPeriodPrevYear, accountCriteria, offsettingAccountItemsPrevYear);
                    reportCashFlowDTO.setTotalPreviousYear(totalPrevYear);
                }

            } else {
                //have children -> calculate by child account criteria
                getChildrenReportCashFlow(reportCashFlowDTO, accountCriteriaDTOS, cid, accountDTOS, listBeforeFromPeriodThisYear,
                        listBeforeToPeriodThisYear, listBeforeFromPeriodPrevYear, listBeforeToPeriodPrevYear, offsettingAccountItemsThisYear, offsettingAccountItemsPrevYear);
                reportCashFlowDTO.calculateTotalThisYearRecursive();
                reportCashFlowDTO.calculateTotalPrevYearRecursive();
            }

        }
        return reportCashFlowDTOs;
    }


    private BigDecimal calculateTotalAmountForCriteria(Long cid, List<AccountDTO> accountDTOS,
                                                       List<PeriodDTO> beforeFromPeriods,
                                                       List<PeriodDTO> beforeToPeriods,
                                                       List<AccountCriteriaDTO> accountCriteria,
                                                       List<OffsettingAccountItem> offsettingAccountItems) {
        BigDecimal totalAmount = BigDecimal.ZERO;
        BigDecimal totalOpenBalance = BigDecimal.ZERO;
        BigDecimal totalEndBalance = BigDecimal.ZERO;
        for (AccountCriteriaDTO accountCriteriaDTO : accountCriteria) {
            //get accountId from list all account
            Long fromAccountCode = accountDTOS.stream().filter(acc -> acc.getId().equals(accountCriteriaDTO.getFromAccountId()))
                    .findFirst().orElse(new AccountDTO()).getRefAccountCode();
            Long toAccountCode = accountDTOS.stream().filter(acc -> acc.getId().equals(accountCriteriaDTO.getToAccountId()))
                    .findFirst().orElse(new AccountDTO()).getRefAccountCode();
            Long fromRefAccountCode = accountDTOS.stream().filter(acc -> acc.getId().equals(accountCriteriaDTO.getFromRefaccountId()))
                    .findFirst().orElse(new AccountDTO()).getRefAccountCode();
            Long toRefAccountCode = accountDTOS.stream().filter(acc -> acc.getId().equals(accountCriteriaDTO.getToRefaccountId()))
                    .findFirst().orElse(new AccountDTO()).getRefAccountCode();

            if (fromAccountCode == null) {
                throw new BusinessException("from-account-code-required-non-null");
            }
            //Get List accountIds in range from - to
            List<Long> accountIds;
            if (!Objects.isNull(toAccountCode)) {
                accountIds = accountDTOS.stream()
                        .filter(acc -> (fromAccountCode <= acc.getRefAccountCode()
                                && acc.getRefAccountCode() <= toAccountCode))
                        .map(AccountDTO::getId)
                        .collect(Collectors.toList());
            } else {
                accountIds = accountDTOS.stream().filter(acc -> acc.getRefAccountCode().equals(fromAccountCode))
                        .map(AccountDTO::getId)
                        .collect(Collectors.toList());
            }
            //Get List accountIds in range from - to
            List<Long> refAccountIds;
            if (!Objects.isNull(toRefAccountCode)) {
                refAccountIds = accountDTOS.stream()
                        .filter(acc -> (fromRefAccountCode <= acc.getRefAccountCode()
                                && acc.getRefAccountCode() <= toRefAccountCode))
                        .map(AccountDTO::getId)
                        .collect(Collectors.toList());
            } else {
                refAccountIds = accountDTOS.stream().filter(acc -> acc.getRefAccountCode().equals(fromRefAccountCode))
                        .map(AccountDTO::getId)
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

    private BigDecimal sumBalanceAccountHistory(int criteriaType, List<AccountHistory> accountHistories, Long periodId) {
        BigDecimal totalBalance = BigDecimal.ZERO;
        for (AccountHistory ah : accountHistories) {
            if (criteriaType == Constants.TYPE.openingBalance.v()) {
                if (ah.getPeriodId().equals(periodId)) {
                    if (ah.getPtdDebitBalance().compareTo(BigDecimal.ZERO) > 0) {
                        totalBalance = totalBalance.add(ah.getPtdDebitBalance());
                    } else {
                        totalBalance = totalBalance.add(ah.getPtdCreditBalance());
                    }
                } else {
                    totalBalance = totalBalance.add(ah.getEndBalance());
                }
            } else if (criteriaType == Constants.TYPE.closingBalance.v()) {
                totalBalance = totalBalance.add(ah.getEndBalance());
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
        List<AccountHistory> accountHistories = new ArrayList<>();
        for (Long id : accountIds) {
            AccountHistory accountHistoryFromPeriod = getAccountHistoryInBeforePeriod(id, cid, listBeforePeriod);
            if (accountHistoryFromPeriod != null) {
                accountHistories.add(accountHistoryFromPeriod);
            }
        }
        BigDecimal totalPerCriteria = sumBalanceAccountHistory(type, accountHistories, periodDTOId);
        totalAmount = totalAmount.add(totalPerCriteria);
        return totalAmount;
    }


    private AccountHistory getAccountHistoryInBeforePeriod(Long accountId, Long cid,
                                                           List<PeriodDTO> listBeforePeriod) {
        AccountHistory accountHistory = null;
        for (PeriodDTO periodDTO : listBeforePeriod) {
            accountHistory = accountHistoryRepo.getAccountHistoryByIdAndPeriodId(cid, accountId, periodDTO.getId());
            if (accountHistory != null) {
                break;
            }
        }
        return accountHistory;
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
                                                        Long cid, List<AccountDTO> accountDTOS,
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
            BigDecimal totalThisYear = calculateTotalAmountForCriteria(cid, accountDTOS,
                    listBeforeFromPeriodThisYear, listBeforeToPeriodThisYear, accountCriteriaEachChild, offsettingAccountItemsThisYear);
            cf.setTotalThisYear(totalThisYear);

            //calculate totalPrevYear
            BigDecimal totalPrevYear = calculateTotalAmountForCriteria(cid, accountDTOS,
                    listBeforeFromPeriodPrevYear,
                    listBeforeToPeriodPrevYear, accountCriteriaEachChild, offsettingAccountItemsPrevYear);
            cf.setTotalPreviousYear(totalPrevYear);

            getChildrenReportCashFlow(cf, accountCriteriaDTOS, cid, accountDTOS, listBeforeFromPeriodThisYear,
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


}
