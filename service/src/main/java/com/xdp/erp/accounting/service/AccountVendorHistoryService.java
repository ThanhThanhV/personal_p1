package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.APTrialBalanceReportDTO;
import com.xdp.erp.accounting.dto.AccountVendorHistoryDTO;
import com.xdp.erp.accounting.dto.ApUpdateAccountHistoryDTO;
import com.xdp.erp.accounting.dto.ArUpdateAccountHistoryDTO;
import com.xdp.erp.accounting.model.AccountCustomerHistory;
import com.xdp.erp.accounting.model.AccountVendorHistory;
import com.xdp.erp.accounting.repo.*;
import com.xdp.erp.md.share.dto.AccountDTO;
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
public class AccountVendorHistoryService {

    private final AccountVendorHistoryRepo repo;

    private final ErpMdModuleService erpMdModuleService;

    private final ApTransHeaderRepo apTransHeaderRepo;

    private final ApTransDetailsRepo apTransDetailsRepo;

    public AccountVendorHistoryService(AccountVendorHistoryRepo repo, ErpMdModuleService erpMdModuleService, ApTransHeaderRepo apTransHeaderRepo, ApTransDetailsRepo apTransDetailsRepo) {
        this.repo = repo;
        this.erpMdModuleService = erpMdModuleService;
        this.apTransHeaderRepo = apTransHeaderRepo;
        this.apTransDetailsRepo = apTransDetailsRepo;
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
        var listBetweenPeriodIds = new ArrayList<Long>();

        for (String vendor : vendorIds.split(",")) {
            listVendorIds.add(Long.parseLong(vendor));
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

        var listAccVenHistory = repo.listTrialBalance(cid, listBetweenPeriodIds, listAccountIds, listVendorIds);

        var listAccVenHistoryBefore = repo.listTrialBalance(cid, listPeriodIds, listAccountIds, listVendorIds);

        var listVendor = erpMdModuleService.listVendor(cid, uid);

        if (listAccVenHistoryBefore.size() > 0) {
            for (var accVenHistoryTemp : listAccVenHistoryBefore) {
                listVendorIdsTemp.add(accVenHistoryTemp.getVendorId());
            }
        } else if (listVendorIds.size() > 0 && listVendorIds.get(0) != 0) {
            for (var vendorId : listVendorIds) {
                listVendorIdsTemp.add(vendorId);
            }
        } else {
            for (var vendor : listVendor) {
                listVendorIdsTemp.add(vendor.getId());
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
            for (var vendorLine : listVendorIdsTemp) {
                AccountVendorHistory lastFromAccountVendorHistory = new AccountVendorHistory();
                AccountVendorHistory lastToAccountVendorHistory = new AccountVendorHistory();
                for (var beforeFromPeriod : listBeforeFromPeriod) {
                    if (fromPeriodDTO.getId() == null || fromPeriodDTO.getId().compareTo(beforeFromPeriod.getId()) != 0) {
                        var lineFromAccountVendorHistory = repo.findByCompanyIdAndAccountIdAndPeriodIdAndVendorIdAndStatus(cid, accountLine, beforeFromPeriod.getId(), vendorLine, Constants.ENTITY_ACTIVE).orElse(new AccountVendorHistory());
                        if (lineFromAccountVendorHistory.isNew() == false) {
                            lastFromAccountVendorHistory = lineFromAccountVendorHistory;
                            break;
                        }
                    }
                }
                for (var beforeToPeriod : listBeforeToPeriod) {
//                    if (toPeriodDTO.getId().compareTo(beforeToPeriod.getId()) != 0) {
                    var lineToAccountVendorHistory = repo.findByCompanyIdAndAccountIdAndPeriodIdAndVendorIdAndStatus(cid, accountLine, beforeToPeriod.getId(), vendorLine, Constants.ENTITY_ACTIVE).orElse(new AccountVendorHistory());
                    if (lineToAccountVendorHistory.isNew() == false) {
                        lastToAccountVendorHistory = lineToAccountVendorHistory;
                        break;
                    }
//                    }
                }
                APTrialBalanceReportDTO resultLine = new APTrialBalanceReportDTO();
                var debitAmount = BigDecimal.ZERO;
                var creditAmount = BigDecimal.ZERO;

                if (lastFromAccountVendorHistory.isNew() == false) {
                    if (lastFromAccountVendorHistory.getEndBalance().compareTo(BigDecimal.ZERO) == 1) {
                        resultLine.setOpenDebitAmount(lastFromAccountVendorHistory.getEndBalance());
                        sumOpenDebitAmount = sumOpenDebitAmount.add(lastFromAccountVendorHistory.getEndBalance());
                    } else if (lastFromAccountVendorHistory.getEndBalance().compareTo(BigDecimal.ZERO) == -1) {
                        resultLine.setOpenCreditAmount(lastFromAccountVendorHistory.getEndBalance());
                        sumOpenCreditAmount = sumOpenCreditAmount.add(lastFromAccountVendorHistory.getEndBalance());
                    }
                }
                if (lastToAccountVendorHistory.isNew() == false) {
                    if (lastToAccountVendorHistory.getEndBalance().compareTo(BigDecimal.ZERO) == 1) {
                        resultLine.setCloseDebitAmount(lastToAccountVendorHistory.getEndBalance());
                        sumCloseDebitAmount = sumCloseDebitAmount.add(lastToAccountVendorHistory.getEndBalance());
                    } else if (lastToAccountVendorHistory.getEndBalance().compareTo(BigDecimal.ZERO) == -1) {
                        resultLine.setCloseCreditAmount(lastToAccountVendorHistory.getEndBalance());
                        sumCloseCreditAmount = sumCloseCreditAmount.add(lastToAccountVendorHistory.getEndBalance());
                    }
                }

                for (var accVenHistory : listAccVenHistory) {
                    if (vendorLine != null && vendorLine.equals(accVenHistory.getVendorId()) && accountLine != null && accountLine.equals(accVenHistory.getAccountId())) {
                        debitAmount = debitAmount.add(accVenHistory.getDebitAmount());
                        creditAmount = creditAmount.add(accVenHistory.getCreditAmount());
                        sumDebitAmount = sumDebitAmount.add(accVenHistory.getDebitAmount());
                        sumCreditAmount = sumCreditAmount.add(accVenHistory.getCreditAmount());
                    }
                }
                if (debitAmount.compareTo(BigDecimal.ZERO) != 0 || creditAmount.compareTo(BigDecimal.ZERO) != 0
                        || resultLine.getOpenDebitAmount().compareTo(BigDecimal.ZERO) != 0 || resultLine.getOpenCreditAmount().compareTo(BigDecimal.ZERO) != 0
                        || resultLine.getCloseDebitAmount().compareTo(BigDecimal.ZERO) != 0 || resultLine.getCloseCreditAmount().compareTo(BigDecimal.ZERO) != 0
                ) {
                    level++;
                    resultLine.setLevel(level);
                    resultLine.setAccountId(accountLine);
                    resultLine.setVendorId(vendorLine);
                    resultLine.setDebitAmount(debitAmount);
                    resultLine.setCreditAmount(creditAmount);
                    result.add(resultLine);
                }
            }
            if (sumDebitAmount.compareTo(BigDecimal.ZERO) != 0 || sumCreditAmount.compareTo(BigDecimal.ZERO) != 0
                    || sumOpenDebitAmount.compareTo(BigDecimal.ZERO) != 0 || sumOpenCreditAmount.compareTo(BigDecimal.ZERO) != 0
                    || sumCloseDebitAmount.compareTo(BigDecimal.ZERO) != 0 || sumCloseCreditAmount.compareTo(BigDecimal.ZERO) != 0
            ) {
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

    public ApUpdateAccountHistoryDTO reUpdateAccountVendorHistory(String periodIds, String vendorIds, String accountIds) {

        ApUpdateAccountHistoryDTO result = new ApUpdateAccountHistoryDTO();

        var listAccountVendor = erpMdModuleService.listByReconAccountTypeWithoutCid(Constants.RECON_ACCOUNT_TYPE.vendor.v());

        var listPeriodIds = new ArrayList<Long>();
        var listVendorIds = new ArrayList<Long>();
        var listAccountIds = new ArrayList<Long>();
        if (periodIds != null && !periodIds.isEmpty()) {
            var arrPeriodIds = periodIds.split(",");
            for (var periodId : arrPeriodIds) {
                listPeriodIds.add(Long.parseLong(periodId));
            }
        }
        if (vendorIds != null && !vendorIds.isEmpty()) {
            var arrVendorIds = vendorIds.split(",");
            for (var vendorId : arrVendorIds) {
                listVendorIds.add(Long.parseLong(vendorId));
            }
        }
        if (accountIds != null && !accountIds.isEmpty()) {
            var arrAccountIds = accountIds.split(",");
            for (var accountId : arrAccountIds) {
                listAccountIds.add(Long.parseLong(accountId));
            }
        }

        if (listAccountIds.get(0) == 0) {
            listAccountIds.clear();
            listAccountIds.addAll(listAccountVendor.stream().map(AccountDTO::getId).collect(Collectors.toList()));
        } else {
            //remove listAccountIds not in list account vendor
            listAccountIds.removeIf(accountId -> listAccountVendor.stream().noneMatch(account -> account.getId().equals(accountId)));
        }

        var listApItems = apTransHeaderRepo.listByApUpdateHistory(listVendorIds, listPeriodIds, listAccountIds);
        listApItems.sort(Comparator.comparing(ApUpdateAccountHistoryDTO::getVendorItemId)
                .thenComparing(ApUpdateAccountHistoryDTO::getAccountId)
                .thenComparing(ApUpdateAccountHistoryDTO::getPeriodId).reversed());

        //remove duplicate accountId, vendorId, periodId in listApItems
        var listApItemsDistinct = listApItems.stream().collect(
                Collectors.collectingAndThen(
                        Collectors.toCollection(() -> new TreeSet<>(Comparator.comparing(ApUpdateAccountHistoryDTO::getAccountId)
                                .thenComparing(ApUpdateAccountHistoryDTO::getVendorHeaderId)
                                .thenComparing(ApUpdateAccountHistoryDTO::getPeriodId)
                                .thenComparing(ApUpdateAccountHistoryDTO::getCompanyId))), ArrayList::new)
        );
        listApItemsDistinct.sort(Comparator.comparing(ApUpdateAccountHistoryDTO::getPostingDate));

        //sum local amount by vendor, account, period in listApItems
        List<ApUpdateAccountHistoryDTO> listApItemsGroup = new ArrayList<>();
        for (ApUpdateAccountHistoryDTO apItemDistinct : listApItemsDistinct) {
            ApUpdateAccountHistoryDTO listApItemsGroupLine = new ApUpdateAccountHistoryDTO();
            var sumLocalDebitAmount = BigDecimal.ZERO;
            var sumLocalCreditAmount = BigDecimal.ZERO;
            //Loop listApItems with condition
            for (ApUpdateAccountHistoryDTO apItem : listApItems) {
                if (apItem.getVendorItemId().equals(apItemDistinct.getVendorItemId())
                        && apItem.getAccountId().equals(apItemDistinct.getAccountId())
                        && apItem.getPeriodId().equals(apItemDistinct.getPeriodId())
                        && apItem.getCompanyId().equals(apItemDistinct.getCompanyId())) {
                    if (apItem.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                        sumLocalDebitAmount = sumLocalDebitAmount.add(apItem.getLocalAmount());
                    } else {
                        sumLocalCreditAmount = sumLocalCreditAmount.add(apItem.getLocalAmount());
                    }
                }
            }
            listApItemsGroupLine.setCompanyId(apItemDistinct.getCompanyId());
            listApItemsGroupLine.setCreateBy(apItemDistinct.getCreateBy());
            listApItemsGroupLine.setVendorItemId(apItemDistinct.getVendorItemId());
            listApItemsGroupLine.setAccountId(apItemDistinct.getAccountId());
            listApItemsGroupLine.setPeriodId(apItemDistinct.getPeriodId());
            listApItemsGroupLine.setDebitAmount(sumLocalDebitAmount);
            listApItemsGroupLine.setCreditAmount(sumLocalCreditAmount);
            listApItemsGroup.add(listApItemsGroupLine);
        }

        for (ApUpdateAccountHistoryDTO apItem : listApItemsGroup) {

            AccountVendorHistory exists = repo.findByCompanyIdAndAccountIdAndPeriodIdAndVendorIdAndStatus(
                    apItem.getCompanyId(),
                    apItem.getAccountId(),
                    apItem.getPeriodId(),
                    apItem.getVendorItemId(),
                    Constants.ENTITY_ACTIVE).orElse(new AccountVendorHistory());

            if (exists.isNew()) {

                AccountVendorHistory obj = new AccountVendorHistory();

                obj.setCompanyId(apItem.getCompanyId());
                obj.setCreateBy(apItem.getCreateBy());
                obj.setUpdateBy(apItem.getCreateBy());
                obj.setAccountId(apItem.getAccountId());
                obj.setVendorId(apItem.getVendorItemId());
                obj.setPeriodId(apItem.getPeriodId());

                AccountVendorHistory lastAccountVendorHistory = new AccountVendorHistory();

                var listBeforePeriod = erpMdModuleService.getBeforePeriod(apItem.getCompanyId(), apItem.getCreateBy(), apItem.getPeriodId());
                //sort Date desc in array
                listBeforePeriod.sort(Comparator.comparing(PeriodDTO::getStartDate));

                var periodDTO = erpMdModuleService.getPeriod(apItem.getCompanyId(), apItem.getCreateBy(), apItem.getPeriodId());

                for (var beforePeriod : listBeforePeriod) {
                    if (beforePeriod.getId().compareTo(periodDTO.getId()) != 0) {
                        var lineAccountVendorHistory = repo.findByCompanyIdAndAccountIdAndPeriodIdAndVendorIdAndStatus(
                                apItem.getCompanyId(),
                                apItem.getAccountId(),
                                beforePeriod.getId(),
                                apItem.getVendorItemId(),
                                Constants.ENTITY_ACTIVE).orElse(new AccountVendorHistory());
                        if (lineAccountVendorHistory.isNew() == false) {
                            lastAccountVendorHistory = lineAccountVendorHistory;
                            break;
                        }
                    }
                }

                if (lastAccountVendorHistory.isNew()) {
                    obj.setOpenCreditBalance(BigDecimal.ZERO);
                    obj.setOpenDebitBalance(BigDecimal.ZERO);
                    obj.setCreditAmount(apItem.getCreditAmount());
                    obj.setDebitAmount(apItem.getDebitAmount());
                    obj.setEndBalance(apItem.getDebitAmount().add(apItem.getCreditAmount()));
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
                    obj.setCreditAmount(apItem.getCreditAmount());
                    obj.setDebitAmount(apItem.getDebitAmount());
                    obj.setEndBalance(apItem.getDebitAmount().add(apItem.getCreditAmount()).add(obj.getOpenCreditBalance()).add(obj.getOpenDebitBalance()));
                }

                obj.setCompanyId(apItem.getCompanyId());
                obj.setCreateBy(apItem.getCreateBy());
                obj.setUpdateBy(apItem.getCreateBy());
                obj.setStatus(Constants.ENTITY_ACTIVE);
                obj = repo.save(obj);

                var afterDatePeriods = erpMdModuleService.getAfterPeriod(apItem.getCompanyId(), apItem.getCreateBy(), apItem.getPeriodId());
                //sort Date asc in array
                afterDatePeriods.sort(Comparator.comparing(PeriodDTO::getStartDate));
                for (PeriodDTO period : afterDatePeriods) {
                    var accountVendorHistoryUpdate = repo.findByCompanyIdAndAccountIdAndPeriodIdAndVendorIdAndStatus(
                            apItem.getCompanyId(),
                            apItem.getAccountId(),
                            period.getId(),
                            apItem.getVendorItemId(),
                            Constants.ENTITY_ACTIVE).orElse(new AccountVendorHistory());

                    if (accountVendorHistoryUpdate.isNew() == false) {
                        if (obj.getEndBalance().compareTo(BigDecimal.ZERO) == 1) {
                            accountVendorHistoryUpdate.setOpenDebitBalance(accountVendorHistoryUpdate.getOpenDebitBalance().add(obj.getDebitAmount()));
                        } else if (obj.getEndBalance().compareTo(BigDecimal.ZERO) == -1) {
                            accountVendorHistoryUpdate.setOpenCreditBalance(accountVendorHistoryUpdate.getOpenCreditBalance().add(obj.getCreditAmount()));
                        }
                        accountVendorHistoryUpdate.setEndBalance(accountVendorHistoryUpdate.getEndBalance().add(obj.getCreditAmount()).add(obj.getDebitAmount()));
                        accountVendorHistoryUpdate = repo.save(accountVendorHistoryUpdate);
                    }
                }
            } else {

                AccountVendorHistory lastAccountVendorHistory = new AccountVendorHistory();

                var listBeforePeriod = erpMdModuleService.getBeforePeriod(apItem.getCompanyId(), apItem.getCreateBy(), apItem.getPeriodId());
                //sort Date desc in array
                listBeforePeriod.sort(Comparator.comparing(PeriodDTO::getStartDate).reversed());

                var periodDTO = erpMdModuleService.getPeriod(apItem.getCompanyId(), apItem.getCreateBy(), apItem.getPeriodId());

                for (var beforePeriod : listBeforePeriod) {
                    if (beforePeriod.getId().compareTo(periodDTO.getId()) != 0) {
                        var lineAccountVendorHistory = repo.findByCompanyIdAndAccountIdAndPeriodIdAndVendorIdAndStatus(
                                apItem.getCompanyId(),
                                apItem.getAccountId(),
                                beforePeriod.getId(),
                                apItem.getVendorItemId(),
                                Constants.ENTITY_ACTIVE).orElse(new AccountVendorHistory());
                        if (lineAccountVendorHistory.isNew() == false) {
                            lastAccountVendorHistory = lineAccountVendorHistory;
                            break;
                        }
                    }
                }

                if (lastAccountVendorHistory.isNew()) {
                    exists.setOpenCreditBalance(BigDecimal.ZERO);
                    exists.setOpenDebitBalance(BigDecimal.ZERO);
                    exists.setCreditAmount(apItem.getCreditAmount());
                    exists.setDebitAmount(apItem.getDebitAmount());
                    exists.setEndBalance(apItem.getDebitAmount().add(apItem.getCreditAmount()));
                } else {
                    if (lastAccountVendorHistory.getEndBalance().compareTo(BigDecimal.ZERO) == 1) {
                        exists.setOpenDebitBalance(lastAccountVendorHistory.getEndBalance());
                        exists.setOpenCreditBalance(BigDecimal.ZERO);
                    } else if (lastAccountVendorHistory.getEndBalance().compareTo(BigDecimal.ZERO) == -1) {
                        exists.setOpenCreditBalance(lastAccountVendorHistory.getEndBalance());
                        exists.setOpenDebitBalance(BigDecimal.ZERO);
                    } else {
                        exists.setOpenCreditBalance(BigDecimal.ZERO);
                        exists.setOpenDebitBalance(BigDecimal.ZERO);
                    }
                    exists.setCreditAmount(apItem.getCreditAmount());
                    exists.setDebitAmount(apItem.getDebitAmount());
                    exists.setEndBalance(apItem.getDebitAmount().add(apItem.getCreditAmount()).add(exists.getOpenCreditBalance()).add(exists.getOpenDebitBalance()));
                }

                exists.setCompanyId(apItem.getCompanyId());
                exists.setCreateBy(apItem.getCreateBy());
                exists.setUpdateBy(apItem.getCreateBy());
                exists.setStatus(Constants.ENTITY_ACTIVE);
                exists = repo.save(exists);

                var afterDatePeriods = erpMdModuleService.getAfterPeriod(apItem.getCompanyId(), apItem.getCreateBy(), apItem.getPeriodId());
                //sort Date asc in array
                afterDatePeriods.sort(Comparator.comparing(PeriodDTO::getStartDate));
                AccountVendorHistory currentAccountVendorHistory = new AccountVendorHistory();
                currentAccountVendorHistory = exists;
                for (PeriodDTO period : afterDatePeriods) {
                    var accountVendorHistoryUpdate = repo.findByCompanyIdAndAccountIdAndPeriodIdAndVendorIdAndStatus(
                            apItem.getCompanyId(),
                            apItem.getAccountId(),
                            period.getId(),
                            apItem.getVendorItemId(),
                            Constants.ENTITY_ACTIVE).orElse(new AccountVendorHistory());

                    if (accountVendorHistoryUpdate.isNew() == false) {
                        if (currentAccountVendorHistory.getEndBalance().compareTo(BigDecimal.ZERO) == 1) {
                            accountVendorHistoryUpdate.setOpenDebitBalance(currentAccountVendorHistory.getEndBalance());
                        } else if (currentAccountVendorHistory.getEndBalance().compareTo(BigDecimal.ZERO) == -1) {
                            accountVendorHistoryUpdate.setOpenCreditBalance(currentAccountVendorHistory.getEndBalance());
                        }
                        accountVendorHistoryUpdate.setEndBalance(accountVendorHistoryUpdate.getOpenCreditBalance().add(accountVendorHistoryUpdate.getOpenDebitBalance()).add(accountVendorHistoryUpdate.getCreditAmount()).add(accountVendorHistoryUpdate.getDebitAmount()));
                        accountVendorHistoryUpdate = repo.save(accountVendorHistoryUpdate);
                        currentAccountVendorHistory = accountVendorHistoryUpdate;
                    }
                }
            }
        }
        return result;
    }
}
