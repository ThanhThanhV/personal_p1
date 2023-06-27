package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.reportDetailAccount.DetailAccountDTO;
import com.xdp.erp.accounting.dto.reportDetailAccount.ReportDetailAccountDTO;
import com.xdp.erp.accounting.model.AccountHistory;
import com.xdp.erp.accounting.repo.*;
import com.xdp.erp.md.share.dto.PeriodDTO;
import com.xdp.erp.md.share.utils.Constants;
import com.xdp.lib.exceptions.BusinessException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.List;

@Service
public class ReportDetailAccountService {

    private final OffsettingItemRepo offsettingDetailRepo;

    private final ErpMdModuleService erpMdModuleService;

    private final AccountHistoryRepo accountHistoryRepo;

    public ReportDetailAccountService(OffsettingItemRepo offsettingDetailRepo, ErpMdModuleService erpMdModuleService, AccountHistoryRepo accountHistoryRepo) {
        this.offsettingDetailRepo = offsettingDetailRepo;
        this.erpMdModuleService = erpMdModuleService;
        this.accountHistoryRepo = accountHistoryRepo;
    }

    public ReportDetailAccountDTO reportDetailAccount(Long cid, String uid, Date fromDate, Date toDate, Long accountId) {
        ReportDetailAccountDTO reportDetailAccountDTO = new ReportDetailAccountDTO();
        PeriodDTO fromPeriodDTO = erpMdModuleService.getPeriodByDate(cid, uid, fromDate);
        if(fromPeriodDTO == null) {
            throw new BusinessException("period-not-found");
        }
        List<PeriodDTO> listBeforeFromPeriod = erpMdModuleService.getBeforePeriod(cid, uid, fromPeriodDTO.getId());
        //sort Date desc in array
        listBeforeFromPeriod.sort(Comparator.comparing(PeriodDTO::getStartDate).reversed());

        AccountHistory accountHistory = getAccountHistoryInBeforePeriod(accountId, cid, listBeforeFromPeriod);

        if (accountHistory != null) {
            if (!accountHistory.getPeriodId().equals(fromPeriodDTO.getId())) {
                reportDetailAccountDTO.setPtdOpenAmount(accountHistory.getEndBalance());
            } else {
                if (accountHistory.getPtdDebitBalance().compareTo(BigDecimal.ZERO) != 0) {
                    reportDetailAccountDTO.setPtdOpenAmount(accountHistory.getPtdDebitBalance());
                } else {
                    reportDetailAccountDTO.setPtdOpenAmount(accountHistory.getPtdCreditBalance());
                }
            }
        }
        BigDecimal balance = reportDetailAccountDTO.getPtdOpenAmount();
        BigDecimal totalDebitAmount = BigDecimal.ZERO;
        BigDecimal totalCreditAmount = BigDecimal.ZERO;
        List<DetailAccountDTO> detailAccountDTOS = offsettingDetailRepo.findForReportDetailAccount(cid, fromDate, toDate, accountId);
        for(DetailAccountDTO detailAccountDTO : detailAccountDTOS) {
            BigDecimal localAmount = detailAccountDTO.getLocalAmount();
            if(detailAccountDTO.getCreditAccountId().equals(accountId)) {
                detailAccountDTO.setOffsetAccountId(detailAccountDTO.getDebitAccountId());
                localAmount = localAmount.negate();
                localAmount = negateValue(localAmount, detailAccountDTO.getPostingType());
                detailAccountDTO.setCreditAmount(localAmount);

                totalCreditAmount = totalCreditAmount.add(detailAccountDTO.getCreditAmount());
            } else if(detailAccountDTO.getDebitAccountId().equals(accountId)) {
                detailAccountDTO.setOffsetAccountId(detailAccountDTO.getCreditAccountId());
                localAmount = negateValue(localAmount, detailAccountDTO.getPostingType());

                detailAccountDTO.setDebitAmount(localAmount);
                totalDebitAmount = totalDebitAmount.add(detailAccountDTO.getDebitAmount());
            }
            balance = balance.add(detailAccountDTO.getCreditAmount()).add(detailAccountDTO.getDebitAmount());
            detailAccountDTO.setOutstandingBalance(balance);
        }
        reportDetailAccountDTO.setTotalCreditAmount(totalCreditAmount);
        reportDetailAccountDTO.setTotalDebitAmount(totalDebitAmount);
        reportDetailAccountDTO.setDetailAccountDTOs(detailAccountDTOS);
        reportDetailAccountDTO.setPtdEndAmount(balance);
        return reportDetailAccountDTO;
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

    private BigDecimal negateValue(BigDecimal value, int postingType) {
        if(postingType == Constants.TRANSACTION_POSTING_TYPE.negative.v()) {
            return value.negate();
        }
        return value;
    }
}
