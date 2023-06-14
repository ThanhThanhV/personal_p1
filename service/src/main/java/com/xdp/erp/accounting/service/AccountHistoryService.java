package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.UpdateAccountHistoryDTO;
import com.xdp.erp.accounting.model.AccountHistory;
import com.xdp.erp.accounting.model.CFEndBalance;
import com.xdp.erp.accounting.model.CarryForward;
import com.xdp.erp.accounting.model.CoElement;
import com.xdp.erp.accounting.repo.AccountHistoryRepo;
import com.xdp.erp.accounting.repo.CFEndBalanceRepo;
import com.xdp.erp.accounting.repo.CarryForwardRepo;
import com.xdp.erp.md.share.dto.AccountHistoryDTO;
import com.xdp.erp.md.share.dto.PeriodDTO;
import com.xdp.erp.md.share.utils.Constants;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;
import lombok.extern.log4j.Log4j2;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

@Service
@Transactional
@Log4j2
public class AccountHistoryService {

    private final AccountHistoryRepo repo;

    private final ErpMdModuleService erpMdModuleService;

    private final CFEndBalanceRepo cfEndBalanceRepo;

    private final CarryForwardRepo carryForwardRepo;


    public AccountHistoryService(AccountHistoryRepo repo, ErpMdModuleService erpMdModuleService, CFEndBalanceRepo cfEndBalanceRepo, CarryForwardRepo carryForwardRepo) {
        this.repo = repo;
        this.erpMdModuleService = erpMdModuleService;
        this.cfEndBalanceRepo = cfEndBalanceRepo;
        this.carryForwardRepo = carryForwardRepo;
    }


