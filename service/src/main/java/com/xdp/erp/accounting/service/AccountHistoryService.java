package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.model.AccountHistory;
import com.xdp.erp.accounting.repo.AccountHistoryRepo;
import com.xdp.erp.md.share.dto.AccountHistoryDTO;
import com.xdp.erp.md.share.utils.Constants;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;
import lombok.extern.log4j.Log4j2;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
@Transactional
@Log4j2
public class AccountHistoryService {

    private final AccountHistoryRepo repo;

    public AccountHistoryService(AccountHistoryRepo repo) {
        this.repo = repo;
    }


    /**
     * common validate
     **/
    public void valid(AccountHistoryDTO request) {

        if (request.getPeriodId() == null || request.getPeriodId() == 0l) {
            throw new BusinessException("invalid-period-id");
        }
    }

    /**
     * create Account
     * cid : id of company update
     * uid: id of user update
     * request: payload update
     **/

    public AccountHistoryDTO create(Long cid, String uid, AccountHistoryDTO request) {
        valid(request);
        AccountHistory exists = repo.findByCompanyIdAndAccountIdAndOrganizationIdAndPeriodIdAndStatus(cid, request.getAccountId(), request.getOrganizationId(), request.getPeriodId(), Constants.ENTITY_ACTIVE).orElse(new AccountHistory());
        if (!exists.isNew()) {

            var originalCreditAmount = Math.abs(Double.parseDouble(request.getCreditBalance().toString()));
            var originalDebitAmount = Math.abs(Double.parseDouble(request.getDebitBalance().toString()));

            exists.setCreditBalance(exists.getCreditBalance().add(BigDecimal.valueOf(originalCreditAmount).multiply(BigDecimal.valueOf(-1))));
            exists.setDebitBalance(exists.getDebitBalance().add(BigDecimal.valueOf(originalDebitAmount)));

            var endBalance = exists.getEndBalance().add(exists.getDebitBalance()).subtract(exists.getCreditBalance());
            exists.setEndBalance(endBalance);

            repo.save(exists);

            return exists.toDTO();
        } else {

            AccountHistory obj = AccountHistory.of(cid, uid, request);

            if (request.getCreditBalance() != null) {
                obj.setCreditBalance(request.getCreditBalance());
            }

            if (request.getDebitBalance() != null) {
                obj.setDebitBalance(request.getDebitBalance());
            }


            var lastAccountHistory = repo.getAccountHistoryByCreateDate(cid, request.getOrganizationId(), request.getAccountId()).orElse(new AccountHistory());

            if (!lastAccountHistory.isNew()) {
                if (lastAccountHistory.getEndBalance().compareTo(BigDecimal.ZERO) == 1) {
                    obj.setPtdDebitBalance(lastAccountHistory.getEndBalance());
                    obj.setPtdCreditBalance(BigDecimal.ZERO);
                } else if (lastAccountHistory.getEndBalance().compareTo(BigDecimal.ZERO) == -1) {
                    obj.setPtdCreditBalance(lastAccountHistory.getEndBalance());
                    obj.setPtdDebitBalance(BigDecimal.ZERO);
                } else {
                    obj.setPtdCreditBalance(BigDecimal.ZERO);
                    obj.setPtdDebitBalance(BigDecimal.ZERO);
                }
            } else {
                obj.setPtdCreditBalance(BigDecimal.ZERO);
                obj.setPtdDebitBalance(BigDecimal.ZERO);
            }

            var endBalance = ((obj.getPtdCreditBalance().add(obj.getPtdDebitBalance())).add(obj.getDebitBalance())).subtract(BigDecimal.valueOf(Math.abs(Double.parseDouble(obj.getCreditBalance().toString()))));
            obj.setEndBalance(endBalance);

            obj.setCompanyId(cid);
            obj.setCreateBy(uid);
            obj.setUpdateBy(uid);
            obj.setStatus(Constants.ENTITY_ACTIVE);
            obj = repo.save(obj);
            return obj.toDTO();
        }
    }


    /**
     * delete Account
     * cid : id of company update
     * uid: id of user update
     * id: id of record
     **/

    public AccountHistoryDTO markDelete(Long cid, String uid, Long id) {
        AccountHistory obj = repo.findByCompanyIdAndId(cid, id).orElseThrow(() -> new EntityNotFoundException(AccountHistory.class, id));
        obj.setStatus(Constants.ENTITY_ACTIVE);
        obj.setUpdateBy(uid);
        obj = repo.save(obj);

        return obj.toDTO();
    }


    /**
     * find AccountClass by id
     * cid : id of company update
     * search: String searchText
     **/
    public AccountHistory findByCompanyIdAndId(Long cid, Long id) {
        AccountHistory obj = repo.findByCompanyIdAndId(cid, id).orElse(new AccountHistory());
        return obj;
    }
}
