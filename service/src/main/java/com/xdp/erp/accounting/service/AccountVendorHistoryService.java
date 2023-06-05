package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.AccountCustomerHistoryDTO;
import com.xdp.erp.accounting.dto.AccountVendorHistoryDTO;
import com.xdp.erp.accounting.model.AccountCustomerHistory;
import com.xdp.erp.accounting.model.AccountHistory;
import com.xdp.erp.accounting.model.AccountVendorHistory;
import com.xdp.erp.accounting.repo.*;
import com.xdp.erp.md.share.dto.AccountHistoryDTO;
import com.xdp.erp.md.share.dto.PeriodDTO;
import com.xdp.erp.md.share.utils.Constants;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;
import lombok.extern.log4j.Log4j2;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Comparator;

@Service
@Transactional
@Log4j2
public class AccountVendorHistoryService {

    private final AccountVendorHistoryRepo repo;

    private final ErpMdModuleService erpMdModuleService;

    public AccountVendorHistoryService(AccountVendorHistoryRepo repo, ErpMdModuleService erpMdModuleService) {
        this.repo = repo;
        this.erpMdModuleService = erpMdModuleService;
    }

    /**
     * common validate
     **/
    public void valid(AccountVendorHistoryDTO request) {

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

    public AccountVendorHistoryDTO create(Long cid, String uid, AccountVendorHistoryDTO request) {
        valid(request);

        AccountVendorHistory exists = repo.findByCompanyIdAndAccountIdAndPeriodIdAndVendorIdAndStatus(cid, request.getAccountId(), request.getId(), request.getVendorId(), Constants.ENTITY_ACTIVE).orElse(new AccountVendorHistory());

        if (exists.isNew()) {

            AccountVendorHistory obj = AccountVendorHistory.of(cid, uid, request);

            AccountVendorHistory lastAccountVendorHistory = new AccountVendorHistory();

            var listBeforePeriod = erpMdModuleService.getBeforePeriod(cid, uid, request.getPeriodId());

            //sort Date desc in array
            listBeforePeriod.sort(Comparator.comparing(PeriodDTO::getStartDate).reversed());

            var periodDTO = erpMdModuleService.getPeriod(cid, uid, request.getPeriodId());

            for (var beforePeriod : listBeforePeriod) {
                if (beforePeriod.getFiscalYearId().equals(periodDTO.getFiscalYearId()) && beforePeriod.getId().compareTo(periodDTO.getId()) != 0) {
                    var lineAccountVendorHistory = repo.findByCompanyIdAndAccountIdAndPeriodIdAndVendorIdAndStatus(cid, request.getAccountId(), beforePeriod.getId(), request.getVendorId(), Constants.ENTITY_ACTIVE).orElse(new AccountVendorHistory());
                    if (lineAccountVendorHistory.isNew() == false) {
                        lastAccountVendorHistory = lineAccountVendorHistory;
                        break;
                    }
                }
            }

//            var maxBeforeAccountVendorHistory = erpMdModuleService.getMaxBeforePeriod(cid, uid, request.getPeriodId());
//
//            if (maxBeforeAccountVendorHistory != null) {
//
//                var lastAccountVendorHistory = repo.findByCompanyIdAndAccountIdAndPeriodIdAndStatus(cid, request.getAccountId(), maxBeforeAccountVendorHistory.getId(), Constants.ENTITY_ACTIVE).orElse(new AccountVendorHistory());

                if (lastAccountVendorHistory.isNew()) {
                    obj.setOpenCreditBalance(BigDecimal.ZERO);
                    obj.setOpenDebitBalance(BigDecimal.ZERO);
                    obj.setCreditAmount(request.getCreditAmount());
                    obj.setDebitAmount(request.getDebitAmount());
                    obj.setEndBalance(request.getCreditAmount().add(request.getDebitAmount()));
                } else {
                    if (lastAccountVendorHistory.getEndBalance().compareTo(BigDecimal.ZERO) == 1) {
                        obj.setOpenDebitBalance(lastAccountVendorHistory.getEndBalance());
                        obj.setOpenCreditBalance(BigDecimal.ZERO);
                    } else if (lastAccountVendorHistory.getEndBalance().compareTo(BigDecimal.ZERO) == -1) {
                        obj.setOpenCreditBalance(lastAccountVendorHistory.getEndBalance());
                        obj.setOpenDebitBalance(BigDecimal.ZERO);
                    } else {
                        obj.setOpenCreditBalance(BigDecimal.ZERO);
                        obj.setOpenDebitBalance(BigDecimal.ZERO);
                    }
                    obj.setCreditAmount(obj.getCreditAmount().add(request.getCreditAmount()));
                    obj.setDebitAmount(obj.getDebitAmount().add(request.getDebitAmount()));
                    obj.setEndBalance(lastAccountVendorHistory.getEndBalance().add(request.getCreditAmount()).add(request.getDebitAmount().add(obj.getOpenCreditBalance()).add(obj.getOpenDebitBalance())));
                }
//            }
//        else {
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
                var accountVendorHistoryUpdate = repo.findByCompanyIdAndAccountIdAndPeriodIdAndVendorIdAndStatus(cid, request.getAccountId(), period.getId(), request.getVendorId(), Constants.ENTITY_ACTIVE).orElse(new AccountVendorHistory());

                if (accountVendorHistoryUpdate.isNew() == false) {
                    if (obj.getEndBalance().compareTo(BigDecimal.ZERO) == 1) {
                        accountVendorHistoryUpdate.setOpenDebitBalance(accountVendorHistoryUpdate.getOpenDebitBalance().add(obj.getDebitAmount()));
                    } else if (obj.getEndBalance().compareTo(BigDecimal.ZERO) == -1) {
                        accountVendorHistoryUpdate.setOpenCreditBalance(accountVendorHistoryUpdate.getOpenCreditBalance().add(obj.getCreditAmount()));
                    }
                    accountVendorHistoryUpdate.setEndBalance(accountVendorHistoryUpdate.getEndBalance().add(request.getCreditAmount()).add(request.getDebitAmount()));
                    accountVendorHistoryUpdate = repo.save(accountVendorHistoryUpdate);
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
                var accountVendorHistoryUpdate = repo.findByCompanyIdAndAccountIdAndPeriodIdAndVendorIdAndStatus(cid, request.getAccountId(), period.getId(), request.getVendorId(), Constants.ENTITY_ACTIVE).orElse(new AccountVendorHistory());

                if (accountVendorHistoryUpdate.isNew() == false) {
                    if (exists.getEndBalance().compareTo(BigDecimal.ZERO) == 1) {
                        accountVendorHistoryUpdate.setOpenDebitBalance(accountVendorHistoryUpdate.getOpenDebitBalance().add(exists.getDebitAmount()));
                    } else if (exists.getEndBalance().compareTo(BigDecimal.ZERO) == -1) {
                        accountVendorHistoryUpdate.setOpenCreditBalance(accountVendorHistoryUpdate.getOpenCreditBalance().add(exists.getCreditAmount()));
                    }
                    accountVendorHistoryUpdate.setEndBalance(accountVendorHistoryUpdate.getEndBalance().add(request.getCreditAmount()).add(request.getDebitAmount()));
                    accountVendorHistoryUpdate = repo.save(accountVendorHistoryUpdate);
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

    public AccountVendorHistoryDTO markDelete(Long cid, String uid, Long id) {
        AccountVendorHistory obj = repo.findByCompanyIdAndId(cid, id).orElseThrow(() -> new EntityNotFoundException(AccountVendorHistory.class, id));
        obj.setStatus(Constants.ENTITY_ACTIVE);
        obj.setUpdateBy(uid);
        obj = repo.save(obj);

        return obj.toDTO();
    }
}
