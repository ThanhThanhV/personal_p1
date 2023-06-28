package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.AccountBalanceDTO;
import com.xdp.erp.accounting.model.AccountHistory;
import com.xdp.erp.accounting.repo.AccountBalanceRepo;
import com.xdp.erp.accounting.repo.AccountHistoryRepo;
import com.xdp.erp.md.share.dto.PeriodDTO;
import lombok.extern.log4j.Log4j2;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;

@Service
@Transactional
@Log4j2
public class AccountBalanceService {

    private final AccountBalanceRepo repo;

    private final ErpMdModuleService erpMdModuleService;

    private final AccountHistoryRepo accountHistoryRepo;

    public AccountBalanceService(AccountBalanceRepo repo, ErpMdModuleService erpMdModuleService, AccountHistoryRepo accountHistoryRepo) {
        this.repo = repo;

        this.erpMdModuleService = erpMdModuleService;
        this.accountHistoryRepo = accountHistoryRepo;
    }

    public List<AccountBalanceDTO> getDataAccountBalance(Long cid, String uid, Date fromDate, Date toDate, Long sobId) {

        var result = new ArrayList<AccountBalanceDTO>();

        // lay danh sach tai khoan theo sob
        var listAccount = erpMdModuleService.listAccountBySobId(cid, uid, sobId);
        var listAccountIds = new ArrayList<Long>();
        for (var account : listAccount) {
            listAccountIds.add(account.getId());
        }
        // lay ky ke toan theo ngay fromDate
        var periodDTO = erpMdModuleService.getPeriodByDate(cid, uid, fromDate);

        List<PeriodDTO> listBeforeFromPeriod = erpMdModuleService.getBeforePeriod(cid, uid, periodDTO.getId());
        //sort Date desc in array
        listBeforeFromPeriod.sort(Comparator.comparing(PeriodDTO::getStartDate).reversed());

        // lay so phat sinh trong ky
        var transactionAmount = repo.transactionAmount(cid, listAccountIds, sobId, fromDate, toDate);
        // lay so du dau ky
//        var beginningBalance = repo.beginningBalance(cid, periodDTO.getId(), listAccountIds);

        for (var account : listAccount) {

            var accountBalanceDTO = new AccountBalanceDTO();

            BigDecimal transactionDrAmount = BigDecimal.ZERO;
            BigDecimal transactionCrAmount = BigDecimal.ZERO;
            BigDecimal openingBalance = BigDecimal.ZERO;
            var obType = 0;
            var cbType = 0;
            for (var transaction : transactionAmount) {
                if (transaction.get("accountId").equals(account.getId())) {
                    transactionDrAmount = BigDecimal.valueOf(Double.parseDouble(transaction.get("transactionDrAmount").toString()));
                    transactionCrAmount = BigDecimal.valueOf(Double.parseDouble(transaction.get("transactionCrAmount").toString()));
                }
            }
            AccountHistory accountHistory = getAccountHistoryInBeforePeriod(account.getId(), cid, listBeforeFromPeriod);
            if (accountHistory != null) {
                if (accountHistory.getPeriodId().equals(periodDTO.getId())) {
                    openingBalance = accountHistory.getPtdDebitBalance().add(accountHistory.getPtdCreditBalance());
                } else {
                    openingBalance = accountHistory.getEndBalance();
                }
            }
            if (openingBalance.compareTo(BigDecimal.ZERO) > 0) {
                obType = 1;
            } else if (openingBalance.compareTo(BigDecimal.ZERO) < 0){
                obType = 2;
            }
            //du cuoi ky
            BigDecimal closingBalance;
            closingBalance = openingBalance.add(transactionDrAmount).subtract(transactionCrAmount.abs());

            //no/co cuoi ky
            if (closingBalance.compareTo(BigDecimal.ZERO) > 0) {
                cbType = 1;
            } else if (closingBalance.compareTo(BigDecimal.ZERO) < 0){
                cbType = 2;
            }
            
            accountBalanceDTO.setAccountId(account.getId());
            accountBalanceDTO.setAccountCode(account.getAccountCode());
            accountBalanceDTO.setAccountName(account.getAccountName());
            accountBalanceDTO.setOpeningBalance(openingBalance);
            accountBalanceDTO.setTransactionDrAmount(transactionDrAmount);
            accountBalanceDTO.setTransactionCrAmount(transactionCrAmount);
            accountBalanceDTO.setClosingBalance(closingBalance);
            accountBalanceDTO.setObType(obType);
            accountBalanceDTO.setCbType(cbType);
            result.add(accountBalanceDTO);
        }
        return result;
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
}
