package com.xdp.erp.accounting.new_feature.provider;

import com.xdp.erp.accounting.new_feature.dto.AvailableForecastDocumentDTO;
import com.xdp.erp.accounting.utils.DateTimeUtils;
import com.xdp.erp.accounting.new_feature.helper.ForecastDocumentFilterUtils;
import com.xdp.erp.accounting.new_feature.model.TreasuryPayment;
import com.xdp.erp.accounting.new_feature.repo.TreasuryPaymentRepo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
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
            Instant queryFromDate = criteria.isIncludeOverdue() ? null : criteria.getFromDate();
            List<TreasuryPayment> payments = treasuryPaymentRepo.findApprovedPaymentsForForecast(
                    criteria.getCompanyId(), queryFromDate, criteria.getToDate()
            );
            if (CollectionUtils.isEmpty(payments)) {
                return Collections.emptyList();
            }

            Instant todayStart = DateTimeUtils.getTodayStartInstant();
            List<AvailableForecastDocumentDTO> result = new ArrayList<>();
            for (TreasuryPayment tp : payments) {
                String docNo = tp.getDocumentNumber();
                String refId = String.valueOf(tp.getId());

                // 1. Loại trừ chứng từ đã có trong dự báo
                if (ForecastDocumentFilterUtils.isExcluded(docNo, refId, criteria.getExcludedDocNos(), criteria.getExcludedRefIds())) {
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

                // 3. Ngày chứng từ và kiểm tra quá hạn
                Instant rawDate = tp.getDocDate() != null ? tp.getDocDate() : (tp.getPostingDate() != null ? tp.getPostingDate() : tp.getCreateDate());
                ForecastDocumentFilterUtils.DateEvaluationResult dateEval = ForecastDocumentFilterUtils.evaluateForecastDate(
                        rawDate, criteria.getFromDate(), criteria.getToDate(), criteria.isIncludeOverdue(), todayStart
                );
                if (dateEval == null) {
                    continue;
                }
                Instant pDate = dateEval.getEffectiveDate();
                boolean isOverdue = dateEval.isOverdue();

                // 4. Số tiền
                BigDecimal amount = tp.getLocalAmount() != null ? tp.getLocalAmount() : tp.getTransactionAmount();
                if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
                    continue;
                }

                String partnerName = tp.getReceiverName() != null ? tp.getReceiverName() : tp.getSenderName();

                // 5. Lọc từ khóa
                if (!ForecastDocumentFilterUtils.matchesKeyword(criteria.getKeyword(), docNo, tp.getDescription(), partnerName)) {
                    continue;
                }

                String src = (tp.getTreasuryType() != null && tp.getTreasuryType() == 1) ? "LENDING_SCHEDULE" : "LOAN_SCHEDULE";
                String method = (tp.getTreasuryType() != null && tp.getTreasuryType() == 1)
                        ? com.xdp.md.sdk.enums.ForecastingMethod.LENDING_AMORTIZATION_SCHEDULE.name()
                        : com.xdp.md.sdk.enums.ForecastingMethod.LOAN_AMORTIZATION_SCHEDULE.name();

                BigDecimal exchangeRate = null;
                if (tp.getTransactionAmount() != null && tp.getLocalAmount() != null
                        && tp.getTransactionAmount().compareTo(BigDecimal.ZERO) > 0) {
                    exchangeRate = tp.getLocalAmount().divide(tp.getTransactionAmount(), 4, RoundingMode.HALF_UP);
                }

                result.add(AvailableForecastDocumentDTO.builder()
                        .refDocumentId(refId)
                        .documentNo(docNo)
                        .source(src)
                        .forecastingMethod(method)
                        .partnerName(partnerName)
                        .forecastDate(pDate)
                        .amount(amount)
                        .description(tp.getDescription())
                        .overdue(isOverdue)
                        .currencyId(tp.getCurrencyId())
                        .exchangeRate(exchangeRate)
                        .originalAmount(tp.getTransactionAmount() != null ? tp.getTransactionAmount() : amount)
                        .build());
            }

            return result;
        } catch (Exception ex) {
            log.warn("Fetch Treasury documents error: {}", ex.getMessage());
            return Collections.emptyList();
        }
    }
}
