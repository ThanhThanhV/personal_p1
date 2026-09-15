package com.xdp.erp.accounting.new_feature.provider;

import com.xdp.erp.accounting.new_feature.dto.AvailableForecastDocumentDTO;
import com.xdp.erp.accounting.new_feature.model.TreasuryPayment;
import com.xdp.erp.accounting.new_feature.repo.TreasuryPaymentRepo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class TreasuryForecastSourceProvider implements ForecastDocumentSourceProvider {

    private final TreasuryPaymentRepo treasuryPaymentRepo;

    @Override
    public String getSource() {
        return "LOAN";
    }

    @Override
    public boolean supportsNature(String nature) {
        // Treasury hỗ trợ cả Thu (Giải ngân - Inflow) và Chi (Trả nợ gốc/lãi - Outflow)
        return true;
    }

    @Override
    public List<AvailableForecastDocumentDTO> fetchDocuments(DocumentSearchCriteria criteria) {
        try {
            Instant queryFromDate = criteria.getFromDate();
            List<TreasuryPayment> payments = treasuryPaymentRepo.findApprovedPaymentsForForecast(
                    criteria.getCompanyId(), queryFromDate, criteria.getToDate()
            );
            if (CollectionUtils.isEmpty(payments)) {
                return Collections.emptyList();
            }

            List<AvailableForecastDocumentDTO> result = new ArrayList<>();
            for (TreasuryPayment tp : payments) {
                String docNo = tp.getDocumentNumber();
                String refId = String.valueOf(tp.getId());

                // 1. Loại trừ chứng từ đã có trong dự báo
                if (docNo != null && criteria.getExcludedDocNos() != null && criteria.getExcludedDocNos().contains(docNo.trim().toLowerCase())) {
                    continue;
                }
                if (criteria.getExcludedRefIds() != null && criteria.getExcludedRefIds().contains(refId)) {
                    continue;
                }

                // 1b. Chỉ lấy chứng từ đã được phê duyệt (transactionStage = 3)
                if (tp.getTransactionStage() != null && !Integer.valueOf(3).equals(tp.getTransactionStage())) {
                    continue;
                }

                // 2. Lọc theo tính chất dòng tiền nếu có chỉ định (1: Thu/Inflow, 2: Chi/Outflow)
                if (StringUtils.hasText(criteria.getNature())) {
                    if ("inflow".equalsIgnoreCase(criteria.getNature().trim()) && tp.getTreasuryType() != null && tp.getTreasuryType() != 1) {
                        continue;
                    }
                    if ("outflow".equalsIgnoreCase(criteria.getNature().trim()) && tp.getTreasuryType() != null && tp.getTreasuryType() != 2) {
                        continue;
                    }
                }

                // 2b. Lọc theo CashflowTypeId nếu chứng từ có chỉ định cashFlowTypeId
                if (criteria.getCashflowTypeId() != null && tp.getCashFlowTypeId() != null) {
                    if (!criteria.getCashflowTypeId().equals(tp.getCashFlowTypeId())) {
                        continue;
                    }
                }

                // 2c. Lọc theo TransactionTypeIds nếu bật strict và có cấu hình Loại giao dịch
                if (criteria.isStrictTransactionType() && !CollectionUtils.isEmpty(criteria.getTransactionTypeIds())) {
                    boolean matchTransType = tp.getTransactionTypeId() != null && criteria.getTransactionTypeIds().contains(tp.getTransactionTypeId());
                    boolean matchCashflowType = tp.getCashFlowTypeId() != null && criteria.getCashflowTypeId() != null && criteria.getCashflowTypeId().equals(tp.getCashFlowTypeId());
                    if (!matchTransType && !matchCashflowType) {
                        continue;
                    }
                }

                // 3. Ngày chứng từ
                Instant pDate = tp.getDocDate() != null ? tp.getDocDate() : (tp.getPostingDate() != null ? tp.getPostingDate() : tp.getCreateDate());
                if (criteria.getFromDate() != null && pDate != null && pDate.isBefore(criteria.getFromDate())) {
                    continue;
                }
                if (criteria.getToDate() != null && pDate != null && pDate.isAfter(criteria.getToDate())) {
                    continue;
                }

                Instant todayStart = java.time.LocalDate.now().atStartOfDay(java.time.ZoneId.systemDefault()).toInstant();
                boolean isOverdue = pDate != null && pDate.isBefore(todayStart);
                if (isOverdue && !criteria.isIncludeOverdue()) {
                    continue;
                }

                // 4. Số tiền
                BigDecimal amount = tp.getLocalAmount() != null ? tp.getLocalAmount() : tp.getTransactionAmount();
                if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
                    continue;
                }

                String partnerName = tp.getReceiverName() != null ? tp.getReceiverName() : tp.getSenderName();

                // 5. Lọc từ khóa
                if (StringUtils.hasText(criteria.getKeyword())) {
                    String kw = criteria.getKeyword().trim().toLowerCase();
                    boolean matched = (docNo != null && docNo.toLowerCase().contains(kw))
                            || (partnerName != null && partnerName.toLowerCase().contains(kw))
                            || (tp.getDescription() != null && tp.getDescription().toLowerCase().contains(kw));
                    if (!matched) {
                        continue;
                    }
                }

                String src = (tp.getTreasuryType() != null && tp.getTreasuryType() == 1) ? "LENDING_SCHEDULE" : "LOAN_SCHEDULE";
                String method = (tp.getTreasuryType() != null && tp.getTreasuryType() == 1)
                        ? com.xdp.md.sdk.enums.ForecastingMethod.LENDING_AMORTIZATION_SCHEDULE.name()
                        : com.xdp.md.sdk.enums.ForecastingMethod.LOAN_AMORTIZATION_SCHEDULE.name();

                result.add(AvailableForecastDocumentDTO.builder()
                        .refDocumentId(refId)
                        .documentNo(docNo)
                        .source(src)
                        .forecastingMethod(method)
                        .transactionTypeId(tp.getTransactionTypeId())
                        .partnerName(partnerName)
                        .forecastDate(pDate)
                        .amount(amount)
                        .description(tp.getDescription())
                        .overdue(isOverdue)
                        .build());
            }

            return result;
        } catch (Exception ex) {
            log.warn("Fetch Treasury documents error: {}", ex.getMessage());
            return Collections.emptyList();
        }
    }
}
