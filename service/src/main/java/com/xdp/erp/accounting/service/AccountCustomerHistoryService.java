package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.ARTrialBalanceReportDTO;
import com.xdp.erp.accounting.dto.AccountCustomerHistoryDTO;
import com.xdp.erp.accounting.model.AccountCustomerHistory;
import com.xdp.erp.accounting.repo.AccountCustomerHistoryRepo;
import com.xdp.erp.md.share.dto.PeriodDTO;
import com.xdp.erp.md.share.utils.Constants;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;
import lombok.extern.log4j.Log4j2;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;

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

    public List<AccountCustomerHistoryDTO> getEndBalanceCreditManagement(Long cid, String uid, Long customerId) {

        List<AccountCustomerHistoryDTO> result = new ArrayList<AccountCustomerHistoryDTO>();

        var listAccountIds = new ArrayList<Long>();

//        for (var accountId : accountIds.split(",")) {
//            listAccountIds.add(Long.parseLong(accountId));
//        }

        var listAccount = erpMdModuleService.listByReconAccountType(cid, uid, Constants.RECON_ACCOUNT_TYPE.customer.v());

        for (var account : listAccount) {
            listAccountIds.add(account.getId());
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

    public List<ARTrialBalanceReportDTO> listTrialBalance(Long cid, String uid, String customerIds, String accountIds, Date fromDate, Date toDate) {

        List<ARTrialBalanceReportDTO> result = new ArrayList<ARTrialBalanceReportDTO>();

        var listCustomerIds = new ArrayList<Long>();
        var listCustomerIdsTemp = new HashSet<Long>();
        var listAccountIds = new ArrayList<Long>();
        var listPeriodIds = new ArrayList<Long>();
        var listBetweenPeriodIds = new ArrayList<Long>();

        for (String customer : customerIds.split(",")) {
            listCustomerIds.add(Long.parseLong(customer));
        }

        for (String account : accountIds.split(",")) {
            listAccountIds.add(Long.parseLong(account));
        }

        var fromPeriodDTO = erpMdModuleService.getPeriodByDate(cid, uid, fromDate);

        var listBeforeFromPeriod = erpMdModuleService.getBeforePeriodByDate(cid, uid, fromDate);

        //sort Date desc in array
        listBeforeFromPeriod.sort(Comparator.comparing(PeriodDTO::getStartDate).reversed());

        var betweenPeriodDTO = erpMdModuleService.getBetweenPeriod(cid, uid, fromDate, toDate);

        var toPeriodDTO = erpMdModuleService.getPeriodByDate(cid, uid, toDate);

        var listBeforeToPeriod = erpMdModuleService.getBeforePeriodByDate(cid, uid, toDate);

        //sort Date desc in array
        listBeforeToPeriod.sort(Comparator.comparing(PeriodDTO::getStartDate).reversed());

//        for (var periodBefore : listBeforeFromPeriod) {
//            listPeriodIds.add(periodBefore.getId());
//        }
//
//        for (var period : betweenPeriodDTO) {
//            listPeriodIds.add(period.getId());
//        }

        for (var periodBeforeTo : listBeforeToPeriod) {
            listPeriodIds.add(periodBeforeTo.getId());
        }

        if (fromPeriodDTO.getId() != null) {
            listBetweenPeriodIds.add(fromPeriodDTO.getId());
        }
        for (var periodBetween : betweenPeriodDTO) {
            listBetweenPeriodIds.add(periodBetween.getId());
        }
        if (toPeriodDTO.getId() != null) {
            listBetweenPeriodIds.add(toPeriodDTO.getId());
        }

        var listAccCusHistory = repo.listTrialBalance(cid, listBetweenPeriodIds, listAccountIds, listCustomerIds);

        var listAccCusHistoryBefore = repo.listTrialBalance(cid, listPeriodIds, listAccountIds, listCustomerIds);

        var listCustomer = erpMdModuleService.listCustomer(cid, uid);

        if (listAccCusHistoryBefore.size() > 0) {
            for (var accCusHistoryTemp : listAccCusHistoryBefore) {
                listCustomerIdsTemp.add(accCusHistoryTemp.getCustomerId());
            }
        } else if (listCustomerIds.size() > 0 && listCustomerIds.get(0) != 0) {
            for (var customerId : listCustomerIds) {
                listCustomerIdsTemp.add(customerId);
            }
        } else {
            for (var customer : listCustomer) {
                listCustomerIdsTemp.add(customer.getId());
            }
        }


        for (var accountLine : listAccountIds) {
            var level = 0;
            var sumDebitAmount = BigDecimal.ZERO;
            var sumCreditAmount = BigDecimal.ZERO;
            var sumOpenDebitAmount = BigDecimal.ZERO;
            var sumOpenCreditAmount = BigDecimal.ZERO;
            var sumCloseDebitAmount = BigDecimal.ZERO;
            var sumCloseCreditAmount = BigDecimal.ZERO;
            for (var customerLine : listCustomerIdsTemp) {
                AccountCustomerHistory lastFromAccountCustomerHistory = new AccountCustomerHistory();
                AccountCustomerHistory lastToAccountCustomerHistory = new AccountCustomerHistory();
                for (var beforeFromPeriod : listBeforeFromPeriod) {
                    if (fromPeriodDTO.getId() == null || fromPeriodDTO.getId().compareTo(beforeFromPeriod.getId()) != 0) {
                        var lineFromAccountCustomerHistory = repo.findByCompanyIdAndAccountIdAndPeriodIdAndCustomerIdAndStatus(cid, accountLine, beforeFromPeriod.getId(), customerLine, Constants.ENTITY_ACTIVE).orElse(new AccountCustomerHistory());
                        if (lineFromAccountCustomerHistory.isNew() == false) {
                            lastFromAccountCustomerHistory = lineFromAccountCustomerHistory;
                            break;
                        }
                    }
                }
                for (var beforeToPeriod : listBeforeToPeriod) {
//                    if (toPeriodDTO.getId().compareTo(beforeToPeriod.getId()) != 0) {
                    var lineToAccountCustomerHistory = repo.findByCompanyIdAndAccountIdAndPeriodIdAndCustomerIdAndStatus(cid, accountLine, beforeToPeriod.getId(), customerLine, Constants.ENTITY_ACTIVE).orElse(new AccountCustomerHistory());
                    if (lineToAccountCustomerHistory.isNew() == false) {
                        lastToAccountCustomerHistory = lineToAccountCustomerHistory;
                        break;
                    }
//                }
                }
                ARTrialBalanceReportDTO resultLine = new ARTrialBalanceReportDTO();
                var debitAmount = BigDecimal.ZERO;
                var creditAmount = BigDecimal.ZERO;

                if (lastFromAccountCustomerHistory.isNew() == false) {
                    if (lastFromAccountCustomerHistory.getEndBalance().compareTo(BigDecimal.ZERO) == 1) {
                        resultLine.setOpenDebitAmount(lastFromAccountCustomerHistory.getEndBalance());
                        sumOpenDebitAmount = sumOpenDebitAmount.add(lastFromAccountCustomerHistory.getEndBalance());
                    } else if (lastFromAccountCustomerHistory.getEndBalance().compareTo(BigDecimal.ZERO) == -1) {
                        resultLine.setOpenCreditAmount(lastFromAccountCustomerHistory.getEndBalance());
                        sumOpenCreditAmount = sumOpenCreditAmount.add(lastFromAccountCustomerHistory.getEndBalance());
                    }
                }

                if (lastToAccountCustomerHistory.isNew() == false) {
                    if (lastToAccountCustomerHistory.getEndBalance().compareTo(BigDecimal.ZERO) == 1) {
                        resultLine.setCloseDebitAmount(lastToAccountCustomerHistory.getEndBalance());
                        sumCloseDebitAmount = sumCloseDebitAmount.add(lastToAccountCustomerHistory.getEndBalance());
                    } else if (lastToAccountCustomerHistory.getEndBalance().compareTo(BigDecimal.ZERO) == -1) {
                        resultLine.setCloseCreditAmount(lastToAccountCustomerHistory.getEndBalance());
                        sumCloseCreditAmount = sumCloseCreditAmount.add(lastToAccountCustomerHistory.getEndBalance());
                    }
                }

                for (var accCusHistory : listAccCusHistory) {
                    if (customerLine.equals(accCusHistory.getCustomerId()) && accountLine.equals(accCusHistory.getAccountId())) {
                        debitAmount = debitAmount.add(accCusHistory.getDebitAmount());
                        creditAmount = creditAmount.add(accCusHistory.getCreditAmount());
                        sumCreditAmount = sumCreditAmount.add(accCusHistory.getCreditAmount());
                        sumDebitAmount = sumDebitAmount.add(accCusHistory.getDebitAmount());
                    }
                }
                if (debitAmount.compareTo(BigDecimal.ZERO) != 0 || creditAmount.compareTo(BigDecimal.ZERO) != 0
                        || resultLine.getOpenDebitAmount().compareTo(BigDecimal.ZERO) != 0 || resultLine.getOpenCreditAmount().compareTo(BigDecimal.ZERO) != 0
                        || resultLine.getCloseDebitAmount().compareTo(BigDecimal.ZERO) != 0 || resultLine.getCloseCreditAmount().compareTo(BigDecimal.ZERO) != 0
                ) {
                    level++;
                    resultLine.setLevel(level);
                    resultLine.setAccountId(accountLine);
                    resultLine.setCustomerId(customerLine);
                    resultLine.setDebitAmount(debitAmount);
                    resultLine.setCreditAmount(creditAmount);
                    result.add(resultLine);
                }
            }
            if (sumDebitAmount.compareTo(BigDecimal.ZERO) != 0 || sumCreditAmount.compareTo(BigDecimal.ZERO) != 0
                    || sumOpenDebitAmount.compareTo(BigDecimal.ZERO) != 0 || sumOpenCreditAmount.compareTo(BigDecimal.ZERO) != 0
                    || sumCloseDebitAmount.compareTo(BigDecimal.ZERO) != 0 || sumCloseCreditAmount.compareTo(BigDecimal.ZERO) != 0
            ) {
                ARTrialBalanceReportDTO resultLine = new ARTrialBalanceReportDTO();
                resultLine.setLevel(0);
                resultLine.setAccountId(accountLine);
                resultLine.setCustomerId(0L);
                resultLine.setDebitAmount(sumDebitAmount);
                resultLine.setCreditAmount(sumCreditAmount);
                resultLine.setOpenDebitAmount(sumOpenDebitAmount);
                resultLine.setOpenCreditAmount(sumOpenCreditAmount);
                resultLine.setCloseDebitAmount(sumCloseDebitAmount);
                resultLine.setCloseCreditAmount(sumCloseCreditAmount);
                result.add(resultLine);
            }
        }

        return result;
    }
}
