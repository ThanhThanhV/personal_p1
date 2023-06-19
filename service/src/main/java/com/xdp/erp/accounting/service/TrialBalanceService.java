package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.trialBalance.AccountTrialBalanceDTO;
import com.xdp.erp.accounting.dto.trialBalance.TrialBalanceDTO;
import com.xdp.erp.accounting.model.AccountHistory;
import com.xdp.erp.accounting.repo.AccountHistoryRepo;
import com.xdp.erp.md.share.dto.AccountDTO;
import com.xdp.erp.md.share.dto.ExtendPeriodDTO;
import com.xdp.erp.md.share.dto.PeriodDTO;
import com.xdp.lib.exceptions.BusinessException;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
public class TrialBalanceService {

    private final AccountHistoryRepo accountHistoryRepo;

    private final ErpMdModuleService erpMdModuleService;

    public TrialBalanceService(AccountHistoryRepo accountHistoryRepo, ErpMdModuleService erpMdModuleService) {
        this.accountHistoryRepo = accountHistoryRepo;
        this.erpMdModuleService = erpMdModuleService;
    }

    public TrialBalanceDTO reportTrialBalance(Long cid, String uid, Long fiscalYearId, Long fromPeriod, Long toPeriod, Long sobId) {
        List<AccountDTO> listAccount = erpMdModuleService.listAccountBySobId(cid, uid, sobId);
        if(ObjectUtils.isEmpty(listAccount)) {
            return new TrialBalanceDTO();
        }
        List<Long> accountIds = listAccount.stream().map(AccountDTO::getId).collect(Collectors.toList());
        List<ExtendPeriodDTO> periodDTOS = new ArrayList<>();
        if(Objects.nonNull(fiscalYearId)) {
            periodDTOS = erpMdModuleService.getPeriodByFiscalYearId(cid, uid, fiscalYearId);
        }
        ExtendPeriodDTO fromPeriodDTO = periodDTOS.stream().filter(p -> p.getId().equals(fromPeriod)).findFirst().orElse(null);

        ExtendPeriodDTO toPeriodDTO = periodDTOS.stream().filter(p -> p.getId().equals(toPeriod)).findFirst().orElse(null);
        if (Objects.isNull(fromPeriodDTO) || Objects.isNull(toPeriodDTO)) {
            throw new BusinessException("Not-found-period-in-fiscal-year");
        }

        List<PeriodDTO> listBeforeFromPeriod = erpMdModuleService.getBeforePeriod(cid, uid, fromPeriodDTO.getId());
        //sort Date desc in array
        listBeforeFromPeriod.sort(Comparator.comparing(PeriodDTO::getStartDate).reversed());

        List<Long> periodIds = periodDTOS.stream()
                .filter(p -> p.getStartDate().getTime() >= fromPeriodDTO.getStartDate().getTime() && p.getEndDate().getTime() <= toPeriodDTO.getEndDate().getTime())
                .map(ExtendPeriodDTO::getId).collect(Collectors.toList());


        TrialBalanceDTO trialBalanceDTO = new TrialBalanceDTO();
        BigDecimal totalPtdDebitAmount = BigDecimal.ZERO;
        BigDecimal totalPtdCreditAmount = BigDecimal.ZERO;

        BigDecimal totalDebitAmount = BigDecimal.ZERO;
        BigDecimal totalCreditAmount = BigDecimal.ZERO;

        BigDecimal totalEndDebitAmount = BigDecimal.ZERO;
        BigDecimal totalEndCreditAmount = BigDecimal.ZERO;

        List<AccountHistory> accountHistory = accountHistoryRepo.getAccountHistoryInRangeIdsAndPeriodIds(cid, accountIds, periodIds);
        List<AccountTrialBalanceDTO> accountTrialBalanceDTOS = new ArrayList<>();
        for (AccountDTO accountDTO : listAccount) {

            AccountTrialBalanceDTO accountTrial = new AccountTrialBalanceDTO();
            accountTrial.setAccountId(accountDTO.getId());
            accountTrial.setAccountName(accountDTO.getAccountName());
            accountTrial.setAccountCode(accountDTO.getAccountCode());

            BigDecimal ptdDebitAmount = BigDecimal.ZERO;
            BigDecimal ptdCreditAmount = BigDecimal.ZERO;

            BigDecimal debitAmount = BigDecimal.ZERO;
            BigDecimal creditAmount = BigDecimal.ZERO;

            BigDecimal endDebitAmount = BigDecimal.ZERO;
            BigDecimal endCreditAmount = BigDecimal.ZERO;

            //ky dau
            List<PeriodDTO> beforePeriod = new ArrayList<>(listBeforeFromPeriod);
            beforePeriod.remove(0);
            AccountHistory accountHistoryFromPeriod = accountHistory.stream()
                    .filter(ah -> ah.getAccountId().equals(accountDTO.getId())
                            && ah.getPeriodId().equals(fromPeriodDTO.getId()))
                    .findFirst().orElse(null);
            accountHistoryFromPeriod = getAccountHistoryInPeriod(accountHistoryFromPeriod, accountDTO, cid, beforePeriod);
            if(accountHistoryFromPeriod != null){
                if(accountHistoryFromPeriod.getPeriodId().equals(fromPeriodDTO.getId())) {
                    ptdDebitAmount = ptdDebitAmount.add(accountHistoryFromPeriod.getPtdDebitBalance());
                    ptdCreditAmount = ptdCreditAmount.add(accountHistoryFromPeriod.getPtdCreditBalance());
                } else {
                    if (accountHistoryFromPeriod.getEndBalance().compareTo(BigDecimal.ZERO) >= 0 ) {
                        ptdDebitAmount = ptdDebitAmount.add(accountHistoryFromPeriod.getEndBalance());
                        totalPtdDebitAmount = totalPtdDebitAmount.add(endDebitAmount);
                    } else {
                        ptdCreditAmount = ptdCreditAmount.add(accountHistoryFromPeriod.getEndBalance());
                        totalPtdCreditAmount = totalPtdCreditAmount.add(endDebitAmount);
                    }
                }
            }
            for (AccountHistory ah : accountHistory) {
                if (ah.getAccountId().equals(accountDTO.getId())) {
                    //Ky cuoi
                    if(ah.getPeriodId().equals(toPeriodDTO.getId())) {
                        if (ah.getEndBalance().compareTo(BigDecimal.ZERO) >= 0 ) {
                            endDebitAmount = endDebitAmount.add(ah.getEndBalance());
                            totalEndDebitAmount = totalEndDebitAmount.add(endDebitAmount);
                        } else {
                            endCreditAmount = endCreditAmount.add(ah.getEndBalance());
                            totalEndCreditAmount = totalEndCreditAmount.add(endCreditAmount);
                        }
                    }

                    //Phat sinh no
                    debitAmount = debitAmount.add(ah.getDebitAmount());
                    creditAmount = creditAmount.add(ah.getCreditAmount());

                    //phat sinh co
                    totalDebitAmount = totalDebitAmount.add(debitAmount);
                    totalCreditAmount = totalCreditAmount.add(creditAmount);
                }
            }
            accountTrial.setPtdDebitAmount(ptdDebitAmount);
            accountTrial.setPtdCreditAmount(ptdCreditAmount);
            accountTrial.setDebitAmount(debitAmount);
            accountTrial.setCreditAmount(creditAmount);
            accountTrial.setEndDebitAmount(endDebitAmount);
            accountTrial.setEndCreditAmount(endCreditAmount);

            accountTrialBalanceDTOS.add(accountTrial);
        }
        accountTrialBalanceDTOS.sort(Comparator.comparing(AccountTrialBalanceDTO::getAccountCode));
        trialBalanceDTO.setAccountTrialBalanceDTO(accountTrialBalanceDTOS);
        trialBalanceDTO.setTotalPtdDebitAmount(totalPtdDebitAmount);
        trialBalanceDTO.setTotalPtdCreditAmount(totalPtdCreditAmount);
        trialBalanceDTO.setTotalDebitAmount(totalDebitAmount);
        trialBalanceDTO.setTotalCreditAmount(totalCreditAmount);
        trialBalanceDTO.setTotalEndDebitAmount(totalEndDebitAmount);
        trialBalanceDTO.setTotalEndCreditAmount(totalEndCreditAmount);
        return trialBalanceDTO;
    }

    private AccountHistory getAccountHistoryInPeriod(AccountHistory accountHistory,
                                                           AccountDTO accountDTO, Long cid,
                                                           List<PeriodDTO> listBeforeFromPeriod) {
        if(accountHistory == null){
            if(!listBeforeFromPeriod.isEmpty()) {
                PeriodDTO beforePeriodDTO = listBeforeFromPeriod.get(0);
                listBeforeFromPeriod.remove(beforePeriodDTO);
                accountHistory = accountHistoryRepo.getAccountHistoryByIdAndPeriodId(cid, accountDTO.getId(), beforePeriodDTO.getId());
                getAccountHistoryInPeriod(accountHistory, accountDTO, cid, listBeforeFromPeriod);
            }
        }
        return accountHistory;
    }
}
