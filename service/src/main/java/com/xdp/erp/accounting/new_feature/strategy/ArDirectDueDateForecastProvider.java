package com.xdp.erp.accounting.new_feature.strategy;

import com.xdp.erp.accounting.model.ApTransHeader;
import com.xdp.erp.accounting.model.ArTransDetails;
import com.xdp.erp.accounting.model.ArTransHeader;
import com.xdp.erp.accounting.new_feature.client.ScmSoShareService;
import com.xdp.erp.accounting.new_feature.dto.CashflowForecastItemDTO;
import com.xdp.erp.accounting.new_feature.dto.ExternalOrderForecastDto;
import com.xdp.erp.accounting.repo.ArTransDetailsRepo;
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
public class ArDirectDueDateForecastProvider implements ForecastDataProviderStrategy {

    private final ScmSoShareService scmSoShareService;
    private final ArTransDetailsRepo arTransDetailsRepo;

    @Override
    public boolean supports(ForecastingMethod method) {
        return ForecastingMethod.AR_DIRECT_DUE_DATE.equals(method);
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
        Set<String> referencedSoIds = new HashSet<>();

        Set<Long> targetTransTypeIds = mappedTransactionTypes.stream()
                .map(TransactionTypeDTO::getId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Map<Long, TransactionTypeDTO> transTypeMap = mappedTransactionTypes.stream()
                .filter(t -> t.getId() != null)
                .collect(Collectors.toMap(TransactionTypeDTO::getId, t -> t, (t1, t2) -> t1));

        Map<Long, List<ArTransDetails>> detailsByHeaderId = new HashMap<>();
        if (!CollectionUtils.isEmpty(arInvoices)) {
            List<Long> arHeaderIds = arInvoices.stream().map(ArTransHeader::getId).filter(Objects::nonNull).collect(Collectors.toList());
            if (!arHeaderIds.isEmpty()) {
                List<ArTransDetails> allDetails = arTransDetailsRepo.findAllByCompanyIdAndArTransHeaderIdInAndStatus(companyId, arHeaderIds, 1);
                if (!CollectionUtils.isEmpty(allDetails)) {
                    detailsByHeaderId = allDetails.stream()
                            .filter(d -> d.getArTransHeaderId() != null)
                            .collect(Collectors.groupingBy(ArTransDetails::getArTransHeaderId));
                }
            }
        }

        // 1. Quét Hóa đơn AR đã duyệt khớp TransactionType của Loại dòng tiền này
        if (!CollectionUtils.isEmpty(arInvoices)) {
            for (ArTransHeader inv : arInvoices) {
                if (inv.getTransactionTypeId() == null || !targetTransTypeIds.contains(inv.getTransactionTypeId())) {
                    continue;
                }

                Instant dueDate = inv.getDueDate();
                if (dueDate == null) {
                    dueDate = inv.getBaseLineDate();
                }
                if (dueDate == null) {
                    dueDate = inv.getPostingDate();
                }
                if (dueDate == null) {
                    dueDate = inv.getDocDate();
                }
                if (dueDate == null) {
                    continue;
                }

                if (startDate != null && dueDate.isBefore(startDate)) {
                    continue;
                }
                if (endDate != null && dueDate.isAfter(endDate)) {
                    continue;
                }

                BigDecimal debit = inv.getDebitAmount() != null ? inv.getDebitAmount() : BigDecimal.ZERO;
                BigDecimal credit = inv.getCreditAmount() != null ? inv.getCreditAmount() : BigDecimal.ZERO;
                BigDecimal totalAmount = debit.compareTo(BigDecimal.ZERO) > 0 ? debit : credit;

                if (totalAmount.compareTo(BigDecimal.ZERO) <= 0) {
                    List<ArTransDetails> details = detailsByHeaderId.getOrDefault(inv.getId(), Collections.emptyList());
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
                        .forecastDate(dueDate)
                        .documentNo(inv.getDocumentNumber())
                        .refDocumentId(inv.getReferenceDocument())
                        .source("AR")
                        .forecastingMethod(ForecastingMethod.AR_DIRECT_DUE_DATE.name())
                        .amount(remaining)
                        .description(inv.getDescription() != null ? inv.getDescription() : "Dự thu từ hóa đơn bán hàng " + inv.getDocumentNumber())
                        .status(1)
                        .build());

                if (StringUtils.hasText(inv.getReferenceDocument())) {
                    referencedSoIds.add(inv.getReferenceDocument());
                }
                if (StringUtils.hasText(inv.getDeliveryOrderIds())) {
                    for (String doId : inv.getDeliveryOrderIds().split("[,;\\s]+")) {
                        if (StringUtils.hasText(doId)) {
                            referencedSoIds.add(doId.trim());
                        }
                    }
                }
            }
        }

        // 2. Quét Đơn bán hàng SO từ SCM (loại trừ các SO đã có hóa đơn AR)
        Map<String, TransactionTypeDTO> transTypeByCodeMap = mappedTransactionTypes.stream()
                .filter(t -> StringUtils.hasText(t.getTransactionTypeCode()))
                .collect(Collectors.toMap(t -> t.getTransactionTypeCode().trim().toUpperCase(), t -> t, (t1, t2) -> t1));

        if (!transTypeByCodeMap.isEmpty()) {
            List<ExternalOrderForecastDto> openSos = scmSoShareService.fetchApprovedSalesOrders(
                    companyId, uid, startDate, endDate, referencedSoIds
            );

            for (ExternalOrderForecastDto so : openSos) {
                if (so.getAmount() == null || so.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
                    continue;
                }
                Instant forecastDate = so.getForecastDate();
                if (forecastDate == null) {
                    continue;
                }
                if (startDate != null && forecastDate.isBefore(startDate)) {
                    continue;
                }
                if (endDate != null && forecastDate.isAfter(endDate)) {
                    continue;
                }

                if (!StringUtils.hasText(so.getTransCode())) {
                    // SO không có mã loại giao dịch (transCode) thì không thể xác định thuộc chỉ tiêu dòng tiền nào
                    continue;
                }

                String cleanCode = so.getTransCode().trim().toUpperCase();
                TransactionTypeDTO matchedTransType = transTypeByCodeMap.get(cleanCode);
                if (matchedTransType == null) {
                    try {
                        Long transId = Long.parseLong(cleanCode);
                        matchedTransType = transTypeMap.get(transId);
                    } catch (NumberFormatException ignored) {}
                }
                if (matchedTransType == null) {
                    // SO có transCode nhưng không thuộc loại giao dịch cấu hình cho dòng tiền này
                    continue;
                }

                items.add(CashflowForecastItemDTO.builder()
                        .companyId(companyId)
                        .cashflowTypeId(cashflowType.getId())
                        .cashflowTypeCode(cashflowType.getCashflowTypeCode())
                        .cashflowTypeName(cashflowType.getCashflowTypeName())
                        .transactionTypeId(matchedTransType != null ? matchedTransType.getId() : null)
                        .transactionTypeCode(matchedTransType != null ? matchedTransType.getTransactionTypeCode() : null)
                        .transactionTypeName(matchedTransType != null ? matchedTransType.getTransactionTypeName() : null)
                        .forecastDate(forecastDate)
                        .documentNo(so.getOrderCode())
                        .refDocumentId(so.getOrderId())
                        .source("SO")
                        .forecastingMethod(ForecastingMethod.AR_DIRECT_DUE_DATE.name())
                        .amount(so.getAmount())
                        .description(so.getDescription() != null ? so.getDescription() : "Dự thu từ đơn bán hàng " + so.getOrderCode())
                        .accountCode(so.getAccountCode())
                        .status(1)
                        .build());
            }
        }

        return items;
    }
}
