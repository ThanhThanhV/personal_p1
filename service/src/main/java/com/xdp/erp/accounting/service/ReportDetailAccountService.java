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
            throw new BusinessException("period-not-found");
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

        // glTransDetails ở trên đã fetch đủ cả 2 kiểu match (g.id in referenceIds OR g.referenceItemId
        // in referenceIds — xem getByAccountIdByAccountIdAndReferenceItemIds), nên dùng lại được luôn
        // để tra dấu THẬT (ưu tiên GlTransDetails.localAmount thay vì abs() từ OffsettingAccountItem),
        // mirror GLGeneralLedger — xem GlSignedAmountResolver.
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

            // Magnitude + trạng thái "hạch toán âm" DÙNG CHUNG cho cả 2 vế Nợ/Có của CÙNG 1 dòng —
            // ưu tiên tra dấu thật từ ApTransDetails/ArTransDetails/GlTransDetails nguồn (mirror
            // GLGeneralLedger), fallback postingType khi không tra được.
            //
            // Quy ước hiển thị ĐỔI để KHỚP sổ nhật ký chung: Nợ/Có bình thường đều hiện dương (cùng
            // giá trị pairAmount, khác cột), hạch toán âm thì cả 2 vế cùng hiện âm — bỏ quy ước
            // "Có = âm bình thường" cũ. Vì quy ước cũ được bake vào công thức outStandingBalance
            // (debitAmount + creditAmount, dựa vào creditAmount ÂM sẵn ở case bình thường để phép
            // cộng thực chất là trừ), công thức đó cũng đổi theo (trừ tường minh creditAmount thay vì
            // cộng multiply(-1)) — về mặt số học, outStandingBalance/ptdEndAmount cho ra kết quả HỆT
            // như trước, chỉ có creditAmount hiển thị đổi dấu.
            boolean fallbackIsReversed = Objects.equals(detailAccountDTO.getPostingType(), Constants.TRANSACTION_POSTING_TYPE.negative.v());
            GlSignedAmountResolver.ResolvedPair resolved = GlSignedAmountResolver.resolvePair(
                    mapRefItemIdAndRecordType, glTransDetailsMap,
                    detailAccountDTO.getReferenceDebitId(), detailAccountDTO.getReferenceCreditId(),
                    detailAccountDTO.getLocalAmount(), fallbackIsReversed
            );

            BigDecimal pairAmount = resolved.reversed() ? resolved.magnitude().negate() : resolved.magnitude();
            BigDecimal localAmount = pairAmount;

            if (detailAccountDTO.getCreditAccountId().equals(accountId)) {
                detailAccountDTO.setOffsetAccountId(detailAccountDTO.getDebitAccountId());

                if (glTransDetailsMap.containsKey(detailAccountDTO.getReferenceCreditId())) {
                    detailAccountDTO.setDescription(glTransDetailsMap.get(detailAccountDTO.getReferenceCreditId()).getDescription());
                }

                detailAccountDTO.setCreditAmount(localAmount);
                detailAccountDTO.setDebitAmount(BigDecimal.ZERO);

                totalCreditAmount = totalCreditAmount.add(detailAccountDTO.getCreditAmount());
                //bỏ trị truyet doi
                // creditAmount giờ cùng quy ước dấu với debitAmount (dương bình thường) nên trừ
                // TƯỜNG MINH thay vì cộng multiply(-1) như trước (dựa vào creditAmount âm sẵn).
                BigDecimal outStandingBalance = sumDebitTopLine.subtract(sumCreditTopLine.multiply(new BigDecimal(-1))).add(detailAccountDTO.getDebitAmount()).subtract(detailAccountDTO.getCreditAmount());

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

            BigDecimal localAmountDebit = pairAmount;

            if (detailAccountDTO.getDebitAccountId().equals(accountId)) {
                DetailAccountDTO detailAccountDebit = new DetailAccountDTO();
                MapperUtils.copy(detailAccountDTO, detailAccountDebit);

                detailAccountDebit.setOffsetAccountId(detailAccountDebit.getCreditAccountId());

                if (glTransDetailsMap.containsKey(detailAccountDebit.getReferenceDebitId())) {
                    detailAccountDebit.setDescription(glTransDetailsMap.get(detailAccountDebit.getReferenceDebitId()).getDescription());
                }

                detailAccountDebit.setDebitAmount(localAmountDebit);
                detailAccountDebit.setCreditAmount(BigDecimal.ZERO);

                totalDebitAmount = totalDebitAmount.add(detailAccountDebit.getDebitAmount());

                // creditAmount ở đây luôn ZERO (dòng debit) nên trừ trực tiếp hay multiply(-1) đều
                // cho cùng kết quả — đổi cho nhất quán với nhánh credit ở trên.
                BigDecimal outStandingBalance = sumDebitTopLine.subtract(sumCreditTopLine.multiply(new BigDecimal(-1))).add(detailAccountDebit.getDebitAmount()).subtract(detailAccountDebit.getCreditAmount());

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
        }

        // creditAmount giờ cùng quy ước dấu với debitAmount (dương bình thường, xem comment ở vòng
        // lặp trên) nên trừ TƯỜNG MINH thay vì cộng multiply(-1) như công thức cũ — nếu không
        // ptdEndAmount sẽ bị cộng nhầm totalCreditAmount, gây lệch với endDebitAmount/endCreditAmount
        // của bảng cân đối phát sinh.
        balance = balance.add(totalDebitAmount).subtract(totalCreditAmount);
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

    public Instant convertStringToInstant(String date) {
        return DateTimeUtils.convertStringToInstant(date);
    }
}
