package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.APTrialBalanceReportDTO;
import com.xdp.erp.accounting.dto.AccountVendorHistoryDTO;
import com.xdp.erp.accounting.dto.ApUpdateAccountHistoryDTO;
import com.xdp.erp.accounting.dto.HistoryReconcileChangeDTO;
import com.xdp.erp.accounting.dto.HistoryReconcileResultDTO;
import com.xdp.erp.accounting.dto.trialBalance.ApSignedAmountDTO;
import com.xdp.erp.accounting.dto.trialBalance.OffSettingItemReportAp;
import com.xdp.erp.accounting.model.AccountPartnerCurrencyHistory;
import com.xdp.erp.accounting.model.AccountVendorHistory;
import com.xdp.erp.accounting.model.ApTransDetails;
import com.xdp.erp.accounting.model.GlTransDetails;
import com.xdp.erp.accounting.repo.*;
import com.xdp.erp.accounting.request.TrialBalanceReportRequest;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.erp.accounting.utils.ConstantsAccounting;
import com.xdp.erp.accounting.utils.DateTimeUtils;
import com.xdp.erp.accounting.utils.GlSignedAmountResolver;


import com.xdp.erp.accounting.share.dto.VendorDTO;

import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;
import com.xdp.md.sdk.dto.erp.ErpAccountDTO;
import com.xdp.md.sdk.dto.erp.PeriodDTO;
import lombok.extern.log4j.Log4j2;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;
import java.time.*;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;



@Service
@Transactional
public class AccountVendorHistoryService {

    static Logger LOGGER = LoggerFactory.getLogger(AccountVendorHistoryService.class);

    private final AccountVendorHistoryRepo repo;

    private final ErpMdModuleService erpMdModuleService;

    private final ApTransHeaderRepo apTransHeaderRepo;

    private final ApTransDetailsRepo apTransDetailsRepo;

    private final OffsettingItemRepo offsettingItemRepo;

    private final GlTransDetailsRepo glTransDetailsRepo;

    private final AccountHistoryLockService accountHistoryLockService;

    private final PartnerCurrencyHistoryService partnerCurrencyHistoryService;

    private final PartnerCurrencyHistoryScheduler partnerCurrencyHistoryScheduler;

    public AccountVendorHistoryService(AccountVendorHistoryRepo repo, ErpMdModuleService erpMdModuleService, ApTransHeaderRepo apTransHeaderRepo, ApTransDetailsRepo apTransDetailsRepo, OffsettingItemRepo offsettingItemRepo, GlTransDetailsRepo glTransDetailsRepo, AccountHistoryLockService accountHistoryLockService, PartnerCurrencyHistoryService partnerCurrencyHistoryService, PartnerCurrencyHistoryScheduler partnerCurrencyHistoryScheduler) {
        this.repo = repo;
        this.erpMdModuleService = erpMdModuleService;
        this.apTransHeaderRepo = apTransHeaderRepo;
        this.apTransDetailsRepo = apTransDetailsRepo;
        this.offsettingItemRepo = offsettingItemRepo;
        this.glTransDetailsRepo = glTransDetailsRepo;
        this.accountHistoryLockService = accountHistoryLockService;
        this.partnerCurrencyHistoryService = partnerCurrencyHistoryService;
        this.partnerCurrencyHistoryScheduler = partnerCurrencyHistoryScheduler;
    }

