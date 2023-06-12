package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.balanceSheet.BalanceSheetDTO;
import com.xdp.erp.accounting.dto.trialBalance.TrialBalanceDTO;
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
public class BalanceSheetReportService {

    private final AccountHistoryRepo accountHistoryRepo;
    private final ErpMdModuleService erpMdModuleService;

    private final Collator collator;


    private static final String LANGUAGE = "vi";
    public BalanceSheetReportService(AccountHistoryRepo accountHistoryRepo, ErpMdModuleService erpMdModuleService) {
        this.accountHistoryRepo = accountHistoryRepo;
        this.erpMdModuleService = erpMdModuleService;
        collator = Collator.getInstance(new Locale(LANGUAGE));
        collator.setStrength(Collator.TERTIARY);
    }

    public List<BalanceSheetDTO> reportBalanceSheet(Long cid, String uid, Long fiscalYearId, Long fromPeriod, Long toPeriod, Long reportId) {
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
        List<ExtendPeriodDTO> periodDTOS = new ArrayList<>();
        if (Objects.nonNull(fiscalYearId)) {
            periodDTOS = erpMdModuleService.getPeriodByFiscalYearId(cid, uid, fiscalYearId);
        }
        ExtendPeriodDTO fromPeriodDTO = periodDTOS.stream().filter(p -> p.getId().equals(fromPeriod)).findFirst().orElse(null);
        ExtendPeriodDTO toPeriodDTO = periodDTOS.stream().filter(p -> p.getId().equals(toPeriod)).findFirst().orElse(null);
        if (Objects.isNull(fromPeriodDTO) || Objects.isNull(toPeriodDTO) ) {
            throw new BusinessException("Not-found-period-in-fiscal-year");
        }

        //Calculate criteria
        List<BalanceSheetDTO> balanceSheetDTOList = new ArrayList<>();
        //Find parent-child criteria
        for (ReportCriteriaDTO reportCriteriaDTO : reportCriteriaDTOS) {
            BalanceSheetDTO balanceSheetDTO = new BalanceSheetDTO();
            if (reportCriteriaDTO.getParentId() == null) {
                balanceSheetDTO.setCriteriaId(reportCriteriaDTO.getId());
                balanceSheetDTO.setCriteriaCode(reportCriteriaDTO.getCriteriaCode());
                balanceSheetDTO.setCriteriaName(reportCriteriaDTO.getCriteriaName());
                balanceSheetDTO.setCriteriaDisclosure(reportCriteriaDTO.getDisclosure());
                balanceSheetDTO.setIsNegative(reportCriteriaDTO.getIsNegative());
                balanceSheetDTO.setChildBalanceSheetDTO(reportCriteriaDTOS.stream()
                        .filter(rc -> Objects.nonNull(rc.getParentId()) && rc.getParentId().equals(balanceSheetDTO.getCriteriaId()))
                        .map(rc2 -> {
                            BalanceSheetDTO child = new BalanceSheetDTO();
                            child.setCriteriaId(rc2.getId());
                            child.setCriteriaCode(rc2.getCriteriaCode());
                            child.setCriteriaName(rc2.getCriteriaName());
                            child.setCriteriaDisclosure(rc2.getDisclosure());
                            child.setIsNegative(rc2.getIsNegative());
                            return child;
                        }).collect(Collectors.toList()));
                balanceSheetDTOList.add(balanceSheetDTO);
            }
        }
        for (BalanceSheetDTO balanceSheetDTO : balanceSheetDTOList) {
            List<AccountCriteriaDTO> accountCriteria = new ArrayList<>();
            //no child -> calculate by its account criteria
            if (ObjectUtils.isEmpty(balanceSheetDTO.getChildBalanceSheetDTO())) {
                accountCriteria = accountCriteriaDTOS.stream()
                        .filter(ac -> ac.getCriteriaId().equals(balanceSheetDTO.getCriteriaId()))
                        .collect(Collectors.toList());
                //calculate open balance
                BigDecimal openBalance = calculateTotalAmountForCriteria(cid, accountDTOS, fromPeriodDTO, accountCriteria);
                balanceSheetDTO.setOpenBalance(openBalance);

                //calculate end balance
                BigDecimal endBalance = calculateTotalAmountForCriteria(cid, accountDTOS, toPeriodDTO, accountCriteria);
                balanceSheetDTO.setEndBalance(endBalance);
            } else {
                //have children -> calculate by child account criteria
                BigDecimal openBalanceParent = BigDecimal.ZERO;
                BigDecimal endBalanceParent = BigDecimal.ZERO;
                List<BalanceSheetDTO> childBalanceSheetDTO = balanceSheetDTO.getChildBalanceSheetDTO();
                for (BalanceSheetDTO bs : childBalanceSheetDTO) {
                    List<AccountCriteriaDTO> accountCriteriaEachChild = accountCriteriaDTOS.stream()
                            .filter(ac -> ac.getCriteriaId().equals(bs.getCriteriaId()))
                            .collect(Collectors.toList());
                    BigDecimal openBalance = calculateTotalAmountForCriteria(cid, accountDTOS, fromPeriodDTO, accountCriteriaEachChild);
                    bs.setOpenBalance(openBalance);
                    openBalanceParent = openBalanceParent.add(openBalance);

                    BigDecimal endBalance = calculateTotalAmountForCriteria(cid, accountDTOS, toPeriodDTO, accountCriteriaEachChild);
                    bs.setEndBalance(endBalance);
                    endBalanceParent = endBalanceParent.add(endBalance);
                }
                balanceSheetDTO.setOpenBalance(openBalanceParent);
                balanceSheetDTO.setEndBalance(endBalanceParent);
            }
        }
        return balanceSheetDTOList;
    }

    private BigDecimal calculateTotalAmountForCriteria(Long cid, List<AccountDTO> accountDTOS, ExtendPeriodDTO periodDTO, List<AccountCriteriaDTO> accountCriteria) {
        BigDecimal totalAmount = BigDecimal.ZERO;
        for (AccountCriteriaDTO accountCriteriaDTO : accountCriteria) {
            //get account code from list all account
            Long fromAccountCode = accountDTOS.stream()
                    .filter(acc -> Objects.nonNull(accountCriteriaDTO.getFromAccountId())
                            && acc.getId().equals(accountCriteriaDTO.getFromAccountId()))
                    .findFirst().orElse(new AccountDTO()).getRefAccountCode();

            if (Objects.isNull(fromAccountCode)) {
                throw new BusinessException("Not-found-account-code");
            }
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
            List<AccountHistory> accountHistories = accountHistoryRepo.getAccountHistoryInRangeIdsAndPeriod(cid, accountIds, periodDTO.getId());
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
}
