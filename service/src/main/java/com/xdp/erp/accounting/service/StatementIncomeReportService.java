package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.statementOfIncome.StatementIncomeDTO;
import com.xdp.erp.accounting.model.AccountHistory;
import com.xdp.erp.accounting.repo.AccountHistoryRepo;
import com.xdp.erp.md.share.dto.AccountCriteriaDTO;
import com.xdp.erp.md.share.dto.AccountDTO;
import com.xdp.erp.md.share.dto.ExtendPeriodDTO;
import com.xdp.erp.md.share.dto.ReportCriteriaDTO;
import com.xdp.erp.md.share.utils.Constants;
import com.xdp.lib.exceptions.BusinessException;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.text.Collator;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class StatementIncomeReportService {
    private final AccountHistoryRepo accountHistoryRepo;
    private final ErpMdModuleService erpMdModuleService;

    private final Collator collator;

    private static final String LANGUAGE = "vi";
    public StatementIncomeReportService(AccountHistoryRepo accountHistoryRepo, ErpMdModuleService erpMdModuleService) {
        this.accountHistoryRepo = accountHistoryRepo;
        this.erpMdModuleService = erpMdModuleService;
        collator = Collator.getInstance(new Locale(LANGUAGE));
        collator.setStrength(Collator.TERTIARY);
    }

    public List<StatementIncomeDTO> reportStatementIncome(Long cid, String uid, Long reportId,
                                                          Long thisFiscalYearId, Long fromPeriodThisYear, Long toPeriodThisYear,
                                                          Long prevFiscalYearId, Long fromPeriodPrevYear, Long toPeriodPrevYear) {
        //Get all account with cid
        List<AccountDTO> accountDTOS = erpMdModuleService.getAllAccountByCid(cid);
        if(ObjectUtils.isEmpty(accountDTOS)) {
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
        if (Objects.nonNull(thisFiscalYearId)) {
            periodsPrevYear = erpMdModuleService.getPeriodByFiscalYearId(cid, uid, prevFiscalYearId);
        }

        ExtendPeriodDTO fromPeriodDTOThisYear = periodsThisYear.stream().filter(p -> p.getId().equals(fromPeriodThisYear)).findFirst().orElse(null);
        ExtendPeriodDTO toPeriodDTOThisYear = periodsThisYear.stream().filter(p -> p.getId().equals(toPeriodThisYear)).findFirst().orElse(null);

        ExtendPeriodDTO fromPeriodDTOPrevYear = periodsPrevYear.stream().filter(p -> p.getId().equals(fromPeriodPrevYear)).findFirst().orElse(null);
        ExtendPeriodDTO toPeriodDTOPrevYear = periodsPrevYear.stream().filter(p -> p.getId().equals(toPeriodPrevYear)).findFirst().orElse(null);

        if (Objects.isNull(fromPeriodDTOThisYear) || Objects.isNull(toPeriodDTOThisYear)
                || Objects.isNull(fromPeriodDTOPrevYear) || Objects.isNull(toPeriodDTOPrevYear)) {
            throw new BusinessException("Not-found-period-in-fiscal-year");
        }
        List<Long> periodIdsThisYear = periodsThisYear.stream()
                .filter(p -> p.getStartDate().getTime() >= fromPeriodDTOThisYear.getStartDate().getTime() && p.getEndDate().getTime() <= toPeriodDTOThisYear.getEndDate().getTime())
                .map(ExtendPeriodDTO::getId).collect(Collectors.toList());

        List<Long> periodIdsPrevYear = periodsPrevYear.stream()
                .filter(p -> p.getStartDate().getTime() >= fromPeriodDTOPrevYear.getStartDate().getTime() && p.getEndDate().getTime() <= toPeriodDTOPrevYear.getEndDate().getTime())
                .map(ExtendPeriodDTO::getId).collect(Collectors.toList());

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
                BigDecimal totalThisYear = calculateTotalAmountForCriteria(cid, accountDTOS, periodIdsThisYear, accountCriteria);
                statementIncomeDTO.setTotalThisYear(totalThisYear);

                //calculate totalPrevYear
                BigDecimal totalPrevYear = calculateTotalAmountForCriteria(cid, accountDTOS, periodIdsPrevYear, accountCriteria);
                statementIncomeDTO.setTotalPreviousYear(totalPrevYear);
            } else {
                //have children -> calculate by child account criteria
                getChildrenStatementIncome(statementIncomeDTO, accountCriteriaDTOS, cid, accountDTOS, periodIdsThisYear, periodIdsPrevYear);
                statementIncomeDTO.calculateTotalThisYearRecursive();
                statementIncomeDTO.calculateTotalPrevYearRecursive();
            }

        }
        return statementIncomeDTOS;
    }


    private BigDecimal calculateTotalAmountForCriteria(Long cid, List<AccountDTO> accountDTOS, List<Long> periodIds, List<AccountCriteriaDTO> accountCriteria) {
        BigDecimal totalAmount = BigDecimal.ZERO;
        for (AccountCriteriaDTO accountCriteriaDTO : accountCriteria) {
            //get account code from list all account
            Long fromAccountCode = accountDTOS.stream()
                    .filter(acc -> Objects.nonNull(accountCriteriaDTO.getFromAccountId())
                            && acc.getId().equals(accountCriteriaDTO.getFromAccountId()))
                    .findFirst().orElse(new AccountDTO()).getRefAccountCode();

            Long toAccountCode = accountDTOS.stream()
                    .filter(acc -> Objects.nonNull(accountCriteriaDTO.getToAccountId())
                            && acc.getId().equals(accountCriteriaDTO.getToAccountId()))
                    .findFirst().orElse(new AccountDTO()).getRefAccountCode();

            //Get List accountIds in range from - to
            List<Long> accountIds;
            if (!Objects.isNull(toAccountCode)) {
                accountIds = accountDTOS.stream()
                        .filter(acc -> (fromAccountCode <= acc.getRefAccountCode()
                                && acc.getRefAccountCode() <= toAccountCode))
                        .map(AccountDTO::getId)
                        .collect(Collectors.toList());
            } else {
                accountIds = accountDTOS.stream()
                        .filter(acc -> fromAccountCode.equals(acc.getRefAccountCode()))
                        .map(AccountDTO::getId)
                        .collect(Collectors.toList());
            }
            List<AccountHistory> accountHistories = accountHistoryRepo.getAccountHistoryInRangeIdsAndPeriodIds(cid, accountIds, periodIds);
            BigDecimal totalPerCriteria = sumBalanceAccountHistory(accountCriteriaDTO.getType(), accountHistories);
            totalAmount = totalAmount.add(totalPerCriteria);
        }
        return totalAmount;
    }

    private BigDecimal sumBalanceAccountHistory(int criteriaType, List<AccountHistory> accountHistories){
        BigDecimal totalBalance = BigDecimal.ZERO;
        for (AccountHistory ah : accountHistories) {
            if (criteriaType == Constants.TYPE.openingBalance.v()) {
                if (ah.getPtdDebitBalance().compareTo(BigDecimal.ZERO) >= 0) {
                    totalBalance = totalBalance.add(ah.getPtdDebitBalance());
                } else {
                    totalBalance = totalBalance.add(ah.getPtdCreditBalance());
                }
            } else if (criteriaType == Constants.TYPE.closingBalance.v()) {
                totalBalance = totalBalance.add(ah.getEndBalance());
            } else if (criteriaType == Constants.TYPE.debtIncurred.v()) {
                totalBalance = totalBalance.add(ah.getDebitAmount());
            } else if (criteriaType == Constants.TYPE.creIncurred.v()) {
                totalBalance = totalBalance.add(ah.getCreditAmount());
            }
        }
        return totalBalance;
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
                                                    Long cid, List<AccountDTO> accountDTOS,
                                                    List<Long> periodIdsThisYear, List<Long> periodIdsPrevYear) {
//        BigDecimal totalThisYearParent = BigDecimal.ZERO;
//        BigDecimal totalPrevYearParent = BigDecimal.ZERO;
        List<StatementIncomeDTO> childStatementIncomeDTO = statementIncomeDTO.getChildStatementIncomeDTO();
        for (StatementIncomeDTO si : childStatementIncomeDTO) {
            List<AccountCriteriaDTO> accountCriteriaEachChild = accountCriteriaDTOS.stream()
                    .filter(ac -> ac.getCriteriaId().equals(si.getCriteriaId()))
                    .collect(Collectors.toList());

            //calculate totalThisYear
            BigDecimal totalThisYear = calculateTotalAmountForCriteria(cid, accountDTOS, periodIdsThisYear, accountCriteriaEachChild);
            si.setTotalThisYear(totalThisYear);
//            totalThisYearParent = totalThisYearParent.add(totalThisYear);

            //calculate totalPrevYear
            BigDecimal totalPrevYear = calculateTotalAmountForCriteria(cid, accountDTOS, periodIdsPrevYear, accountCriteriaEachChild);
            si.setTotalPreviousYear(totalPrevYear);
//            totalPrevYearParent = totalPrevYearParent.add(totalPrevYear);

            getChildrenStatementIncome(si, accountCriteriaDTOS, cid, accountDTOS, periodIdsThisYear,
                    periodIdsPrevYear);
        }
        return statementIncomeDTO;
    }



}
