package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.balanceSheet.BalanceSheetDTO;
import com.xdp.erp.accounting.model.AccountHistory;
import com.xdp.erp.accounting.repo.AccountHistoryRepo;
import com.xdp.erp.md.share.dto.*;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
public class BalanceSheetReportService {

    private final AccountHistoryRepo accountHistoryRepo;
    private final ErpMdModuleService erpMdModuleService;

    public BalanceSheetReportService(AccountHistoryRepo accountHistoryRepo, ErpMdModuleService erpMdModuleService) {
        this.accountHistoryRepo = accountHistoryRepo;
        this.erpMdModuleService = erpMdModuleService;
    }

    public List<BalanceSheetDTO> reportBalanceSheet(Long cid, String uid, Long fiscalYearId, Long fromPeriod, Long toPeriod, Long reportId) {
        List<AccountDTO> accountDTOS = erpMdModuleService.getAllAccountByCid(cid);
        List<ReportCriteriaDTO> reportCriteriaDTOS = erpMdModuleService.getReportCriteriaByReportId(cid, reportId);
        List<Long> reportCriteriaIds = reportCriteriaDTOS.stream().map(ReportCriteriaDTO::getId).collect(Collectors.toList());
        List<AccountCriteriaDTO> accountCriteriaDTOS = erpMdModuleService.getAccountCriterialByCriteriaReportIds(cid, reportCriteriaIds);

        List<ExtendPeriodDTO> periodDTOS = new ArrayList<>();
        if (Objects.nonNull(fiscalYearId)) {
            periodDTOS = erpMdModuleService.getPeriodByFiscalYearId(cid, uid, fiscalYearId);
        }
        ExtendPeriodDTO fromPeriodDTO = periodDTOS.stream().filter(p -> p.getId().equals(fromPeriod)).findFirst().orElse(null);
        ExtendPeriodDTO toPeriodDTO = periodDTOS.stream().filter(p -> p.getId().equals(toPeriod)).findFirst().orElse(null);


        List<BalanceSheetDTO> balanceSheetDTOList = new ArrayList<>();
        for (ReportCriteriaDTO reportCriteriaDTO : reportCriteriaDTOS) {
            BalanceSheetDTO balanceSheetDTO = new BalanceSheetDTO();
            if (reportCriteriaDTO.getParentId() == null) {
                balanceSheetDTO.setCriteriaId(reportCriteriaDTO.getId());
                balanceSheetDTO.setCriteriaCode(reportCriteriaDTO.getCriteriaCode());
                balanceSheetDTO.setCriteriaName(reportCriteriaDTO.getCriteriaName());
                balanceSheetDTO.setCriteriaDisclosure(reportCriteriaDTO.getDisclosure());
                balanceSheetDTO.setChildBalanceSheetDTO(reportCriteriaDTOS.stream()
                        .filter(rc -> rc.getParentId().equals(balanceSheetDTO.getCriteriaId()))
                        .map(rc2 -> {
                            BalanceSheetDTO child = new BalanceSheetDTO();
                            child.setCriteriaId(rc2.getId());
                            child.setCriteriaCode(rc2.getCriteriaCode());
                            child.setCriteriaName(rc2.getCriteriaName());
                            child.setCriteriaDisclosure(rc2.getDisclosure());
                            return child;
                        }).collect(Collectors.toList()));
            }
            balanceSheetDTOList.add(balanceSheetDTO);
        }
        for (BalanceSheetDTO balanceSheetDTO : balanceSheetDTOList) {
            List<AccountCriteriaDTO> accountCriteria = new ArrayList<>();
            //no child
            if (balanceSheetDTO.getChildBalanceSheetDTO() == null) {
                accountCriteria = accountCriteriaDTOS.stream()
                        .filter(ac -> ac.getCriteriaId().equals(balanceSheetDTO.getCriteriaId()))
                        .collect(Collectors.toList());
            } else {
                List<BalanceSheetDTO> childBalanceSheetDTO = balanceSheetDTO.getChildBalanceSheetDTO();
                for (BalanceSheetDTO bs : childBalanceSheetDTO) {
                    List<AccountCriteriaDTO> accountCriteriaEachChild = accountCriteriaDTOS.stream()
                            .filter(ac -> ac.getCriteriaId().equals(bs.getCriteriaId()))
                            .collect(Collectors.toList());
                    accountCriteria.addAll(accountCriteriaEachChild);
                }
            }
            BigDecimal openBalance = calculateTotalAmount(accountDTOS, fromPeriodDTO, accountCriteria);
            balanceSheetDTO.setOpenBalance(openBalance);
            BigDecimal endBalance = calculateTotalAmount(accountDTOS, toPeriodDTO, accountCriteria);
            balanceSheetDTO.setEndBalance(endBalance);
        }
        return balanceSheetDTOList;
    }

    private BigDecimal calculateTotalAmount(List<AccountDTO> accountDTOS, ExtendPeriodDTO periodDTO, List<AccountCriteriaDTO> accountCriteria) {
        BigDecimal totalAmount = BigDecimal.ZERO;
        for (AccountCriteriaDTO accountCriteriaDTO : accountCriteria) {
            Long fromAccountCode = accountDTOS.stream().filter(acc -> acc.getId().equals(accountCriteriaDTO.getFromAccountId())).findFirst().get().getRefAccountCode();
            Long toAccountCode = accountDTOS.stream().filter(acc -> acc.getId().equals(accountCriteriaDTO.getToAccountId())).findFirst().get().getRefAccountCode();
            //todo : check null from or to
            List<Long> accountIdsInRangeCriteria = accountDTOS.stream().filter(acc -> fromAccountCode <= acc.getRefAccountCode() && acc.getRefAccountCode() <= toAccountCode).map(AccountDTO::getId).collect(Collectors.toList());
            List<AccountHistory> accountHistories = accountHistoryRepo.getAccountHistoryInRangeIdsAndPeriod(accountIdsInRangeCriteria, periodDTO.getId());
            BigDecimal total = sumBalanceAccountHistory(accountCriteriaDTO.getType().intValue(), accountHistories);
            totalAmount = totalAmount.add(total);
        }
        return totalAmount;
    }

    private BigDecimal sumBalanceAccountHistory(int criteriaType, List<AccountHistory> accountHistories){
        BigDecimal totalBalance = BigDecimal.ZERO;
        for (AccountHistory ah : accountHistories) {
            if (criteriaType == 1) {
                if (ah.getPtdDebitBalance().compareTo(BigDecimal.ZERO) >= 0) {
                    totalBalance = totalBalance.add(ah.getPtdDebitBalance());
                } else {
                    totalBalance = totalBalance.add(ah.getPtdCreditBalance());
                }
            } else if (criteriaType == 2) {
                totalBalance = totalBalance.add(ah.getEndBalance());
            } else if (criteriaType == 3) {
                totalBalance = totalBalance.add(ah.getDebitAmount());
            } else if (criteriaType == 4) {
                totalBalance = totalBalance.add(ah.getCreditAmount());
            }
        }
        return totalBalance;
    }
    
    

}