    /**
     * common validate
     **/
    public void valid(AccountVendorHistoryDTO request) {

        if (request.getPeriodId() == null || request.getPeriodId() == 0L) {
            throw new BusinessException(Constants.ValidationCode.invalid_period_id);
        }
        if (request.getAccountId() == null || request.getAccountId() == 0L) {
            throw new BusinessException(Constants.ValidationCode.invalid_account_id);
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

        // Serialize concurrent create() calls for the same (cid, accountId, vendorId) so the find-then-insert
        // below can't race across periods and create duplicate active history rows. Callers that need several
        // of these locks at once (e.g. finishRequest) should pre-acquire them all via
        // AccountHistoryLockService#acquireAll instead of relying on this single-key lock, to avoid deadlocks;
        // this call is then a harmless no-op re-lock of a key the transaction already holds.
        accountHistoryLockService.acquire(accountHistoryLockService.vendorKey(cid, request.getAccountId(), request.getVendorId()));

        // Tính lại số dư theo loại tiền (account_partner_currency_history) sau khi transaction commit
        partnerCurrencyHistoryScheduler.scheduleRefresh(cid, uid, AccountPartnerCurrencyHistory.PARTNER_TYPE_VENDOR,
                request.getAccountId(), request.getVendorId());

        AccountVendorHistory exists = repo.findByCompanyIdAndAccountIdAndPeriodIdAndVendorIdAndStatus(cid, request.getAccountId(), request.getPeriodId(), request.getVendorId(), Constants.ENTITY_ACTIVE).orElse(null);

        if (exists == null) {

            AccountVendorHistory obj = AccountVendorHistory.of(cid, uid, request);

            AccountVendorHistory lastAccountVendorHistory = new AccountVendorHistory();

            var listBeforePeriod = erpMdModuleService.getBeforePeriod(cid, uid, request.getPeriodId());

            //sort Date desc in array
            listBeforePeriod.sort(Comparator.comparing(PeriodDTO::getStartDate).reversed());

            var periodDTO = erpMdModuleService.getPeriod(cid, uid, request.getPeriodId());

            for (var beforePeriod : listBeforePeriod) {
//                if (beforePeriod.getFiscalYearId().equals(periodDTO.getFiscalYearId()) && beforePeriod.getId().compareTo(periodDTO.getId()) != 0) {
                if (beforePeriod.getId().compareTo(periodDTO.getId()) != 0) {
                    var lineAccountVendorHistory = repo.findByCompanyIdAndAccountIdAndPeriodIdAndVendorIdAndStatus(cid, request.getAccountId(), beforePeriod.getId(), request.getVendorId(), Constants.ENTITY_ACTIVE).orElse(null);
                    if (lineAccountVendorHistory != null) {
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
                var accountVendorHistoryUpdate = repo.findByCompanyIdAndAccountIdAndPeriodIdAndVendorIdAndStatus(cid, request.getAccountId(), period.getId(), request.getVendorId(), Constants.ENTITY_ACTIVE).orElse(null);

                if (accountVendorHistoryUpdate != null) {
                    if (request.getDebitAmount() != BigDecimal.ZERO) {
                        accountVendorHistoryUpdate.setOpenDebitBalance(accountVendorHistoryUpdate.getOpenDebitBalance().add(request.getDebitAmount()));
                    } else if (request.getCreditAmount() != BigDecimal.ZERO) {
                        accountVendorHistoryUpdate.setOpenCreditBalance(accountVendorHistoryUpdate.getOpenCreditBalance().add(request.getCreditAmount()));
                    }
                    accountVendorHistoryUpdate.setEndBalance(accountVendorHistoryUpdate.getEndBalance().add(request.getCreditAmount()).add(request.getDebitAmount()));
                    repo.save(accountVendorHistoryUpdate);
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
                var accountVendorHistoryUpdate = repo.findByCompanyIdAndAccountIdAndPeriodIdAndVendorIdAndStatus(cid, request.getAccountId(), period.getId(), request.getVendorId(), Constants.ENTITY_ACTIVE).orElse(null);

                if (accountVendorHistoryUpdate != null) {
                    if (request.getDebitAmount() != BigDecimal.ZERO) {
                        accountVendorHistoryUpdate.setOpenDebitBalance(accountVendorHistoryUpdate.getOpenDebitBalance().add(request.getDebitAmount()));
                    } else if (request.getCreditAmount() != BigDecimal.ZERO) {
                        accountVendorHistoryUpdate.setOpenCreditBalance(accountVendorHistoryUpdate.getOpenCreditBalance().add(request.getCreditAmount()));
                    }
                    accountVendorHistoryUpdate.setEndBalance(accountVendorHistoryUpdate.getEndBalance().add(request.getCreditAmount()).add(request.getDebitAmount()));
                    repo.save(accountVendorHistoryUpdate);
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
        AccountVendorHistory obj = repo.findByCompanyIdAndId(cid, id).orElseThrow(() -> new BusinessException(Constants.ValidationCode.data_not_found));
        obj.setStatus(Constants.ENTITY_INACTIVE);
        obj.setUpdateBy(uid);
        obj = repo.save(obj);

        return obj.toDTO();
    }

    public List<APTrialBalanceReportDTO> listTrialBalance(Long cid, String uid, String vendorIds, String accountIds, Instant fromDate, Instant toDate) {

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
                        if (!lineFromAccountVendorHistory.isNew()) {
                            lastFromAccountVendorHistory = lineFromAccountVendorHistory;
                            break;
                        }
                    }
                }
                for (var beforeToPeriod : listBeforeToPeriod) {
//                    if (toPeriodDTO.getId().compareTo(beforeToPeriod.getId()) != 0) {
                    var lineToAccountVendorHistory = repo.findByCompanyIdAndAccountIdAndPeriodIdAndVendorIdAndStatus(cid, accountLine, beforeToPeriod.getId(), vendorLine, Constants.ENTITY_ACTIVE).orElse(null);
                    if (lineToAccountVendorHistory != null) {
                        lastToAccountVendorHistory = lineToAccountVendorHistory;
                        break;
                    }
//                    }
                }
                APTrialBalanceReportDTO resultLine = new APTrialBalanceReportDTO();
                var debitAmount = BigDecimal.ZERO;
                var creditAmount = BigDecimal.ZERO;

                if (!lastFromAccountVendorHistory.isNew()) {
                    if (lastFromAccountVendorHistory.getEndBalance().compareTo(BigDecimal.ZERO) == 1) {
                        resultLine.setOpenDebitAmount(lastFromAccountVendorHistory.getEndBalance());
                        sumOpenDebitAmount = sumOpenDebitAmount.add(lastFromAccountVendorHistory.getEndBalance());
                    } else if (lastFromAccountVendorHistory.getEndBalance().compareTo(BigDecimal.ZERO) == -1) {
                        resultLine.setOpenCreditAmount(lastFromAccountVendorHistory.getEndBalance());
                        sumOpenCreditAmount = sumOpenCreditAmount.add(lastFromAccountVendorHistory.getEndBalance());
                    }
                }
                if (!lastToAccountVendorHistory.isNew()) {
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

    public Object listTrialBalanceV3(Long cid, String uid, TrialBalanceReportRequest request) {
        List<APTrialBalanceReportDTO> result = new ArrayList<>();

        Instant fromDate = DateTimeUtils.truncMonth(request.getFromDate());
        Instant toDate = DateTimeUtils.getLastDayOfMonth(request.getToDate());

        var listVendorIdsTemp = new HashSet<Long>();

        List<Long> vendorIds = request.getVendorIds();
        List<Long> accountIds = request.getAccountIds();
        List<Long> listPeriodIds = new ArrayList<>();

        PeriodDTO fromPeriodDTO = erpMdModuleService.getPeriodByDate(cid, uid, fromDate);
        List<PeriodDTO> listBeforeToPeriod = erpMdModuleService.getBeforePeriodByDate(cid, uid, toDate);
        List<PeriodDTO> listBeforeFromPeriod = erpMdModuleService.getBeforePeriodByDate(cid, uid, fromDate);
        List<PeriodDTO> listAllPeriod = erpMdModuleService.getAllPeriodDTO(cid, uid);
        Map<Long, PeriodDTO> listBeforeFromPeriodMap = listAllPeriod.stream().collect(Collectors.toMap(PeriodDTO::getId, Function.identity()));
        for (PeriodDTO periodBeforeTo : listBeforeToPeriod) {
            listPeriodIds.add(periodBeforeTo.getId());
        }
        var listAccVenHistoryBefore = repo.listTrialBalance(cid, listPeriodIds, accountIds, request.getVendorIds());
        List<VendorDTO> listVendor = erpMdModuleService.listVendor(cid, uid);
        if (!listAccVenHistoryBefore.isEmpty()) {
            listVendorIdsTemp.addAll(listAccVenHistoryBefore.stream().map(AccountVendorHistory::getVendorId).collect(Collectors.toSet()));
        } else {
            listVendorIdsTemp.addAll(listVendor.stream().map(VendorDTO::getId).collect(Collectors.toSet()));
        }
        Map<Long, List<OffSettingItemReportAp>> mapReportGroupAccountId = offsettingItemRepo.getListReport(cid, listVendorIdsTemp, new HashSet<>(accountIds), fromDate, toDate).stream().collect(Collectors.groupingBy(OffSettingItemReportAp::getAccountId));
        Map<String, AccountVendorHistory> lineFromAccountVendorMap = repo.findByCompanyIdAndAccountIdInAndPeriodIdAndVendorIdInAndStatus(
                        cid,
                        accountIds,
                        fromPeriodDTO.getId(),
                        vendorIds, Constants.ENTITY_ACTIVE)
                .stream()
                .collect(
                        Collectors.toMap(item -> ConstantsAccounting.genKeyAccount(item.getAccountId(), item.getVendorId()),
                                Function.identity())
                );
        // lấy các kỳ khác
        Map<String, List<AccountVendorHistory>> lineFromAccountVendorOthersMap = repo.findByCompanyIdAndAccountIdInAndPeriodIdInAndVendorIdInAndStatus(
                        cid,
                        accountIds,
                        listBeforeFromPeriod.stream().map(PeriodDTO::getId).collect(Collectors.toList()),
                        vendorIds, Constants.ENTITY_ACTIVE)
                .stream()
                .collect(
                        Collectors.groupingBy(item -> ConstantsAccounting.genKeyAccount(item.getAccountId(), item.getVendorId()))
                );
        for (Long accountLine : accountIds) {
            List<OffSettingItemReportAp> offSettingItemReportAps = mapReportGroupAccountId.get(accountLine);
            var level = 0;
            var sumDebitAmount = BigDecimal.ZERO;
            var sumCreditAmount = BigDecimal.ZERO;
            var sumOpenDebitAmount = BigDecimal.ZERO;
            var sumOpenCreditAmount = BigDecimal.ZERO;
            var sumCloseDebitAmount = BigDecimal.ZERO;
            var sumCloseCreditAmount = BigDecimal.ZERO;
            for (var vendorLine : listVendorIdsTemp) {
                var debitAmount = BigDecimal.ZERO;
                var creditAmount = BigDecimal.ZERO;
                var openDebitAmount = BigDecimal.ZERO;
                var openCreditAmount = BigDecimal.ZERO;
                APTrialBalanceReportDTO resultLine = new APTrialBalanceReportDTO();
                var key = ConstantsAccounting.genKeyAccount(accountLine, vendorLine);
                var sumAmount = BigDecimal.ZERO;
                AccountVendorHistory lineFromAccountVendorHistory = lineFromAccountVendorMap.get(key);
                if (lineFromAccountVendorHistory != null) {

                    if (lineFromAccountVendorHistory != null && !lineFromAccountVendorHistory.isNew()) {
                        sumAmount = lineFromAccountVendorHistory.getOpenDebitBalance().add(lineFromAccountVendorHistory.getOpenCreditBalance());
                    }
                } else {
                    List<AccountVendorHistory> accountHistories = lineFromAccountVendorOthersMap.get(key);
                    if (accountHistories != null && !accountHistories.isEmpty()) {
                        Comparator<AccountVendorHistory> comParseAccount = (f1, f2) -> {
                            PeriodDTO periodDTO1 = listBeforeFromPeriodMap.get(f1.getPeriodId());
                            PeriodDTO periodDTO2 = listBeforeFromPeriodMap.get(f2.getPeriodId());
                            return periodDTO1.getStartDate().compareTo(periodDTO2.getStartDate());
                        };
                        accountHistories.sort(comParseAccount);
                        lineFromAccountVendorHistory = accountHistories.stream().reduce((first, second) -> second).get();
                        if (!lineFromAccountVendorHistory.isNew()) {
                            sumAmount = lineFromAccountVendorHistory.getEndBalance();
                        }
                    }
                }
                if (sumAmount.compareTo(BigDecimal.ZERO) < 0) {
                    openCreditAmount = sumAmount;
                    sumOpenCreditAmount = sumOpenCreditAmount.add(sumAmount);
                } else {
                    openDebitAmount = sumAmount;
                    sumOpenDebitAmount = sumOpenDebitAmount.add(sumAmount);
                }
                if (offSettingItemReportAps != null) {
                    if (debitAmount.compareTo(BigDecimal.ZERO) != 0 || creditAmount.compareTo(BigDecimal.ZERO) != 0
                            || openDebitAmount.compareTo(BigDecimal.ZERO) != 0 || openCreditAmount.compareTo(BigDecimal.ZERO) != 0
                    ) {
                        level++;
                        resultLine.setDebitAmount(debitAmount);
                        resultLine.setAccountId(accountLine);
                        resultLine.setCreditAmount(creditAmount);
                        resultLine.setOpenDebitAmount(openDebitAmount);
                        resultLine.setOpenCreditAmount(openCreditAmount);
                        resultLine.setVendorId(vendorLine);
                        resultLine.setLevel(level);
                        BigDecimal debitAmountLastMonth = openCreditAmount.add(openDebitAmount).subtract(creditAmount).add(debitAmount);
                        if (debitAmountLastMonth.compareTo(BigDecimal.ZERO) > 0) {
                            resultLine.setCloseDebitAmount(debitAmountLastMonth);
                            sumCloseDebitAmount = sumCloseDebitAmount.add(debitAmountLastMonth);
                        } else {
                            resultLine.setCloseCreditAmount(debitAmountLastMonth);
                            sumCloseCreditAmount = sumCloseCreditAmount.add(debitAmountLastMonth);
                        }
                        sumCreditAmount = sumCreditAmount.add(creditAmount);
                        sumDebitAmount = sumDebitAmount.add(debitAmount);

                        result.add(resultLine);
                    }
                } else {
                    if (debitAmount.compareTo(BigDecimal.ZERO) != 0
                            || creditAmount.compareTo(BigDecimal.ZERO) != 0
                            || openDebitAmount.compareTo(BigDecimal.ZERO) != 0 || openCreditAmount.compareTo(BigDecimal.ZERO) != 0
                    ) {
                        level++;
                        resultLine.setDebitAmount(debitAmount);
                        resultLine.setAccountId(accountLine);
                        resultLine.setCreditAmount(creditAmount);
                        resultLine.setOpenDebitAmount(openDebitAmount);
                        resultLine.setOpenCreditAmount(openCreditAmount);
                        resultLine.setVendorId(vendorLine);
                        resultLine.setLevel(level);

                        sumCreditAmount = sumCreditAmount.add(creditAmount);
                        sumDebitAmount = sumDebitAmount.add(debitAmount);

                        BigDecimal debitAmountLastMonth = openCreditAmount.add(openDebitAmount).subtract(creditAmount).add(debitAmount);
                        if (debitAmountLastMonth.compareTo(BigDecimal.ZERO) > 0) {
                            resultLine.setCloseDebitAmount(debitAmountLastMonth);
                            sumCloseDebitAmount = sumCloseDebitAmount.add(debitAmountLastMonth);
                        } else {
                            resultLine.setCloseCreditAmount(debitAmountLastMonth);
                            sumCloseCreditAmount = sumCloseCreditAmount.add(debitAmountLastMonth);
                        }
                        result.add(resultLine);
                    }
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

    public List<APTrialBalanceReportDTO> listTrialBalanceV2(Long cid, String uid, String vendorIds, String accountIds, Instant fromDate, Instant toDate) {
        return listTrialBalanceV2(cid, uid, vendorIds, accountIds, fromDate, toDate, null);
    }

    public List<APTrialBalanceReportDTO> listTrialBalanceV2(Long cid, String uid, String vendorIds, String accountIds, Instant fromDate, Instant toDate, Long sobId) {
        List<APTrialBalanceReportDTO> result = new ArrayList<>();
        Instant toDateFilter = DateTimeUtils.getLastDayOfMonth(toDate);
        var listVendorIds = new ArrayList<Long>();
        var listVendorIdsTemp = new HashSet<Long>();
        var listAccountIds = new ArrayList<Long>();
        var listPeriodIds = new ArrayList<Long>();
        var listBetweenPeriodIds = new ArrayList<Long>();
        var listBetweenFiscalYearIds = new ArrayList<Long>();
        if (vendorIds != null && !vendorIds.isBlank()) {
            for (String vendor : vendorIds.split(",")) {
                String trimmed = vendor.trim();
                if (!trimmed.isEmpty()) {
                    listVendorIds.add(Long.parseLong(trimmed));
                }
            }
        }
        if (listVendorIds.isEmpty()) {
            listVendorIds.add(0L);
        }
        if (accountIds != null && !accountIds.isBlank()) {
            for (String account : accountIds.split(",")) {
                String trimmed = account.trim();
                if (!trimmed.isEmpty()) {
                    listAccountIds.add(Long.parseLong(trimmed));
                }
            }
        }

        // Lọc danh sách tài khoản theo Sổ kế toán (sobId) giống báo cáo GL: mỗi SOB ứng với 1 hệ thống tài khoản riêng
        if (sobId != null) {
            List<ErpAccountDTO> sobAccounts = erpMdModuleService.listAccountBySobId(cid, uid, sobId);
            if (sobAccounts == null || sobAccounts.isEmpty()) {
                throw new BusinessException(Constants.ValidationCode.invalid_account_id);
            }
            Set<Long> sobAccountIdSet = sobAccounts.stream()
                    .map(ErpAccountDTO::getId)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toCollection(LinkedHashSet::new));
            boolean wildcardAccount = listAccountIds.isEmpty() || listAccountIds.contains(0L);
            if (wildcardAccount) {
                listAccountIds = sobAccounts.stream()
                        .filter(a -> a.getId() != null && Objects.equals(3, a.getReconAccountType()))
                        .map(ErpAccountDTO::getId)
                        .distinct()
                        .collect(Collectors.toCollection(ArrayList::new));
            } else {
                listAccountIds = listAccountIds.stream()
                        .filter(sobAccountIdSet::contains)
                        .distinct()
                        .collect(Collectors.toCollection(ArrayList::new));
            }
        }
        if (listAccountIds.isEmpty()) {
            throw new BusinessException(Constants.ValidationCode.invalid_account_id);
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

        var listAllPeriod = erpMdModuleService.getAllPeriodDTO(cid, uid);
        Map<Long, PeriodDTO> listBeforeFromPeriodMap = listAllPeriod.stream().collect(Collectors.toMap(PeriodDTO::getId, Function.identity()));

        for (var periodBeforeTo : listBeforeToPeriod) {
            listPeriodIds.add(periodBeforeTo.getId());
        }

        if (fromPeriodDTO.getId() != null) {
            listBetweenPeriodIds.add(fromPeriodDTO.getId());
            listBetweenFiscalYearIds.add(fromPeriodDTO.getFiscalYearId());
        }
        for (var periodBetween : betweenPeriodDTO) {
            listBetweenPeriodIds.add(periodBetween.getId());
            listBetweenFiscalYearIds.add(periodBetween.getFiscalYearId());
        }
        if (toPeriodDTO.getId() != null) {
            listBetweenPeriodIds.add(toPeriodDTO.getId());
            listBetweenFiscalYearIds.add(toPeriodDTO.getFiscalYearId());
        }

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

        var listReport = offsettingItemRepo.getListReport(cid, listVendorIdsTemp, new HashSet<>(listAccountIds), fromDate, toDateFilter);
        List<Instant> docDates = listReport.stream().map(OffSettingItemReportAp::getDocumentDate).distinct().sorted().toList();
        Set<Long> referenceItemIds = new HashSet<>();

        for (OffSettingItemReportAp offSettingItemReportAp : listReport) {
            referenceItemIds.add(offSettingItemReportAp.getReferenceCreditId());
            referenceItemIds.add(offSettingItemReportAp.getReferenceDebitId());
        }

        List<ApTransDetails> apTransDetails = apTransDetailsRepo.getByReport(cid, listAccountIds, docDates);
        Map<Long, ApTransDetails> apTransDetailsMap = apTransDetails.stream().collect(Collectors.toMap(ApTransDetails::getId, Function.identity()));

        List<GlTransDetails> glTransDetailsList = glTransDetailsRepo.findAllByCompanyIdAndStatusAndReferenceItemIdInOrIdIn(cid, Constants.ENTITY_ACTIVE, referenceItemIds, referenceItemIds);
        Map<Long, GlTransDetails> glTransDetailsMap = glTransDetailsList.stream().collect(Collectors.toMap(GlTransDetails::getId, Function.identity()));

        // Map số tiền CÓ DẤU của dòng AP nguồn — dùng để cộng dồn creditAmount/debitAmount (phát sinh
        // trong kỳ) đúng dấu thay vì luôn cộng magnitude dương của getLocalAmount() như trước, khiến
        // chứng từ "hạch toán âm" (đáng lẽ phải TRỪ khỏi số dư) lại bị cộng dội vào closeCreditAmount/
        // closeDebitAmount — mirror ApTransHeaderService.trialBalanceReport/signedApAmount().
        Map<String, BigDecimal> apSignedAmountMap = apTransDetailsRepo.getSignedAmountsByReport(cid, listAccountIds, docDates)
                .stream()
                .collect(Collectors.toMap(ApSignedAmountDTO::key, ApSignedAmountDTO::getLocalAmount, (a, b) -> a));

        Map<Long, Map<Integer, GlTransDetails>> mapRefItemIdAndRecordType =
                GlSignedAmountResolver.buildRefItemIdRecordTypeMap(glTransDetailsList);

        Map<Long, List<OffSettingItemReportAp>> listReportGroupAccountId = listReport.stream().collect(Collectors.groupingBy(OffSettingItemReportAp::getAccountId));


        Map<String, AccountVendorHistory> lineFromAccountVendorMap = repo.findByCompanyIdAndAccountIdInAndPeriodIdAndVendorIdInAndStatus(
                        cid,
                        listAccountIds.stream().collect(Collectors.toList()),
                        fromPeriodDTO.getId(),
                        listVendorIds.stream().collect(Collectors.toList()), Constants.ENTITY_ACTIVE)
                .stream()
                .collect(
                        Collectors.toMap(item -> ConstantsAccounting.genKeyAccount(item.getAccountId(), item.getVendorId()),
                                Function.identity())
                );

        // lấy các kỳ khác
        Map<String, List<AccountVendorHistory>> lineFromAccountVendorOthersMap = repo.findByCompanyIdAndAccountIdInAndPeriodIdInAndVendorIdInAndStatus(
                        cid,
                        listAccountIds,
                        listBeforeFromPeriod.stream().map(PeriodDTO::getId).collect(Collectors.toList()),
                        listVendorIds.stream().collect(Collectors.toList()), Constants.ENTITY_ACTIVE)
                .stream()
                .collect(
                        Collectors.groupingBy(item -> ConstantsAccounting.genKeyAccount(item.getAccountId(), item.getVendorId()))
                );

        for (var accountLine : listAccountIds) {
            List<OffSettingItemReportAp> offSettingItemReportAps = listReportGroupAccountId.get(accountLine);
            var level = 0;
            var sumDebitAmount = BigDecimal.ZERO;
            var sumCreditAmount = BigDecimal.ZERO;
            var sumOpenDebitAmount = BigDecimal.ZERO;
            var sumOpenCreditAmount = BigDecimal.ZERO;
            var sumCloseDebitAmount = BigDecimal.ZERO;
            var sumCloseCreditAmount = BigDecimal.ZERO;
            for (var vendorLine : listVendorIdsTemp) {
                var debitAmount = BigDecimal.ZERO;
                var creditAmount = BigDecimal.ZERO;
                var openDebitAmount = BigDecimal.ZERO;
                var openCreditAmount = BigDecimal.ZERO;
                var closeDebitAmount = BigDecimal.ZERO;
                var closeCreditAmount = BigDecimal.ZERO;

                APTrialBalanceReportDTO resultLine = new APTrialBalanceReportDTO();

                var key = ConstantsAccounting.genKeyAccount(accountLine, vendorLine);
                var lineFromAccountVendorHistory = new AccountVendorHistory();

                var sumAmount = BigDecimal.ZERO;

                if (!lineFromAccountVendorMap.containsKey(key)) {
                    if (lineFromAccountVendorOthersMap.containsKey(key)) {
                        List<AccountVendorHistory> accountHistories = lineFromAccountVendorOthersMap.get(key);

                        if (accountHistories != null && !accountHistories.isEmpty()) {
                            Comparator<AccountVendorHistory> comParseAccount = (f1, f2) -> {
                                PeriodDTO periodDTO1 = listBeforeFromPeriodMap.get(f1.getPeriodId());
                                PeriodDTO periodDTO2 = listBeforeFromPeriodMap.get(f2.getPeriodId());
                                return periodDTO1.getStartDate().compareTo(periodDTO2.getStartDate());
                            };

                            accountHistories.sort(comParseAccount);

                            lineFromAccountVendorHistory = accountHistories.stream().reduce((first, second) -> second).get();

                            if (lineFromAccountVendorHistory != null && !lineFromAccountVendorHistory.isNew()) {
                                sumAmount = lineFromAccountVendorHistory.getEndBalance();
                            }
                        }
                    }
                } else {
                    lineFromAccountVendorHistory = lineFromAccountVendorMap.get(key);
                    if (lineFromAccountVendorHistory != null && !lineFromAccountVendorHistory.isNew()) {
                        sumAmount = lineFromAccountVendorHistory.getOpenDebitBalance().add(lineFromAccountVendorHistory.getOpenCreditBalance());
                    }
                }

                // openCreditAmount giữ giá trị CÓ DẤU (âm) để tính số dư cuối kỳ bên dưới; chỉ trả ra
                // magnitude dương ở cột Có — mirror ApTransHeaderService#trialBalanceDetailReportV2.
                if (sumAmount.compareTo(BigDecimal.ZERO) < 0) {
                    openCreditAmount = sumAmount;
                    sumOpenCreditAmount = sumOpenCreditAmount.add(sumAmount.abs());
                } else {
                    openDebitAmount = sumAmount;
                    sumOpenDebitAmount = sumOpenDebitAmount.add(sumAmount);
                }

//                BigDecimal closeAmount = openCreditAmount.abs().subtract(openDebitAmount);

                if (offSettingItemReportAps != null) {
//                    boolean checkExistVendor = false;
                    for (OffSettingItemReportAp offSettingItemReportAp : offSettingItemReportAps) {
                        if (Objects.equals(offSettingItemReportAp.getVendorId(), vendorLine)) {

                            Long idTransApDebit = glTransDetailsMap.containsKey(offSettingItemReportAp.getReferenceDebitId()) ? glTransDetailsMap.get(offSettingItemReportAp.getReferenceDebitId()).getReferenceItemId() : null;
                            Long vendorDebit = idTransApDebit != null && apTransDetailsMap.containsKey(idTransApDebit) ? apTransDetailsMap.get(idTransApDebit).getVendorId() : null;

                            Long idTransApCredit = glTransDetailsMap.containsKey(offSettingItemReportAp.getReferenceCreditId()) ? glTransDetailsMap.get(offSettingItemReportAp.getReferenceCreditId()).getReferenceItemId() : null;
                            Long vendorCredit = idTransApCredit != null && apTransDetailsMap.containsKey(idTransApCredit) ? apTransDetailsMap.get(idTransApCredit).getVendorId() : null;

                            if (isReportTrialBalance(offSettingItemReportAp, accountLine, vendorDebit, vendorCredit)) {
//                                checkExistVendor = true;
                                Long debitAcct = offSettingItemReportAp.getDebitAcct();
                                Long creditAcct = offSettingItemReportAp.getCreditAcct();
                                BigDecimal localAmount = offSettingItemReportAp.getLocalAmount();

                                // Cộng dồn magnitude CÓ DẤU thật (không phải luôn cộng abs() như trước) —
                                // chứng từ "hạch toán âm" phải TRỪ khỏi creditAmount/debitAmount, nếu không
                                // closeCreditAmount/closeDebitAmount sẽ lệch khỏi số dư thực tế. Xem
                                // signedApAmount().
                                if (!Objects.equals(debitAcct, creditAcct)) {
                                    if (Objects.equals(creditAcct, accountLine)) {
                                        creditAmount = creditAmount.add(signedApAmount(apSignedAmountMap, mapRefItemIdAndRecordType, glTransDetailsMap,
                                                offSettingItemReportAp.getDocumentNumber(), accountLine, Constants.TRANSACTION_RECORD_TYPE_CREDIT,
                                                offSettingItemReportAp.getReferenceCreditId(), localAmount));
                                    } else if (Objects.equals(debitAcct, accountLine)) {
                                        debitAmount = debitAmount.add(signedApAmount(apSignedAmountMap, mapRefItemIdAndRecordType, glTransDetailsMap,
                                                offSettingItemReportAp.getDocumentNumber(), accountLine, Constants.TRANSACTION_RECORD_TYPE_DEBIT,
                                                offSettingItemReportAp.getReferenceDebitId(), localAmount));
                                    }
                                } else {
                                    if (vendorCredit != null && Objects.equals(creditAcct, accountLine) && vendorCredit.equals(offSettingItemReportAp.getVendorId())) {

                                        creditAmount = creditAmount.add(signedApAmount(apSignedAmountMap, mapRefItemIdAndRecordType, glTransDetailsMap,
                                                offSettingItemReportAp.getDocumentNumber(), accountLine, Constants.TRANSACTION_RECORD_TYPE_CREDIT,
                                                offSettingItemReportAp.getReferenceCreditId(), offSettingItemReportAp.getLocalAmount()));
                                    } else if (vendorDebit != null && Objects.equals(debitAcct, accountLine) && vendorDebit.equals(offSettingItemReportAp.getVendorId())) {
                                        debitAmount = debitAmount.add(signedApAmount(apSignedAmountMap, mapRefItemIdAndRecordType, glTransDetailsMap,
                                                offSettingItemReportAp.getDocumentNumber(), accountLine, Constants.TRANSACTION_RECORD_TYPE_DEBIT,
                                                offSettingItemReportAp.getReferenceDebitId(), offSettingItemReportAp.getLocalAmount()));
                                    }
                                }

//                                BigDecimal totalClose = closeAmount.add(creditAmount).subtract(debitAmount);

//                                if (totalClose.compareTo(BigDecimal.ZERO) < 0) {
//                                    closeDebitAmount = totalClose.abs();
//                                } else {
//                                    closeCreditAmount = totalClose;
//                                }

                            }
                        }
                    }

//                    if(!checkExistVendor) {
//                        if (closeAmount.compareTo(BigDecimal.ZERO) < 0) {
//                            closeDebitAmount = closeAmount.abs();
//                        } else {
//                            closeCreditAmount = closeAmount;
//                        }
//                    }

                    if (debitAmount.compareTo(BigDecimal.ZERO) != 0 || creditAmount.compareTo(BigDecimal.ZERO) != 0
                            || openDebitAmount.compareTo(BigDecimal.ZERO) != 0 || openCreditAmount.compareTo(BigDecimal.ZERO) != 0
                    ) {
                        level++;
                        resultLine.setDebitAmount(debitAmount);
                        resultLine.setAccountId(accountLine);
                        resultLine.setCreditAmount(creditAmount);
                        resultLine.setOpenDebitAmount(openDebitAmount);
                        resultLine.setOpenCreditAmount(openCreditAmount.abs());
                        resultLine.setVendorId(vendorLine);
                        resultLine.setLevel(level);
//                        resultLine.setCloseCreditAmount(closeCreditAmount);
//                        resultLine.setCloseDebitAmount(closeDebitAmount);

                        BigDecimal debitAmountLastMonth = openCreditAmount.add(openDebitAmount).subtract(creditAmount).add(debitAmount);
                        if (debitAmountLastMonth.compareTo(BigDecimal.ZERO) > 0) {
                            resultLine.setCloseDebitAmount(debitAmountLastMonth);
                            sumCloseDebitAmount = sumCloseDebitAmount.add(debitAmountLastMonth);
                        } else {
                            resultLine.setCloseCreditAmount(debitAmountLastMonth.abs());
                            sumCloseCreditAmount = sumCloseCreditAmount.add(debitAmountLastMonth.abs());
                        }

                        sumCreditAmount = sumCreditAmount.add(creditAmount);
                        sumDebitAmount = sumDebitAmount.add(debitAmount);

                        result.add(resultLine);
                    }
                } else {
//                    BigDecimal totalClose = openCreditAmount.abs().subtract(openDebitAmount).add(creditAmount).subtract(debitAmount);
//
//                    if (totalClose.compareTo(BigDecimal.ZERO) < 0) {
//                        closeDebitAmount = totalClose.abs();
//                    } else {
//                        closeCreditAmount = totalClose;
//                    }

                    if (debitAmount.compareTo(BigDecimal.ZERO) != 0
                            || creditAmount.compareTo(BigDecimal.ZERO) != 0
                            || openDebitAmount.compareTo(BigDecimal.ZERO) != 0 || openCreditAmount.compareTo(BigDecimal.ZERO) != 0
                    ) {
                        level++;
                        resultLine.setDebitAmount(debitAmount);
                        resultLine.setAccountId(accountLine);
                        resultLine.setCreditAmount(creditAmount);
                        resultLine.setOpenDebitAmount(openDebitAmount);
                        resultLine.setOpenCreditAmount(openCreditAmount.abs());
//                        resultLine.setCloseCreditAmount(closeCreditAmount);
//                        resultLine.setCloseDebitAmount(closeDebitAmount);
                        resultLine.setVendorId(vendorLine);
                        resultLine.setLevel(level);

                        sumCreditAmount = sumCreditAmount.add(creditAmount);
                        sumDebitAmount = sumDebitAmount.add(debitAmount);

                        BigDecimal debitAmountLastMonth = openCreditAmount.add(openDebitAmount).subtract(creditAmount).add(debitAmount);
                        if (debitAmountLastMonth.compareTo(BigDecimal.ZERO) > 0) {
                            resultLine.setCloseDebitAmount(debitAmountLastMonth);
                            sumCloseDebitAmount = sumCloseDebitAmount.add(debitAmountLastMonth);
                        } else {
                            resultLine.setCloseCreditAmount(debitAmountLastMonth.abs());
                            sumCloseCreditAmount = sumCloseCreditAmount.add(debitAmountLastMonth.abs());
                        }

                        result.add(resultLine);
                    }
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

    /**
     * Trả về số tiền CÓ DẤU thực sự của 1 dòng report, ưu tiên lấy từ ApTransDetails nguồn
     * (documentNumber+accountId+recordType); nếu bút toán không xuất phát từ AP (GL thuần) thì
     * fallback tra GlTransDetails — mirror ApTransHeaderService.resolveApOrGlSignedAmount().
     */
    private BigDecimal resolveApOrGlSignedAmount(Map<String, BigDecimal> apSignedAmountMap,
                                                 Map<Long, Map<Integer, GlTransDetails>> mapRefItemIdAndRecordType,
                                                 Map<Long, GlTransDetails> glTransDetailsMap,
                                                 String documentNumber, Long accountId, Integer recordType,
                                                 Long glDetailIdFallback) {
        String key = documentNumber + "|" + accountId + "|" + recordType;
        BigDecimal fromAp = apSignedAmountMap.get(key);
        if (fromAp != null) {
            return fromAp;
        }
        return GlSignedAmountResolver.resolveSignedAmount(mapRefItemIdAndRecordType, glTransDetailsMap, glDetailIdFallback, recordType, null);
    }

    /**
     * Trả về magnitude (dương) hoặc -magnitude (âm, nếu chứng từ bị "hạch toán âm" — dấu ngược quy
     * ước Nợ/Có bình thường) — mirror ApTransHeaderService.signedApAmount(). Không tra được dấu thật
     * (null) thì fallback giữ nguyên abs() như hành vi cũ (an toàn hơn giả định sai dấu).
     */
    private BigDecimal signedApAmount(Map<String, BigDecimal> apSignedAmountMap,
                                      Map<Long, Map<Integer, GlTransDetails>> mapRefItemIdAndRecordType,
                                      Map<Long, GlTransDetails> glTransDetailsMap,
                                      String documentNumber, Long accountId, Integer recordType, Long referenceIdFallback,
                                      BigDecimal magnitudeFallback) {
        BigDecimal signed = resolveApOrGlSignedAmount(apSignedAmountMap, mapRefItemIdAndRecordType, glTransDetailsMap, documentNumber, accountId, recordType, referenceIdFallback);
        BigDecimal magnitude = magnitudeFallback == null ? BigDecimal.ZERO : magnitudeFallback.abs();
        if (signed == null) {
            return magnitude;
        }
        boolean reversed = Constants.TRANSACTION_RECORD_TYPE_CREDIT.equals(recordType)
                ? signed.signum() > 0
                : signed.signum() < 0;
        return reversed ? magnitude.negate() : magnitude;
    }

    private Boolean isReportTrialBalance(OffSettingItemReportAp item, Long accountLine, Long vendorDebit, Long vendorCredit) {
        Long debitAcc = item.getDebitAcct();
        Long creditAcc = item.getCreditAcct();
        if (!Objects.equals(debitAcc, creditAcc)) {
            return Objects.equals(debitAcc, accountLine) || Objects.equals(creditAcc, accountLine);
        }
        if (Objects.equals(debitAcc, accountLine)) {
            if (vendorDebit != null && vendorCredit != null) {
                return !vendorDebit.equals(vendorCredit);
            }
            if (vendorCredit != null) {
                return true;
            }
        }
        return false;
    }

    /**
     * Full reconciliation of AccountVendorHistory (AP) against the current ApTransHeader/ApTransDetails
     * data. Unlike {@link #reUpdateAccountVendorHistory}, this scans ALL periods for the given
     * account/vendor scope (not just periods that still have matching source rows), so it correctly
     * finds and cleans up orphaned rows left over from a since-corrected periodId. Runs strictly within cid.
     *
     * @param accountIds empty/null = all AP recon accounts
     * @param vendorIds  empty/null = all vendors
     * @param dryRun     when true (default), computes and returns the diff without writing to the DB
     */
    public HistoryReconcileResultDTO rebuildAccountVendorHistory(Long cid, String uid, List<Long> accountIds, List<Long> vendorIds, Boolean dryRun) {

        boolean isDryRun = dryRun == null || dryRun;

        List<Long> scopeAccountIds = orWildcard(accountIds);
        List<Long> scopeVendorIds = orWildcard(vendorIds);

        var listAccountVendor = erpMdModuleService.listByReconAccountType(cid, uid, Constants.RECON_ACCOUNT_TYPE.vendor.v());
        if (scopeAccountIds.get(0) == 0L) {
            scopeAccountIds = new ArrayList<>(listAccountVendor.stream().map(ErpAccountDTO::getId).collect(Collectors.toList()));
            if (scopeAccountIds.isEmpty()) {
                scopeAccountIds.add(0L);
            }
        } else {
            scopeAccountIds.removeIf(accountId -> listAccountVendor.stream().noneMatch(account -> account.getId().equals(accountId)));
        }

        List<ApUpdateAccountHistoryDTO> rawItems = apTransHeaderRepo.listByApUpdateHistory(scopeVendorIds, Collections.singletonList(0L), scopeAccountIds);

        Map<ApKey, BigDecimal[]> correctMap = new HashMap<>();
        for (ApUpdateAccountHistoryDTO item : rawItems) {
            if (!cid.equals(item.getCompanyId())) {
                continue;
            }
            ApKey key = new ApKey(item.getAccountId(), item.getVendorItemId(), item.getPeriodId());
            BigDecimal[] amounts = correctMap.computeIfAbsent(key, k -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
            if (Constants.TRANSACTION_RECORD_TYPE_DEBIT.equals(item.getRecordType())) {
                amounts[0] = amounts[0].add(item.getLocalAmount());
            } else {
                amounts[1] = amounts[1].add(item.getLocalAmount());
            }
        }

        List<AccountVendorHistory> existingRows = repo.findAllForReconcile(cid, scopeAccountIds, scopeVendorIds, Constants.ENTITY_ACTIVE);
        Map<ApKey, AccountVendorHistory> existingMap = new HashMap<>();
        for (AccountVendorHistory row : existingRows) {
            existingMap.put(new ApKey(row.getAccountId(), row.getVendorId(), row.getPeriodId()), row);
        }

        Set<ApKey> allKeys = new HashSet<>();
        allKeys.addAll(correctMap.keySet());
        allKeys.addAll(existingMap.keySet());

        List<HistoryReconcileChangeDTO> changes = new ArrayList<>();
        List<AccountVendorHistory> toDelete = new ArrayList<>();
        Map<ApAccountVendorKey, List<ApChainRow>> survivorsByAccountVendor = new HashMap<>();
        int created = 0, updated = 0, deleted = 0, unchanged = 0;

        for (ApKey key : allKeys) {
            Long accountId = key.accountId();
            Long vendorId = key.vendorId();
            Long periodId = key.periodId();
            BigDecimal[] correctAmounts = correctMap.get(key);
            AccountVendorHistory existing = existingMap.get(key);

            if (correctAmounts == null) {
                deleted++;
                changes.add(HistoryReconcileChangeDTO.builder()
                        .action("DELETE")
                        .accountId(accountId)
                        .subKeyId(vendorId)
                        .periodId(periodId)
                        .before(balanceMap(existing.getDebitAmount(), existing.getCreditAmount()))
                        .build());
                toDelete.add(existing);
                continue;
            }

            ApChainRow row = new ApChainRow();
            row.accountId = accountId;
            row.vendorId = vendorId;
            row.periodId = periodId;
            row.debit = correctAmounts[0];
            row.credit = correctAmounts[1];
            row.entity = existing;

            if (existing == null) {
                created++;
                changes.add(HistoryReconcileChangeDTO.builder()
                        .action("CREATE")
                        .accountId(accountId)
                        .subKeyId(vendorId)
                        .periodId(periodId)
                        .after(balanceMap(row.debit, row.credit))
                        .build());
            } else if (existing.getDebitAmount().compareTo(row.debit) != 0 || existing.getCreditAmount().compareTo(row.credit) != 0) {
                updated++;
                changes.add(HistoryReconcileChangeDTO.builder()
                        .action("UPDATE")
                        .accountId(accountId)
                        .subKeyId(vendorId)
                        .periodId(periodId)
                        .before(balanceMap(existing.getDebitAmount(), existing.getCreditAmount()))
                        .after(balanceMap(row.debit, row.credit))
                        .build());
            } else {
                unchanged++;
            }

            survivorsByAccountVendor.computeIfAbsent(new ApAccountVendorKey(accountId, vendorId), k -> new ArrayList<>()).add(row);
        }

        if (!survivorsByAccountVendor.isEmpty()) {
            Map<Long, Integer> periodOrder = buildPeriodOrder(erpMdModuleService.getAllPeriodDTO(cid, uid));
            for (List<ApChainRow> rows : survivorsByAccountVendor.values()) {
                rows.sort(Comparator.comparing(r -> periodOrder.getOrDefault(r.periodId, Integer.MAX_VALUE)));
                ApChainRow prev = null;
                for (ApChainRow row : rows) {
                    if (prev == null || prev.endBalance.compareTo(BigDecimal.ZERO) == 0) {
                        row.openDebit = BigDecimal.ZERO;
                        row.openCredit = BigDecimal.ZERO;
                    } else if (prev.endBalance.compareTo(BigDecimal.ZERO) > 0) {
                        row.openDebit = prev.endBalance;
                        row.openCredit = BigDecimal.ZERO;
                    } else {
                        row.openCredit = prev.endBalance;
                        row.openDebit = BigDecimal.ZERO;
                    }
                    row.endBalance = row.openDebit.add(row.openCredit).add(row.debit).add(row.credit);
                    prev = row;
                }
            }
        }

        if (!isDryRun) {
            // Serialize against concurrent create() calls on the same (account, vendor) keys before writing.
            // Acquire in a stable ascending order to avoid deadlocking against another concurrent rebuild/create().
            survivorsByAccountVendor.keySet().stream()
                    .sorted(Comparator.comparing(ApAccountVendorKey::accountId, Comparator.nullsFirst(Comparator.naturalOrder()))
                            .thenComparing(ApAccountVendorKey::vendorId, Comparator.nullsFirst(Comparator.naturalOrder())))
                    .forEach(k -> accountHistoryLockService.acquire(accountHistoryLockService.vendorKey(cid, k.accountId(), k.vendorId())));
            toDelete.forEach(d -> accountHistoryLockService.acquire(accountHistoryLockService.vendorKey(cid, d.getAccountId(), d.getVendorId())));

            for (AccountVendorHistory del : toDelete) {
                del.setStatus(Constants.ENTITY_INACTIVE);
                del.setUpdateBy(uid);
            }
            if (!toDelete.isEmpty()) repo.saveAll(toDelete);

            List<AccountVendorHistory> toSave = new ArrayList<>();
            for (List<ApChainRow> rows : survivorsByAccountVendor.values()) {
                for (ApChainRow row : rows) {
                    AccountVendorHistory entity = row.entity;
                    if (entity == null) {
                        entity = new AccountVendorHistory();
                        entity.setCompanyId(cid);
                        entity.setCreateBy(uid);
                        entity.setAccountId(row.accountId);
                        entity.setVendorId(row.vendorId);
                        entity.setPeriodId(row.periodId);
                        entity.setStatus(Constants.ENTITY_ACTIVE);
                    }
                    entity.setDebitAmount(row.debit);
                    entity.setCreditAmount(row.credit);
                    entity.setOpenDebitBalance(row.openDebit);
                    entity.setOpenCreditBalance(row.openCredit);
                    entity.setEndBalance(row.endBalance);
                    entity.setUpdateBy(uid);
                    toSave.add(entity);
                }
            }
            if (!toSave.isEmpty()) repo.saveAll(toSave);

            // Rebuild luôn số dư theo loại tiền cho cùng phạm vi
            partnerCurrencyHistoryService.rebuild(cid, uid, AccountPartnerCurrencyHistory.PARTNER_TYPE_VENDOR, accountIds, vendorIds, false);
        }

        return HistoryReconcileResultDTO.builder()
                .companyId(cid)
                .dryRun(isDryRun)
                .groupsScanned(allKeys.size())
                .created(created)
                .updated(updated)
                .deleted(deleted)
                .unchanged(unchanged)
                .changes(changes)
                .build();
    }

    /** Null-safe composite key — never parsed back from a string, so a null vendorId can't blow up. */
    private record ApKey(Long accountId, Long vendorId, Long periodId) {
    }

    private record ApAccountVendorKey(Long accountId, Long vendorId) {
    }

    private static class ApChainRow {
        Long accountId;
        Long vendorId;
        Long periodId;
        BigDecimal debit;
        BigDecimal credit;
        BigDecimal openDebit = BigDecimal.ZERO;
        BigDecimal openCredit = BigDecimal.ZERO;
        BigDecimal endBalance = BigDecimal.ZERO;
        AccountVendorHistory entity;
    }

    private static Map<Long, Integer> buildPeriodOrder(List<PeriodDTO> periods) {
        List<PeriodDTO> sorted = new ArrayList<>(periods);
        sorted.sort(Comparator.comparing(PeriodDTO::getStartDate));
        Map<Long, Integer> order = new HashMap<>();
        for (int i = 0; i < sorted.size(); i++) {
            order.put(sorted.get(i).getId(), i);
        }
        return order;
    }

    private static Map<String, BigDecimal> balanceMap(BigDecimal debit, BigDecimal credit) {
        Map<String, BigDecimal> m = new LinkedHashMap<>();
        m.put("debitAmount", debit);
        m.put("creditAmount", credit);
        return m;
    }

    private static List<Long> orWildcard(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.singletonList(0L);
        }
        return ids;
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
            listAccountIds.addAll(listAccountVendor.stream().map(ErpAccountDTO::getId).collect(Collectors.toList()));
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

            partnerCurrencyHistoryScheduler.scheduleRefresh(apItem.getCompanyId(), apItem.getCreateBy(),
                    AccountPartnerCurrencyHistory.PARTNER_TYPE_VENDOR, apItem.getAccountId(), apItem.getVendorItemId());

            AccountVendorHistory exists = repo.findByCompanyIdAndAccountIdAndPeriodIdAndVendorIdAndStatus(
                    apItem.getCompanyId(),
                    apItem.getAccountId(),
                    apItem.getPeriodId(),
                    apItem.getVendorItemId(),
                    Constants.ENTITY_ACTIVE).orElse(null);

            if (exists == null) {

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
                        if (!lineAccountVendorHistory.isNew()) {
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

                    if (!accountVendorHistoryUpdate.isNew()) {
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
                                Constants.ENTITY_ACTIVE).orElse(null);
                        if (lineAccountVendorHistory != null) {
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

                    if (!accountVendorHistoryUpdate.isNew()) {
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
