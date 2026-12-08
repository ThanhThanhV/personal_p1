package com.xdp.erp.accounting.service;

import com.aspose.cells.PageOrientationType;
import com.aspose.cells.SaveFormat;
import com.xdp.erp.accounting.dto.ARTrialBalanceReportDTO;
import com.xdp.erp.accounting.dto.ArDebtReconciliationDTO;
import com.xdp.erp.accounting.dto.AccountCustomerHistoryDTO;
import com.xdp.erp.accounting.dto.ArUpdateAccountHistoryDTO;
import com.xdp.erp.accounting.dto.CustomerDTO;
import com.xdp.erp.accounting.dto.HistoryReconcileChangeDTO;
import com.xdp.erp.accounting.dto.HistoryReconcileResultDTO;
import com.xdp.erp.accounting.dto.trialBalance.ApSignedAmountDTO;
import com.xdp.erp.accounting.dto.trialBalance.OffSettingItemReportAr;
import com.xdp.erp.accounting.model.AccountCustomerHistory;
import com.xdp.erp.accounting.model.AccountPartnerCurrencyHistory;
import com.xdp.erp.accounting.model.ArTransDetails;
import com.xdp.erp.accounting.model.GlTransDetails;
import com.xdp.erp.accounting.process.ExcelAccountingProcessor;
import com.xdp.erp.accounting.process.ExcelHeader;
import com.xdp.erp.accounting.process.ExcelRow;
import com.xdp.erp.accounting.process.ExcelSheet;
import com.xdp.erp.accounting.repo.*;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.erp.accounting.utils.ConstantsAccounting;
import com.xdp.erp.accounting.utils.DateTimeUtils;
import com.xdp.erp.accounting.utils.GlSignedAmountResolver;
import com.xdp.erp.accounting.utils.VietnameseCurrencyWordsUtils;



import com.xdp.lib.exceptions.BusinessException;
import com.xdp.md.sdk.dto.erp.ErpAccountDTO;
import com.xdp.md.sdk.dto.erp.PeriodDTO;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.Instant;
import java.util.*;
import java.time.*;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;



@Service
@Transactional
public class AccountCustomerHistoryService {

    private final AccountCustomerHistoryRepo repo;

    private final ErpMdModuleService erpMdModuleService;

    private final ArTransHeaderRepo arTransHeaderRepo;

    private final ArTransDetailsRepo arTransDetailsRepo;

    private final OffsettingItemRepo offsettingItemRepo;

    private final GlTransDetailsRepo glTransDetailsRepo;

    private final AccountHistoryLockService accountHistoryLockService;

    private final PartnerCurrencyHistoryService partnerCurrencyHistoryService;

    private final PartnerCurrencyHistoryScheduler partnerCurrencyHistoryScheduler;

    public AccountCustomerHistoryService(AccountCustomerHistoryRepo repo, ErpMdModuleService erpMdModuleService, ArTransHeaderRepo arTransHeaderRepo, ArTransDetailsRepo arTransDetailsRepo, OffsettingItemRepo offsettingItemRepo, GlTransDetailsRepo glTransDetailsRepo, ImportTransactionGLService importTransactionGLService, AccountHistoryLockService accountHistoryLockService, PartnerCurrencyHistoryService partnerCurrencyHistoryService, PartnerCurrencyHistoryScheduler partnerCurrencyHistoryScheduler) {
        this.repo = repo;
        this.erpMdModuleService = erpMdModuleService;
        this.arTransHeaderRepo = arTransHeaderRepo;
        this.arTransDetailsRepo = arTransDetailsRepo;
        this.offsettingItemRepo = offsettingItemRepo;
        this.glTransDetailsRepo = glTransDetailsRepo;
        this.accountHistoryLockService = accountHistoryLockService;
        this.partnerCurrencyHistoryService = partnerCurrencyHistoryService;
        this.partnerCurrencyHistoryScheduler = partnerCurrencyHistoryScheduler;
    }

    /**
     * common validate
     **/
    public void valid(AccountCustomerHistoryDTO request) {

        if (request.getPeriodId() == null || request.getPeriodId() == 0l) {
            throw new BusinessException(Constants.ValidationCode.invalid_period_id);
        }
        if (request.getAccountId() == null || request.getAccountId() == 0l) {
            throw new BusinessException(Constants.ValidationCode.invalid_account_id);
        }
    }

    private long lockKey(Long cid, Long accountId, Long customerId) {
        return Objects.hash("account_customer_history", cid, accountId, customerId);
    }

    /**
     * create Account
     * cid : id of company update
     * uid: id of user update
     * request: payload update
     **/

