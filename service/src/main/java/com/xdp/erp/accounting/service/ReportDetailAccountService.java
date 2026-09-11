package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.reportDetailAccount.DetailAccountDTO;
import com.xdp.erp.accounting.dto.reportDetailAccount.ReportDetailAccountDTO;
import com.xdp.erp.accounting.model.*;
import com.xdp.erp.accounting.repo.*;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.erp.accounting.utils.DateTimeUtils;
import com.xdp.erp.accounting.utils.GlSignedAmountResolver;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.MapperUtils;
import com.xdp.md.sdk.dto.erp.ErpAccountDTO;
import com.xdp.md.sdk.dto.erp.PeriodDTO;
import org.springframework.stereotype.Service;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import java.time.*;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class ReportDetailAccountService {

    private final OffsettingItemRepo offsettingDetailRepo;

    private final ErpMdModuleService erpMdModuleService;

    private final AccountHistoryRepo accountHistoryRepo;

    private final OffsettingAccountHistoryRepo offsettingAccountHistoryRepo;

    private final ArTransDetailsRepo arTransDetailsRepo;

    private final ApTransDetailsRepo apTransDetailsRepo;

    private final GlTransDetailsRepo glTransDetailsRepo;
    private final GlTransHeaderRepo glTransHeaderRepo;
    private final ArTransHeaderRepo arTransHeaderRepo;

    private final ApTransHeaderRepo apTransHeaderRepo;

    public ReportDetailAccountService(OffsettingItemRepo offsettingDetailRepo, ErpMdModuleService erpMdModuleService, AccountHistoryRepo accountHistoryRepo, OffsettingAccountHistoryRepo offsettingAccountHistoryRepo, ArTransDetailsRepo arTransDetailsRepo, ApTransDetailsRepo apTransDetailsRepo, GlTransDetailsRepo glTransDetailsRepo, ArTransHeaderRepo arTransHeaderRepo, ApTransHeaderRepo apTransHeaderRepo, GlTransHeaderRepo glTransHeaderRepo) {
        this.offsettingDetailRepo = offsettingDetailRepo;
        this.erpMdModuleService = erpMdModuleService;
        this.accountHistoryRepo = accountHistoryRepo;
        this.offsettingAccountHistoryRepo = offsettingAccountHistoryRepo;
        this.arTransDetailsRepo = arTransDetailsRepo;
        this.apTransDetailsRepo = apTransDetailsRepo;
        this.glTransDetailsRepo = glTransDetailsRepo;
        this.arTransHeaderRepo = arTransHeaderRepo;
        this.apTransHeaderRepo = apTransHeaderRepo;
        this.glTransHeaderRepo = glTransHeaderRepo;
    }

    public ReportDetailAccountDTO reportDetailAccount(Long cid, String uid, Instant fromDate, Instant toDate, Long accountId, Long accountIdOffset, String search) {
        ReportDetailAccountDTO reportDetailAccountDTO = new ReportDetailAccountDTO();
        PeriodDTO fromPeriodDTO = erpMdModuleService.getPeriodByDate(cid, uid, fromDate);
        if (fromPeriodDTO == null) {
            throw new BusinessException(Constants.ValidationCode.period_not_found);
        }

        if (accountIdOffset == null) {
            accountIdOffset = -1L;
        }
        List<PeriodDTO> listBeforeFromPeriod = erpMdModuleService.getBeforePeriod(cid, uid, fromPeriodDTO.getId());
        //sort Date desc in array
        listBeforeFromPeriod.sort(Comparator.comparing(PeriodDTO::getStartDate).reversed());

        var listAllPeriod = erpMdModuleService.getAllPeriodDTO(cid, uid);
        Map<Long, PeriodDTO> listBeforeFromPeriodMap = listAllPeriod.stream().collect(Collectors.toMap(PeriodDTO::getId, Function.identity()));

        ErpAccountDTO accountDTO = erpMdModuleService.getAccountById(uid, cid, accountId);

        List<OffsettingAccountHistory> currentHistoryList = offsettingAccountHistoryRepo.findByCompanyIdAndAccountIdInAndPeriodIdInAndStatus(
                cid, Collections.singletonList(accountId), Collections.singletonList(fromPeriodDTO.getId()), Constants.ENTITY_ACTIVE);
        OffsettingAccountHistory accountHistory = currentHistoryList.isEmpty() ? null : currentHistoryList.get(0);

        var listAccountHistoryPeriodsBefore = offsettingAccountHistoryRepo.findByCompanyIdAndAccountIdInAndPeriodIdInAndStatus(
                cid, Collections.singletonList(accountId), listBeforeFromPeriod.stream().map(PeriodDTO::getId).collect(Collectors.toList()), Constants.ENTITY_ACTIVE);

        // openingDebitBalance/openingCreditBalance và closingDebitBalance/closingCreditBalance của
        // offsetting_account_history đều lưu không âm (2 cột tách biệt) — khác ptdDebitBalance/
        // ptdCreditBalance bên AccountHistory (cột Có mang dấu âm) — nên quy về số dư ròng có dấu
        // (dương = dư Nợ, âm = dư Có) bằng debit - credit thay vì cộng trực tiếp.
        if (accountHistory != null) {
            var sumAmount = nullSafe(accountHistory.getOpeningDebitBalance()).subtract(nullSafe(accountHistory.getOpeningCreditBalance()));

            reportDetailAccountDTO.setPtdOpenAmount(sumAmount);
        } else if (!listAccountHistoryPeriodsBefore.isEmpty()) {
            Comparator<OffsettingAccountHistory> comParseAccount = (f1, f2) -> {
                PeriodDTO periodDTO1 = listBeforeFromPeriodMap.get(f1.getPeriodId());
                PeriodDTO periodDTO2 = listBeforeFromPeriodMap.get(f2.getPeriodId());
                return periodDTO1.getStartDate().compareTo(periodDTO2.getStartDate());
            };

            listAccountHistoryPeriodsBefore.sort(comParseAccount);

            OffsettingAccountHistory lastHistory = listAccountHistoryPeriodsBefore.stream().reduce((first, second) -> second).get();

            var sumAmount = nullSafe(lastHistory.getClosingDebitBalance()).subtract(nullSafe(lastHistory.getClosingCreditBalance()));
            reportDetailAccountDTO.setPtdOpenAmount(sumAmount);
        }

        BigDecimal balance = reportDetailAccountDTO.getPtdOpenAmount();
        BigDecimal totalDebitAmount = BigDecimal.ZERO;
        BigDecimal totalCreditAmount = BigDecimal.ZERO;
        List<DetailAccountDTO> detailAccountDTOS = offsettingDetailRepo.findForReportDetailAccount(cid, fromDate, toDate, accountId, accountIdOffset);
        detailAccountDTOS = detailAccountDTOS
                .stream()
                .sorted(Comparator
                        .comparing(DetailAccountDTO::getPostingDate, Comparator.nullsFirst(Comparator.naturalOrder()))
                        .thenComparing(DetailAccountDTO::getDocDate, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(DetailAccountDTO::getDocumentNumber, Comparator.nullsLast(Comparator.naturalOrder())) // Thêm so sánh documentType
                )
                .toList();

        List<Long> funcIds = detailAccountDTOS.stream().map(DetailAccountDTO::getFuncId).collect(Collectors.toList());

        List<ArTransHeader> arTransHeaders = arTransHeaderRepo.findAllByCompanyIdAndStatusAndIdIn(cid, Constants.ENTITY_ACTIVE, funcIds);
        Map<Long, ArTransHeader> arTransHeaderMap = arTransHeaders.stream().collect(Collectors.toMap(ArTransHeader::getId, Function.identity()));

        List<ApTransHeader> apTransHeaders = apTransHeaderRepo.findAllByCompanyIdAndStatusAndIdIn(cid, Constants.ENTITY_ACTIVE, funcIds);
        Map<Long, ApTransHeader> apTransHeaderMap =  apTransHeaders.stream().collect(Collectors.toMap(ApTransHeader::getId, Function.identity()));

        List<Long> referenceIds = new ArrayList<>();

        for (DetailAccountDTO detailAccountDTO : detailAccountDTOS) {
            referenceIds.add(detailAccountDTO.getReferenceCreditId());
            referenceIds.add(detailAccountDTO.getReferenceDebitId());
        }

        List<ArTransDetails> arTransDetails = arTransDetailsRepo.findAllByCompanyIdAndIdInAndStatus(cid, referenceIds, Constants.STATUS_ACTIVE);
        Map<Long, ArTransDetails> arTransDetailsMap = arTransDetails.stream().collect(Collectors.toMap(ArTransDetails::getId, Function.identity()));

        List<ApTransDetails> apTransDetails = apTransDetailsRepo.findAllByCompanyIdAndIdInAndStatus(cid, referenceIds, Constants.STATUS_ACTIVE);
        Map<Long, ApTransDetails> apTransDetailsMap = apTransDetails.stream().collect(Collectors.toMap(ApTransDetails::getId, Function.identity()));

        List<GlTransDetails> glTransDetails = glTransDetailsRepo.getByAccountIdByAccountIdAndReferenceItemIds(cid, Constants.STATUS_ACTIVE, new ArrayList<>(referenceIds), new ArrayList<>(referenceIds));
        var glTransHeaderIds = glTransDetails.stream().map(o -> o.getGlTransHeaderId()).collect(Collectors.toList());
        List<GlTransHeader> glTransHeaders = glTransHeaderRepo.findByIdInAndCancelStatusInAndStatus(glTransHeaderIds, new ArrayList<Integer>(Arrays.asList(Constants.CANCEL_STATUS_NORMAL, Constants.CANCEL_STATUS_ADJUSTED)), Constants.STATUS_ACTIVE);
        glTransDetails = glTransDetails.stream().filter(o -> glTransHeaders.stream().filter(x -> x.getId().equals(o.getGlTransHeaderId())).collect(Collectors.toList()).size() > 0).collect(Collectors.toList());
        Map<Long, GlTransDetails> glTransDetailsMap = glTransDetails.stream().collect(Collectors.toMap(GlTransDetails::getId, Function.identity()));
        // Dùng chung GlSignedAmountResolver (mirror GLGeneralLedger/TrialBalanceService) để tra DẤU THẬT
        // của GlTransDetails nguồn cho từng dòng — OffsettingAccountItem.localAmount luôn dương nên
        // postingType đơn thuần không phản ánh được case "hạch toán âm" (dấu ngược quy ước).
        Map<Long, Map<Integer, GlTransDetails>> mapRefItemIdAndRecordType =
                GlSignedAmountResolver.buildRefItemIdRecordTypeMap(glTransDetails);


        List<DetailAccountDTO> detailAccountResponse = new ArrayList<>();

        BigDecimal sumCreditTopLine = BigDecimal.ZERO;
        BigDecimal sumDebitTopLine = BigDecimal.ZERO;

        if(reportDetailAccountDTO.getPtdOpenAmount().compareTo(BigDecimal.ZERO) < 0) {
            sumCreditTopLine = reportDetailAccountDTO.getPtdOpenAmount();
        } else if (reportDetailAccountDTO.getPtdOpenAmount().compareTo(BigDecimal.ZERO) > 0) {
            sumDebitTopLine = reportDetailAccountDTO.getPtdOpenAmount();
        }
        Map<Long, String> glDocNumberMap = glTransHeaders.stream()
                .collect(Collectors.toMap(
                        GlTransHeader::getId,
                        GlTransHeader::getDocumentNumber
                ));
        detailAccountDTOS = detailAccountDTOS.stream()
                .filter(o -> glDocNumberMap.containsKey(o.getTransHeaderId()))
                .peek(o -> o.setDocumentNumber(
                        glDocNumberMap.get(o.getTransHeaderId())
                ))
                .collect(Collectors.toList());
        for (DetailAccountDTO detailAccountDTO : detailAccountDTOS) {
            if(detailAccountDTO.getFuncId() != null) {
                if(arTransHeaderMap.containsKey(detailAccountDTO.getFuncId())) {
                    if(!arTransHeaderMap.get(detailAccountDTO.getFuncId()).getCancelStatus().equals(Constants.CANCEL_STATUS_NORMAL)) {
                        continue;
                    }
                } else if (apTransHeaderMap.containsKey(detailAccountDTO.getFuncId())) {
                    if(!apTransHeaderMap.get(detailAccountDTO.getFuncId()).getCancelStatus().equals(Constants.CANCEL_STATUS_NORMAL)) {
                        continue;
                    }
                }
            }

            if (accountDTO.getReconAccountType() != null && accountDTO.getReconAccountType().equals(Constants.RECON_ACCOUNT_TYPE.customer.v())) {
                if (!detailAccountDTO.getCreditAccountId().equals(detailAccountDTO.getDebitAccountId())) {
                } else {
                    if (arTransDetailsMap.containsKey(detailAccountDTO.getReferenceCreditId()) && arTransDetailsMap.containsKey(detailAccountDTO.getReferenceDebitId())) {
                        ArTransDetails arTransDetailCredit = arTransDetailsMap.get(detailAccountDTO.getReferenceCreditId());

                        ArTransDetails arTransDetailDebit = arTransDetailsMap.get(detailAccountDTO.getReferenceDebitId());

                        if (arTransDetailCredit.getCustomerId() != null &&
                                arTransDetailDebit.getCustomerId() != null &&
                                arTransDetailCredit.getCustomerId().equals(arTransDetailDebit.getCustomerId())) continue;
                    } else {
                        continue;
                    }
                }

            } else if (accountDTO.getReconAccountType() != null && accountDTO.getReconAccountType().equals(Constants.RECON_ACCOUNT_TYPE.vendor.v())) {
                if (!detailAccountDTO.getCreditAccountId().equals(detailAccountDTO.getDebitAccountId())) {
                } else {
                    if (apTransDetailsMap.containsKey(detailAccountDTO.getReferenceCreditId()) && apTransDetailsMap.containsKey(detailAccountDTO.getReferenceDebitId())) {
                        ApTransDetails apTransDetailCredit = apTransDetailsMap.get(detailAccountDTO.getReferenceCreditId());
                        ApTransDetails apTransDetailDebit = apTransDetailsMap.get(detailAccountDTO.getReferenceDebitId());

                        if (apTransDetailCredit.getVendorId() != null &&
                                apTransDetailDebit.getVendorId() != null &&
                                apTransDetailCredit.getVendorId().equals(apTransDetailDebit.getVendorId())
                        ) continue;
                    } else {
                        continue;
                    }
                }
            }

            BigDecimal localAmount = detailAccountDTO.getLocalAmount();

            if (detailAccountDTO.getCreditAccountId().equals(accountId)) {
                detailAccountDTO.setOffsetAccountId(detailAccountDTO.getDebitAccountId());

                if (glTransDetailsMap.containsKey(detailAccountDTO.getReferenceCreditId())) {
                    detailAccountDTO.setDescription(glTransDetailsMap.get(detailAccountDTO.getReferenceCreditId()).getDescription());
                }

                // Quy ước report này: Có âm bình thường, Nợ dương bình thường (xem GlSignedAmountResolver).
                // "hạch toán âm" (dấu ngược quy ước tra được từ GlTransDetails nguồn) thì đảo lại.
                localAmount = localAmount.negate();
                if (isReversedPosting(mapRefItemIdAndRecordType, glTransDetailsMap, detailAccountDTO)) {
                    localAmount = localAmount.negate();
                }

                detailAccountDTO.setCreditAmount(localAmount);
                detailAccountDTO.setDebitAmount(BigDecimal.ZERO);

                totalCreditAmount = totalCreditAmount.add(detailAccountDTO.getCreditAmount());
                //bỏ trị truyet doi
                BigDecimal outStandingBalance = sumDebitTopLine.subtract(sumCreditTopLine.multiply(new BigDecimal(-1))).add(detailAccountDTO.getDebitAmount()).subtract(detailAccountDTO.getCreditAmount().multiply(new BigDecimal(-1)));

                if (outStandingBalance.compareTo(BigDecimal.ZERO) < 0) {
                    sumDebitTopLine = BigDecimal.ZERO;
                    sumCreditTopLine = outStandingBalance;
                } else {
                    sumDebitTopLine = outStandingBalance;
                    sumCreditTopLine = BigDecimal.ZERO;
                }

                //balance = balance.subtract(detailAccountDTO.getCreditAmount().multiply(new BigDecimal(-1)).add(detailAccountDTO.getDebitAmount()));
                detailAccountDTO.setOutstandingBalance(outStandingBalance);

                if (Objects.equals(detailAccountDTO.getDocumentNumber(), null)) {
                    GlTransHeader rootGlTransHeader = glTransHeaderRepo.findByCompanyIdAndId(cid, detailAccountDTO.getTransHeaderId())
                            .orElse(new GlTransHeader());
                    detailAccountDTO.setDocumentNumber(rootGlTransHeader.getDocumentNumber());
                }

                detailAccountResponse.add(detailAccountDTO);
            }

            BigDecimal localAmountDebit = detailAccountDTO.getLocalAmount();

            if (detailAccountDTO.getDebitAccountId().equals(accountId)) {
                DetailAccountDTO detailAccountDebit = new DetailAccountDTO();
                MapperUtils.copy(detailAccountDTO, detailAccountDebit);

                detailAccountDebit.setOffsetAccountId(detailAccountDebit.getCreditAccountId());

                if (glTransDetailsMap.containsKey(detailAccountDebit.getReferenceDebitId())) {
                    detailAccountDebit.setDescription(glTransDetailsMap.get(detailAccountDebit.getReferenceDebitId()).getDescription());
                }

                if (isReversedPosting(mapRefItemIdAndRecordType, glTransDetailsMap, detailAccountDebit)) {
                    localAmountDebit = localAmountDebit.negate();
                }

                detailAccountDebit.setDebitAmount(localAmountDebit);
                detailAccountDebit.setCreditAmount(BigDecimal.ZERO);

                totalDebitAmount = totalDebitAmount.add(detailAccountDebit.getDebitAmount());

                BigDecimal outStandingBalance = sumDebitTopLine.subtract(sumCreditTopLine.multiply(new BigDecimal(-1))).add(detailAccountDebit.getDebitAmount()).subtract(detailAccountDebit.getCreditAmount().multiply(new BigDecimal(-1)));

                if (outStandingBalance.compareTo(BigDecimal.ZERO) < 0) {
                    sumDebitTopLine = BigDecimal.ZERO;
                    sumCreditTopLine = outStandingBalance;
                } else {
                    sumDebitTopLine = outStandingBalance;
                    sumCreditTopLine = BigDecimal.ZERO;
                }

                //balance = balance.subtract(detailAccountDebit.getCreditAmount().multiply(new BigDecimal(-1)).add(detailAccountDebit.getDebitAmount()));
                detailAccountDebit.setOutstandingBalance(outStandingBalance);

                if (Objects.equals(detailAccountDebit.getDocumentNumber(), null)) {
                    GlTransHeader rootGlTransHeader = glTransHeaderRepo.findByCompanyIdAndId(cid, detailAccountDebit.getTransHeaderId())
                            .orElse(new GlTransHeader());
                    detailAccountDebit.setDocumentNumber(rootGlTransHeader.getDocumentNumber());
                }

                detailAccountResponse.add(detailAccountDebit);
            }
        }

        if(search != null && !search.isEmpty()) {
            String searchKey = search.toLowerCase();
            detailAccountResponse = detailAccountResponse.stream().filter(
                    dto -> dto.getDocumentNumber().toLowerCase().contains(searchKey)
                            || dto.getDescription().toLowerCase().contains(searchKey)
            ).toList();

            // search thu hẹp tập chứng từ hiển thị -> tính lại tổng phát sinh Nợ/Có theo đúng
            // tập đã lọc (thay vì giữ nguyên tổng phát sinh của toàn bộ tài khoản trong kỳ),
            // để ptdEndAmount bên dưới phản ánh đúng số dư theo kết quả search.
            totalDebitAmount = detailAccountResponse.stream()
                    .map(DetailAccountDTO::getDebitAmount)
                    .filter(Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            totalCreditAmount = detailAccountResponse.stream()
                    .map(DetailAccountDTO::getCreditAmount)
                    .filter(Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            // Tính lại số dư lũy kế (outstandingBalance) của từng dòng theo đúng thứ tự các dòng
            // còn lại sau search — coi như các dòng bị lọc bỏ không tồn tại, cộng dồn debit/credit
            // (creditAmount vốn đã mang dấu âm) tuần tự từ số dư đầu kỳ, tương đương công thức đang
            // dùng trong vòng lặp phía trên.
            BigDecimal runningBalance = reportDetailAccountDTO.getPtdOpenAmount();
            for (DetailAccountDTO dto : detailAccountResponse) {
                runningBalance = runningBalance.add(nullSafe(dto.getDebitAmount())).add(nullSafe(dto.getCreditAmount()));
                dto.setOutstandingBalance(runningBalance);
            }
        }

        balance = balance.subtract(totalCreditAmount.multiply(new BigDecimal(-1))).add(totalDebitAmount);
        reportDetailAccountDTO.setTotalCreditAmount(totalCreditAmount);
        reportDetailAccountDTO.setTotalDebitAmount(totalDebitAmount);
        reportDetailAccountDTO.setDetailAccountDTOs(detailAccountResponse);
        reportDetailAccountDTO.setPtdEndAmount(balance);
        return reportDetailAccountDTO;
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

    private static BigDecimal nullSafe(BigDecimal value) {
        return value != null ? value : BigDecimal.ZERO;
    }

    /**
     * Trả về true nếu dòng này bị "hạch toán âm" (dấu ngược quy ước Nợ/Có bình thường) — ưu tiên tra
     * DẤU THẬT qua GlTransDetails nguồn (referenceDebitId/referenceCreditId của detailAccountDTO, xem
     * GlSignedAmountResolver), fallback về postingType (hành vi cũ) nếu không tra được.
     */
    private boolean isReversedPosting(
            Map<Long, Map<Integer, GlTransDetails>> mapRefItemIdAndRecordType,
            Map<Long, GlTransDetails> mapGlDetailsById,
            DetailAccountDTO detailAccountDTO
    ) {
        boolean fallbackReversed = detailAccountDTO.getPostingType() != null
                && detailAccountDTO.getPostingType().equals(Constants.TRANSACTION_POSTING_TYPE.negative.v());
        return GlSignedAmountResolver.resolvePair(
                mapRefItemIdAndRecordType,
                mapGlDetailsById,
                detailAccountDTO.getReferenceDebitId(),
                detailAccountDTO.getReferenceCreditId(),
                detailAccountDTO.getLocalAmount(),
                fallbackReversed
        ).reversed();
    }

    public Instant convertStringToInstant(String date) {
        return DateTimeUtils.convertStringToInstant(date);
    }
}
