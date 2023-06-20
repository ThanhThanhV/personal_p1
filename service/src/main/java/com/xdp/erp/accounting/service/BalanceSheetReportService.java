package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.balanceSheet.BalanceSheetDTO;
import com.xdp.erp.accounting.model.AccountHistory;
import com.xdp.erp.accounting.repo.AccountHistoryRepo;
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

        List<PeriodDTO> listBeforeToPeriod = erpMdModuleService.getBeforePeriod(cid, uid, toPeriodDTO.getId());
        //sort Date desc in array
        listBeforeToPeriod.sort(Comparator.comparing(PeriodDTO::getStartDate).reversed());

        List<PeriodDTO> listBeforeFromPeriod = listBeforeToPeriod.stream()
                .filter(p -> p.getEndDate().compareTo(toPeriodDTO.getStartDate()) < 0)
                .sorted(Comparator.comparing(PeriodDTO::getStartDate).reversed()).collect(Collectors.toList());

        listBeforeToPeriod.remove(0);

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
                balanceSheetDTO.setIsBold(reportCriteriaDTO.getIsBold());
                balanceSheetDTO.setIsItalic(reportCriteriaDTO.getIsItalic());
                balanceSheetDTO.setBsType(reportCriteriaDTO.getBsType());
                balanceSheetDTO.setPnlType(reportCriteriaDTO.getPnlType());
                setChildrenBalanceSheetDTO(balanceSheetDTO, reportCriteriaDTOS);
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
                BigDecimal openBalance = calculateTotalOpenAmountForCriteria(cid, accountDTOS, fromPeriodDTO,
                        accountCriteria, Constants.TYPE.openingBalance.v(), listBeforeFromPeriod);

                balanceSheetDTO.setOpenBalance(openBalance);

                //calculate end balance
                BigDecimal endBalance = calculateTotalEndAmountForCriteria(cid, accountDTOS, toPeriodDTO,
                        accountCriteria, Constants.TYPE.closingBalance.v(), listBeforeToPeriod);
                balanceSheetDTO.setEndBalance(endBalance);
            } else {
                getChildrenBalanceSheet(balanceSheetDTO,accountCriteriaDTOS, cid,
                        accountDTOS, fromPeriodDTO, toPeriodDTO, listBeforeFromPeriod, listBeforeToPeriod);
                balanceSheetDTO.calculateOpenBalancesRecursive();
                balanceSheetDTO.calculateEndBalancesRecursive();
            }
        }
        return balanceSheetDTOList;
    }

    private BigDecimal calculateTotalOpenAmountForCriteria(Long cid, List<AccountDTO> accountDTOS,
                                                           ExtendPeriodDTO fromPeriodDTO,
                                                           List<AccountCriteriaDTO> accountCriteria, Integer type,
                                                           List<PeriodDTO> listBeforeFromPeriod) {
        BigDecimal totalAmount = BigDecimal.ZERO;
        for (AccountCriteriaDTO accountCriteriaDTO : accountCriteria) {
            //get account code from list all account
            List<Long> accountIds = getAccountIdsInCriteria(accountDTOS, accountCriteriaDTO);
            List<AccountHistory> accountHistories = new ArrayList<>();
            for (Long id : accountIds) {
                //ky dau
                AccountHistory accountHistoryFromPeriod = accountHistoryRepo.getAccountHistoryByIdAndPeriodId(cid, id, fromPeriodDTO.getId());
                if(accountHistoryFromPeriod == null) {
                    accountHistoryFromPeriod = getAccountHistoryInBeforePeriod(id, cid, listBeforeFromPeriod);
                }
                if(accountHistoryFromPeriod != null) {
                    accountHistories.add(accountHistoryFromPeriod);
                }
            }
            BigDecimal totalPerCriteria = sumBalanceAccountHistory(type, accountHistories);
            totalAmount = totalAmount.add(totalPerCriteria);
        }
        return totalAmount;
    }

    private AccountHistory getAccountHistoryInBeforePeriod(Long accountId, Long cid,
                                                           List<PeriodDTO> listBeforePeriod) {
        AccountHistory accountHistory;
        List<PeriodDTO> periodDTOS = new ArrayList<>(listBeforePeriod);
        do {
            PeriodDTO beforePeriodDTO = periodDTOS.get(0);
            periodDTOS.remove(beforePeriodDTO);
            accountHistory = accountHistoryRepo.getAccountHistoryByIdAndPeriodId(cid, accountId, beforePeriodDTO.getId());
        } while (accountHistory == null && !periodDTOS.isEmpty());
        return accountHistory;
    }

    private BigDecimal calculateTotalEndAmountForCriteria(Long cid, List<AccountDTO> accountDTOS,
                                                           ExtendPeriodDTO toPeriodDTO,
                                                           List<AccountCriteriaDTO> accountCriteria, Integer type,
                                                           List<PeriodDTO> listBeforeToPeriod) {
        BigDecimal totalAmount = BigDecimal.ZERO;
        for (AccountCriteriaDTO accountCriteriaDTO : accountCriteria) {
            //get account code from list all account
            List<Long> accountIds = getAccountIdsInCriteria(accountDTOS, accountCriteriaDTO);
            List<AccountHistory> accountHistories = new ArrayList<>();
            for (Long id : accountIds) {
                //ky cuoi
                AccountHistory accountHistoryFromPeriod = accountHistoryRepo.getAccountHistoryByIdAndPeriodId(cid, id, toPeriodDTO.getId());
                if(accountHistoryFromPeriod == null) {
                    accountHistoryFromPeriod = getAccountHistoryInBeforePeriod(id, cid, listBeforeToPeriod);
                }
                if(accountHistoryFromPeriod != null) {
                    accountHistories.add(accountHistoryFromPeriod);
                }
            }
            BigDecimal totalPerCriteria = sumBalanceAccountHistory(type, accountHistories);
            totalAmount = totalAmount.add(totalPerCriteria);
        }
        return totalAmount;
    }
    private List<Long> getAccountIdsInCriteria(List<AccountDTO> accountDTOS, AccountCriteriaDTO accountCriteriaDTO){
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
        return accountIds;
    }

    private BigDecimal sumBalanceAccountHistory(int type, List<AccountHistory> accountHistories){
        BigDecimal totalBalance = BigDecimal.ZERO;
        for (AccountHistory ah : accountHistories) {
            if (type == Constants.TYPE.openingBalance.v()) {
                totalBalance = totalBalance.add(ah.getPtdDebitBalance());
                totalBalance = totalBalance.add(ah.getPtdCreditBalance());
            } else if (type == Constants.TYPE.closingBalance.v()) {
                totalBalance = totalBalance.add(ah.getEndBalance());
            }
        }
        return totalBalance;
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
                                                    Long cid, List<AccountDTO> accountDTOS,
                                                    ExtendPeriodDTO fromPeriodDTO,
                                                    ExtendPeriodDTO toPeriodDTO,
                                                    List<PeriodDTO> listBeforeFromPeriod,
                                                    List<PeriodDTO> listBeforeToPeriod) {
        List<BalanceSheetDTO> childBalanceSheet = balanceSheetDTO.getChildBalanceSheetDTO();
        for (BalanceSheetDTO child : childBalanceSheet) {
            List<AccountCriteriaDTO> accountCriteriaEachChild = accountCriteriaDTOS.stream()
                    .filter(ac -> ac.getCriteriaId().equals(child.getCriteriaId()))
                    .collect(Collectors.toList());
            BigDecimal openBalance = calculateTotalOpenAmountForCriteria(cid, accountDTOS, fromPeriodDTO,
                    accountCriteriaEachChild, Constants.TYPE.openingBalance.v(), listBeforeFromPeriod);
            child.setOpenBalance(openBalance);

            BigDecimal endBalance = calculateTotalEndAmountForCriteria(cid, accountDTOS, toPeriodDTO,
                    accountCriteriaEachChild, Constants.TYPE.closingBalance.v(), listBeforeToPeriod);
            child.setEndBalance(endBalance);
            getChildrenBalanceSheet(child, accountCriteriaDTOS, cid, accountDTOS, fromPeriodDTO,
                    toPeriodDTO, listBeforeFromPeriod, listBeforeToPeriod);
        }
        return balanceSheetDTO;
    }
}