    public AccountCustomerHistoryDTO create(Long cid, String uid, AccountCustomerHistoryDTO request) {
        valid(request);

        // Serialize concurrent create() calls for the same (cid, accountId, customerId) so the find-then-insert
        // below can't race across periods and create duplicate active history rows.
        repo.acquireLock(lockKey(cid, request.getAccountId(), request.getCustomerId()));

        // Tính lại số dư theo loại tiền (account_partner_currency_history) sau khi transaction commit
        partnerCurrencyHistoryScheduler.scheduleRefresh(cid, uid, AccountPartnerCurrencyHistory.PARTNER_TYPE_CUSTOMER,
                request.getAccountId(), request.getCustomerId());

        AccountCustomerHistory exists = repo.findByCompanyIdAndAccountIdAndPeriodIdAndCustomerIdAndStatus(cid, request.getAccountId(), request.getPeriodId(), request.getCustomerId(), Constants.ENTITY_ACTIVE).orElse(null);

        if (exists == null) {

            AccountCustomerHistory obj = AccountCustomerHistory.of(cid, uid, request);

            AccountCustomerHistory lastAccountCustomerHistory = new AccountCustomerHistory();

            var listBeforePeriod = erpMdModuleService.getBeforePeriod(cid, uid, request.getPeriodId());

            //sort Date desc in array
            listBeforePeriod.sort(Comparator.comparing(PeriodDTO::getStartDate).reversed());

            var periodDTO = erpMdModuleService.getPeriod(cid, uid, request.getPeriodId());

            for (var beforePeriod : listBeforePeriod) {
//                if (beforePeriod.getFiscalYearId().equals(periodDTO.getFiscalYearId()) && beforePeriod.getId().compareTo(periodDTO.getId()) != 0) {
                if (beforePeriod.getId().compareTo(periodDTO.getId()) != 0) {
                    var lineAccountCustomerHistory = repo.findByCompanyIdAndAccountIdAndPeriodIdAndCustomerIdAndStatus(cid, request.getAccountId(), beforePeriod.getId(), request.getCustomerId(), Constants.ENTITY_ACTIVE).orElse(null);
                    if (lineAccountCustomerHistory != null) {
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
                var accountCustomerHistoryUpdate = repo.findByCompanyIdAndAccountIdAndPeriodIdAndCustomerIdAndStatus(cid, request.getAccountId(), period.getId(), request.getCustomerId(), Constants.ENTITY_ACTIVE).orElse(null);

                if (accountCustomerHistoryUpdate != null) {
                    if (request.getDebitAmount() != BigDecimal.ZERO) {
                        accountCustomerHistoryUpdate.setOpenDebitBalance(accountCustomerHistoryUpdate.getOpenDebitBalance().add(request.getDebitAmount()));
                    } else if (request.getCreditAmount() != BigDecimal.ZERO) {
                        accountCustomerHistoryUpdate.setOpenCreditBalance(accountCustomerHistoryUpdate.getOpenCreditBalance().add(request.getCreditAmount()));
                    }
                    accountCustomerHistoryUpdate.setEndBalance(accountCustomerHistoryUpdate.getEndBalance().add(request.getCreditAmount()).add(request.getDebitAmount()));
                    repo.save(accountCustomerHistoryUpdate);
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
                var accountCustomerHistoryUpdate = repo.findByCompanyIdAndAccountIdAndPeriodIdAndCustomerIdAndStatus(cid, request.getAccountId(), period.getId(), request.getCustomerId(), Constants.ENTITY_ACTIVE).orElse(null);

                if (accountCustomerHistoryUpdate != null) {
                    if (request.getDebitAmount() != BigDecimal.ZERO) {
                        accountCustomerHistoryUpdate.setOpenDebitBalance(accountCustomerHistoryUpdate.getOpenDebitBalance().add(request.getDebitAmount()));
                    } else if (request.getCreditAmount() != BigDecimal.ZERO) {
                        accountCustomerHistoryUpdate.setOpenCreditBalance(accountCustomerHistoryUpdate.getOpenCreditBalance().add(request.getCreditAmount()));
                    }
                    accountCustomerHistoryUpdate.setEndBalance(accountCustomerHistoryUpdate.getEndBalance().add(request.getCreditAmount()).add(request.getDebitAmount()));
                    repo.save(accountCustomerHistoryUpdate);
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
        AccountCustomerHistory obj = repo.findByCompanyIdAndId(cid, id).orElseThrow(() -> new BusinessException(Constants.ValidationCode.data_not_found));
        obj.setStatus(Constants.ENTITY_INACTIVE);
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

        Instant date = Instant.now();

        var periodDTO = erpMdModuleService.getPeriodByDate(cid, uid, date);

        var listBeforePeriod = erpMdModuleService.getBeforePeriod(cid, uid, periodDTO.getId());
        //sort Date desc in array
        listBeforePeriod.sort(Comparator.comparing(PeriodDTO::getStartDate).reversed());

        for (var accountIdHistory : listAccountIds) {
            for (var period : listBeforePeriod) {
                var accountCustomerHistory = repo.findByCompanyIdAndAccountIdAndPeriodIdAndCustomerIdAndStatus(cid, accountIdHistory, period.getId(), customerId, Constants.ENTITY_ACTIVE).orElse(null);
                if (accountCustomerHistory != null) {
                    result.add(accountCustomerHistory.toDTO());
                    break;
                }
            }
        }

        return result;
    }

    public List<ARTrialBalanceReportDTO> listTrialBalance(Long cid, String uid, String customerIds, String accountIds, Instant fromDate, Instant toDate) {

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
                        var lineFromAccountCustomerHistory = repo.findByCompanyIdAndAccountIdAndPeriodIdAndCustomerIdAndStatus(cid, accountLine, beforeFromPeriod.getId(), customerLine, Constants.ENTITY_ACTIVE).orElse(null);
                        if (lineFromAccountCustomerHistory != null) {
                            lastFromAccountCustomerHistory = lineFromAccountCustomerHistory;
                            break;
                        }
                    }
                }
                for (var beforeToPeriod : listBeforeToPeriod) {
//                    if (toPeriodDTO.getId().compareTo(beforeToPeriod.getId()) != 0) {
                    var lineToAccountCustomerHistory = repo.findByCompanyIdAndAccountIdAndPeriodIdAndCustomerIdAndStatus(cid, accountLine, beforeToPeriod.getId(), customerLine, Constants.ENTITY_ACTIVE).orElse(null);
                    if (lineToAccountCustomerHistory != null) {
                        lastToAccountCustomerHistory = lineToAccountCustomerHistory;
                        break;
                    }
//                }
                }
                ARTrialBalanceReportDTO resultLine = new ARTrialBalanceReportDTO();
                var debitAmount = BigDecimal.ZERO;
                var creditAmount = BigDecimal.ZERO;

                if (!lastFromAccountCustomerHistory.isNew()) {
                    if (lastFromAccountCustomerHistory.getEndBalance().compareTo(BigDecimal.ZERO) == 1) {
                        resultLine.setOpenDebitAmount(lastFromAccountCustomerHistory.getEndBalance());
                        sumOpenDebitAmount = sumOpenDebitAmount.add(lastFromAccountCustomerHistory.getEndBalance());
                    } else if (lastFromAccountCustomerHistory.getEndBalance().compareTo(BigDecimal.ZERO) == -1) {
                        resultLine.setOpenCreditAmount(lastFromAccountCustomerHistory.getEndBalance());
                        sumOpenCreditAmount = sumOpenCreditAmount.add(lastFromAccountCustomerHistory.getEndBalance());
                    }
                }

                if (!lastToAccountCustomerHistory.isNew()) {
                    if (lastToAccountCustomerHistory.getEndBalance().compareTo(BigDecimal.ZERO) == 1) {
                        resultLine.setCloseDebitAmount(lastToAccountCustomerHistory.getEndBalance());
                        sumCloseDebitAmount = sumCloseDebitAmount.add(lastToAccountCustomerHistory.getEndBalance());
                    } else if (lastToAccountCustomerHistory.getEndBalance().compareTo(BigDecimal.ZERO) == -1) {
                        resultLine.setCloseCreditAmount(lastToAccountCustomerHistory.getEndBalance());
                        sumCloseCreditAmount = sumCloseCreditAmount.add(lastToAccountCustomerHistory.getEndBalance());
                    }
                }

                for (var accCusHistory : listAccCusHistory) {
                    if (customerLine != null && customerLine.equals(accCusHistory.getCustomerId()) && accountLine != null && accountLine.equals(accCusHistory.getAccountId())) {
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

    /**
     * Full reconciliation of AccountCustomerHistory (AR) against the current ArTransHeader/ArTransDetails
     * data. Unlike {@link #reUpdateAccountCustomerHistory}, this scans ALL periods for the given
     * account/customer scope (not just periods that still have matching source rows), so it correctly
     * finds and cleans up orphaned rows left over from a since-corrected periodId. Runs strictly within cid.
     *
     * @param accountIds  empty/null = all AR recon accounts
     * @param customerIds empty/null = all customers
     * @param dryRun      when true (default), computes and returns the diff without writing to the DB
     */
    public HistoryReconcileResultDTO rebuildAccountCustomerHistory(Long cid, String uid, List<Long> accountIds, List<Long> customerIds, Boolean dryRun) {

        boolean isDryRun = dryRun == null || dryRun;

        List<Long> scopeAccountIds = orWildcard(accountIds);
        List<Long> scopeCustomerIds = orWildcard(customerIds);

        var listAccountCustomer = erpMdModuleService.listByReconAccountType(cid, uid, Constants.RECON_ACCOUNT_TYPE.customer.v());
        if (scopeAccountIds.get(0) == 0L) {
            scopeAccountIds = new ArrayList<>(listAccountCustomer.stream().map(ErpAccountDTO::getId).collect(Collectors.toList()));
            if (scopeAccountIds.isEmpty()) {
                scopeAccountIds.add(0L);
            }
        } else {
            scopeAccountIds.removeIf(accountId -> listAccountCustomer.stream().noneMatch(account -> account.getId().equals(accountId)));
        }

        List<ArUpdateAccountHistoryDTO> rawItems = arTransHeaderRepo.listByArUpdateHistory(scopeCustomerIds, Collections.singletonList(0L), scopeAccountIds);

        Map<ArKey, BigDecimal[]> correctMap = new HashMap<>();
        for (ArUpdateAccountHistoryDTO item : rawItems) {
            if (!cid.equals(item.getCompanyId())) {
                continue;
            }
            ArKey key = new ArKey(item.getAccountId(), item.getCustomerItemId(), item.getPeriodId());
            BigDecimal[] amounts = correctMap.computeIfAbsent(key, k -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
            if (Constants.TRANSACTION_RECORD_TYPE_DEBIT.equals(item.getRecordType())) {
                amounts[0] = amounts[0].add(item.getLocalAmount());
            } else {
                amounts[1] = amounts[1].add(item.getLocalAmount());
            }
        }

        List<AccountCustomerHistory> existingRows = repo.findAllForReconcile(cid, scopeAccountIds, scopeCustomerIds, Constants.ENTITY_ACTIVE);
        Map<ArKey, AccountCustomerHistory> existingMap = new HashMap<>();
        for (AccountCustomerHistory row : existingRows) {
            existingMap.put(new ArKey(row.getAccountId(), row.getCustomerId(), row.getPeriodId()), row);
        }

        Set<ArKey> allKeys = new HashSet<>();
        allKeys.addAll(correctMap.keySet());
        allKeys.addAll(existingMap.keySet());

        List<HistoryReconcileChangeDTO> changes = new ArrayList<>();
        List<AccountCustomerHistory> toDelete = new ArrayList<>();
        Map<ArAccountCustomerKey, List<ArChainRow>> survivorsByAccountCustomer = new HashMap<>();
        int created = 0, updated = 0, deleted = 0, unchanged = 0;

        for (ArKey key : allKeys) {
            Long accountId = key.accountId();
            Long customerId = key.customerId();
            Long periodId = key.periodId();
            BigDecimal[] correctAmounts = correctMap.get(key);
            AccountCustomerHistory existing = existingMap.get(key);

            if (correctAmounts == null) {
                deleted++;
                changes.add(HistoryReconcileChangeDTO.builder()
                        .action("DELETE")
                        .accountId(accountId)
                        .subKeyId(customerId)
                        .periodId(periodId)
                        .before(balanceMap(existing.getDebitAmount(), existing.getCreditAmount()))
                        .build());
                toDelete.add(existing);
                continue;
            }

            ArChainRow row = new ArChainRow();
            row.accountId = accountId;
            row.customerId = customerId;
            row.periodId = periodId;
            row.debit = correctAmounts[0];
            row.credit = correctAmounts[1];
            row.entity = existing;

            if (existing == null) {
                created++;
                changes.add(HistoryReconcileChangeDTO.builder()
                        .action("CREATE")
                        .accountId(accountId)
                        .subKeyId(customerId)
                        .periodId(periodId)
                        .after(balanceMap(row.debit, row.credit))
                        .build());
            } else if (existing.getDebitAmount().compareTo(row.debit) != 0 || existing.getCreditAmount().compareTo(row.credit) != 0) {
                updated++;
                changes.add(HistoryReconcileChangeDTO.builder()
                        .action("UPDATE")
                        .accountId(accountId)
                        .subKeyId(customerId)
                        .periodId(periodId)
                        .before(balanceMap(existing.getDebitAmount(), existing.getCreditAmount()))
                        .after(balanceMap(row.debit, row.credit))
                        .build());
            } else {
                unchanged++;
            }

            survivorsByAccountCustomer.computeIfAbsent(new ArAccountCustomerKey(accountId, customerId), k -> new ArrayList<>()).add(row);
        }

        if (!survivorsByAccountCustomer.isEmpty()) {
            Map<Long, Integer> periodOrder = buildPeriodOrder(erpMdModuleService.getAllPeriodDTO(cid, uid));
            for (List<ArChainRow> rows : survivorsByAccountCustomer.values()) {
                rows.sort(Comparator.comparing(r -> periodOrder.getOrDefault(r.periodId, Integer.MAX_VALUE)));
                ArChainRow prev = null;
                for (ArChainRow row : rows) {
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
            // Serialize against concurrent create() calls on the same (account, customer) keys before writing.
            // Acquire in a stable ascending order to avoid deadlocking against another concurrent rebuild/create().
            survivorsByAccountCustomer.keySet().stream()
                    .sorted(Comparator.comparing(ArAccountCustomerKey::accountId, Comparator.nullsFirst(Comparator.naturalOrder()))
                            .thenComparing(ArAccountCustomerKey::customerId, Comparator.nullsFirst(Comparator.naturalOrder())))
                    .forEach(k -> repo.acquireLock(lockKey(cid, k.accountId(), k.customerId())));
            toDelete.forEach(d -> repo.acquireLock(lockKey(cid, d.getAccountId(), d.getCustomerId())));

            for (AccountCustomerHistory del : toDelete) {
                del.setStatus(Constants.ENTITY_INACTIVE);
                del.setUpdateBy(uid);
            }
            if (!toDelete.isEmpty()) repo.saveAll(toDelete);

            List<AccountCustomerHistory> toSave = new ArrayList<>();
            for (List<ArChainRow> rows : survivorsByAccountCustomer.values()) {
                for (ArChainRow row : rows) {
                    AccountCustomerHistory entity = row.entity;
                    if (entity == null) {
                        entity = new AccountCustomerHistory();
                        entity.setCompanyId(cid);
                        entity.setCreateBy(uid);
                        entity.setAccountId(row.accountId);
                        entity.setCustomerId(row.customerId);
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
            partnerCurrencyHistoryService.rebuild(cid, uid, AccountPartnerCurrencyHistory.PARTNER_TYPE_CUSTOMER, accountIds, customerIds, false);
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

    /** Null-safe composite key — never parsed back from a string, so a null customerId can't blow up. */
    private record ArKey(Long accountId, Long customerId, Long periodId) {
    }

    private record ArAccountCustomerKey(Long accountId, Long customerId) {
    }

    private static class ArChainRow {
        Long accountId;
        Long customerId;
        Long periodId;
        BigDecimal debit;
        BigDecimal credit;
        BigDecimal openDebit = BigDecimal.ZERO;
        BigDecimal openCredit = BigDecimal.ZERO;
        BigDecimal endBalance = BigDecimal.ZERO;
        AccountCustomerHistory entity;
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

    public ArUpdateAccountHistoryDTO reUpdateAccountCustomerHistory(String periodIds, String customerIds, String accountIds) {

        ArUpdateAccountHistoryDTO result = new ArUpdateAccountHistoryDTO();

        var listAccountCustomer = erpMdModuleService.listByReconAccountTypeWithoutCid(Constants.RECON_ACCOUNT_TYPE.customer.v());

        var listPeriodIds = new ArrayList<Long>();
        var listCustomerIds = new ArrayList<Long>();
        var listAccountIds = new ArrayList<Long>();
        if (periodIds != null && !periodIds.isEmpty()) {
            var arrPeriodIds = periodIds.split(",");
            for (var periodId : arrPeriodIds) {
                listPeriodIds.add(Long.parseLong(periodId));
            }
        }
        if (customerIds != null && !customerIds.isEmpty()) {
            var arrCustomerIds = customerIds.split(",");
            for (var customerId : arrCustomerIds) {
                listCustomerIds.add(Long.parseLong(customerId));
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
            listAccountIds.addAll(listAccountCustomer.stream().map(ErpAccountDTO::getId).collect(Collectors.toList()));
        } else {
            //remove listAccountIds not in list account customer
            listAccountIds.removeIf(accountId -> listAccountCustomer.stream().noneMatch(account -> account.getId().equals(accountId)));
        }

        var listArItems = arTransHeaderRepo.listByArUpdateHistory(listCustomerIds, listPeriodIds, listAccountIds);
        listArItems.sort(Comparator.comparing(ArUpdateAccountHistoryDTO::getCustomerItemId)
                .thenComparing(ArUpdateAccountHistoryDTO::getAccountId)
                .thenComparing(ArUpdateAccountHistoryDTO::getPeriodId).reversed());

        //remove duplicate accountId, customerId, periodId in listArItems
        var listArItemsDistinct = listArItems.stream().collect(
                Collectors.collectingAndThen(
                        Collectors.toCollection(() -> new TreeSet<>(Comparator.comparing(ArUpdateAccountHistoryDTO::getAccountId)
                                .thenComparing(ArUpdateAccountHistoryDTO::getCustomerHeaderId)
                                .thenComparing(ArUpdateAccountHistoryDTO::getPeriodId)
                                .thenComparing(ArUpdateAccountHistoryDTO::getCompanyId))), ArrayList::new)
        );
        listArItemsDistinct.sort(Comparator.comparing(ArUpdateAccountHistoryDTO::getPostingDate));

        //sum local amount by customer, account, period in listArItems
        List<ArUpdateAccountHistoryDTO> listArItemsGroup = new ArrayList<>();
        for (ArUpdateAccountHistoryDTO arItemDistinct : listArItemsDistinct) {
            ArUpdateAccountHistoryDTO listArItemsGroupLine = new ArUpdateAccountHistoryDTO();
            var sumLocalDebitAmount = BigDecimal.ZERO;
            var sumLocalCreditAmount = BigDecimal.ZERO;
            //Loop listArItems with condition
            for (ArUpdateAccountHistoryDTO arItem : listArItems) {
                if (arItem.getCustomerItemId().equals(arItemDistinct.getCustomerItemId())
                        && arItem.getAccountId().equals(arItemDistinct.getAccountId())
                        && arItem.getPeriodId().equals(arItemDistinct.getPeriodId())
                        && arItem.getCompanyId().equals(arItemDistinct.getCompanyId())) {
                    if (arItem.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                        sumLocalDebitAmount = sumLocalDebitAmount.add(arItem.getLocalAmount());
                    } else {
                        sumLocalCreditAmount = sumLocalCreditAmount.add(arItem.getLocalAmount());
                    }
                }
            }
            listArItemsGroupLine.setCompanyId(arItemDistinct.getCompanyId());
            listArItemsGroupLine.setCreateBy(arItemDistinct.getCreateBy());
            listArItemsGroupLine.setCustomerItemId(arItemDistinct.getCustomerItemId());
            listArItemsGroupLine.setAccountId(arItemDistinct.getAccountId());
            listArItemsGroupLine.setPeriodId(arItemDistinct.getPeriodId());
            listArItemsGroupLine.setDebitAmount(sumLocalDebitAmount);
            listArItemsGroupLine.setCreditAmount(sumLocalCreditAmount);
            listArItemsGroup.add(listArItemsGroupLine);
        }

        for (ArUpdateAccountHistoryDTO arItem : listArItemsGroup) {

            partnerCurrencyHistoryScheduler.scheduleRefresh(arItem.getCompanyId(), arItem.getCreateBy(),
                    AccountPartnerCurrencyHistory.PARTNER_TYPE_CUSTOMER, arItem.getAccountId(), arItem.getCustomerItemId());

            AccountCustomerHistory exists = repo.findByCompanyIdAndAccountIdAndPeriodIdAndCustomerIdAndStatus(
                    arItem.getCompanyId(),
                    arItem.getAccountId(),
                    arItem.getPeriodId(),
                    arItem.getCustomerItemId(),
                    Constants.ENTITY_ACTIVE).orElse(null);

            if (exists == null) {

                AccountCustomerHistory obj = new AccountCustomerHistory();

                obj.setCompanyId(arItem.getCompanyId());
                obj.setCreateBy(arItem.getCreateBy());
                obj.setUpdateBy(arItem.getCreateBy());
                obj.setAccountId(arItem.getAccountId());
                obj.setCustomerId(arItem.getCustomerItemId());
                obj.setPeriodId(arItem.getPeriodId());

                AccountCustomerHistory lastAccountCustomerHistory = new AccountCustomerHistory();

                var listBeforePeriod = erpMdModuleService.getBeforePeriod(arItem.getCompanyId(), arItem.getCreateBy(), arItem.getPeriodId());
                //sort Date desc in array
                listBeforePeriod.sort(Comparator.comparing(PeriodDTO::getStartDate));

                var periodDTO = erpMdModuleService.getPeriod(arItem.getCompanyId(), arItem.getCreateBy(), arItem.getPeriodId());

                for (var beforePeriod : listBeforePeriod) {
                    if (beforePeriod.getId().compareTo(periodDTO.getId()) != 0) {
                        var lineAccountCustomerHistory = repo.findByCompanyIdAndAccountIdAndPeriodIdAndCustomerIdAndStatus(
                                arItem.getCompanyId(),
                                arItem.getAccountId(),
                                beforePeriod.getId(),
                                arItem.getCustomerItemId(),
                                Constants.ENTITY_ACTIVE).orElse(null);
                        if (lineAccountCustomerHistory != null) {
                            lastAccountCustomerHistory = lineAccountCustomerHistory;
                            break;
                        }
                    }
                }

                if (lastAccountCustomerHistory.isNew()) {
                    obj.setOpenCreditBalance(BigDecimal.ZERO);
                    obj.setOpenDebitBalance(BigDecimal.ZERO);
                    obj.setCreditAmount(arItem.getCreditAmount());
                    obj.setDebitAmount(arItem.getDebitAmount());
                    obj.setEndBalance(arItem.getDebitAmount().add(arItem.getCreditAmount()));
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
                    obj.setCreditAmount(arItem.getCreditAmount());
                    obj.setDebitAmount(arItem.getDebitAmount());
                    obj.setEndBalance(arItem.getDebitAmount().add(arItem.getCreditAmount()).add(obj.getOpenCreditBalance()).add(obj.getOpenDebitBalance()));
                }

                obj.setCompanyId(arItem.getCompanyId());
                obj.setCreateBy(arItem.getCreateBy());
                obj.setUpdateBy(arItem.getCreateBy());
                obj.setStatus(Constants.ENTITY_ACTIVE);
                obj = repo.save(obj);

                var afterDatePeriods = erpMdModuleService.getAfterPeriod(arItem.getCompanyId(), arItem.getCreateBy(), arItem.getPeriodId());
                //sort Date asc in array
                afterDatePeriods.sort(Comparator.comparing(PeriodDTO::getStartDate));
                for (PeriodDTO period : afterDatePeriods) {
                    var accountCustomerHistoryUpdate = repo.findByCompanyIdAndAccountIdAndPeriodIdAndCustomerIdAndStatus(
                            arItem.getCompanyId(),
                            arItem.getAccountId(),
                            period.getId(),
                            arItem.getCustomerItemId(),
                            Constants.ENTITY_ACTIVE).orElse(null);

                    if (accountCustomerHistoryUpdate != null) {
                        if (obj.getEndBalance().compareTo(BigDecimal.ZERO) == 1) {
                            accountCustomerHistoryUpdate.setOpenDebitBalance(accountCustomerHistoryUpdate.getOpenDebitBalance().add(obj.getDebitAmount()));
                        } else if (obj.getEndBalance().compareTo(BigDecimal.ZERO) == -1) {
                            accountCustomerHistoryUpdate.setOpenCreditBalance(accountCustomerHistoryUpdate.getOpenCreditBalance().add(obj.getCreditAmount()));
                        }
                        accountCustomerHistoryUpdate.setEndBalance(accountCustomerHistoryUpdate.getEndBalance().add(obj.getCreditAmount()).add(obj.getDebitAmount()));
                        accountCustomerHistoryUpdate = repo.save(accountCustomerHistoryUpdate);
                    }
                }
            } else {

                AccountCustomerHistory lastAccountCustomerHistory = new AccountCustomerHistory();

                var listBeforePeriod = erpMdModuleService.getBeforePeriod(arItem.getCompanyId(), arItem.getCreateBy(), arItem.getPeriodId());
                //sort Date desc in array
                listBeforePeriod.sort(Comparator.comparing(PeriodDTO::getStartDate).reversed());

                var periodDTO = erpMdModuleService.getPeriod(arItem.getCompanyId(), arItem.getCreateBy(), arItem.getPeriodId());

                for (var beforePeriod : listBeforePeriod) {
                    if (beforePeriod.getId().compareTo(periodDTO.getId()) != 0) {
                        var lineAccountCustomerHistory = repo.findByCompanyIdAndAccountIdAndPeriodIdAndCustomerIdAndStatus(
                                arItem.getCompanyId(),
                                arItem.getAccountId(),
                                beforePeriod.getId(),
                                arItem.getCustomerItemId(),
                                Constants.ENTITY_ACTIVE).orElse(null);
                        if (lineAccountCustomerHistory != null) {
                            lastAccountCustomerHistory = lineAccountCustomerHistory;
                            break;
                        }
                    }
                }

                if (lastAccountCustomerHistory.isNew()) {
                    exists.setOpenCreditBalance(BigDecimal.ZERO);
                    exists.setOpenDebitBalance(BigDecimal.ZERO);
                    exists.setCreditAmount(arItem.getCreditAmount());
                    exists.setDebitAmount(arItem.getDebitAmount());
                    exists.setEndBalance(arItem.getDebitAmount().add(arItem.getCreditAmount()));
                } else {
                    if (lastAccountCustomerHistory.getEndBalance().compareTo(BigDecimal.ZERO) == 1) {
                        exists.setOpenDebitBalance(lastAccountCustomerHistory.getEndBalance());
                        exists.setOpenCreditBalance(BigDecimal.ZERO);
                    } else if (lastAccountCustomerHistory.getEndBalance().compareTo(BigDecimal.ZERO) == -1) {
                        exists.setOpenCreditBalance(lastAccountCustomerHistory.getEndBalance());
                        exists.setOpenDebitBalance(BigDecimal.ZERO);
                    } else {
                        exists.setOpenCreditBalance(BigDecimal.ZERO);
                        exists.setOpenDebitBalance(BigDecimal.ZERO);
                    }
                    exists.setCreditAmount(arItem.getCreditAmount());
                    exists.setDebitAmount(arItem.getDebitAmount());
                    exists.setEndBalance(arItem.getDebitAmount().add(arItem.getCreditAmount()).add(exists.getOpenCreditBalance()).add(exists.getOpenDebitBalance()));
                }

                exists.setCompanyId(arItem.getCompanyId());
                exists.setCreateBy(arItem.getCreateBy());
                exists.setUpdateBy(arItem.getCreateBy());
                exists.setStatus(Constants.ENTITY_ACTIVE);
                exists = repo.save(exists);

                var afterDatePeriods = erpMdModuleService.getAfterPeriod(arItem.getCompanyId(), arItem.getCreateBy(), arItem.getPeriodId());
                //sort Date asc in array
                afterDatePeriods.sort(Comparator.comparing(PeriodDTO::getStartDate));
                AccountCustomerHistory currentAccountCustomerHistory = new AccountCustomerHistory();
                currentAccountCustomerHistory = exists;
                for (PeriodDTO period : afterDatePeriods) {
                    var accountCustomerHistoryUpdate = repo.findByCompanyIdAndAccountIdAndPeriodIdAndCustomerIdAndStatus(
                            arItem.getCompanyId(),
                            arItem.getAccountId(),
                            period.getId(),
                            arItem.getCustomerItemId(),
                            Constants.ENTITY_ACTIVE).orElse(null);

                    if (accountCustomerHistoryUpdate != null) {
                        if (currentAccountCustomerHistory.getEndBalance().compareTo(BigDecimal.ZERO) == 1) {
                            accountCustomerHistoryUpdate.setOpenDebitBalance(currentAccountCustomerHistory.getEndBalance());
                        } else if (currentAccountCustomerHistory.getEndBalance().compareTo(BigDecimal.ZERO) == -1) {
                            accountCustomerHistoryUpdate.setOpenCreditBalance(currentAccountCustomerHistory.getEndBalance());
                        }
                        accountCustomerHistoryUpdate.setEndBalance(accountCustomerHistoryUpdate.getOpenCreditBalance().add(accountCustomerHistoryUpdate.getOpenDebitBalance()).add(accountCustomerHistoryUpdate.getCreditAmount()).add(accountCustomerHistoryUpdate.getDebitAmount()));
                        accountCustomerHistoryUpdate = repo.save(accountCustomerHistoryUpdate);
                        currentAccountCustomerHistory = accountCustomerHistoryUpdate;
                    }
                }
            }
        }
        return result;
    }

    public List<ARTrialBalanceReportDTO> listTrialBalanceV2(Long cid, String uid, String customerIds, String accountIds, Instant fromDate, Instant toDate) {
        return listTrialBalanceV2(cid, uid, customerIds, accountIds, fromDate, toDate, null);
    }

    public List<ARTrialBalanceReportDTO> listTrialBalanceV2(Long cid, String uid, String customerIds, String accountIds, Instant fromDate, Instant toDate, Long sobId) {

        List<ARTrialBalanceReportDTO> result = new ArrayList<ARTrialBalanceReportDTO>();

        Instant toDateFilter = DateTimeUtils.getLastDayOfMonth(toDate);

        var listCustomerIds = new ArrayList<Long>();
        var listCustomerIdsTemp = new HashSet<Long>();
        var listAccountIds = new ArrayList<Long>();
        var listPeriodIds = new ArrayList<Long>();
        var listBetweenPeriodIds = new ArrayList<Long>();
        var listBetweenFiscalYearIds = new ArrayList<Long>();

        if (customerIds != null && !customerIds.isBlank()) {
            for (String customer : customerIds.split(",")) {
                String trimmed = customer.trim();
                if (!trimmed.isEmpty()) {
                    listCustomerIds.add(Long.parseLong(trimmed));
                }
            }
        }
        if (listCustomerIds.isEmpty()) {
            listCustomerIds.add(0L);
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
                        .filter(a -> a.getId() != null && Objects.equals(2, a.getReconAccountType()))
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

        var listReport = offsettingItemRepo.getListReportAr(cid, listCustomerIdsTemp, new HashSet<>(listAccountIds), listBetweenFiscalYearIds, fromDate, toDateFilter);
        List<Instant> docDates = listReport.stream().map(OffSettingItemReportAr::getDocumentDate).distinct().sorted().toList();

        Set<Long> referenceItemIds = new HashSet<>();

        for (OffSettingItemReportAr offSettingItemReportAp : listReport) {
            referenceItemIds.add(offSettingItemReportAp.getReferenceCreditId());
            referenceItemIds.add(offSettingItemReportAp.getReferenceDebitId());
        }

        List<ArTransDetails> apTransDetails = arTransDetailsRepo.getByReport(cid, listAccountIds, docDates);
        Map<Long, ArTransDetails> arTransDetailsMap = apTransDetails.stream().collect(Collectors.toMap(ArTransDetails::getId, Function.identity()));

        List<GlTransDetails> glTransDetailsList = glTransDetailsRepo.findAllByCompanyIdAndStatusAndReferenceItemIdInOrIdIn(cid, Constants.ENTITY_ACTIVE, referenceItemIds, referenceItemIds);

        Map<Long, GlTransDetails> glTransDetailsMap = glTransDetailsList.stream().collect(Collectors.toMap(GlTransDetails::getId, Function.identity()));

        // Map số tiền CÓ DẤU của dòng AR nguồn — dùng để cộng dồn creditAmount/debitAmount (phát sinh
        // trong kỳ) đúng dấu thay vì luôn cộng magnitude dương của getLocalAmount() như trước, khiến
        // chứng từ "hạch toán âm" (đáng lẽ phải TRỪ khỏi số dư) lại bị cộng dội vào closeCreditAmount/
        // closeDebitAmount — mirror AccountVendorHistoryService.listTrialBalanceV2/signedArAmount().
        Map<String, BigDecimal> arSignedAmountMap = arTransDetailsRepo.getSignedAmountsByReport(cid, listAccountIds, docDates)
                .stream()
                .collect(Collectors.toMap(ApSignedAmountDTO::key, ApSignedAmountDTO::getLocalAmount, (a, b) -> a));

        Map<Long, Map<Integer, GlTransDetails>> mapRefItemIdAndRecordType =
                GlSignedAmountResolver.buildRefItemIdRecordTypeMap(glTransDetailsList);

        Map<Long, List<OffSettingItemReportAr>> listReportGroupAccountId = listReport.stream().collect(Collectors.groupingBy(OffSettingItemReportAr::getAccountId));


        // Lấy trong kỳ dau
        Map<String, AccountCustomerHistory> lineFromAccountCustomerMap = repo.findByCompanyIdAndAccountIdInAndPeriodIdAndCustomerIdInAndStatus(
                        cid,
                        listAccountIds.stream().collect(Collectors.toList()),
                        fromPeriodDTO.getId(),
                        listCustomerIdsTemp.stream().collect(Collectors.toList()), Constants.ENTITY_ACTIVE)
                .stream()
                .collect(
                        Collectors.toMap(item -> genKeyAccount(item.getAccountId(), item.getCustomerId()),
                                Function.identity())
                );

        // lấy các kỳ khác

        Map<String, List<AccountCustomerHistory>> lineFromAccountCustomerOthersMap = repo.findByCompanyIdAndAccountIdInAndPeriodIdInAndCustomerIdInAndStatus(
                        cid,
                        listAccountIds,
                        listBeforeFromPeriod.stream().map(p->p.getId()).collect(Collectors.toList()),
                        listCustomerIdsTemp.stream().collect(Collectors.toList()), Constants.ENTITY_ACTIVE)
                .stream()
                .collect(
                        Collectors.groupingBy(item -> genKeyAccount(item.getAccountId(), item.getCustomerId()))
                );

        for (var accountLine : listAccountIds) {
            List<OffSettingItemReportAr> offSettingItemReportArs = listReportGroupAccountId.get(accountLine);
            var level = 0;
            var sumDebitAmount = BigDecimal.ZERO;
            var sumCreditAmount = BigDecimal.ZERO;
            var sumOpenDebitAmount = BigDecimal.ZERO;
            var sumOpenCreditAmount = BigDecimal.ZERO;
            var sumCloseDebitAmount = BigDecimal.ZERO;
            var sumCloseCreditAmount = BigDecimal.ZERO;
            for (var customerLine : listCustomerIdsTemp) {
                var debitAmount = BigDecimal.ZERO;
                var creditAmount = BigDecimal.ZERO;
                var openDebitAmount = BigDecimal.ZERO;
                var openCreditAmount = BigDecimal.ZERO;
                var closeDebitAmount = BigDecimal.ZERO;
                var closeCreditAmount = BigDecimal.ZERO;

                ARTrialBalanceReportDTO resultLine = new ARTrialBalanceReportDTO();

                var key = genKeyAccount(accountLine, customerLine);
                var lineFromAccountCustomerHistory = new AccountCustomerHistory();

                var sumAmount = BigDecimal.ZERO;

                if (!lineFromAccountCustomerMap.containsKey(key)) {
                    if (lineFromAccountCustomerOthersMap.containsKey(key)) {
                        List<AccountCustomerHistory> accountHistories = lineFromAccountCustomerOthersMap.get(key);

                        if (accountHistories != null && !accountHistories.isEmpty()) {
                            Comparator<AccountCustomerHistory> comParseAccount = (f1, f2) -> {
                                PeriodDTO periodDTO1 = listBeforeFromPeriodMap.get(f1.getPeriodId());
                                PeriodDTO periodDTO2 = listBeforeFromPeriodMap.get(f2.getPeriodId());
                                return periodDTO1.getStartDate().compareTo(periodDTO2.getStartDate());
                            };

                            accountHistories.sort(comParseAccount);

                            lineFromAccountCustomerHistory = accountHistories.stream().reduce((first, second) -> second).get();

                            if (lineFromAccountCustomerHistory != null && !lineFromAccountCustomerHistory.isNew()) {
                                sumAmount = lineFromAccountCustomerHistory.getEndBalance();
                            }
                        }
                    }
                } else {
                    lineFromAccountCustomerHistory = lineFromAccountCustomerMap.get(key);
                    if (lineFromAccountCustomerHistory != null && !lineFromAccountCustomerHistory.isNew()) {
                        sumAmount = lineFromAccountCustomerHistory.getOpenDebitBalance().add(lineFromAccountCustomerHistory.getOpenCreditBalance());
                    }
                }

                // openCreditAmount giữ giá trị CÓ DẤU (âm) để tính số dư cuối kỳ bên dưới; chỉ trả ra
                // magnitude dương ở cột Có — mirror ArTransHeaderService#trialBalanceDetailReportV2.
                if (sumAmount.compareTo(BigDecimal.ZERO) < 0) {
                    openCreditAmount = sumAmount;
                    sumOpenCreditAmount = sumOpenCreditAmount.add(sumAmount.abs());
                } else {
                    openDebitAmount = sumAmount;
                    sumOpenDebitAmount = sumOpenDebitAmount.add(sumAmount);
                }

//                BigDecimal closeAmount = openCreditAmount.abs().subtract(openDebitAmount);

                if (offSettingItemReportArs != null) {
//                    boolean checkExistCustomer = false;

                    for (OffSettingItemReportAr offSettingItemReportAr : offSettingItemReportArs) {
                        if (Objects.equals(offSettingItemReportAr.getCustomerId(), customerLine)) {

                            Long idTransArDebit = glTransDetailsMap.containsKey(offSettingItemReportAr.getReferenceDebitId()) ? glTransDetailsMap.get(offSettingItemReportAr.getReferenceDebitId()).getReferenceItemId() : null;
                            Long customerDebit = idTransArDebit != null && arTransDetailsMap.containsKey(idTransArDebit) ? arTransDetailsMap.get(idTransArDebit).getCustomerId() : null;

                            Long idTransArCredit = glTransDetailsMap.containsKey(offSettingItemReportAr.getReferenceCreditId()) ? glTransDetailsMap.get(offSettingItemReportAr.getReferenceCreditId()).getReferenceItemId() : null;
                            Long customerCredit = idTransArCredit != null && arTransDetailsMap.containsKey(idTransArCredit) ? arTransDetailsMap.get(idTransArCredit).getCustomerId() : null;

                            if (isReportTrialBalance(offSettingItemReportAr, accountLine, customerDebit, customerCredit)) {
//                                checkExistCustomer = true;
                                Long debitAcct = offSettingItemReportAr.getDebitAcct();
                                Long creditAcct = offSettingItemReportAr.getCreditAcct();
                                BigDecimal localAmount = offSettingItemReportAr.getLocalAmount();

                                // Cộng dồn magnitude CÓ DẤU thật (không phải luôn cộng abs() như trước) —
                                // chứng từ "hạch toán âm" phải TRỪ khỏi creditAmount/debitAmount, nếu không
                                // closeCreditAmount/closeDebitAmount sẽ lệch khỏi số dư thực tế. Xem
                                // signedArAmount().
                                if (!Objects.equals(debitAcct, creditAcct)) {
                                    if (Objects.equals(creditAcct, accountLine)) {
                                        creditAmount = creditAmount.add(signedArAmount(arSignedAmountMap, mapRefItemIdAndRecordType, glTransDetailsMap,
                                                offSettingItemReportAr.getDocumentNumber(), accountLine, Constants.TRANSACTION_RECORD_TYPE_CREDIT,
                                                offSettingItemReportAr.getReferenceCreditId(), localAmount));
                                    } else if (Objects.equals(debitAcct, accountLine)) {
                                        debitAmount = debitAmount.add(signedArAmount(arSignedAmountMap, mapRefItemIdAndRecordType, glTransDetailsMap,
                                                offSettingItemReportAr.getDocumentNumber(), accountLine, Constants.TRANSACTION_RECORD_TYPE_DEBIT,
                                                offSettingItemReportAr.getReferenceDebitId(), localAmount));
                                    }
                                } else {
                                    if (customerCredit != null && Objects.equals(creditAcct, accountLine) && customerCredit.equals(offSettingItemReportAr.getCustomerId())) {
                                        creditAmount = creditAmount.add(signedArAmount(arSignedAmountMap, mapRefItemIdAndRecordType, glTransDetailsMap,
                                                offSettingItemReportAr.getDocumentNumber(), accountLine, Constants.TRANSACTION_RECORD_TYPE_CREDIT,
                                                offSettingItemReportAr.getReferenceCreditId(), offSettingItemReportAr.getLocalAmount()));
                                    } else if (customerDebit != null && Objects.equals(debitAcct, accountLine) && customerDebit.equals(offSettingItemReportAr.getCustomerId())) {
                                        debitAmount = debitAmount.add(signedArAmount(arSignedAmountMap, mapRefItemIdAndRecordType, glTransDetailsMap,
                                                offSettingItemReportAr.getDocumentNumber(), accountLine, Constants.TRANSACTION_RECORD_TYPE_DEBIT,
                                                offSettingItemReportAr.getReferenceDebitId(), offSettingItemReportAr.getLocalAmount()));
                                    }
                                }

//                                BigDecimal totalClose = closeAmount.add(creditAmount).subtract(debitAmount);
//
//                                if(totalClose.compareTo(BigDecimal.ZERO) < 0) {
//                                    closeDebitAmount = totalClose.abs();
//                                } else {
//                                    closeCreditAmount = totalClose;
//                                }

                            }
                        }
                    }

//                    if(!checkExistCustomer) {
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
//                        resultLine.setCloseCreditAmount(closeCreditAmount);
//                        resultLine.setCloseDebitAmount(closeDebitAmount);
                        resultLine.setCustomerId(customerLine);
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
                        resultLine.setCustomerId(customerLine);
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

    private static final int IN_CLAUSE_BATCH_SIZE = 5000;

    private record PastBalance(Long customerId, Long periodId, BigDecimal endBalance) {
    }

    /**
     * Số liệu Biên bản đối chiếu công nợ khách hàng theo đúng khoảng ngày [fromDate, toDate]:
     * cộng gộp theo từng khách hàng trên các tài khoản công nợ phải thu được chọn (hoặc toàn bộ TK reconAccountType = 2),
     * đồng thời điều chỉnh số dư đầu kỳ nếu fromDate nằm giữa kỳ kế toán và cắt phát sinh đúng tại toDate.
     */
    @Transactional(readOnly = true)
    public List<ArDebtReconciliationDTO> listDebtReconciliation(
            Long cid, String uid, String customerIds, String accountIds, Instant fromDate, Instant toDate) {
        if (fromDate == null || toDate == null) {
            return Collections.emptyList();
        }
        Instant fromDateNormalized = DateTimeUtils.normalizeFromDate(fromDate);
        Instant toDateExclusive = toDate.atZone(DateTimeUtils.DEFAULT_ZONE)
                .toLocalDate().plusDays(1).atStartOfDay(DateTimeUtils.DEFAULT_ZONE).toInstant();
        if (!fromDateNormalized.isBefore(toDateExclusive)) {
            return Collections.emptyList();
        }

        List<Long> requestedCustomerIds = parseIdList(customerIds);
        boolean wildcardCustomer = requestedCustomerIds.isEmpty() || requestedCustomerIds.contains(0L);
        List<Long> listAccountIds = resolveReconciliationAccountIds(cid, uid, parseIdList(accountIds));
        if (listAccountIds.isEmpty()) {
            return Collections.emptyList();
        }

        List<PeriodDTO> allPeriods = erpMdModuleService.getAllPeriodDTO(cid, uid);
        if (allPeriods == null) {
            allPeriods = Collections.emptyList();
        }
        Map<Long, PeriodDTO> periodById = allPeriods.stream()
                .filter(p -> p.getId() != null)
                .collect(Collectors.toMap(PeriodDTO::getId, Function.identity(), (a, b) -> a));

        PeriodDTO fromPeriod = allPeriods.stream()
                .filter(p -> p.getId() != null && p.getStartDate() != null && p.getEndDate() != null
                        && !fromDateNormalized.isBefore(p.getStartDate())
                        && !fromDateNormalized.isAfter(DateTimeUtils.getEndOfDate(p.getEndDate())))
                .min(Comparator.comparing(PeriodDTO::getStartDate))
                .orElse(null);

        List<PeriodDTO> periodsBeforeFrom = allPeriods.stream()
                .filter(p -> p.getId() != null && p.getStartDate() != null && p.getEndDate() != null
                        && (fromPeriod != null
                                ? p.getStartDate().isBefore(fromPeriod.getStartDate())
                                : DateTimeUtils.getEndOfDate(p.getEndDate()).isBefore(fromDateNormalized)))
                .toList();

        List<Long> customerFilterParam = wildcardCustomer ? List.of(0L) : requestedCustomerIds;

        Map<String, AccountCustomerHistory> lineFromMap = fromPeriod == null
                ? Collections.emptyMap()
                : repo.listTrialBalance(cid, List.of(fromPeriod.getId()), listAccountIds, customerFilterParam).stream()
                        .collect(Collectors.toMap(
                                h -> genKeyAccount(h.getAccountId(), h.getCustomerId()),
                                Function.identity(), (a, b) -> a));

        Map<String, PastBalance> nearestBeforeMap = new HashMap<>();
        if (!periodsBeforeFrom.isEmpty()) {
            List<Long> pastCustomerParam = customerFilterParam;
            if (!wildcardCustomer) {
                List<Long> missingCustomerIds = new ArrayList<>();
                for (Long cusId : requestedCustomerIds) {
                    boolean missingAnyAccount = false;
                    for (Long accId : listAccountIds) {
                        if (!lineFromMap.containsKey(genKeyAccount(accId, cusId))) {
                            missingAnyAccount = true;
                            break;
                        }
                    }
                    if (missingAnyAccount) {
                        missingCustomerIds.add(cusId);
                    }
                }
                pastCustomerParam = missingCustomerIds;
            }
            if (!pastCustomerParam.isEmpty()) {
                List<Long> beforePeriodIds = periodsBeforeFrom.stream().map(PeriodDTO::getId).toList();
                for (Object[] row : repo.listPastEndBalances(cid, beforePeriodIds, listAccountIds, pastCustomerParam)) {
                    Long accId = (Long) row[0];
                    Long cusId = (Long) row[1];
                    Long periodId = (Long) row[2];
                    BigDecimal endBalance = (BigDecimal) row[3];
                    PeriodDTO p = periodById.get(periodId);
                    if (p == null || p.getStartDate() == null) {
                        continue;
                    }
                    String key = genKeyAccount(accId, cusId);
                    PastBalance prev = nearestBeforeMap.get(key);
                    PeriodDTO prevPeriod = prev == null ? null : periodById.get(prev.periodId());
                    if (prevPeriod == null || prevPeriod.getStartDate() == null
                            || p.getStartDate().isAfter(prevPeriod.getStartDate())) {
                        nearestBeforeMap.put(key, new PastBalance(cusId, periodId, endBalance));
                    }
                }
            }
        }

        // Bất biến AccountCustomerHistory: mọi bút toán ghi sổ trong kỳ P đều tạo/cập nhật dòng history cho kỳ P,
        // nên nếu KH/TK chỉ có dòng ở kỳ cũ hơn thì giữa kỳ cũ đó và fromPeriod không có phát sinh trung gian
        // (pastHist.endBalance đã là số dư đầu kỳ đúng tại fromPeriod.startDate). Không kéo lùi openingAnchor về kỳ cũ.
        Instant openingAnchor = null;
        if (fromPeriod != null) {
            openingAnchor = fromPeriod.getStartDate();
        } else if (!periodsBeforeFrom.isEmpty()) {
            PeriodDTO latestBefore = periodsBeforeFrom.stream()
                    .max(Comparator.comparing(PeriodDTO::getStartDate))
                    .orElse(null);
            if (latestBefore != null && latestBefore.getEndDate() != null) {
                openingAnchor = latestBefore.getEndDate().atZone(DateTimeUtils.DEFAULT_ZONE)
                        .toLocalDate().plusDays(1).atStartOfDay(DateTimeUtils.DEFAULT_ZONE).toInstant();
            }
        }
        Instant queryStart = openingAnchor == null
                ? Instant.EPOCH
                : (openingAnchor.isBefore(fromDateNormalized) ? openingAnchor : fromDateNormalized);

        List<Long> betweenFiscalYearIds = allPeriods.stream()
                .filter(p -> p.getFiscalYearId() != null && p.getStartDate() != null && p.getEndDate() != null
                        && !p.getStartDate().isAfter(toDateExclusive)
                        && !DateTimeUtils.getEndOfDate(p.getEndDate()).isBefore(queryStart))
                .map(PeriodDTO::getFiscalYearId)
                .distinct()
                .collect(Collectors.toList());
        if (betweenFiscalYearIds.isEmpty()) {
            betweenFiscalYearIds = List.of(0L);
        }

        List<OffSettingItemReportAr> listReport = offsettingItemRepo.getListReportArByCustomers(
                cid, new HashSet<>(customerFilterParam), new HashSet<>(listAccountIds),
                betweenFiscalYearIds, queryStart, toDateExclusive);

        Map<Long, Long> arCustomerByDetailId = Collections.emptyMap();
        Map<Long, GlTransDetails> glTransDetailsMap = Collections.emptyMap();
        Map<String, BigDecimal> arSignedAmountMap = Collections.emptyMap();
        Map<Long, Map<Integer, GlTransDetails>> mapRefItemIdAndRecordType = Collections.emptyMap();

        if (!listReport.isEmpty()) {
            Set<Long> arHeaderIds = new LinkedHashSet<>();
            Set<Long> referenceItemIds = new LinkedHashSet<>();
            for (OffSettingItemReportAr item : listReport) {
                if (item.getTransHeaderId() != null) arHeaderIds.add(item.getTransHeaderId());
                if (item.getReferenceCreditId() != null) referenceItemIds.add(item.getReferenceCreditId());
                if (item.getReferenceDebitId() != null) referenceItemIds.add(item.getReferenceDebitId());
            }
            if (!arHeaderIds.isEmpty()) {
                Map<Long, Long> customerByDetailId = new HashMap<>();
                Map<String, BigDecimal> signedAmountMap = new HashMap<>();
                for (List<Long> headerChunk : partitionIds(arHeaderIds, IN_CLAUSE_BATCH_SIZE)) {
                    for (Object[] row : arTransDetailsRepo.getReconciliationDetailsByHeaderIds(
                            cid, listAccountIds, headerChunk)) {
                        Long detailId = (Long) row[0];
                        Long detailCustomerId = (Long) row[1];
                        String docNumber = (String) row[2];
                        Long detailAccountId = (Long) row[3];
                        Integer recordType = (Integer) row[4];
                        BigDecimal localAmount = (BigDecimal) row[5];
                        Integer status = (Integer) row[6];
                        if (detailId != null && detailCustomerId != null) {
                            customerByDetailId.putIfAbsent(detailId, detailCustomerId);
                        }
                        if (Integer.valueOf(Constants.ENTITY_ACTIVE).equals(status) && localAmount != null) {
                            String signedKey = docNumber + "|" + detailAccountId + "|" + recordType;
                            signedAmountMap.putIfAbsent(signedKey, localAmount);
                        }
                    }
                }
                arCustomerByDetailId = customerByDetailId;
                arSignedAmountMap = signedAmountMap;
            }
            if (!referenceItemIds.isEmpty()) {
                List<GlTransDetails> glDetails = new ArrayList<>();
                for (List<Long> refChunk : partitionIds(referenceItemIds, IN_CLAUSE_BATCH_SIZE)) {
                    Set<Long> chunkSet = new HashSet<>(refChunk);
                    glDetails.addAll(glTransDetailsRepo
                            .findAllByCompanyIdAndStatusAndReferenceItemIdInOrIdIn(
                                    cid, Constants.ENTITY_ACTIVE, chunkSet, chunkSet));
                }
                glTransDetailsMap = glDetails.stream()
                        .collect(Collectors.toMap(GlTransDetails::getId, Function.identity(), (a, b) -> a));
                mapRefItemIdAndRecordType = GlSignedAmountResolver.buildRefItemIdRecordTypeMap(glDetails);
            }
        }

        Map<String, List<OffSettingItemReportAr>> itemsByAcctCustomer = new HashMap<>();
        Set<Long> activeCustomerIds = new LinkedHashSet<>();
        if (!wildcardCustomer) {
            activeCustomerIds.addAll(requestedCustomerIds);
        } else {
            lineFromMap.values().forEach(h -> {
                if (h.getCustomerId() != null) activeCustomerIds.add(h.getCustomerId());
            });
            nearestBeforeMap.values().forEach(h -> {
                if (h.customerId() != null) activeCustomerIds.add(h.customerId());
            });
        }
        for (OffSettingItemReportAr item : listReport) {
            if (item.getAccountId() == null || item.getCustomerId() == null) {
                continue;
            }
            if (!wildcardCustomer && !activeCustomerIds.contains(item.getCustomerId())) {
                continue;
            }
            activeCustomerIds.add(item.getCustomerId());
            itemsByAcctCustomer.computeIfAbsent(
                    genKeyAccount(item.getAccountId(), item.getCustomerId()),
                    k -> new ArrayList<>()).add(item);
        }

        if (activeCustomerIds.isEmpty()) {
            return Collections.emptyList();
        }

        List<CustomerDTO> allCustomers = erpMdModuleService.listCustomer(cid, uid);
        Map<Long, CustomerDTO> customerMap = (allCustomers == null ? Collections.<CustomerDTO>emptyList() : allCustomers)
                .stream()
                .filter(c -> c.getId() != null)
                .collect(Collectors.toMap(CustomerDTO::getId, Function.identity(), (a, b) -> a));

        List<ArDebtReconciliationDTO> result = new ArrayList<>();
        for (Long customerId : activeCustomerIds) {
            BigDecimal totalOpen = BigDecimal.ZERO;
            BigDecimal totalDebit = BigDecimal.ZERO;
            BigDecimal totalCredit = BigDecimal.ZERO;

            for (Long accountId : listAccountIds) {
                String key = genKeyAccount(accountId, customerId);
                AccountCustomerHistory openHist = lineFromMap.get(key);
                PastBalance pastHist = nearestBeforeMap.get(key);

                Instant effectiveAnchor = null;
                BigDecimal acctOpen;
                if (openHist != null) {
                    acctOpen = safeAmount(openHist.getOpenDebitBalance()).add(safeAmount(openHist.getOpenCreditBalance()));
                    if (fromPeriod != null) {
                        effectiveAnchor = fromPeriod.getStartDate();
                    }
                } else if (pastHist != null) {
                    acctOpen = safeAmount(pastHist.endBalance());
                    PeriodDTO pastPeriod = periodById.get(pastHist.periodId());
                    if (pastPeriod != null && pastPeriod.getEndDate() != null) {
                        effectiveAnchor = pastPeriod.getEndDate().atZone(DateTimeUtils.DEFAULT_ZONE)
                                .toLocalDate().plusDays(1).atStartOfDay(DateTimeUtils.DEFAULT_ZONE).toInstant();
                    }
                } else {
                    acctOpen = BigDecimal.ZERO;
                }
                BigDecimal acctDebit = BigDecimal.ZERO;
                BigDecimal acctCredit = BigDecimal.ZERO;

                List<OffSettingItemReportAr> items = itemsByAcctCustomer.getOrDefault(key, Collections.emptyList());
                for (OffSettingItemReportAr item : items) {
                    if (effectiveAnchor != null && item.getPostingDate() != null
                            && item.getPostingDate().isBefore(effectiveAnchor)) {
                        continue;
                    }
                    Long refDebitId = item.getReferenceDebitId();
                    Long idTransArDebit = refDebitId != null && glTransDetailsMap.containsKey(refDebitId)
                            ? glTransDetailsMap.get(refDebitId).getReferenceItemId() : null;
                    Long customerDebit = idTransArDebit != null ? arCustomerByDetailId.get(idTransArDebit) : null;

                    Long refCreditId = item.getReferenceCreditId();
                    Long idTransArCredit = refCreditId != null && glTransDetailsMap.containsKey(refCreditId)
                            ? glTransDetailsMap.get(refCreditId).getReferenceItemId() : null;
                    Long customerCredit = idTransArCredit != null ? arCustomerByDetailId.get(idTransArCredit) : null;

                    if (!Boolean.TRUE.equals(isReportTrialBalance(item, accountId, customerDebit, customerCredit))) {
                        continue;
                    }

                    BigDecimal itemDebit = BigDecimal.ZERO;
                    BigDecimal itemCredit = BigDecimal.ZERO;
                    Long debitAcct = item.getDebitAcct();
                    Long creditAcct = item.getCreditAcct();
                    BigDecimal localAmount = item.getLocalAmount();

                    if (!Objects.equals(debitAcct, creditAcct)) {
                        if (Objects.equals(creditAcct, accountId)) {
                            itemCredit = signedArAmount(arSignedAmountMap, mapRefItemIdAndRecordType, glTransDetailsMap,
                                    item.getDocumentNumber(), accountId, Constants.TRANSACTION_RECORD_TYPE_CREDIT,
                                    item.getReferenceCreditId(), localAmount);
                        } else if (Objects.equals(debitAcct, accountId)) {
                            itemDebit = signedArAmount(arSignedAmountMap, mapRefItemIdAndRecordType, glTransDetailsMap,
                                    item.getDocumentNumber(), accountId, Constants.TRANSACTION_RECORD_TYPE_DEBIT,
                                    item.getReferenceDebitId(), localAmount);
                        }
                    } else {
                        if (customerCredit != null && Objects.equals(creditAcct, accountId)
                                && Objects.equals(customerCredit, item.getCustomerId())) {
                            itemCredit = signedArAmount(arSignedAmountMap, mapRefItemIdAndRecordType, glTransDetailsMap,
                                    item.getDocumentNumber(), accountId, Constants.TRANSACTION_RECORD_TYPE_CREDIT,
                                    item.getReferenceCreditId(), localAmount);
                        } else if (customerDebit != null && Objects.equals(debitAcct, accountId)
                                && Objects.equals(customerDebit, item.getCustomerId())) {
                            itemDebit = signedArAmount(arSignedAmountMap, mapRefItemIdAndRecordType, glTransDetailsMap,
                                    item.getDocumentNumber(), accountId, Constants.TRANSACTION_RECORD_TYPE_DEBIT,
                                    item.getReferenceDebitId(), localAmount);
                        }
                    }

                    if (item.getPostingDate() != null && item.getPostingDate().isBefore(fromDateNormalized)) {
                        acctOpen = acctOpen.add(itemDebit).subtract(itemCredit);
                    } else {
                        acctDebit = acctDebit.add(itemDebit);
                        acctCredit = acctCredit.add(itemCredit);
                    }
                }

                totalOpen = totalOpen.add(acctOpen);
                totalDebit = totalDebit.add(acctDebit);
                totalCredit = totalCredit.add(acctCredit);
            }

            BigDecimal totalClose = totalOpen.add(totalDebit).subtract(totalCredit);
            if (totalOpen.compareTo(BigDecimal.ZERO) == 0
                    && totalDebit.compareTo(BigDecimal.ZERO) == 0
                    && totalCredit.compareTo(BigDecimal.ZERO) == 0
                    && totalClose.compareTo(BigDecimal.ZERO) == 0) {
                continue;
            }

            CustomerDTO cus = customerMap.get(customerId);
            String address = cus == null ? ""
                    : (cus.getAccountAddress() != null && !cus.getAccountAddress().isBlank()
                            ? cus.getAccountAddress()
                            : (cus.getAddress1() != null ? cus.getAddress1() : ""));

            result.add(ArDebtReconciliationDTO.builder()
                    .customerId(customerId)
                    .customerCode(cus != null ? cus.getAccountCode() : "")
                    .customerName(cus != null ? cus.getAccountName() : "")
                    .taxCode(cus != null ? cus.getTaxCode() : "")
                    .address(address)
                    .openAmount(totalOpen)
                    .debitAmount(totalDebit)
                    .creditAmount(totalCredit)
                    .closeAmount(totalClose)
                    .amountInWords(VietnameseCurrencyWordsUtils.toVietnameseWords(totalClose))
                    .build());
        }

        result.sort(Comparator
                .comparing(ArDebtReconciliationDTO::getCustomerCode, Comparator.nullsLast(String::compareToIgnoreCase))
                .thenComparing(ArDebtReconciliationDTO::getCustomerName, Comparator.nullsLast(String::compareToIgnoreCase)));
        return result;
    }

    private static List<List<Long>> partitionIds(Collection<Long> ids, int batchSize) {
        List<Long> list = new ArrayList<>(ids);
        List<List<Long>> chunks = new ArrayList<>((list.size() + batchSize - 1) / batchSize);
        for (int i = 0; i < list.size(); i += batchSize) {
            chunks.add(list.subList(i, Math.min(i + batchSize, list.size())));
        }
        return chunks;
    }

    private List<Long> parseIdList(String csv) {
        if (csv == null || csv.isBlank()) {
            return Collections.emptyList();
        }
        List<Long> ids = new ArrayList<>();
        for (String token : csv.split(",")) {
            String trimmed = token.trim();
            if (!trimmed.isEmpty()) {
                ids.add(Long.parseLong(trimmed));
            }
        }
        return ids;
    }

    private List<Long> resolveReconciliationAccountIds(Long cid, String uid, List<Long> requested) {
        if (!requested.isEmpty() && !requested.contains(0L)) {
            return requested.stream().distinct().toList();
        }
        List<ErpAccountDTO> allAccounts = erpMdModuleService.getAllAccountByCid(cid, uid);
        if (allAccounts == null) {
            return Collections.emptyList();
        }
        return allAccounts.stream()
                .filter(a -> a.getId() != null && Objects.equals(2, a.getReconAccountType()))
                .map(ErpAccountDTO::getId)
                .distinct()
                .toList();
    }

    private static BigDecimal safeAmount(BigDecimal value) {
        return value != null ? value : BigDecimal.ZERO;
    }

    /**
     * Trả về số tiền CÓ DẤU thực sự của 1 dòng report, ưu tiên lấy từ ArTransDetails nguồn
     * (documentNumber+accountId+recordType); nếu bút toán không xuất phát từ AR (GL thuần) thì
     * fallback tra GlTransDetails — mirror ArTransHeaderService.resolveArOrGlSignedAmount().
     */
    private BigDecimal resolveArOrGlSignedAmount(Map<String, BigDecimal> arSignedAmountMap,
                                                 Map<Long, Map<Integer, GlTransDetails>> mapRefItemIdAndRecordType,
                                                 Map<Long, GlTransDetails> glTransDetailsMap,
                                                 String documentNumber, Long accountId, Integer recordType,
                                                 Long glDetailIdFallback) {
        String key = documentNumber + "|" + accountId + "|" + recordType;
        BigDecimal fromAr = arSignedAmountMap.get(key);
        if (fromAr != null) {
            return fromAr;
        }
        return GlSignedAmountResolver.resolveSignedAmount(mapRefItemIdAndRecordType, glTransDetailsMap, glDetailIdFallback, recordType, null);
    }

    /**
     * Trả về magnitude (dương) hoặc -magnitude (âm, nếu chứng từ bị "hạch toán âm" — dấu ngược quy
     * ước Nợ/Có bình thường) — mirror ArTransHeaderService.signedArAmount(). Không tra được dấu thật
     * (null) thì fallback giữ nguyên abs() như hành vi cũ (an toàn hơn giả định sai dấu).
     */
    private BigDecimal signedArAmount(Map<String, BigDecimal> arSignedAmountMap,
                                      Map<Long, Map<Integer, GlTransDetails>> mapRefItemIdAndRecordType,
                                      Map<Long, GlTransDetails> glTransDetailsMap,
                                      String documentNumber, Long accountId, Integer recordType, Long referenceIdFallback,
                                      BigDecimal magnitudeFallback) {
        BigDecimal signed = resolveArOrGlSignedAmount(arSignedAmountMap, mapRefItemIdAndRecordType, glTransDetailsMap, documentNumber, accountId, recordType, referenceIdFallback);
        BigDecimal magnitude = magnitudeFallback == null ? BigDecimal.ZERO : magnitudeFallback.abs();
        if (signed == null) {
            return magnitude;
        }
        boolean reversed = Constants.TRANSACTION_RECORD_TYPE_CREDIT.equals(recordType)
                ? signed.signum() > 0
                : signed.signum() < 0;
        return reversed ? magnitude.negate() : magnitude;
    }

    private Boolean isReportTrialBalance(OffSettingItemReportAr item, Long accountLine, Long customerDebit, Long customerCredit) {
        Long debitAcc = item.getDebitAcct();
        Long creditAcc = item.getCreditAcct();
        if (!Objects.equals(debitAcc, creditAcc)) {
            return Objects.equals(debitAcc, accountLine) || Objects.equals(creditAcc, accountLine);
        }
        if (Objects.equals(debitAcc, accountLine)) {
            if (customerDebit != null && customerCredit != null) {
                return !customerDebit.equals(customerCredit);
            }
            if (customerCredit != null) {
                return true;
            }
        }
        return false;
    }

    private String genKeyAccount(Long accountId, Long customerId) {
        StringBuilder genKey = new StringBuilder();
        genKey.append(accountId);
        genKey.append("-");
        genKey.append(customerId);
        return genKey.toString();
    }

//    public Object ExportTrialBalance(Long cid, String uid, String customerIds, String accountIds, Instant fromDate, Instant toDate, MultipartFile file, String type) throws Exception {
//        var result = listTrialBalanceV2(cid, uid, customerIds, accountIds, fromDate, toDate);
//
//        var listAccount = repo.findAllAccountByCompanyId(cid);
//        var listCustomer = repo.findAllCustomerByCompanyId(cid);
//
//
//        BigDecimal sumOpenDebitAmount = BigDecimal.ZERO;
//        BigDecimal sumOpenCreditAmount = BigDecimal.ZERO;
//        BigDecimal sumDebitAmount = BigDecimal.ZERO;
//        BigDecimal sumCreditAmount = BigDecimal.ZERO;
//        BigDecimal sumCloseDebitAmount = BigDecimal.ZERO;
//        BigDecimal sumCloseCreditAmount = BigDecimal.ZERO;
//
//        for (ARTrialBalanceReportDTO dto :result){
//            if (dto.getOpenDebitAmount() != null && dto.getCustomerId()!=0) {
//                sumOpenDebitAmount = sumOpenDebitAmount.add(dto.getOpenDebitAmount());
//            }
//            if (dto.getOpenCreditAmount() != null && dto.getCustomerId()!=0) {
//                sumOpenCreditAmount = sumOpenCreditAmount.add(dto.getOpenCreditAmount());
//            }
//            if (dto.getDebitAmount() != null && dto.getCustomerId()!=0) {
//                sumDebitAmount = sumDebitAmount.add(dto.getDebitAmount());
//            }
//            if (dto.getCreditAmount() != null && dto.getCustomerId()!=0) {
//                sumCreditAmount = sumCreditAmount.add(dto.getCreditAmount());
//            }
//            if (dto.getCloseDebitAmount() != null && dto.getCustomerId()!=0) {
//                sumCloseDebitAmount = sumCloseDebitAmount.add(dto.getCloseDebitAmount());
//            }
//            if (dto.getCloseCreditAmount() != null && dto.getCustomerId()!=0) {
//                sumCloseCreditAmount = sumCloseCreditAmount.add(dto.getCreditAmount());
//            }
//        }
//
//        List<Map<String, Object>> mappedResult = new ArrayList<>();
//        for (ARTrialBalanceReportDTO dto: result) {
//            Map<String, Object> map = new HashMap<>();
//            map.put("level", dto.getLevel());
//            map.put("accountId", dto.getAccountId());
//            if(dto.getCustomerId()!=0){
//                map.put("customerId", dto.getCustomerId());
//            }
//            if(dto.getCustomerId()==0) {
//                map.put("customerName", "Tổng cộng");
//            }
//            map.put("openDebitAmount", formatAmount(dto.getOpenDebitAmount().abs()));
//            map.put("openCreditAmount", formatAmount(dto.getOpenCreditAmount().abs()));
//            map.put("debitAmount", formatAmount(dto.getDebitAmount().abs()));
//            map.put("creditAmount", formatAmount(dto.getCreditAmount().abs()));
//            map.put("closeDebitAmount", formatAmount(dto.getCloseDebitAmount().abs()));
//            map.put("closeCreditAmount", formatAmount(dto.getCloseCreditAmount().abs()));
//            mappedResult.add(map);
//
//                if ( dto.getCustomerId()==0  ) {
//                    Map<String, Object> nullMap = new HashMap<>();
//                    mappedResult.add(nullMap);
//                }
//            }
//
//
//
//        List<Map<String, Object>> modifiedResult = new ArrayList<>();
//
//        for (Map<String, Object> objectMap : mappedResult) {
//            Map<String, Object> modifiableMap = new HashMap<>(objectMap);
//
//            Object accountId = modifiableMap.get("accountId");
//            for (Map<String, Object> t : listAccount) {
//                Object id = t.get("id");
//
//                if (id != null && accountId != null) {
//                    if (Long.valueOf(id.toString()).equals(Long.valueOf(accountId.toString()))) {
//                        modifiableMap.put("accountCode", t.get("account_code")+"-"+t.get("account_name"));
//                        break;
//                    }
//                }
//            }
//
//            Object customerId = modifiableMap.get("customerId");
//            for (Map<String, Object> t : listCustomer) {
//                Object id = t.get("id");
//
//                if (id != null && customerId != null) {
//                    if (Long.valueOf(id.toString()).equals(Long.valueOf(customerId.toString()))) {
//                        modifiableMap.put("customerName", t.get("customer_name"));
//                        break;
//                    }
//                }
//            }
//            for (Map<String, Object> t : listCustomer) {
//                Object id = t.get("id");
//
//                if (id != null && customerId != null) {
//                    if (Long.valueOf(id.toString()).equals(Long.valueOf(customerId.toString()))) {
//                        modifiableMap.put("customerCode", t.get("customer_code"));
//                        break;
//                    }
//                }
//            }
//            modifiedResult.add(modifiableMap);
//        }
//
//        for (int i = 0; i < mappedResult.size(); i++) {
//            mappedResult.set(i, modifiedResult.get(i));
//        }
//
//        Map<String,Object> map = new HashMap<>();
//        map.put("customerName","Tổng cộng");
//        map.put("openDebitAmount", formatAmount(sumOpenDebitAmount.abs()));
//        map.put("openCreditAmount", formatAmount(sumOpenCreditAmount.abs()));
//        map.put("debitAmount", formatAmount(sumDebitAmount.abs()));
//        map.put("creditAmount", formatAmount(sumCreditAmount.abs()));
//        map.put("closeDebitAmount", formatAmount(sumCloseDebitAmount.abs()));
//        map.put("closeCreditAmount", formatAmount(sumCloseCreditAmount.abs()));
//        mappedResult.add(map);
//
//        Map<String,Object> listDataFieldsTemplate = new HashMap<>();
//        return   TrialBalanceExport(cid,uid, file,listDataFieldsTemplate,mappedResult,type);
//    }

    public ResponseEntity TrialBalanceExport(Long cid, String uid, MultipartFile file, Map<String, Object> listDataFieldsTemplate, Object result, String type) throws Exception {
        InputStream inputStream = null;
        if (file != null) {
            try {
                inputStream = file.getInputStream();
            } catch (Exception ex) {
                System.out.println(ex);
            }
        }

        if (inputStream != null) {
            Workbook workbook = new XSSFWorkbook(inputStream);
            Sheet sheet = workbook.getSheetAt(0); // Lấy sheet đầu tiên, bạn có thể thay đổi nếu cần
            for (Row row : sheet) {
                for (Cell cell : row) {
                    if (cell.getCellType() == CellType.STRING) {
                        String cellValue = cell.getStringCellValue();
                        for (Map.Entry<String, Object> entry : listDataFieldsTemplate.entrySet()) {
                            String placeholder = "${" + entry.getKey() + "}";
                            if (cellValue.contains(placeholder)) {
                                cellValue = cellValue.replace(placeholder, entry.getValue().toString());
                            }
                        }
                        cell.setCellValue(cellValue);
                    }
                }
            }

            // Ghi workbook đã cập nhật vào một ByteArrayOutputStream
            ByteArrayOutputStream updatedInputStream = new ByteArrayOutputStream();
            workbook.write(updatedInputStream);
            workbook.close();
            inputStream.close();

            // Đổi inputStream thành updatedInputStream
            inputStream = new ByteArrayInputStream(updatedInputStream.toByteArray());
        }

        List<Map<String, Object>> listResult = (List<Map<String, Object>>) result;
        //tao format ListExcelSheet
        ExcelSheet excelSheet = new ExcelSheet();
        //ten trung voi ten sheet trong template hoac de trong
        excelSheet.setName("Sheet1");
        excelSheet.setCode("Sheet1");
        //tao style cho sheet
        Map<String, Object> styleExcelSheet = new HashMap<>();
        Map<String, Object> paperSetup = new HashMap<>();
        paperSetup.put("orientation", PageOrientationType.LANDSCAPE);
        styleExcelSheet.put("paperSetup", paperSetup);
        excelSheet.setStyle(styleExcelSheet);
        // tao cac cot
        // cai nay tu tao kieu gi ra List<ExcelColumn> tuong ung voi cac cot trong file excel
        List<ExcelHeader> listHeader = new LinkedList<>();

        //custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(com.xdp.document.utils.Constants.ALIGN_KEY, com.xdp.document.utils.Constants.ALIGN_LEFT_KEY);
        //custom style align giua
        Map<String, Object> styleAlignCenter = new HashMap<>();
        styleAlignCenter.put(com.xdp.document.utils.Constants.ALIGN_KEY, com.xdp.document.utils.Constants.ALIGN_CENTER_KEY);


        listHeader.add(new ExcelHeader("accountCode", ConstantsAccounting.getLocalisedText("account-code") ));
        listHeader.add(new ExcelHeader("customerName", ConstantsAccounting.getLocalisedText("customer-name"), styleAlignLeft));

        ExcelHeader cellDocument1 = new ExcelHeader("openingBalance", ConstantsAccounting.getLocalisedText("opening-balance"), styleAlignLeft);
        cellDocument1.setChildren(List.of(new ExcelHeader("openDebitAmount", ConstantsAccounting.getLocalisedText("debit"), styleAlignLeft),
                new ExcelHeader("openCreditAmount", ConstantsAccounting.getLocalisedText("credit"), styleAlignLeft)));
        listHeader.add(cellDocument1);

        ExcelHeader cellDocument2 = new ExcelHeader("inBalance", ConstantsAccounting.getLocalisedText("in-balance"), styleAlignLeft);
        cellDocument2.setChildren(List.of(new ExcelHeader("debitAmount", ConstantsAccounting.getLocalisedText("debit"), styleAlignLeft),
                new ExcelHeader("creditAmount", ConstantsAccounting.getLocalisedText("credit"), styleAlignLeft)));
        listHeader.add(cellDocument2);

        ExcelHeader cellDocument3 = new ExcelHeader("closingBalance", ConstantsAccounting.getLocalisedText("closing-balance"), styleAlignLeft);
        cellDocument3.setChildren(List.of(new ExcelHeader("closeDebitAmount", ConstantsAccounting.getLocalisedText("debit"), styleAlignLeft),
                new ExcelHeader("closeCreditAmount", ConstantsAccounting.getLocalisedText("credit"), styleAlignLeft)));
        listHeader.add(cellDocument3);


        excelSheet.setHeaders(listHeader);
        excelSheet.setBody(listResult.stream().map(r -> {
            ExcelRow row = new ExcelRow();
            row.setData(r);
            return row;
        }).collect(Collectors.toList()));

        List<ExcelSheet> excelSheets = List.of(excelSheet);
        //goi ham xu ly export
        ExcelAccountingProcessor processor = new ExcelAccountingProcessor();
        ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();

        if(type.trim().equals("pdf")){
            processor.createTemplateToPdf(inputStream, excelSheets, byteArrayOutputStream);
        }
        else if(type.trim().equals("excel")){
            processor.createTemplate(inputStream, excelSheets, byteArrayOutputStream, SaveFormat.XLSX);
        }
        else {
            throw  new BusinessException(Constants.ValidationCode.type_not_found);
        }
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        if(type.trim().equals("pdf")){
            headers.setContentDispositionFormData("attachment", "example.pdf");
        }
        else if(type.trim().equals("excel")){
            headers.setContentDispositionFormData("attachment", "example.xlsx");
        }
        return new ResponseEntity<>(byteArrayOutputStream.toByteArray(), headers, HttpStatus.OK);
    }

    private  String formatAmount(BigDecimal amount){
        DecimalFormatSymbols symbols = new DecimalFormatSymbols();
        symbols.setGroupingSeparator(',');
        symbols.setDecimalSeparator('.');

        String pattern = "#,##0";
        DecimalFormat decimalFormat = new DecimalFormat(pattern, symbols);

        String result = decimalFormat.format(amount);
        return result;
    }

}
