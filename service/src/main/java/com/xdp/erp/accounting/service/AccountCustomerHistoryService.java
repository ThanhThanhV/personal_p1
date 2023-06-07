package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.AccountCustomerHistoryDTO;
import com.xdp.erp.accounting.model.AccountCustomerHistory;
import com.xdp.erp.accounting.model.AccountCustomerHistory;
import com.xdp.erp.accounting.model.AccountHistory;
import com.xdp.erp.accounting.repo.AccountCustomerHistoryRepo;
import com.xdp.erp.md.share.dto.AccountHistoryDTO;
import com.xdp.erp.md.share.dto.PeriodDTO;
import com.xdp.erp.md.share.utils.Constants;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;
import lombok.extern.log4j.Log4j2;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.List;

@Service
@Transactional
@Log4j2
public class AccountCustomerHistoryService {

    private final AccountCustomerHistoryRepo repo;

    private final ErpMdModuleService erpMdModuleService;

    public AccountCustomerHistoryService(AccountCustomerHistoryRepo repo, ErpMdModuleService erpMdModuleService) {
        this.repo = repo;
        this.erpMdModuleService = erpMdModuleService;
    }

    /**
     * common validate
     **/
    public void valid(AccountCustomerHistoryDTO request) {

        if (request.getPeriodId() == null || request.getPeriodId() == 0l) {
            throw new BusinessException("invalid-period-id");
        }
        if (request.getAccountId() == null || request.getAccountId() == 0l) {
            throw new BusinessException("invalid-account-id");
        }
    }

    /**
     * create Account
     * cid : id of company update
     * uid: id of user update
     * request: payload update
     **/

    public AccountCustomerHistoryDTO create(Long cid, String uid, AccountCustomerHistoryDTO request) {
        valid(request);

        AccountCustomerHistory exists = repo.findByCompanyIdAndAccountIdAndPeriodIdAndCustomerIdAndStatus(cid, request.getAccountId(), request.getPeriodId(), request.getCustomerId(), Constants.ENTITY_ACTIVE).orElse(new AccountCustomerHistory());

        if (exists.isNew()) {

            AccountCustomerHistory obj = AccountCustomerHistory.of(cid, uid, request);

            AccountCustomerHistory lastAccountCustomerHistory = new AccountCustomerHistory();

            var listBeforePeriod = erpMdModuleService.getBeforePeriod(cid, uid, request.getPeriodId());

            //sort Date desc in array
            listBeforePeriod.sort(Comparator.comparing(PeriodDTO::getStartDate).reversed());

            var periodDTO = erpMdModuleService.getPeriod(cid, uid, request.getPeriodId());

            for (var beforePeriod : listBeforePeriod) {
//                if (beforePeriod.getFiscalYearId().equals(periodDTO.getFiscalYearId()) && beforePeriod.getId().compareTo(periodDTO.getId()) != 0) {
                if (beforePeriod.getId().compareTo(periodDTO.getId()) != 0) {
                    var lineAccountCustomerHistory = repo.findByCompanyIdAndAccountIdAndPeriodIdAndCustomerIdAndStatus(cid, request.getAccountId(), beforePeriod.getId(), request.getCustomerId(), Constants.ENTITY_ACTIVE).orElse(new AccountCustomerHistory());
                    if (lineAccountCustomerHistory.isNew() == false) {
                        lastAccountCustomerHistory = lineAccountCustomerHistory;
                        break;
                    }
//                    }
                }
            }

//            if (maxBeforeAccountCustomerHistory != null) {

//                var lastAccountCustomerHistory = repo.findByCompanyIdAndAccountIdAndPeriodIdAndCustomerIdAndStatus(cid, request.getAccountId(), maxBeforeAccountCustomerHistory.getId(), request.getCustomerId(), Constants.ENTITY_ACTIVE).orElse(new AccountCustomerHistory());

            if (lastAccountCustomerHistory.isNew()) {
                obj.setOpenCreditBalance(BigDecimal.ZERO);
                obj.setOpenDebitBalance(BigDecimal.ZERO);
                obj.setCreditAmount(request.getCreditAmount());
                obj.setDebitAmount(request.getDebitAmount());
                obj.setEndBalance(request.getCreditAmount().add(request.getDebitAmount()));
            } else {
                if (lastAccountCustomerHistory.getEndBalance().compareTo(BigDecimal.ZERO) == 1) {
                    obj.setOpenDebitBalance(lastAccountCustomerHistory.getEndBalance());
                    obj.setOpenCreditBalance(BigDecimal.ZERO);
                } else if (lastAccountCustomerHistory.getEndBalance().compareTo(BigDecimal.ZERO) == -1) {
                    obj.setOpenCreditBalance(lastAccountCustomerHistory.getEndBalance());
                    obj.setOpenDebitBalance(BigDecimal.ZERO);
                } else {
                    obj.setOpenCreditBalance(BigDecimal.ZERO);
                    obj.setOpenDebitBalance(BigDecimal.ZERO);
                }
                obj.setCreditAmount(request.getCreditAmount());
                obj.setDebitAmount(request.getDebitAmount());
                obj.setEndBalance(request.getCreditAmount().add(request.getDebitAmount().add(obj.getOpenCreditBalance()).add(obj.getOpenDebitBalance())));
            }
//            }
//            else {
//                obj.setOpenCreditBalance(BigDecimal.ZERO);
//                obj.setOpenDebitBalance(BigDecimal.ZERO);
//                obj.setCreditAmount(request.getCreditAmount());
//                obj.setDebitAmount(request.getDebitAmount());
//                obj.setEndBalance(request.getCreditAmount().add(request.getDebitAmount()));
//            }

            obj.setCompanyId(cid);
            obj.setCreateBy(uid);
            obj.setUpdateBy(uid);
            obj.setStatus(Constants.ENTITY_ACTIVE);
            obj = repo.save(obj);

            var afterDatePeriods = erpMdModuleService.getAfterPeriod(cid, uid, request.getPeriodId());
            for (PeriodDTO period : afterDatePeriods) {
                var accountCustomerHistoryUpdate = repo.findByCompanyIdAndAccountIdAndPeriodIdAndCustomerIdAndStatus(cid, request.getAccountId(), period.getId(), request.getCustomerId(), Constants.ENTITY_ACTIVE).orElse(new AccountCustomerHistory());

                if (accountCustomerHistoryUpdate.isNew() == false) {
                    if (obj.getEndBalance().compareTo(BigDecimal.ZERO) == 1) {
                        accountCustomerHistoryUpdate.setOpenDebitBalance(accountCustomerHistoryUpdate.getOpenDebitBalance().add(request.getDebitAmount()));
                    } else if (obj.getEndBalance().compareTo(BigDecimal.ZERO) == -1) {
                        accountCustomerHistoryUpdate.setOpenCreditBalance(accountCustomerHistoryUpdate.getOpenCreditBalance().add(request.getCreditAmount()));
                    }
                    accountCustomerHistoryUpdate.setEndBalance(accountCustomerHistoryUpdate.getEndBalance().add(request.getCreditAmount()).add(request.getDebitAmount()));
                    accountCustomerHistoryUpdate = repo.save(accountCustomerHistoryUpdate);
                }
            }

            return obj.toDTO();

        } else {
            exists.setOpenCreditBalance(exists.getOpenCreditBalance());
            exists.setOpenDebitBalance(exists.getOpenDebitBalance());
            exists.setCreditAmount(exists.getCreditAmount().add(request.getCreditAmount()));
            exists.setDebitAmount(exists.getDebitAmount().add(request.getDebitAmount()));
            exists.setEndBalance(exists.getEndBalance().add(request.getCreditAmount()).add(request.getDebitAmount()));
            repo.save(exists);

            var afterDatePeriods = erpMdModuleService.getAfterPeriod(cid, uid, request.getPeriodId());
            for (PeriodDTO period : afterDatePeriods) {
                var accountCustomerHistoryUpdate = repo.findByCompanyIdAndAccountIdAndPeriodIdAndCustomerIdAndStatus(cid, request.getAccountId(), period.getId(), request.getCustomerId(), Constants.ENTITY_ACTIVE).orElse(new AccountCustomerHistory());

                if (accountCustomerHistoryUpdate.isNew() == false) {
                    if (exists.getEndBalance().compareTo(BigDecimal.ZERO) == 1) {
                        accountCustomerHistoryUpdate.setOpenDebitBalance(accountCustomerHistoryUpdate.getOpenDebitBalance().add(request.getDebitAmount()));
                    } else if (exists.getEndBalance().compareTo(BigDecimal.ZERO) == -1) {
                        accountCustomerHistoryUpdate.setOpenCreditBalance(accountCustomerHistoryUpdate.getOpenCreditBalance().add(request.getCreditAmount()));
                    }
                    accountCustomerHistoryUpdate.setEndBalance(accountCustomerHistoryUpdate.getEndBalance().add(request.getCreditAmount()).add(request.getDebitAmount()));
                    accountCustomerHistoryUpdate = repo.save(accountCustomerHistoryUpdate);
                }
            }

            return exists.toDTO();
        }
    }

