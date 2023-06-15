package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.APTrialBalanceReportDTO;
import com.xdp.erp.accounting.dto.AccountVendorHistoryDTO;
import com.xdp.erp.accounting.model.AccountVendorHistory;
import com.xdp.erp.accounting.repo.*;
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

        AccountVendorHistory exists = repo.findByCompanyIdAndAccountIdAndPeriodIdAndVendorIdAndStatus(cid, request.getAccountId(), request.getPeriodId(), request.getVendorId(), Constants.ENTITY_ACTIVE).orElse(new AccountVendorHistory());

        if (exists.isNew()) {

            AccountVendorHistory obj = AccountVendorHistory.of(cid, uid, request);

            AccountVendorHistory lastAccountVendorHistory = new AccountVendorHistory();

            var listBeforePeriod = erpMdModuleService.getBeforePeriod(cid, uid, request.getPeriodId());

            //sort Date desc in array
            listBeforePeriod.sort(Comparator.comparing(PeriodDTO::getStartDate).reversed());

            var periodDTO = erpMdModuleService.getPeriod(cid, uid, request.getPeriodId());

            for (var beforePeriod : listBeforePeriod) {
//                if (beforePeriod.getFiscalYearId().equals(periodDTO.getFiscalYearId()) && beforePeriod.getId().compareTo(periodDTO.getId()) != 0) {
                if (beforePeriod.getId().compareTo(periodDTO.getId()) != 0) {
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
                    obj.setCreditAmount(request.getCreditAmount());
                    obj.setDebitAmount(request.getDebitAmount());
                    obj.setEndBalance(request.getCreditAmount().add(request.getDebitAmount().add(obj.getOpenCreditBalance()).add(obj.getOpenDebitBalance())));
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
                        accountVendorHistoryUpdate.setOpenDebitBalance(accountVendorHistoryUpdate.getOpenDebitBalance().add(request.getDebitAmount()));
                    } else if (obj.getEndBalance().compareTo(BigDecimal.ZERO) == -1) {
                        accountVendorHistoryUpdate.setOpenCreditBalance(accountVendorHistoryUpdate.getOpenCreditBalance().add(request.getCreditAmount()));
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
                        accountVendorHistoryUpdate.setOpenDebitBalance(accountVendorHistoryUpdate.getOpenDebitBalance().add(request.getDebitAmount()));
                    } else if (exists.getEndBalance().compareTo(BigDecimal.ZERO) == -1) {
                        accountVendorHistoryUpdate.setOpenCreditBalance(accountVendorHistoryUpdate.getOpenCreditBalance().add(request.getCreditAmount()));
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

    public List<APTrialBalanceReportDTO> listTrialBalance(Long cid, String uid, String vendorIds, String accountIds, Date fromDate, Date toDate) {

        List<APTrialBalanceReportDTO> result = new ArrayList<APTrialBalanceReportDTO>();

        var listVendorIds = new ArrayList<Long>();
        var listVendorIdsTemp = new HashSet<Long>();
        var listAccountIds = new ArrayList<Long>();
        var listPeriodIds = new ArrayList<Long>();

        for (String vendor : vendorIds.split(",")) {
            listVendorIds.add(Long.parseLong(vendor));
        }

        for (String account : accountIds.split(",")) {
            listAccountIds.add(Long.parseLong(account));
        }

        var fromPeriodDTO = erpMdModuleService.getPeriodByDate(cid, uid, fromDate);

        var listBeforeFromPeriod = erpMdModuleService.getBeforePeriod(cid, uid, fromPeriodDTO.getId());

        //sort Date desc in array
        listBeforeFromPeriod.sort(Comparator.comparing(PeriodDTO::getStartDate).reversed());

        var betweenPeriodDTO = erpMdModuleService.getBetweenPeriod(cid, uid, fromDate, toDate);

        var toPeriodDTO = erpMdModuleService.getPeriodByDate(cid, uid, toDate);

        var listBeforeToPeriod = erpMdModuleService.getBeforePeriod(cid, uid, toPeriodDTO.getId());

        //sort Date desc in array
        listBeforeToPeriod.sort(Comparator.comparing(PeriodDTO::getStartDate).reversed());

        listPeriodIds.add(fromPeriodDTO.getId());
        for (var period : betweenPeriodDTO) {
            listPeriodIds.add(period.getId());
        }
        listPeriodIds.add(toPeriodDTO.getId());

        var listAccVenHistory = repo.listTrialBalance(cid, listPeriodIds, listAccountIds, listVendorIds);

        for (var accVenHistoryTemp : listAccVenHistory) {
            listVendorIdsTemp.add(accVenHistoryTemp.getVendorId());
        }

        for (var accountLine : listAccountIds) {
            var level = 0;
            var sumDebitAmount = BigDecimal.ZERO;
            var sumCreditAmount = BigDecimal.ZERO;
            var sumOpenDebitAmount = BigDecimal.ZERO;
            var sumOpenCreditAmount = BigDecimal.ZERO;
            var sumCloseDebitAmount = BigDecimal.ZERO;
            var sumCloseCreditAmount = BigDecimal.ZERO;
            AccountVendorHistory lastFromAccountVendorHistory = new AccountVendorHistory();
            AccountVendorHistory lastToAccountVendorHistory = new AccountVendorHistory();
            for (var vendorLine : listVendorIdsTemp) {
                for (var beforeFromPeriod : listBeforeFromPeriod) {
                    if (fromPeriodDTO.getId().compareTo(beforeFromPeriod.getId()) != 0) {
                        var lineFromAccountVendorHistory = repo.findByCompanyIdAndAccountIdAndPeriodIdAndVendorIdAndStatus(cid, accountLine, beforeFromPeriod.getId(), vendorLine, Constants.ENTITY_ACTIVE).orElse(new AccountVendorHistory());
                        if (lineFromAccountVendorHistory.isNew() == false) {
                            lastFromAccountVendorHistory = lineFromAccountVendorHistory;
                            break;
                        }
                    }
                }
                for (var beforeToPeriod : listBeforeToPeriod) {
                    if (toPeriodDTO.getId().compareTo(beforeToPeriod.getId()) != 0) {
                        var lineToAccountVendorHistory = repo.findByCompanyIdAndAccountIdAndPeriodIdAndVendorIdAndStatus(cid, accountLine, beforeToPeriod.getId(), vendorLine, Constants.ENTITY_ACTIVE).orElse(new AccountVendorHistory());
                        if (lineToAccountVendorHistory.isNew() == false) {
                            lastToAccountVendorHistory = lineToAccountVendorHistory;
                            break;
                        }
                    }
                }
                APTrialBalanceReportDTO resultLine = new APTrialBalanceReportDTO();
                var debitAmount = BigDecimal.ZERO;
                var creditAmount = BigDecimal.ZERO;
                for (var accVenHistory : listAccVenHistory) {
                    if (vendorLine.equals(accVenHistory.getVendorId()) && accountLine.equals(accVenHistory.getAccountId())) {
                        debitAmount = debitAmount.add(accVenHistory.getDebitAmount());
                        creditAmount = creditAmount.add(accVenHistory.getCreditAmount());
                        sumDebitAmount = sumDebitAmount.add(accVenHistory.getDebitAmount());
                        sumCreditAmount = sumCreditAmount.add(accVenHistory.getCreditAmount());
//                        if (accVenHistory.getPeriodId().equals(fromPeriodDTO.getId())) {
                        if (accVenHistory.getPeriodId().equals(fromPeriodDTO.getId())) {
//                            resultLine.setOpenDebitAmount(accVenHistory.getOpenDebitBalance());
//                            resultLine.setOpenCreditAmount(accVenHistory.getOpenCreditBalance());
//                            sumOpenCreditAmount = sumOpenCreditAmount.add(accVenHistory.getOpenCreditBalance());
//                            sumOpenDebitAmount = sumOpenDebitAmount.add(accVenHistory.getOpenDebitBalance());
                            if (lastFromAccountVendorHistory.getEndBalance().compareTo(BigDecimal.ZERO) == 1) {
                                resultLine.setOpenDebitAmount(lastFromAccountVendorHistory.getEndBalance());
                                sumOpenDebitAmount = sumOpenDebitAmount.add(lastFromAccountVendorHistory.getEndBalance());
                            } else if (lastFromAccountVendorHistory.getEndBalance().compareTo(BigDecimal.ZERO) == -1) {
                                resultLine.setOpenCreditAmount(lastFromAccountVendorHistory.getEndBalance());
                                sumOpenCreditAmount = sumOpenCreditAmount.add(lastFromAccountVendorHistory.getEndBalance());
                            }
                        }
//                        if (accVenHistory.getPeriodId().equals(toPeriodDTO.getId())) {
                        if (accVenHistory.getPeriodId().equals(toPeriodDTO.getId())) {
//                            if (accVenHistory.getEndBalance().compareTo(BigDecimal.ZERO) == 1) {
//                                resultLine.setCloseDebitAmount(accVenHistory.getEndBalance());
//                                sumCloseDebitAmount = sumCloseDebitAmount.add(accVenHistory.getEndBalance());
//                            }
//                            else if (accVenHistory.getEndBalance().compareTo(BigDecimal.ZERO) == -1) {
//                                resultLine.setCloseCreditAmount(accVenHistory.getEndBalance());
//                                sumCloseCreditAmount = sumCloseCreditAmount.add(accVenHistory.getEndBalance());
//                            }
                            if (lastToAccountVendorHistory.getEndBalance().compareTo(BigDecimal.ZERO) == 1) {
                                resultLine.setCloseDebitAmount(lastToAccountVendorHistory.getEndBalance());
                                sumCloseDebitAmount = sumCloseDebitAmount.add(lastToAccountVendorHistory.getEndBalance());
                            } else if (lastToAccountVendorHistory.getEndBalance().compareTo(BigDecimal.ZERO) == -1) {
                                resultLine.setCloseCreditAmount(lastToAccountVendorHistory.getEndBalance());
                                sumCloseCreditAmount = sumCloseCreditAmount.add(lastToAccountVendorHistory.getEndBalance());
                            }
                        }
                    }
                }
                if (debitAmount.compareTo(BigDecimal.ZERO) != 0 || creditAmount.compareTo(BigDecimal.ZERO) != 0) {
                    level++;
                    resultLine.setLevel(level);
                    resultLine.setAccountId(accountLine);
                    resultLine.setVendorId(vendorLine);
                    resultLine.setDebitAmount(debitAmount);
                    resultLine.setCreditAmount(creditAmount);
                    result.add(resultLine);
                }
            }
            if (sumDebitAmount.compareTo(BigDecimal.ZERO) != 0 || sumCreditAmount.compareTo(BigDecimal.ZERO) != 0) {
                APTrialBalanceReportDTO resultLine = new APTrialBalanceReportDTO();
                resultLine.setLevel(0);
                resultLine.setAccountId(accountLine);
                resultLine.setVendorId(0L);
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
