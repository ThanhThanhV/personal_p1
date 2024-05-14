package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.reportDetailAccount.DetailAccountDTO;
import com.xdp.erp.accounting.dto.trialBalance.AccountTrialBalanceDTO;
import com.xdp.erp.accounting.dto.trialBalance.TrialBalanceDTO;
import com.xdp.erp.accounting.model.*;
import com.xdp.erp.accounting.repo.*;
import com.xdp.erp.md.share.dto.AccountDTO;
import com.xdp.erp.md.share.dto.ExtendPeriodDTO;
import com.xdp.erp.md.share.dto.PeriodDTO;
import com.xdp.erp.md.share.utils.Constants;
import com.xdp.lib.exceptions.BusinessException;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class TrialBalanceService {

    private final AccountHistoryRepo accountHistoryRepo;

    private final ErpMdModuleService erpMdModuleService;

    private final OffsettingItemRepo offsettingDetailRepo;

    private final ArTransDetailsRepo arTransDetailsRepo;

    private final ApTransDetailsRepo apTransDetailsRepo;

    private final GlTransDetailsRepo glTransDetailsRepo;

    private final ArTransHeaderRepo arTransHeaderRepo;

    private final ApTransHeaderRepo apTransHeaderRepo;

    public TrialBalanceService(AccountHistoryRepo accountHistoryRepo, ErpMdModuleService erpMdModuleService, OffsettingItemRepo offsettingDetailRepo, ArTransDetailsRepo arTransDetailsRepo, ApTransDetailsRepo apTransDetailsRepo, GlTransDetailsRepo glTransDetailsRepo, ArTransHeaderRepo arTransHeaderRepo, ApTransHeaderRepo apTransHeaderRepo) {
        this.accountHistoryRepo = accountHistoryRepo;
        this.erpMdModuleService = erpMdModuleService;
        this.offsettingDetailRepo = offsettingDetailRepo;
        this.arTransDetailsRepo = arTransDetailsRepo;
        this.apTransDetailsRepo = apTransDetailsRepo;
        this.glTransDetailsRepo = glTransDetailsRepo;
        this.arTransHeaderRepo = arTransHeaderRepo;
        this.apTransHeaderRepo = apTransHeaderRepo;
    }

    public TrialBalanceDTO reportTrialBalance(Long cid, String uid, Long fiscalYearId, Long fromPeriod, Long toPeriod, Long sobId) {
        List<AccountDTO> listAccount = erpMdModuleService.listAccountBySobId(cid, uid, sobId);
        if (ObjectUtils.isEmpty(listAccount)) {
            return new TrialBalanceDTO();
        }
        List<Long> accountIds = listAccount.stream().map(AccountDTO::getId).collect(Collectors.toList());
        List<ExtendPeriodDTO> periodDTOS = new ArrayList<>();
        if (Objects.nonNull(fiscalYearId)) {
            periodDTOS = erpMdModuleService.getPeriodByFiscalYearId(cid, uid, fiscalYearId);
        }
        ExtendPeriodDTO fromPeriodDTO = periodDTOS.stream().filter(p -> p.getId().equals(fromPeriod)).findFirst().orElse(null);

        ExtendPeriodDTO toPeriodDTO = periodDTOS.stream().filter(p -> p.getId().equals(toPeriod)).findFirst().orElse(null);
        if (Objects.isNull(fromPeriodDTO) || Objects.isNull(toPeriodDTO)) {
            throw new BusinessException("Not-found-period-in-fiscal-year");
        }

        List<PeriodDTO> listBeforeFromPeriod = erpMdModuleService.getBeforePeriod(cid, uid, fromPeriodDTO.getId());
        //sort Date desc in array
        listBeforeFromPeriod.sort(Comparator.comparing(PeriodDTO::getStartDate).reversed());
        var listAllPeriod = erpMdModuleService.getAllPeriodDTO(cid, uid);
        Map<Long, PeriodDTO> listBeforeFromPeriodMap = listAllPeriod.stream().collect(Collectors.toMap(PeriodDTO::getId, Function.identity()));

        TrialBalanceDTO trialBalanceDTO = new TrialBalanceDTO();

        List<AccountHistory> accountListHistory = accountHistoryRepo.getAccountHistoryInRangeIdsAndPeriodIds(cid, accountIds, List.of(fromPeriodDTO.getId()));
        Map<Long, AccountHistory> accountHistoryMap = accountListHistory.stream().collect(Collectors.toMap(AccountHistory::getAccountId, Function.identity()));

        var listAccountHistoryPeriodsBefore = accountHistoryRepo.findByCompanyIdAndAccountIdInAndPeriodIdInAndStatus(cid, accountIds, listBeforeFromPeriod.stream().map(PeriodDTO::getId).collect(Collectors.toList()), Constants.ENTITY_ACTIVE);
        Map<Long, List<AccountHistory>> listAccountHistoryPeriodsBeforeMap = listAccountHistoryPeriodsBefore.stream().collect(Collectors.groupingBy(AccountHistory::getAccountId));

        List<AccountTrialBalanceDTO> accountTrialBalanceDTOS = new ArrayList<>();

        List<DetailAccountDTO> detailAccountDTOS = offsettingDetailRepo.findForReportDetailInAccount(cid, fromPeriodDTO.getStartDate(), toPeriodDTO.getEndDate(), accountIds);

        List<Long> funcIds = detailAccountDTOS.stream().map(DetailAccountDTO::getFuncId).collect(Collectors.toList());

        List<ArTransHeader> arTransHeaders = arTransHeaderRepo.findAllByCompanyIdAndStatusAndIdIn(cid, Constants.ENTITY_ACTIVE, funcIds);
        Map<Long, ArTransHeader> arTransHeaderMap = arTransHeaders.stream().collect(Collectors.toMap(ArTransHeader::getId, Function.identity()));

        List<ApTransHeader> apTransHeaders = apTransHeaderRepo.findAllByCompanyIdAndStatusAndIdIn(cid, Constants.ENTITY_ACTIVE, funcIds);
        Map<Long, ApTransHeader> apTransHeaderMap = apTransHeaders.stream().collect(Collectors.toMap(ApTransHeader::getId, Function.identity()));

        List<Long> referenceIds = new ArrayList<>();

        for (DetailAccountDTO detailAccountDTO : detailAccountDTOS) {
            referenceIds.add(detailAccountDTO.getReferenceCreditId());
            referenceIds.add(detailAccountDTO.getReferenceDebitId());
        }

        List<ArTransDetails> arTransDetails = arTransDetailsRepo.findAllByCompanyIdAndIdInAndStatus(cid, referenceIds, Constants.STATUS_ACTIVE);
        Map<Long, ArTransDetails> arTransDetailsMap = arTransDetails.stream().collect(Collectors.toMap(ArTransDetails::getId, Function.identity()));

        List<ApTransDetails> apTransDetails = apTransDetailsRepo.findAllByCompanyIdAndIdInAndStatus(cid, referenceIds, Constants.STATUS_ACTIVE);
        Map<Long, ApTransDetails> apTransDetailsMap = apTransDetails.stream().collect(Collectors.toMap(ApTransDetails::getId, Function.identity()));
        BigDecimal totalPtdDebitAmount = BigDecimal.ZERO;
        BigDecimal totalPtdCreditAmount = BigDecimal.ZERO;

        BigDecimal totalDebitAmount = BigDecimal.ZERO;
        BigDecimal totalCreditAmount = BigDecimal.ZERO;

        BigDecimal totalEndDebitAmount = BigDecimal.ZERO;
        BigDecimal totalEndCreditAmount = BigDecimal.ZERO;
        for (AccountDTO accountDTO : listAccount) {
            List<DetailAccountDTO> detailAccountDTOList = detailAccountDTOS
                    .stream()
                    .filter(d -> d.getDebitAccountId().equals(accountDTO.getId()) || d.getCreditAccountId().equals(accountDTO.getId()))
                    .collect(Collectors.toList());

            AccountTrialBalanceDTO accountTrial = new AccountTrialBalanceDTO();
            accountTrial.setAccountId(accountDTO.getId());
            accountTrial.setAccountName(accountDTO.getAccountName());
            accountTrial.setAccountCode(accountDTO.getAccountCode());

            BigDecimal ptdDebitAmount = BigDecimal.ZERO;
            BigDecimal ptdCreditAmount = BigDecimal.ZERO;

            BigDecimal debitAmount = BigDecimal.ZERO;
            BigDecimal creditAmount = BigDecimal.ZERO;

            BigDecimal endDebitAmount = BigDecimal.ZERO;
            BigDecimal endCreditAmount = BigDecimal.ZERO;

            //ky dau
//            List<PeriodDTO> beforePeriod = new ArrayList<>(listBeforeFromPeriod);
//            beforePeriod.remove(0);
//            AccountHistory accountHistoryFromPeriod = accountHistory.stream()
//                    .filter(ah -> ah.getAccountId().equals(accountDTO.getId())
//                            && ah.getPeriodId().equals(fromPeriodDTO.getId()))
//                    .findFirst().orElse(null);
//            if(accountHistoryFromPeriod == null) {
//                accountHistoryFromPeriod = getAccountHistoryInBeforePeriod(accountDTO.getId(), cid, beforePeriod);
//            }
//            if(accountHistoryFromPeriod != null){
//                if(accountHistoryFromPeriod.getPeriodId().equals(fromPeriodDTO.getId())) {
//                    ptdDebitAmount = ptdDebitAmount.add(accountHistoryFromPeriod.getPtdDebitBalance());
//                    ptdCreditAmount = ptdCreditAmount.add(accountHistoryFromPeriod.getPtdCreditBalance());
//                } else {
//                    if (accountHistoryFromPeriod.getEndBalance().compareTo(BigDecimal.ZERO) >= 0 ) {
//                        ptdDebitAmount = ptdDebitAmount.add(accountHistoryFromPeriod.getEndBalance());
//                    } else {
//                        ptdCreditAmount = ptdCreditAmount.add(accountHistoryFromPeriod.getEndBalance());
//                    }
//                }
//            }

            AccountHistory accountHistory = accountHistoryMap.get(accountDTO.getId());

            var sumAmount = BigDecimal.ZERO;
            if (accountHistory != null) {
                sumAmount = sumAmount.add(accountHistory.getPtdCreditBalance().add(accountHistory.getPtdDebitBalance()));
            } else if (listAccountHistoryPeriodsBeforeMap.containsKey(accountDTO.getId())) {
                List<AccountHistory> accountHistories = listAccountHistoryPeriodsBeforeMap.get(accountDTO.getId());

                if (accountHistories != null && !accountHistories.isEmpty()) {
                    Comparator<AccountHistory> comParseAccount = (f1, f2) -> {
                        PeriodDTO periodDTO1 = listBeforeFromPeriodMap.get(f1.getPeriodId());
                        PeriodDTO periodDTO2 = listBeforeFromPeriodMap.get(f2.getPeriodId());
                        return periodDTO1.getStartDate().compareTo(periodDTO2.getStartDate());
                    };

                    accountHistories.sort(comParseAccount);

                    accountHistory = accountHistories.stream().reduce((first, second) -> second).get();
                    sumAmount = accountHistory.getEndBalance();
                }
            }

            if (sumAmount.compareTo(BigDecimal.ZERO) >= 0) {
                ptdDebitAmount = ptdDebitAmount.add(sumAmount);
            } else {
                ptdCreditAmount = ptdCreditAmount.add(sumAmount);
            }
            for (DetailAccountDTO detailAccountDTO : detailAccountDTOList) {
                if (detailAccountDTO.getFuncId() != null) {
                    if (arTransHeaderMap.containsKey(detailAccountDTO.getFuncId())) {
                        if (!arTransHeaderMap.get(detailAccountDTO.getFuncId()).getCancelStatus().equals(Constants.CANCEL_STATUS_NORMAL)) {
                            continue;
                        }
                    } else if (apTransHeaderMap.containsKey(detailAccountDTO.getFuncId())) {
                        if (!apTransHeaderMap.get(detailAccountDTO.getFuncId()).getCancelStatus().equals(Constants.CANCEL_STATUS_NORMAL)) {
                            continue;
                        }
                    }
                }

                if (accountDTO.getReconAccountType() == null || (accountDTO.getReconAccountType() != null && accountDTO.getReconAccountType().equals(Constants.RECON_ACCOUNT_TYPE.asset.v()))) {
                    if (detailAccountDTO.getDebitAccountId().equals(accountDTO.getId())) {
                        debitAmount = getAmount(debitAmount, detailAccountDTO);
                    }
                    if (detailAccountDTO.getCreditAccountId().equals(accountDTO.getId())) {
                        creditAmount = getAmount(creditAmount, detailAccountDTO);
                    }
                } else if (accountDTO.getReconAccountType() != null && accountDTO.getReconAccountType().equals(Constants.RECON_ACCOUNT_TYPE.customer.v())) {
                    if (detailAccountDTO.getDebitAccountId().equals(accountDTO.getId()) && !detailAccountDTO.getCreditAccountId().equals(accountDTO.getId())) {
                        debitAmount = getAmount(debitAmount, detailAccountDTO);
                    } else if (detailAccountDTO.getCreditAccountId().equals(accountDTO.getId()) && !detailAccountDTO.getDebitAccountId().equals(accountDTO.getId())) {
                        creditAmount = getAmount(creditAmount, detailAccountDTO);
                    } else {
                        if (arTransDetailsMap.containsKey(detailAccountDTO.getReferenceCreditId()) && arTransDetailsMap.containsKey(detailAccountDTO.getReferenceDebitId())) {
                            ArTransDetails arTransDetailCredit = arTransDetailsMap.get(detailAccountDTO.getReferenceCreditId());

                            ArTransDetails arTransDetailDebit = arTransDetailsMap.get(detailAccountDTO.getReferenceDebitId());

                            if (arTransDetailCredit.getCustomerId() != null &&
                                    arTransDetailDebit.getCustomerId() != null &&
                                    !arTransDetailCredit.getCustomerId().equals(arTransDetailDebit.getCustomerId())) {
                                if (detailAccountDTO.getPostingType().equals(Constants.TRANSACTION_POSTING_TYPE.common.v()) || detailAccountDTO.getPostingType().equals(Constants.TRANSACTION_POSTING_TYPE.invert.v())) {
                                    creditAmount = creditAmount.add(detailAccountDTO.getLocalAmount().abs());
                                    debitAmount = debitAmount.add(detailAccountDTO.getLocalAmount().abs());
                                } else if (detailAccountDTO.getPostingType().equals(Constants.TRANSACTION_POSTING_TYPE.negative.v())) {
                                    creditAmount = creditAmount.subtract(detailAccountDTO.getLocalAmount().abs());
                                    debitAmount = debitAmount.subtract(detailAccountDTO.getLocalAmount().abs());
                                }
                            }
                        }
                    }
                } else if (accountDTO.getReconAccountType() != null && accountDTO.getReconAccountType().equals(Constants.RECON_ACCOUNT_TYPE.vendor.v())) {
                    if (detailAccountDTO.getDebitAccountId().equals(accountDTO.getId()) && !detailAccountDTO.getCreditAccountId().equals(accountDTO.getId())) {
                        debitAmount = getAmount(debitAmount, detailAccountDTO);
                    } else if (detailAccountDTO.getCreditAccountId().equals(accountDTO.getId()) && !detailAccountDTO.getDebitAccountId().equals(accountDTO.getId())) {
                        creditAmount = getAmount(creditAmount, detailAccountDTO);
                    } else {
                        if (apTransDetailsMap.containsKey(detailAccountDTO.getReferenceCreditId()) && apTransDetailsMap.containsKey(detailAccountDTO.getReferenceDebitId())) {
                            ApTransDetails apTransDetailCredit = apTransDetailsMap.get(detailAccountDTO.getReferenceCreditId());
                            ApTransDetails apTransDetailDebit = apTransDetailsMap.get(detailAccountDTO.getReferenceDebitId());

                            if (apTransDetailCredit.getVendorId() != null &&
                                    apTransDetailDebit.getVendorId() != null &&
                                    !apTransDetailCredit.getVendorId().equals(apTransDetailDebit.getVendorId())) {
                                if (detailAccountDTO.getPostingType().equals(Constants.TRANSACTION_POSTING_TYPE.common.v()) || detailAccountDTO.getPostingType().equals(Constants.TRANSACTION_POSTING_TYPE.invert.v())) {
                                    creditAmount = creditAmount.add(detailAccountDTO.getLocalAmount().abs());
                                    debitAmount = debitAmount.add(detailAccountDTO.getLocalAmount().abs());
                                } else if (detailAccountDTO.getPostingType().equals(Constants.TRANSACTION_POSTING_TYPE.negative.v())) {
                                    creditAmount = creditAmount.subtract(detailAccountDTO.getLocalAmount().abs());
                                    debitAmount = debitAmount.subtract(detailAccountDTO.getLocalAmount().abs());
                                }
                            }
                        }
                    }
                }
            }

            BigDecimal endBalance = ptdDebitAmount.add(ptdCreditAmount).add(debitAmount).subtract(creditAmount);
            if (endBalance.compareTo(BigDecimal.ZERO) > 0) {
                endDebitAmount = endBalance;
            } else {
                endCreditAmount = endBalance;
            }
            accountTrial.setPtdDebitAmount(ptdDebitAmount);
            accountTrial.setPtdCreditAmount(ptdCreditAmount);
            accountTrial.setDebitAmount(debitAmount);
            accountTrial.setCreditAmount(creditAmount);
            accountTrial.setEndDebitAmount(endDebitAmount);
            accountTrial.setEndCreditAmount(endCreditAmount);
            accountTrialBalanceDTOS.add(accountTrial);
            totalPtdDebitAmount=totalPtdDebitAmount.add(ptdDebitAmount);
            totalPtdCreditAmount=totalPtdCreditAmount.add(ptdCreditAmount);
            totalCreditAmount=totalCreditAmount.add(creditAmount);
            totalDebitAmount=totalDebitAmount.add(debitAmount);
            totalEndDebitAmount=totalEndDebitAmount.add(endDebitAmount);
            totalEndCreditAmount=totalEndCreditAmount.add(endCreditAmount);
            totalCreditAmount=totalCreditAmount.add(endCreditAmount);
        }


//        for(AccountTrialBalanceDTO accountTrialDTO : accountTrialBalanceDTOS) {
//            totalPtdDebitAmount = totalPtdDebitAmount.add(accountTrialDTO.getPtdDebitAmount());
//            totalPtdCreditAmount = totalPtdCreditAmount.add(accountTrialDTO.getPtdCreditAmount());
//            totalCreditAmount = totalCreditAmount.add(accountTrialDTO.getCreditAmount());
//            totalDebitAmount = totalDebitAmount.add(accountTrialDTO.getDebitAmount());
//            totalEndDebitAmount = totalEndDebitAmount.add(accountTrialDTO.getEndDebitAmount());
//            totalEndCreditAmount = totalEndCreditAmount.add(accountTrialDTO.getEndCreditAmount());
//        }
        accountTrialBalanceDTOS.sort(Comparator.comparing(AccountTrialBalanceDTO::getAccountCode));
        trialBalanceDTO.setAccountTrialBalanceDTO(accountTrialBalanceDTOS);
        trialBalanceDTO.setTotalPtdDebitAmount(totalPtdDebitAmount);
        trialBalanceDTO.setTotalPtdCreditAmount(totalPtdCreditAmount);
        trialBalanceDTO.setTotalDebitAmount(totalDebitAmount);
        trialBalanceDTO.setTotalCreditAmount(totalCreditAmount);
        trialBalanceDTO.setTotalEndDebitAmount(totalEndDebitAmount);
        trialBalanceDTO.setTotalEndCreditAmount(totalEndCreditAmount);
        return trialBalanceDTO;
    }

    private BigDecimal getAmount(BigDecimal amount, DetailAccountDTO detailAccountDTO) {
        if (detailAccountDTO.getPostingType().equals(Constants.TRANSACTION_POSTING_TYPE.common.v()) || detailAccountDTO.getPostingType().equals(Constants.TRANSACTION_POSTING_TYPE.invert.v())) {
            amount = amount.add(detailAccountDTO.getLocalAmount().abs());
        } else if (detailAccountDTO.getPostingType().equals(Constants.TRANSACTION_POSTING_TYPE.negative.v())) {
            amount = amount.subtract(detailAccountDTO.getLocalAmount().abs());
        }
        return amount;
    }

    private AccountHistory getAccountHistoryInBeforePeriod(Long accountId, Long cid,
                                                           List<PeriodDTO> listBeforePeriod) {
        AccountHistory accountHistory = null;
        for (PeriodDTO periodDTO : listBeforePeriod) {
            accountHistory = accountHistoryRepo.getAccountHistoryByIdAndPeriodId(cid, accountId, periodDTO.getId());
            if (accountHistory != null) {
                break;
            }
        }
        return accountHistory;
    }
}