    /**
     * delete Account
     * cid : id of company update
     * uid: id of user update
     * id: id of record
     **/

    public AccountCustomerHistoryDTO markDelete(Long cid, String uid, Long id) {
        AccountCustomerHistory obj = repo.findByCompanyIdAndId(cid, id).orElseThrow(() -> new EntityNotFoundException(AccountCustomerHistory.class, id));
        obj.setStatus(Constants.ENTITY_ACTIVE);
        obj.setUpdateBy(uid);
        obj = repo.save(obj);

        return obj.toDTO();
    }

    public List<AccountCustomerHistoryDTO> getEndBalanceCreditManagement(Long cid, String uid, Long customerId, String accountIds) {

        List<AccountCustomerHistoryDTO> result = new ArrayList<AccountCustomerHistoryDTO>();

        var listAccountIds = new ArrayList<Long>();

        for (var accountId : accountIds.split(",")) {
            listAccountIds.add(Long.parseLong(accountId));
        }

        Date date = new Date();

        var periodDTO = erpMdModuleService.getPeriodByDate(cid, uid, date);

        var listBeforePeriod = erpMdModuleService.getBeforePeriod(cid, uid, periodDTO.getId());
        //sort Date desc in array
        listBeforePeriod.sort(Comparator.comparing(PeriodDTO::getStartDate).reversed());

        for (var accountIdHistory : listAccountIds) {
            for (var period : listBeforePeriod) {
                var accountCustomerHistory = repo.findByCompanyIdAndAccountIdAndPeriodIdAndCustomerIdAndStatus(cid, accountIdHistory, period.getId(), customerId, Constants.ENTITY_ACTIVE).orElse(new AccountCustomerHistory());
                if (accountCustomerHistory.isNew() == false) {
                    result.add(accountCustomerHistory.toDTO());
                    break;
                }
            }
        }

        return result;
    }
}
