package com.xdp.erp.accounting.new_feature.strategy;

import com.xdp.erp.accounting.model.ApTransDetails;
import com.xdp.erp.accounting.model.ApTransHeader;
import com.xdp.erp.accounting.model.ArTransHeader;
import com.xdp.erp.accounting.new_feature.client.ScmPoShareService;
import com.xdp.erp.accounting.new_feature.dto.CashflowForecastItemDTO;
import com.xdp.erp.accounting.new_feature.dto.ExternalOrderForecastDto;
import com.xdp.erp.accounting.repo.ApTransDetailsRepo;
import com.xdp.md.sdk.dto.erp.CashflowTypeDTO;
import com.xdp.md.sdk.dto.erp.TransactionTypeDTO;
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
public class ApDirectDueDateForecastProvider implements ForecastDataProviderStrategy {

    private final ScmPoShareService scmPoShareService;
    private final ApTransDetailsRepo apTransDetailsRepo;

    @Override
    public boolean supports(ForecastingMethod method) {
        return ForecastingMethod.AP_DIRECT_DUE_DATE.equals(method);
    }

    @Override
    public List<CashflowForecastItemDTO> collectForecastItems(
            Long companyId,
            String uid,
            Instant startDate,
            Instant endDate,
            CashflowTypeDTO cashflowType,
            List<TransactionTypeDTO> mappedTransactionTypes,
            List<ApTransHeader> apInvoices,
            List<ArTransHeader> arInvoices) {

        // Nếu Loại dòng tiền chưa được map với bất kỳ Loại giao dịch nào, mặc định không quét hóa đơn
        if (CollectionUtils.isEmpty(mappedTransactionTypes)) {
            return Collections.emptyList();
        }

        List<CashflowForecastItemDTO> items = new ArrayList<>();
        Set<String> referencedPoIds = new HashSet<>();

        Set<Long> targetTransTypeIds = mappedTransactionTypes.stream()
                .map(TransactionTypeDTO::getId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Map<Long, TransactionTypeDTO> transTypeMap = mappedTransactionTypes.stream()
                .filter(t -> t.getId() != null)
                .collect(Collectors.toMap(TransactionTypeDTO::getId, t -> t, (t1, t2) -> t1));

        Map<Long, List<ApTransDetails>> detailsByHeaderId = new HashMap<>();
        if (!CollectionUtils.isEmpty(apInvoices)) {
            List<Long> apHeaderIds = apInvoices.stream().map(ApTransHeader::getId).filter(Objects::nonNull).collect(Collectors.toList());
            if (!apHeaderIds.isEmpty()) {
                List<ApTransDetails> allDetails = apTransDetailsRepo.findAllByCompanyIdAndApTransHeaderIdInAndStatus(companyId, apHeaderIds, 1);
                if (!CollectionUtils.isEmpty(allDetails)) {
                    detailsByHeaderId = allDetails.stream()
                            .filter(d -> d.getApTransHeaderId() != null)
                            .collect(Collectors.groupingBy(ApTransDetails::getApTransHeaderId));
                }
            }
        }

        // 1. Quét Hóa đơn AP đã duyệt khớp TransactionType của Loại dòng tiền này
        if (!CollectionUtils.isEmpty(apInvoices)) {
            for (ApTransHeader inv : apInvoices) {
                if (inv.getTransactionTypeId() == null || !targetTransTypeIds.contains(inv.getTransactionTypeId())) {
                    continue;
                }

                Instant paymentDate = inv.getDueDate();
                if (paymentDate == null) {
                    paymentDate = inv.getBaseLineDate();
                }
                if (paymentDate == null) {
                    paymentDate = inv.getPostingDate();
                }
                if (paymentDate == null) {
                    paymentDate = inv.getDocDate();
                }
                if (paymentDate == null) {
                    continue;
                }

                if (startDate != null && paymentDate.isBefore(startDate)) {
                    continue;
                }
                if (endDate != null && paymentDate.isAfter(endDate)) {
                    continue;
                }

                BigDecimal credit = inv.getCreditAmount() != null ? inv.getCreditAmount() : BigDecimal.ZERO;
                BigDecimal debit = inv.getDebitAmount() != null ? inv.getDebitAmount() : BigDecimal.ZERO;
                BigDecimal totalAmount = credit.compareTo(BigDecimal.ZERO) > 0 ? credit : debit;

                if (totalAmount.compareTo(BigDecimal.ZERO) <= 0) {
                    List<ApTransDetails> details = detailsByHeaderId.getOrDefault(inv.getId(), Collections.emptyList());
                    totalAmount = details.stream()
                            .filter(d -> (d.getRecordType() != null && d.getRecordType() == 1) || (d.getLocalAmount() != null && d.getLocalAmount().compareTo(BigDecimal.ZERO) > 0))
                            .map(d -> d.getLocalAmount() != null ? d.getLocalAmount().abs() : (d.getBaseAmount() != null ? d.getBaseAmount().abs() : BigDecimal.ZERO))
                            .reduce(BigDecimal.ZERO, BigDecimal::add);
                }

                BigDecimal paidAmount = inv.getPaymentAmount() != null ? inv.getPaymentAmount() : BigDecimal.ZERO;
                BigDecimal remaining = totalAmount.subtract(paidAmount);

                if (remaining.compareTo(BigDecimal.ZERO) <= 0) {
                    continue;
                }

                TransactionTypeDTO transType = transTypeMap.get(inv.getTransactionTypeId());

                items.add(CashflowForecastItemDTO.builder()
                        .companyId(companyId)
                        .cashflowTypeId(cashflowType.getId())
                        .cashflowTypeCode(cashflowType.getCashflowTypeCode())
                        .cashflowTypeName(cashflowType.getCashflowTypeName())
                        .transactionTypeId(inv.getTransactionTypeId())
                        .transactionTypeCode(transType != null ? transType.getTransactionTypeCode() : null)
                        .transactionTypeName(transType != null ? transType.getTransactionTypeName() : null)
                        .forecastDate(paymentDate)
                        .documentNo(inv.getDocumentNumber())
                        .refDocumentId(inv.getReferenceDocument())
                        .source("AP")
                        .forecastingMethod(ForecastingMethod.AP_DIRECT_DUE_DATE.name())
                        .amount(remaining)
                        .description(inv.getDescription() != null ? inv.getDescription() : "Dự chi từ hóa đơn mua hàng " + inv.getDocumentNumber())
                        .status(1)
                        .build());

                if (StringUtils.hasText(inv.getReferenceDocument())) {
                    referencedPoIds.add(inv.getReferenceDocument());
                }
                if (StringUtils.hasText(inv.getPurchaseOrderIds())) {
                    for (String poId : inv.getPurchaseOrderIds().split("[,;\\s]+")) {
                        if (StringUtils.hasText(poId)) {
                            referencedPoIds.add(poId.trim());
                        }
                    }
                }
            }
        }

        // 2. Quét Đơn mua hàng PO từ SCM (loại trừ các PO đã có hóa đơn AP)
        // Chỉ gom PO vào Loại dòng tiền Mua hàng (ví dụ CHI_TU_HDMH hoặc có mapped loại giao dịch mua hàng)
        boolean isPoApplicable = "CHI_TU_HDMH".equalsIgnoreCase(cashflowType.getCashflowTypeCode())
                || mappedTransactionTypes.stream().anyMatch(t -> {
                    String code = t.getTransactionTypeCode() != null ? t.getTransactionTypeCode().toUpperCase() : "";
                    String name = t.getTransactionTypeName() != null ? t.getTransactionTypeName().toLowerCase() : "";
                    return code.startsWith("AP01") || code.startsWith("AP04") || code.startsWith("AP10") || code.startsWith("AP11")
                            || name.contains("mua hàng") || name.contains("nhập kho") || name.contains("lưu kho");
                });

        if (isPoApplicable) {
            List<ExternalOrderForecastDto> openPos = scmPoShareService.fetchApprovedPurchaseOrders(
                    companyId, uid, startDate, endDate, referencedPoIds
            );

            for (ExternalOrderForecastDto po : openPos) {
                if (po.getAmount() != null && po.getAmount().compareTo(BigDecimal.ZERO) > 0) {
                    Instant forecastDate = po.getForecastDate();
                    if (forecastDate == null) {
                        continue;
                    }
                    if (startDate != null && forecastDate.isBefore(startDate)) {
                        continue;
                    }
                    if (endDate != null && forecastDate.isAfter(endDate)) {
                        continue;
                    }

                    items.add(CashflowForecastItemDTO.builder()
                            .companyId(companyId)
                            .cashflowTypeId(cashflowType.getId())
                            .cashflowTypeCode(cashflowType.getCashflowTypeCode())
                            .cashflowTypeName(cashflowType.getCashflowTypeName())
                            .forecastDate(forecastDate)
                            .documentNo(po.getOrderCode())
                            .refDocumentId(po.getOrderId())
                            .source("PO")
                            .forecastingMethod(ForecastingMethod.AP_DIRECT_DUE_DATE.name())
                            .amount(po.getAmount())
                            .description(po.getDescription() != null ? po.getDescription() : "Dự chi từ đơn mua hàng " + po.getOrderCode())
                            .accountCode(po.getAccountCode())
                            .status(1)
                            .build());
                }
            }
        }

        return items;
    }
}
