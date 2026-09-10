package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.GlUpdateAccountHistoryDTO;
import com.xdp.erp.accounting.dto.HistoryReconcileChangeDTO;
import com.xdp.erp.accounting.dto.HistoryReconcileResultDTO;
import com.xdp.erp.accounting.model.AccountCustomerHistory;
import com.xdp.erp.accounting.model.AccountHistory;
import com.xdp.erp.accounting.model.CarryForward;
import com.xdp.erp.accounting.repo.AccountHistoryRepo;
import com.xdp.erp.accounting.repo.CarryForwardRepo;
import com.xdp.erp.accounting.repo.GlTransDetailsRepo;
import com.xdp.erp.accounting.repo.GlTransHeaderRepo;


import com.xdp.erp.accounting.share.dto.AccountHistoryDTO;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.md.sdk.dto.erp.PeriodDTO;
import lombok.extern.log4j.Log4j2;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;
import java.time.*;
import java.util.*;
import java.util.stream.Collectors;

import static com.xdp.erp.accounting.utils.ErrorUtil.errorMessage;


@Service
@Transactional
public class AccountHistoryService {

    private final AccountHistoryRepo repo;

    private final ErpMdModuleService erpMdModuleService;

    private final CarryForwardRepo carryForwardRepo;

    private final GlTransHeaderRepo glTransHeaderRepo;

    private final GlTransDetailsRepo glTransDetailsRepo;

    private final AccountHistoryLockService accountHistoryLockService;

    public AccountHistoryService(AccountHistoryRepo repo, ErpMdModuleService erpMdModuleService, CarryForwardRepo carryForwardRepo, GlTransHeaderRepo glTransHeaderRepo, GlTransDetailsRepo glTransDetailsRepo, AccountHistoryLockService accountHistoryLockService) {
        this.repo = repo;
        this.erpMdModuleService = erpMdModuleService;
        this.carryForwardRepo = carryForwardRepo;
        this.glTransHeaderRepo = glTransHeaderRepo;
        this.glTransDetailsRepo = glTransDetailsRepo;
        this.accountHistoryLockService = accountHistoryLockService;
    }


