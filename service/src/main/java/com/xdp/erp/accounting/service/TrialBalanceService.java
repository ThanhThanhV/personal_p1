package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.trialBalance.AccountTrialBalanceDTO;
import com.xdp.erp.accounting.dto.trialBalance.TrialBalanceDTO;
import com.xdp.erp.accounting.repo.AccountHistoryRepo;
import com.xdp.erp.md.share.dto.AccountDTO;
import com.xdp.erp.md.share.dto.ExtendPeriodDTO;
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
        List<Long> periodIds = periodDTOS.stream()
                .filter(p -> p.getStartDate().getTime() >= fromPeriodDTO.getStartDate().getTime() && p.getEndDate().getTime() <= toPeriodDTO.getEndDate().getTime())
                .map(ExtendPeriodDTO::getId).collect(Collectors.toList());


        TrialBalanceDTO trialBalanceDTO = new TrialBalanceDTO();
        List<Long> accountTrialHistoryIds = new ArrayList<>();
        List<AccountTrialBalanceDTO> accountTrialHistory = accountHistoryRepo.reportTrialBalance(accountIds, periodIds);
        accountTrialHistory.forEach(tb -> {
            accountTrialHistoryIds.add(tb.getAccountId());
            AccountDTO accountDTO = listAccount.stream().filter(acc -> acc.getId().equals(tb.getAccountId())).findFirst().orElse(new AccountDTO());
            tb.setAccountName(accountDTO.getAccountName());
            tb.setAccountCode(accountDTO.getAccountCode());
            if (tb.getEndPeriod().compareTo(BigDecimal.ZERO) >= 0 ) {
                tb.setEndCreditAmount(tb.getEndPeriod());
                tb.setEndDebitAmount(BigDecimal.ZERO);
            } else {
                tb.setEndDebitAmount(tb.getEndPeriod());
                tb.setEndCreditAmount(BigDecimal.ZERO);
            }
            trialBalanceDTO.setTotalCreditAmount(trialBalanceDTO.getTotalCreditAmount().add(tb.getCreditAmount()));
            trialBalanceDTO.setTotalDebitAmount(trialBalanceDTO.getTotalDebitAmount().add(tb.getDebitAmount()));

            trialBalanceDTO.setTotalPtdCreditAmount(trialBalanceDTO.getTotalPtdCreditAmount().add(tb.getPtdCreditAmount()));
            trialBalanceDTO.setTotalPtdDebitAmount(trialBalanceDTO.getTotalPtdDebitAmount().add(tb.getPtdDebitAmount()));

            trialBalanceDTO.setTotalEndCreditAmount(trialBalanceDTO.getTotalEndCreditAmount().add(tb.getEndCreditAmount()));
            trialBalanceDTO.setTotalEndDebitAmount(trialBalanceDTO.getTotalEndDebitAmount().add(tb.getEndDebitAmount()));

        });
        List<AccountTrialBalanceDTO> accountTrialBalanceDTOS = new ArrayList<>();
        listAccount.forEach(acc -> {
            if(!accountTrialHistoryIds.contains(acc.getId())) {
                AccountTrialBalanceDTO accountTrial = new AccountTrialBalanceDTO();
                accountTrial.setAccountId(acc.getId());
                accountTrial.setAccountName(acc.getAccountName());
                accountTrial.setAccountCode(acc.getAccountCode());
                accountTrialBalanceDTOS.add(accountTrial);
            }
        });
        accountTrialBalanceDTOS.addAll(accountTrialHistory);
        accountTrialBalanceDTOS.sort(Comparator.comparing(AccountTrialBalanceDTO::getAccountCode));
        trialBalanceDTO.setAccountTrialBalanceDTO(accountTrialBalanceDTOS);
        return trialBalanceDTO;
    }
}
