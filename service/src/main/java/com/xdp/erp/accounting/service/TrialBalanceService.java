package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.trialBalance.TrialBalanceDTO;
import com.xdp.erp.accounting.repo.AccountHistoryRepo;
import com.xdp.erp.md.share.dto.AccountDTO;
import com.xdp.erp.md.share.dto.ExtendPeriodDTO;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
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

    public List<TrialBalanceDTO> reportTrialBalance(Long cid, String uid, Long fiscalYearId, Long fromPeriod, Long toPeriod, Long sobId) {
        List<AccountDTO> listAccount = erpMdModuleService.listAccountBySobId(cid, uid, sobId);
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

        List<TrialBalanceDTO> trialBalanceDTOS = accountHistoryRepo.reportTrialBalance(accountIds, periodIds);
        trialBalanceDTOS.forEach(tb -> {
            tb.setAccountName(listAccount.stream().filter(acc -> acc.getId().equals(tb.getAccountId())).findFirst().orElse(new AccountDTO()).getAccountName());
            if (tb.getEndPeriod().compareTo(BigDecimal.ZERO) >= 0 ) {
                tb.setEndCreditAmount(tb.getEndPeriod());
            } else {
                tb.setEndDebitAmount(tb.getEndPeriod());
            }
        });
        return trialBalanceDTOS;
    }
}