    /**
     * common validate
     **/
    public void valid(AccountHistoryDTO request) {

        if (request.getPeriodId() == null || request.getPeriodId() == 0l) {
            throw new BusinessException(Constants.ValidationCode.invalid_period_id);
        }
        if (request.getAccountId() == null || request.getAccountId() == 0l) {
            throw new BusinessException(Constants.ValidationCode.invalid_account_id);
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

        // Serialize concurrent create() calls for the same (cid, accountId) so the find-then-insert
        // below can't race across periods and create duplicate active history rows. Callers that need
        // several of these locks at once (e.g. GlTransHeaderService#finishRequest) should pre-acquire
        // them all via AccountHistoryLockService#acquireAll instead of relying on this single-key lock,
        // to avoid deadlocks; this call is then a harmless no-op re-lock of a key the transaction
        // already holds.
        accountHistoryLockService.acquire(accountHistoryLockService.glKey(cid, request.getAccountId()));

        AccountHistory exists = repo.findByCompanyIdAndAccountIdAndPeriodIdAndStatus(cid, request.getAccountId(), request.getPeriodId(), Constants.ENTITY_ACTIVE).orElse(null);

        if (exists == null) {

            AccountHistory obj = AccountHistory.of(cid, uid, request);

            AccountHistory lastAccountHistory = null;

            var listBeforePeriod = erpMdModuleService.getBeforePeriod(cid, uid, request.getPeriodId());

            //sort Date desc in array
            listBeforePeriod.sort(Comparator.comparing(PeriodDTO::getStartDate).reversed());

            var periodDTO = erpMdModuleService.getPeriod(cid, uid, request.getPeriodId());

            for (var beforePeriod : listBeforePeriod) {
                if (beforePeriod.getId().compareTo(periodDTO.getId()) != 0) {
                    var lineAccountHistory = repo.findByCompanyIdAndAccountIdAndPeriodIdAndStatus(cid, request.getAccountId(), beforePeriod.getId(), Constants.ENTITY_ACTIVE).orElse(null);
                    if (lineAccountHistory != null) {
                        lastAccountHistory = lineAccountHistory;
                        break;
                    }
                }
            }

            if (lastAccountHistory == null) {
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


            obj.setCompanyId(cid);
            obj.setCreateBy(uid);
            obj.setUpdateBy(uid);
            obj.setStatus(Constants.ENTITY_ACTIVE);
            obj = repo.save(obj);

            var afterDatePeriods = erpMdModuleService.getAfterPeriod(cid, uid, request.getPeriodId());
            return getAccountHistoryDTO(cid, request, obj, afterDatePeriods);

        } else {
            exists.setPtdCreditBalance(exists.getPtdCreditBalance());
            exists.setPtdDebitBalance(exists.getPtdDebitBalance());
            exists.setCreditAmount(exists.getCreditAmount().add(request.getCreditAmount()));
            exists.setDebitAmount(exists.getDebitAmount().add(request.getDebitAmount()));
            exists.setEndBalance(exists.getEndBalance().add(request.getCreditAmount()).add(request.getDebitAmount()));
            repo.save(exists);

            var afterDatePeriods = erpMdModuleService.getAfterPeriod(cid, uid, request.getPeriodId());
            return getAccountHistoryDTO(cid, request, exists, afterDatePeriods);
        }
    }

    private AccountHistoryDTO getAccountHistoryDTO(Long cid, AccountHistoryDTO request, AccountHistory exists, List<PeriodDTO> afterDatePeriods) {
        for (PeriodDTO period : afterDatePeriods) {
            var accountHistoryUpdate = repo.findByCompanyIdAndAccountIdAndPeriodIdAndStatus(cid, request.getAccountId(), period.getId(), Constants.ENTITY_ACTIVE).orElse(null);

            if (accountHistoryUpdate != null) {
                if (!Objects.equals(request.getDebitAmount(), BigDecimal.ZERO)) {
                    accountHistoryUpdate.setPtdDebitBalance(accountHistoryUpdate.getPtdDebitBalance().add(request.getDebitAmount()));
                } else if (!Objects.equals(request.getCreditAmount(), BigDecimal.ZERO)) {
                    accountHistoryUpdate.setPtdCreditBalance(accountHistoryUpdate.getPtdCreditBalance().add(request.getCreditAmount()));
                }

                accountHistoryUpdate.setEndBalance(accountHistoryUpdate.getEndBalance().add(request.getCreditAmount()).add(request.getDebitAmount()));
                repo.save(accountHistoryUpdate);
            }
//
//                if (accountHistoryUpdate.isNew() == false) {
//                    if (exists.getEndBalance().compareTo(BigDecimal.ZERO) == 1) {
//                        accountHistoryUpdate.setPtdDebitBalance(accountHistoryUpdate.getPtdDebitBalance().add(request.getDebitAmount()));
//                    } else if (exists.getEndBalance().compareTo(BigDecimal.ZERO) == -1) {
//                        accountHistoryUpdate.setPtdCreditBalance(accountHistoryUpdate.getPtdCreditBalance().add(request.getCreditAmount()));
//                    }
//                    accountHistoryUpdate.setEndBalance(accountHistoryUpdate.getEndBalance().add(request.getCreditAmount()).add(request.getDebitAmount()));
//                    accountHistoryUpdate = repo.save(accountHistoryUpdate);
//                }
        }

        return exists.toDTO();
    }


    /**
     * delete Account
     * cid : id of company update
     * uid: id of user update
     * id: id of record
     **/

    public AccountHistoryDTO markDelete(Long cid, String uid, Long id) {
        AccountHistory obj = repo.findByCompanyIdAndId(cid, id).orElseThrow(() -> new BusinessException(Constants.ValidationCode.data_not_found));
        obj.setStatus(Constants.ENTITY_INACTIVE);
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

        return repo.findByCompanyIdAndId(cid, id).orElseThrow(() -> new BusinessException(Constants.ValidationCode.data_not_found));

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

        var carryForward = carryForwardRepo.findByCompanyIdAndIdAndStatus(cid, carryForwardId, Constants.ENTITY_ACTIVE).orElseThrow(() -> new BusinessException(Constants.ValidationCode.data_not_found));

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

    public GlUpdateAccountHistoryDTO reUpdateAccountHistory(String periodIds, String accountIds) {

        GlUpdateAccountHistoryDTO result = new GlUpdateAccountHistoryDTO();

        var listPeriodIds = new ArrayList<Long>();
        var listAccountIds = new ArrayList<Long>();
        if (periodIds != null && !periodIds.isEmpty()) {
            var arrPeriodIds = periodIds.split(",");
            for (var periodId : arrPeriodIds) {
                listPeriodIds.add(Long.parseLong(periodId));
            }
        }
        if (accountIds != null && !accountIds.isEmpty()) {
            var arrAccountIds = accountIds.split(",");
            for (var accountId : arrAccountIds) {
                listAccountIds.add(Long.parseLong(accountId));
            }
        }

        // 0L = wildcard: this endpoint intentionally spans all companies (dedup key below includes companyId).
        var listGlItems = glTransHeaderRepo.listByGlUpdateHistory(0L, listPeriodIds, listAccountIds);
        listGlItems.sort(Comparator.comparing(GlUpdateAccountHistoryDTO::getAccountId)
                .thenComparing(GlUpdateAccountHistoryDTO::getPeriodId).reversed());

        //remove duplicate accountId, periodId in listGlItems
        var listGlItemsDistinct = listGlItems.stream().collect(
                Collectors.collectingAndThen(
                        Collectors.toCollection(() -> new TreeSet<>(Comparator.comparing(GlUpdateAccountHistoryDTO::getAccountId)
                                .thenComparing(GlUpdateAccountHistoryDTO::getPeriodId)
                                .thenComparing(GlUpdateAccountHistoryDTO::getCompanyId))), ArrayList::new)
        );
        listGlItemsDistinct.sort(Comparator.comparing(GlUpdateAccountHistoryDTO::getPostingDate));

        //sum local amount by customer, account, period in listGlItems
        List<GlUpdateAccountHistoryDTO> listGlItemsGroup = new ArrayList<>();
        for (GlUpdateAccountHistoryDTO glItemDistinct : listGlItemsDistinct) {
            GlUpdateAccountHistoryDTO listGlItemsGroupLine = new GlUpdateAccountHistoryDTO();
            var sumLocalDebitAmount = BigDecimal.ZERO;
            var sumLocalCreditAmount = BigDecimal.ZERO;
            //Loop listGlItems with condition
            for (GlUpdateAccountHistoryDTO glItem : listGlItems) {
                if (glItem.getAccountId().equals(glItemDistinct.getAccountId())
                        && glItem.getPeriodId().equals(glItemDistinct.getPeriodId())
                        && glItem.getCompanyId().equals(glItemDistinct.getCompanyId())) {
                    if (glItem.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                        sumLocalDebitAmount = sumLocalDebitAmount.add(glItem.getLocalAmount());
                    } else {
                        sumLocalCreditAmount = sumLocalCreditAmount.add(glItem.getLocalAmount());
                    }
                }
            }
            listGlItemsGroupLine.setCompanyId(glItemDistinct.getCompanyId());
            listGlItemsGroupLine.setCreateBy(glItemDistinct.getCreateBy());
            listGlItemsGroupLine.setAccountId(glItemDistinct.getAccountId());
            listGlItemsGroupLine.setPeriodId(glItemDistinct.getPeriodId());
            listGlItemsGroupLine.setDebitAmount(sumLocalDebitAmount);
            listGlItemsGroupLine.setCreditAmount(sumLocalCreditAmount);
            listGlItemsGroup.add(listGlItemsGroupLine);
        }

        for (GlUpdateAccountHistoryDTO glItem : listGlItemsGroup) {

            AccountHistory exists = repo.findByCompanyIdAndAccountIdAndPeriodIdAndStatus(
                    glItem.getCompanyId(),
                    glItem.getAccountId(),
                    glItem.getPeriodId(),
                    Constants.ENTITY_ACTIVE).orElse(null);

            if (exists == null) {

                AccountHistory obj = new AccountHistory();

                obj.setCompanyId(glItem.getCompanyId());
                obj.setCreateBy(glItem.getCreateBy());
                obj.setUpdateBy(glItem.getCreateBy());
                obj.setAccountId(glItem.getAccountId());
                obj.setPeriodId(glItem.getPeriodId());

                AccountHistory lastAccountHistory = null;

                var listBeforePeriod = erpMdModuleService.getBeforePeriod(glItem.getCompanyId(), glItem.getCreateBy(), glItem.getPeriodId());
                //sort Date desc in array
                listBeforePeriod.sort(Comparator.comparing(PeriodDTO::getStartDate));

                var periodDTO = erpMdModuleService.getPeriod(glItem.getCompanyId(), glItem.getCreateBy(), glItem.getPeriodId());

                for (var beforePeriod : listBeforePeriod) {
                    if (beforePeriod.getId().compareTo(periodDTO.getId()) != 0) {
                        var lineAccountHistory = repo.findByCompanyIdAndAccountIdAndPeriodIdAndStatus(
                                glItem.getCompanyId(),
                                glItem.getAccountId(),
                                beforePeriod.getId(),
                                Constants.ENTITY_ACTIVE).orElse(null);
                        if (lineAccountHistory != null) {
                            lastAccountHistory = lineAccountHistory;
                            break;
                        }
                    }
                }

                if (lastAccountHistory == null) {
                    obj.setPtdCreditBalance(BigDecimal.ZERO);
                    obj.setPtdDebitBalance(BigDecimal.ZERO);
                    obj.setCreditAmount(glItem.getCreditAmount());
                    obj.setDebitAmount(glItem.getDebitAmount());
                    obj.setEndBalance(glItem.getDebitAmount().add(glItem.getCreditAmount()));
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
                    obj.setCreditAmount(glItem.getCreditAmount());
                    obj.setDebitAmount(glItem.getDebitAmount());
                    obj.setEndBalance(glItem.getDebitAmount().add(glItem.getCreditAmount()).add(obj.getPtdCreditBalance()).add(obj.getPtdDebitBalance()));
                }

                obj.setCompanyId(glItem.getCompanyId());
                obj.setCreateBy(glItem.getCreateBy());
                obj.setUpdateBy(glItem.getCreateBy());
                obj.setStatus(Constants.ENTITY_ACTIVE);
                obj = repo.save(obj);

                var afterDatePeriods = erpMdModuleService.getAfterPeriod(glItem.getCompanyId(), glItem.getCreateBy(), glItem.getPeriodId());
                //sort Date asc in array
                afterDatePeriods.sort(Comparator.comparing(PeriodDTO::getStartDate));
                for (PeriodDTO period : afterDatePeriods) {
                    var accountHistoryUpdate = repo.findByCompanyIdAndAccountIdAndPeriodIdAndStatus(
                            glItem.getCompanyId(),
                            glItem.getAccountId(),
                            period.getId(),
                            Constants.ENTITY_ACTIVE).orElse(null);

                    if (accountHistoryUpdate != null) {
                        if (obj.getEndBalance().compareTo(BigDecimal.ZERO) > 0) {
                            accountHistoryUpdate.setPtdDebitBalance(accountHistoryUpdate.getPtdDebitBalance().add(obj.getDebitAmount()));
                        } else if (obj.getEndBalance().compareTo(BigDecimal.ZERO) < 0) {
                            accountHistoryUpdate.setPtdCreditBalance(accountHistoryUpdate.getPtdCreditBalance().add(obj.getCreditAmount()));
                        }
                        accountHistoryUpdate.setEndBalance(accountHistoryUpdate.getEndBalance().add(obj.getCreditAmount()).add(obj.getDebitAmount()));
                        accountHistoryUpdate = repo.save(accountHistoryUpdate);
                    }
                }
            } else {

                AccountHistory lastAccountHistory = null;

                var listBeforePeriod = erpMdModuleService.getBeforePeriod(glItem.getCompanyId(), glItem.getCreateBy(), glItem.getPeriodId());
                //sort Date desc in array
                listBeforePeriod.sort(Comparator.comparing(PeriodDTO::getStartDate).reversed());

                var periodDTO = erpMdModuleService.getPeriod(glItem.getCompanyId(), glItem.getCreateBy(), glItem.getPeriodId());

                for (var beforePeriod : listBeforePeriod) {
                    if (beforePeriod.getId().compareTo(periodDTO.getId()) != 0) {
                        var lineAccountHistory = repo.findByCompanyIdAndAccountIdAndPeriodIdAndStatus(
                                glItem.getCompanyId(),
                                glItem.getAccountId(),
                                beforePeriod.getId(),
                                Constants.ENTITY_ACTIVE).orElse(null);
                        if (lineAccountHistory != null) {
                            lastAccountHistory = lineAccountHistory;
                            break;
                        }
                    }
                }

                if (lastAccountHistory == null) {
                    exists.setPtdCreditBalance(BigDecimal.ZERO);
                    exists.setPtdDebitBalance(BigDecimal.ZERO);
                    exists.setCreditAmount(glItem.getCreditAmount());
                    exists.setDebitAmount(glItem.getDebitAmount());
                    exists.setEndBalance(glItem.getDebitAmount().add(glItem.getCreditAmount()));
                } else {
                    if (lastAccountHistory.getEndBalance().compareTo(BigDecimal.ZERO) > 0) {
                        exists.setPtdDebitBalance(lastAccountHistory.getEndBalance());
                        exists.setPtdCreditBalance(BigDecimal.ZERO);
                    } else if (lastAccountHistory.getEndBalance().compareTo(BigDecimal.ZERO) < 0) {
                        exists.setPtdCreditBalance(lastAccountHistory.getEndBalance());
                        exists.setPtdDebitBalance(BigDecimal.ZERO);
                    } else {
                        exists.setPtdCreditBalance(BigDecimal.ZERO);
                        exists.setPtdDebitBalance(BigDecimal.ZERO);
                    }
                    exists.setCreditAmount(glItem.getCreditAmount());
                    exists.setDebitAmount(glItem.getDebitAmount());
                    exists.setEndBalance(glItem.getDebitAmount().add(glItem.getCreditAmount()).add(exists.getPtdCreditBalance()).add(exists.getPtdDebitBalance()));
                }

                exists.setCompanyId(glItem.getCompanyId());
                exists.setCreateBy(glItem.getCreateBy());
                exists.setUpdateBy(glItem.getCreateBy());
                exists.setStatus(Constants.ENTITY_ACTIVE);
                exists = repo.save(exists);

                var afterDatePeriods = erpMdModuleService.getAfterPeriod(glItem.getCompanyId(), glItem.getCreateBy(), glItem.getPeriodId());
                //sort Date asc in array
                afterDatePeriods.sort(Comparator.comparing(PeriodDTO::getStartDate));
                AccountHistory currentAccountHistory = new AccountHistory();
                currentAccountHistory = exists;
                for (PeriodDTO period : afterDatePeriods) {
                    var accountHistoryUpdate = repo.findByCompanyIdAndAccountIdAndPeriodIdAndStatus(
                            glItem.getCompanyId(),
                            glItem.getAccountId(),
                            period.getId(),
                            Constants.ENTITY_ACTIVE).orElse(null);

                    if (accountHistoryUpdate != null) {
                        if (currentAccountHistory.getEndBalance().compareTo(BigDecimal.ZERO) > 0) {
                            accountHistoryUpdate.setPtdDebitBalance(currentAccountHistory.getEndBalance());
                        } else if (currentAccountHistory.getEndBalance().compareTo(BigDecimal.ZERO) < 0) {
                            accountHistoryUpdate.setPtdCreditBalance(currentAccountHistory.getEndBalance());
                        }
                        accountHistoryUpdate.setEndBalance(accountHistoryUpdate.getPtdCreditBalance().add(accountHistoryUpdate.getPtdDebitBalance()).add(accountHistoryUpdate.getCreditAmount()).add(accountHistoryUpdate.getDebitAmount()));
                        accountHistoryUpdate = repo.save(accountHistoryUpdate);
                        currentAccountHistory = accountHistoryUpdate;
                    }
                }
            }
        }
        return result;
    }

    public List<AccountHistory> getListAccountHistoryByAccountIds(Long cid ,List<Long> accountIds, List<Long> periodIds) {
        return repo.findByCompanyIdAndAccountIdInAndPeriodIdInAndStatus(cid, accountIds, periodIds, Constants.ENTITY_ACTIVE);
    }

    /**
     * Full reconciliation of AccountHistory (GL) against the current GlTransHeader/GlTransDetails data.
     * Unlike {@link #reUpdateAccountHistory}, this scans ALL periods for the given account scope (not just
     * periods that still have matching source rows), so it correctly finds and cleans up orphaned rows left
     * over from a since-corrected periodId. Runs strictly within cid.
     *
     * @param accountIds empty/null = all accounts
     * @param dryRun     when true (default), computes and returns the diff without writing to the DB
     */
    public HistoryReconcileResultDTO rebuildAccountHistory(Long cid, String uid, List<Long> accountIds, Boolean dryRun) {

        boolean isDryRun = dryRun == null || dryRun;
        List<Long> scopeAccountIds = orWildcard(accountIds);

        List<GlUpdateAccountHistoryDTO> rawItems = glTransHeaderRepo.listByGlUpdateHistory(cid, Collections.singletonList(0L), scopeAccountIds);

        Map<GlKey, BigDecimal[]> correctMap = new HashMap<>();
        for (GlUpdateAccountHistoryDTO item : rawItems) {
            GlKey key = new GlKey(item.getAccountId(), item.getPeriodId());
            BigDecimal[] amounts = correctMap.computeIfAbsent(key, k -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
            if (Constants.TRANSACTION_RECORD_TYPE_DEBIT.equals(item.getRecordType())) {
                amounts[0] = amounts[0].add(item.getLocalAmount());
            } else {
                amounts[1] = amounts[1].add(item.getLocalAmount());
            }
        }

        List<AccountHistory> existingRows = repo.findAllForReconcile(cid, scopeAccountIds, Constants.ENTITY_ACTIVE);

        // Group by key first (instead of a plain Map#put) so duplicate ACTIVE rows for the same
        // (accountId, periodId) — which should never happen but have in the past due to races that
        // predate AccountHistoryLockService — are detected instead of silently dropped: keep the most
        // recently created row as canonical and soft-delete the rest.
        Map<GlKey, List<AccountHistory>> existingByKey = new HashMap<>();
        for (AccountHistory row : existingRows) {
            existingByKey.computeIfAbsent(new GlKey(row.getAccountId(), row.getPeriodId()), k -> new ArrayList<>()).add(row);
        }

        Map<GlKey, AccountHistory> existingMap = new HashMap<>();
        List<AccountHistory> toDelete = new ArrayList<>();
        for (var entry : existingByKey.entrySet()) {
            List<AccountHistory> dup = entry.getValue();
            AccountHistory keep = dup.get(0);
            for (AccountHistory row : dup) {
                if (row.getId() > keep.getId()) {
                    keep = row;
                }
            }
            for (AccountHistory row : dup) {
                if (!row.getId().equals(keep.getId())) {
                    toDelete.add(row);
                }
            }
            existingMap.put(entry.getKey(), keep);
        }

        Set<GlKey> allKeys = new HashSet<>();
        allKeys.addAll(correctMap.keySet());
        allKeys.addAll(existingMap.keySet());

        Map<Long, List<GlChainRow>> survivorsByAccount = new HashMap<>();

        for (GlKey key : allKeys) {
            Long accountId = key.accountId();
            Long periodId = key.periodId();
            BigDecimal[] correctAmounts = correctMap.get(key);
            AccountHistory existing = existingMap.get(key);

            if (correctAmounts == null) {
                toDelete.add(existing);
                continue;
            }

            GlChainRow row = new GlChainRow();
            row.accountId = accountId;
            row.periodId = periodId;
            row.debit = correctAmounts[0];
            row.credit = correctAmounts[1];
            row.entity = existing;
            survivorsByAccount.computeIfAbsent(accountId, k -> new ArrayList<>()).add(row);
        }

        if (!survivorsByAccount.isEmpty()) {
            Map<Long, Integer> periodOrder = buildPeriodOrder(erpMdModuleService.getAllPeriodDTO(cid, uid));
            for (List<GlChainRow> rows : survivorsByAccount.values()) {
                rows.sort(Comparator.comparing(r -> periodOrder.getOrDefault(r.periodId, Integer.MAX_VALUE)));
                GlChainRow prev = null;
                for (GlChainRow row : rows) {
                    if (prev == null || prev.endBalance.compareTo(BigDecimal.ZERO) == 0) {
                        row.ptdDebit = BigDecimal.ZERO;
                        row.ptdCredit = BigDecimal.ZERO;
                    } else if (prev.endBalance.compareTo(BigDecimal.ZERO) > 0) {
                        row.ptdDebit = prev.endBalance;
                        row.ptdCredit = BigDecimal.ZERO;
                    } else {
                        row.ptdCredit = prev.endBalance;
                        row.ptdDebit = BigDecimal.ZERO;
                    }
                    row.endBalance = row.ptdDebit.add(row.ptdCredit).add(row.debit).add(row.credit);
                    prev = row;
                }
            }
        }

        // Build the diff report from the FINAL chained state (ptd/endBalance included), after the cascade
        // above has run — not from the raw debit/credit comparison — so dryRun=true shows exactly what
        // dryRun=false would write, including rows whose own debit/credit didn't change but whose
        // ptd/endBalance shifted because an earlier period in the same account was created/fixed/removed.
        List<HistoryReconcileChangeDTO> changes = new ArrayList<>();
        int created = 0, updated = 0, deleted = 0, unchanged = 0;

        for (AccountHistory del : toDelete) {
            deleted++;
            changes.add(HistoryReconcileChangeDTO.builder()
                    .action("DELETE")
                    .accountId(del.getAccountId())
                    .periodId(del.getPeriodId())
                    .before(balanceMap(del))
                    .build());
        }

        for (List<GlChainRow> rows : survivorsByAccount.values()) {
            for (GlChainRow row : rows) {
                AccountHistory existing = row.entity;
                if (existing == null) {
                    created++;
                    changes.add(HistoryReconcileChangeDTO.builder()
                            .action("CREATE")
                            .accountId(row.accountId)
                            .periodId(row.periodId)
                            .after(balanceMap(row))
                            .build());
                } else if (hasDiff(existing, row)) {
                    updated++;
                    changes.add(HistoryReconcileChangeDTO.builder()
                            .action("UPDATE")
                            .accountId(row.accountId)
                            .periodId(row.periodId)
                            .before(balanceMap(existing))
                            .after(balanceMap(row))
                            .build());
                } else {
                    unchanged++;
                }
            }
        }

        if (!isDryRun) {
            // Serialize against concurrent create() calls, and against each other, on the same accounts
            // before writing anything. Combine survivor + delete accounts into a single sorted set and
            // acquire through acquireAll (rather than two separate un-coordinated acquire() loops) so the
            // lock order is always ascending accountId, matching the convention used everywhere else this
            // service takes more than one AccountHistory lock at a time.
            Set<Long> lockAccountIds = new TreeSet<>(survivorsByAccount.keySet());
            for (AccountHistory del : toDelete) {
                lockAccountIds.add(del.getAccountId());
            }
            accountHistoryLockService.acquireAll(
                    lockAccountIds.stream().map(accId -> accountHistoryLockService.glKey(cid, accId)).collect(Collectors.toList()));

            for (AccountHistory del : toDelete) {
                del.setStatus(Constants.ENTITY_INACTIVE);
                del.setUpdateBy(uid);
            }
            if (!toDelete.isEmpty()) repo.saveAll(toDelete);

            List<AccountHistory> toSave = new ArrayList<>();
            for (List<GlChainRow> rows : survivorsByAccount.values()) {
                for (GlChainRow row : rows) {
                    AccountHistory entity = row.entity;
                    if (entity == null) {
                        entity = new AccountHistory();
                        entity.setCompanyId(cid);
                        entity.setCreateBy(uid);
                        entity.setAccountId(row.accountId);
                        entity.setPeriodId(row.periodId);
                        entity.setStatus(Constants.ENTITY_ACTIVE);
                    }
                    entity.setDebitAmount(row.debit);
                    entity.setCreditAmount(row.credit);
                    entity.setPtdDebitBalance(row.ptdDebit);
                    entity.setPtdCreditBalance(row.ptdCredit);
                    entity.setEndBalance(row.endBalance);
                    entity.setUpdateBy(uid);
                    toSave.add(entity);
                }
            }
            if (!toSave.isEmpty()) repo.saveAll(toSave);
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

    /** True if any persisted amount/balance field differs from the freshly computed chain row. */
    private static boolean hasDiff(AccountHistory existing, GlChainRow row) {
        return nz(existing.getDebitAmount()).compareTo(row.debit) != 0
                || nz(existing.getCreditAmount()).compareTo(row.credit) != 0
                || nz(existing.getPtdDebitBalance()).compareTo(row.ptdDebit) != 0
                || nz(existing.getPtdCreditBalance()).compareTo(row.ptdCredit) != 0
                || nz(existing.getEndBalance()).compareTo(row.endBalance) != 0;
    }

    private static BigDecimal nz(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }

    /** Null-safe composite key — never parsed back from a string, so a null accountId/periodId can't blow up. */
    private record GlKey(Long accountId, Long periodId) {
    }

    private static class GlChainRow {
        Long accountId;
        Long periodId;
        BigDecimal debit;
        BigDecimal credit;
        BigDecimal ptdDebit = BigDecimal.ZERO;
        BigDecimal ptdCredit = BigDecimal.ZERO;
        BigDecimal endBalance = BigDecimal.ZERO;
        AccountHistory entity;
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

    private static Map<String, BigDecimal> balanceMap(BigDecimal debit, BigDecimal credit, BigDecimal ptdDebit, BigDecimal ptdCredit, BigDecimal endBalance) {
        Map<String, BigDecimal> m = new LinkedHashMap<>();
        m.put("debitAmount", debit);
        m.put("creditAmount", credit);
        m.put("ptdDebitBalance", ptdDebit);
        m.put("ptdCreditBalance", ptdCredit);
        m.put("endBalance", endBalance);
        return m;
    }

    private static Map<String, BigDecimal> balanceMap(AccountHistory h) {
        return balanceMap(nz(h.getDebitAmount()), nz(h.getCreditAmount()), nz(h.getPtdDebitBalance()), nz(h.getPtdCreditBalance()), nz(h.getEndBalance()));
    }

    private static Map<String, BigDecimal> balanceMap(GlChainRow r) {
        return balanceMap(r.debit, r.credit, r.ptdDebit, r.ptdCredit, r.endBalance);
    }

    private static List<Long> orWildcard(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.singletonList(0L);
        }
        return ids;
    }
}