    /**
     * common validate
     **/
    public void valid(AccountHistoryDTO request) {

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

    public AccountHistoryDTO create(Long cid, String uid, AccountHistoryDTO request) {
        valid(request);

        AccountHistory exists = repo.findByCompanyIdAndAccountIdAndPeriodIdAndStatus(cid, request.getAccountId(), request.getPeriodId(), Constants.ENTITY_ACTIVE).orElse(new AccountHistory());

        if (exists.isNew()) {

            AccountHistory obj = AccountHistory.of(cid, uid, request);

//            var maxBeforeAccountHistory = erpMdModuleService.getMaxBeforePeriod(cid, uid, request.getPeriodId());

            AccountHistory lastAccountHistory = new AccountHistory();

            var listBeforePeriod = erpMdModuleService.getBeforePeriod(cid, uid, request.getPeriodId());

            //sort Date desc in array
            listBeforePeriod.sort(Comparator.comparing(PeriodDTO::getStartDate).reversed());

            var periodDTO = erpMdModuleService.getPeriod(cid, uid, request.getPeriodId());

            for (var beforePeriod : listBeforePeriod) {
//                if (beforePeriod.getFiscalYearId().equals(periodDTO.getFiscalYearId()) && beforePeriod.getId().compareTo(periodDTO.getId()) != 0) {
                if (beforePeriod.getId().compareTo(periodDTO.getId()) != 0) {
                    var lineAccountHistory = repo.findByCompanyIdAndAccountIdAndPeriodIdAndStatus(cid, request.getAccountId(), beforePeriod.getId(), Constants.ENTITY_ACTIVE).orElse(new AccountHistory());
                    if (lineAccountHistory.isNew() == false) {
                        lastAccountHistory = lineAccountHistory;
                        break;
                    }
                }
            }

//            if (maxBeforeAccountHistory != null) {

//                var lastAccountHistory = repo.findByCompanyIdAndAccountIdAndPeriodIdAndStatus(cid, request.getAccountId(), maxBeforeAccountHistory.getId(), Constants.ENTITY_ACTIVE).orElse(new AccountHistory());

                if (lastAccountHistory.isNew()) {
                    obj.setPtdCreditBalance(BigDecimal.ZERO);
                    obj.setPtdDebitBalance(BigDecimal.ZERO);
                    obj.setCreditAmount(request.getCreditAmount());
                    obj.setDebitAmount(request.getDebitAmount());
                    obj.setEndBalance(request.getCreditAmount().add(request.getDebitAmount()));
                } else {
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
                    obj.setCreditAmount(request.getCreditAmount());
                    obj.setDebitAmount(request.getDebitAmount());
                    obj.setEndBalance(request.getCreditAmount().add(request.getDebitAmount().add(obj.getPtdCreditBalance()).add(obj.getPtdDebitBalance())));
                }
//            }
//            else {
//                obj.setPtdCreditBalance(BigDecimal.ZERO);
//                obj.setPtdDebitBalance(BigDecimal.ZERO);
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
                var accountHistoryUpdate = repo.findByCompanyIdAndAccountIdAndPeriodIdAndStatus(cid, request.getAccountId(), period.getId(), Constants.ENTITY_ACTIVE).orElse(new AccountHistory());
//                var accountHistoryUpdate1 = repo.findByCompanyIdAndAccountIdAndPeriodIdAndStatus(cid, request.getAccountId(), period.getId(), Constants.ENTITY_ACTIVE).orElse(new AccountHistory());

                if (accountHistoryUpdate.isNew() == false) {
                    if (obj.getEndBalance().compareTo(BigDecimal.ZERO) == 1) {
                        accountHistoryUpdate.setPtdDebitBalance(accountHistoryUpdate.getPtdDebitBalance().add(request.getDebitAmount()));
                    } else if (obj.getEndBalance().compareTo(BigDecimal.ZERO) == -1) {
                        accountHistoryUpdate.setPtdCreditBalance(accountHistoryUpdate.getPtdCreditBalance().add(request.getCreditAmount()));
                    }
                    accountHistoryUpdate.setEndBalance(accountHistoryUpdate.getEndBalance().add(request.getCreditAmount()).add(request.getDebitAmount()));
                    accountHistoryUpdate = repo.save(accountHistoryUpdate);
                }
            }

            return obj.toDTO();

        } else {
            exists.setPtdCreditBalance(exists.getPtdCreditBalance());
            exists.setPtdDebitBalance(exists.getPtdDebitBalance());
            exists.setCreditAmount(exists.getCreditAmount().add(request.getCreditAmount()));
            exists.setDebitAmount(exists.getDebitAmount().add(request.getDebitAmount()));
            exists.setEndBalance(exists.getEndBalance().add(request.getCreditAmount()).add(request.getDebitAmount()));
            repo.save(exists);

            var afterDatePeriods = erpMdModuleService.getAfterPeriod(cid, uid, request.getPeriodId());
            for (PeriodDTO period : afterDatePeriods) {
                var accountHistoryUpdate = repo.findByCompanyIdAndAccountIdAndPeriodIdAndStatus(cid, request.getAccountId(), period.getId(), Constants.ENTITY_ACTIVE).orElse(new AccountHistory());

                if (accountHistoryUpdate.isNew() == false) {
                    if (exists.getEndBalance().compareTo(BigDecimal.ZERO) == 1) {
                        accountHistoryUpdate.setPtdDebitBalance(accountHistoryUpdate.getPtdDebitBalance().add(request.getDebitAmount()));
                    } else if (exists.getEndBalance().compareTo(BigDecimal.ZERO) == -1) {
                        accountHistoryUpdate.setPtdCreditBalance(accountHistoryUpdate.getPtdCreditBalance().add(request.getCreditAmount()));
                    }
                    accountHistoryUpdate.setEndBalance(accountHistoryUpdate.getEndBalance().add(request.getCreditAmount()).add(request.getDebitAmount()));
                    accountHistoryUpdate = repo.save(accountHistoryUpdate);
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

        return repo.findByCompanyIdAndId(cid, id).orElseThrow(() -> new EntityNotFoundException(AccountHistory.class, id));

    }

    public List<AccountHistoryDTO> getByAccountIdAndPeriodId(Long cid, Long organizationId, String accountIds, Long periodId) {

        var result = new ArrayList<AccountHistoryDTO>();

        var accountIdsToQuery = new ArrayList<Long>();
        for (String x : accountIds.split(",")) {
            accountIdsToQuery.add(Long.parseLong(x));
        }

        var listAccHistory = repo.findByCompanyIdAndAccountIdInAndPeriodIdAndStatus(cid, accountIdsToQuery, periodId, Constants.ENTITY_ACTIVE);

        for (var accountHistory : listAccHistory) {

            result.add(accountHistory.toDTO());

        }

        return result;

    }

    public List<AccountHistoryDTO> getEndBalance(Long cid, String accountIds, Long carryForwardId) {

        var carryForward = carryForwardRepo.findByCompanyIdAndIdAndStatus(cid, carryForwardId, Constants.ENTITY_ACTIVE).orElseThrow(() -> new EntityNotFoundException(CarryForward.class, carryForwardId));

        var result = new ArrayList<AccountHistoryDTO>();

        var accountIdsToQuery = new ArrayList<Long>();
        for (String x : accountIds.split(",")) {
            accountIdsToQuery.add(Long.parseLong(x));
        }

        var listAccHistory = repo.findByCompanyIdAndAccountIdInAndPeriodIdAndStatus(cid, accountIdsToQuery, carryForward.getPeriodId(), Constants.ENTITY_ACTIVE);

        for (var accountHistory : listAccHistory) {

            result.add(accountHistory.toDTO());

        }

        return result;


    }


    public List<CFEndBalance> saveAmount(Long cid, String uid, Long carryForwardId, List<UpdateAccountHistoryDTO> dtos) {


        var result = new ArrayList<CFEndBalance>();

        for (var dto : dtos) {

            var cfEndBalance = CFEndBalance.of(cid, uid, dto);
            cfEndBalance.setCarryForwardId(carryForwardId);
            cfEndBalance.setStatus(Constants.ENTITY_ACTIVE);
            cfEndBalance = cfEndBalanceRepo.save(cfEndBalance);
            result.add(cfEndBalance);

        }

        return result;

    }
}
