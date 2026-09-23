package com.xdp.erp.accounting.new_feature.provider;

import com.xdp.erp.accounting.model.ApTransDetails;
import com.xdp.erp.accounting.model.ApTransHeader;
import com.xdp.erp.accounting.new_feature.dto.AvailableForecastDocumentDTO;
import com.xdp.erp.accounting.utils.DateTimeUtils;
import com.xdp.erp.accounting.new_feature.helper.ForecastDocumentFilterUtils;
import com.xdp.erp.accounting.repo.ApTransDetailsRepo;
import com.xdp.erp.accounting.repo.ApTransHeaderRepo;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.md.sdk.enums.ForecastingMethod;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
@Slf4j
public class ApForecastSourceProvider implements ForecastDocumentSourceProvider {

    private final ApTransHeaderRepo apTransHeaderRepo;
    private final ApTransDetailsRepo apTransDetailsRepo;
    private final ErpMdModuleService erpMdModuleService;

    @Override
    public String getSource() {
        return "AP";
    }

    @Override
    public boolean supportsNature(String nature) {
        return !StringUtils.hasText(nature) || "outflow".equalsIgnoreCase(nature.trim());
    }

    @Override
    public List<AvailableForecastDocumentDTO> fetchDocuments(DocumentSearchCriteria criteria) {
        try {
            Instant queryFromDate = criteria.isIncludeOverdue() ? null : criteria.getFromDate();
            List<ApTransHeader> invoices = apTransHeaderRepo.findApprovedInvoicesForForecast(
                    criteria.getCompanyId(), queryFromDate, criteria.getToDate()
            );
            if (CollectionUtils.isEmpty(invoices)) {
                return Collections.emptyList();
            }

            // Thu thập chi tiết hạch toán theo lô để dự phòng trường hợp header debitAmount/creditAmount là null
            List<Long> headerIds = invoices.stream().map(ApTransHeader::getId).filter(Objects::nonNull).collect(Collectors.toList());
            Map<Long, List<ApTransDetails>> detailsByHeaderId = new HashMap<>();
            List<Long> allDetailIds = new ArrayList<>();
            if (!headerIds.isEmpty()) {
                List<ApTransDetails> allDetails = apTransDetailsRepo.findAllByCompanyIdAndApTransHeaderIdInAndStatus(criteria.getCompanyId(), headerIds, 1);
                if (!CollectionUtils.isEmpty(allDetails)) {
                    detailsByHeaderId = allDetails.stream()
                            .filter(d -> d.getApTransHeaderId() != null)
                            .collect(Collectors.groupingBy(ApTransDetails::getApTransHeaderId));
                    for (ApTransDetails d : allDetails) {
                        if (d.getId() != null) {
                            allDetailIds.add(d.getId());
                        }
                    }
                }
            }

            // Tra cứu số tiền thanh toán thực tế thời gian thực từ các chứng từ thanh toán liên kết
            Map<Long, BigDecimal> paidByDetailId = new HashMap<>();
            if (!allDetailIds.isEmpty()) {
                try {
                    List<Object[]> paidRows = apTransDetailsRepo.sumPaidAmountByReferenceItemIds(criteria.getCompanyId(), allDetailIds);
                    if (!CollectionUtils.isEmpty(paidRows)) {
                        for (Object[] r : paidRows) {
                            if (r != null && r.length >= 2 && r[0] != null && r[1] != null) {
                                paidByDetailId.put((Long) r[0], (BigDecimal) r[1]);
                            }
                        }
                    }
                } catch (Exception ex) {
                    log.debug("Get paid amounts for AP details error: {}", ex.getMessage());
                }
            }

            Long localCurrencyId = null;
            try {
                Map<String, Object> companyDTO = erpMdModuleService.getCompanyById(criteria.getCompanyId(), criteria.getUid());
                if (companyDTO != null && companyDTO.get("localCurrencyId") != null) {
                    localCurrencyId = ((Number) companyDTO.get("localCurrencyId")).longValue();
                }
            } catch (Exception ex) {
                log.debug("Get local currency error: {}", ex.getMessage());
            }
            if (localCurrencyId == null) {
                localCurrencyId = 1L;
            }

            Instant todayStart = DateTimeUtils.getTodayStartInstant();
            List<AvailableForecastDocumentDTO> result = new ArrayList<>();
            for (ApTransHeader inv : invoices) {
                String docNo = inv.getDocumentNumber();
                String refId = String.valueOf(inv.getId());

                // 1. Loại trừ chứng từ đã tồn tại trong dự báo
                if (ForecastDocumentFilterUtils.isExcluded(docNo, refId, criteria.getExcludedDocNos(), criteria.getExcludedRefIds())) {
                    continue;
                }

                // 1b. Chỉ lấy chứng từ đã được phê duyệt (transStage = 3) và không bị hủy
                if (!ForecastDocumentFilterUtils.isApprovedAndNotCancelled(inv.getTransStage(), inv.getCancelStatus())) {
                    continue;
                }

                // 1c. Loại trừ chứng từ bị chặn thanh toán
                if (Boolean.TRUE.equals(inv.getIsPaymentBlock())) {
                    continue;
                }

                // 1d. Chỉ nhận hóa đơn mua hàng (apDocType = 1: vendorInvoice, 5: vendorInvoicePo, hoặc null legacy)
                if (!ForecastDocumentFilterUtils.isValidInvoiceDocType(inv.getApDocType())) {
                    continue;
                }

                // 4. Xác định ngày dự kiến chi tiền và đánh giá quá hạn / cuốn nợ
                Instant rawDate = ForecastDocumentFilterUtils.resolveInvoiceForecastDate(
                        inv.getDueDate(), inv.getBaseLineDate(), inv.getPostingDate(), inv.getDocDate(), inv.getCreateDate()
                );
                boolean isPriorPeriod = criteria.getFromDate() != null && rawDate != null && rawDate.isBefore(criteria.getFromDate());
                boolean allowInPeriodDateEval = criteria.isIncludePaidInPeriod() && !isPriorPeriod;

                ForecastDocumentFilterUtils.DateEvaluationResult dateEval = ForecastDocumentFilterUtils.evaluateForecastDate(
                        rawDate, criteria.getFromDate(), criteria.getToDate(), criteria.isIncludeOverdue() || allowInPeriodDateEval, todayStart
                );
                if (dateEval == null) {
                    continue;
                }
                Instant fDate = dateEval.getEffectiveDate();
                boolean isOverdue = dateEval.isOverdue();

                List<ApTransDetails> details = detailsByHeaderId.getOrDefault(inv.getId(), Collections.emptyList());
                boolean allDetailsCleared = !details.isEmpty() && details.stream().allMatch(d -> d.getClearingStatus() != null && d.getClearingStatus() == 0);
                boolean isHeaderClearing = Boolean.TRUE.equals(inv.getIsClearing());

                // Nếu là chứng từ từ kỳ trước (quá hạn) hoặc không yêu cầu lấy chứng từ đã thanh toán (includePaidInPeriod = false):
                // Loại trừ ngay nếu chứng từ đã tất toán/cấn trừ
                if (isPriorPeriod || !criteria.isIncludePaidInPeriod()) {
                    if (isHeaderClearing || allDetailsCleared) {
                        continue;
                    }
                }

                // 2. Lọc theo CashflowTypeId
                boolean matchesCashflowType = false;
                BigDecimal matchedDetailAmount = BigDecimal.ZERO;

                if (criteria.getCashflowTypeId() != null) {
                    if (Objects.equals(inv.getCashflowTypeId(), criteria.getCashflowTypeId())) {
                        matchesCashflowType = true;
                    }
                    List<ApTransDetails> matchedDetails = details.stream()
                            .filter(d -> Objects.equals(d.getCashflowTypeId(), criteria.getCashflowTypeId()))
                            .collect(Collectors.toList());
                    if (!matchedDetails.isEmpty()) {
                        matchesCashflowType = true;
                        for (ApTransDetails d : matchedDetails) {
                            BigDecimal lineAmt = d.getLocalAmount() != null ? d.getLocalAmount().abs()
                                     : (d.getBaseAmount() != null ? d.getBaseAmount().abs() : BigDecimal.ZERO);
                            matchedDetailAmount = matchedDetailAmount.add(lineAmt);
                        }
                    }
                    if (!matchesCashflowType) {
                        continue;
                    }
                }

                // 3. Tính số tiền còn lại phải trả (trừ đi số tiền đã thanh toán thực tế)
                BigDecimal credit = inv.getCreditAmount() != null ? inv.getCreditAmount() : BigDecimal.ZERO;
                BigDecimal debit = inv.getDebitAmount() != null ? inv.getDebitAmount() : BigDecimal.ZERO;
                BigDecimal total = credit.compareTo(BigDecimal.ZERO) > 0 ? credit : debit;

                if (total.compareTo(BigDecimal.ZERO) <= 0) {
                    total = details.stream()
                            .filter(d -> (d.getRecordType() != null && d.getRecordType() == 1) || (d.getLocalAmount() != null && d.getLocalAmount().compareTo(BigDecimal.ZERO) > 0))
                            .map(d -> d.getLocalAmount() != null ? d.getLocalAmount().abs() : (d.getBaseAmount() != null ? d.getBaseAmount().abs() : BigDecimal.ZERO))
                            .reduce(BigDecimal.ZERO, BigDecimal::add);
                }

                // Tổng hợp thanh toán thực tế thời gian thực từ chi tiết liên kết
                BigDecimal realtimePaid = BigDecimal.ZERO;
                for (ApTransDetails d : details) {
                    if (d.getId() != null && paidByDetailId.containsKey(d.getId())) {
                        realtimePaid = realtimePaid.add(paidByDetailId.get(d.getId()));
                    }
                }
                BigDecimal fullAmount = (matchedDetailAmount.compareTo(BigDecimal.ZERO) > 0) ? matchedDetailAmount : total;
                BigDecimal headerPaid = inv.getPaymentAmount() != null ? inv.getPaymentAmount() : BigDecimal.ZERO;
                BigDecimal paid = headerPaid.max(realtimePaid);
                BigDecimal remaining = ForecastDocumentFilterUtils.calculateRemainingAmount(total, paid, matchedDetailAmount);

                boolean isFullyPaidOrCleared = isHeaderClearing || allDetailsCleared || (remaining != null && remaining.compareTo(BigDecimal.ZERO) <= 0);

                BigDecimal docAmount;
                if (isFullyPaidOrCleared) {
                    if (isPriorPeriod || !criteria.isIncludePaidInPeriod()) {
                        continue;
                    }
                    // Chứng từ trong kỳ đã thanh toán: Giữ lại chứng từ và cộng vào cả dự báo và thực tế
                    docAmount = ForecastDocumentFilterUtils.applyAdjustmentDecrease(fullAmount, inv.getPostingType());
                    if (docAmount == null) {
                        continue;
                    }
                } else {
                    // Nếu là chứng từ chưa thanh toán nhưng đã quá hạn mà tiêu chí không bao gồm nợ quá hạn: loại trừ
                    if (isOverdue && !criteria.isIncludeOverdue()) {
                        continue;
                    }
                    remaining = ForecastDocumentFilterUtils.applyAdjustmentDecrease(remaining, inv.getPostingType());
                    if (remaining == null) {
                        continue;
                    }
                    // Nếu là chứng từ trong kỳ và có bao gồm thanh toán: lấy fullAmount của chứng từ để Dự báo >= Thực tế
                    if (!isPriorPeriod && criteria.isIncludePaidInPeriod()) {
                        docAmount = ForecastDocumentFilterUtils.applyAdjustmentDecrease(fullAmount, inv.getPostingType());
                        if (docAmount == null) {
                            continue;
                        }
                    } else {
                        docAmount = remaining;
                    }
                }

                // 5. Lọc từ khóa
                if (!ForecastDocumentFilterUtils.matchesKeyword(criteria.getKeyword(), docNo, inv.getDescription(), null)) {
                    continue;
                }

                Long currencyId = inv.getFromCurrencyId();
                BigDecimal origAmount = null;
                if (currencyId != null && !currencyId.equals(localCurrencyId)) {
                    BigDecimal sumBaseAmount = details.stream()
                            .filter(d -> d.getRecordType() != null && d.getRecordType() == 1 && d.getBaseAmount() != null)
                            .map(d -> d.getBaseAmount().abs())
                            .reduce(BigDecimal.ZERO, BigDecimal::add);
                    if (sumBaseAmount.compareTo(BigDecimal.ZERO) <= 0) {
                        sumBaseAmount = details.stream()
                                .filter(d -> d.getBaseAmount() != null)
                                .map(d -> d.getBaseAmount().abs())
                                .reduce(BigDecimal.ZERO, BigDecimal::add);
                    }
                    if (sumBaseAmount.compareTo(BigDecimal.ZERO) > 0) {
                        origAmount = sumBaseAmount;
                    }
                }

                if (origAmount == null || origAmount.compareTo(BigDecimal.ZERO) == 0) {
                    origAmount = inv.getDebitAmount() != null && inv.getDebitAmount().compareTo(BigDecimal.ZERO) > 0
                            ? inv.getDebitAmount() : (inv.getCreditAmount() != null ? inv.getCreditAmount() : (total.compareTo(BigDecimal.ZERO) > 0 ? total : docAmount));
                }

                result.add(AvailableForecastDocumentDTO.builder()
                        .refDocumentId(refId)
                        .documentNo(docNo)
                        .source(getSource())
                        .forecastingMethod(ForecastingMethod.AP_DIRECT_DUE_DATE.name())
                        .partnerId(inv.getVendorId())
                        .forecastDate(fDate)
                        .amount(docAmount)
                        .description(inv.getDescription())
                        .overdue(isOverdue)
                        .currencyId(inv.getFromCurrencyId())
                        .exchangeRate(inv.getExchangeRate())
                        .originalAmount(origAmount)
                        .build());
            }

            return result;
        } catch (Exception ex) {
            log.warn("Fetch AP documents error: {}", ex.getMessage());
            return Collections.emptyList();
        }
    }
}
