package com.xdp.erp.accounting.new_feature.helper;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.Collection;

/**
 * Reusable utility for common invoice filtering, validation, date fallback cascades,
 * overdue roll-forward, pro-rating, and keyword matching across AP and AR forecast providers.
 */
public final class ForecastDocumentFilterUtils {

    private ForecastDocumentFilterUtils() {
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DateEvaluationResult {
        private Instant effectiveDate;
        private boolean overdue;
    }

    /**
     * Check whether a document should be excluded based on its document number or reference ID.
     */
    public static boolean isExcluded(String docNo, String refId, Collection<String> excludedDocNos, Collection<String> excludedRefIds) {
        if (docNo != null && excludedDocNos != null && (excludedDocNos.contains(docNo.trim()) || excludedDocNos.contains(docNo.trim().toLowerCase()) || excludedDocNos.contains(docNo.trim().toUpperCase()))) {
            return true;
        }
        if (refId != null && excludedRefIds != null && (excludedRefIds.contains(refId.trim()) || excludedRefIds.contains(refId.trim().toLowerCase()))) {
            return true;
        }
        return false;
    }

    /**
     * Check if invoice is approved (transStage = 3) and not cancelled (cancelStatus = 0).
     */
    public static boolean isApprovedAndNotCancelled(Integer transStage, Integer cancelStatus) {
        if (transStage != null && !Integer.valueOf(3).equals(transStage)) {
            return false;
        }
        if (cancelStatus != null && !Integer.valueOf(0).equals(cancelStatus)) {
            return false;
        }
        return true;
    }

    /**
     * Check if invoice is payment blocked or marked as clearing.
     */
    public static boolean isBlockedOrClearing(Boolean isPaymentBlock, Boolean isClearing) {
        return Boolean.TRUE.equals(isPaymentBlock) || Boolean.TRUE.equals(isClearing);
    }

    /**
     * Check if invoice doc type is valid (1: standard invoice, 5: PO/DO invoice, or null legacy).
     */
    public static boolean isValidInvoiceDocType(Integer docType) {
        return docType == null || Integer.valueOf(1).equals(docType) || Integer.valueOf(5).equals(docType);
    }

    /**
     * Resolve forecast date using date fallback cascade:
     * dueDate -> baseLineDate -> postingDate -> docDate -> createDate.
     */
    public static Instant resolveInvoiceForecastDate(Instant dueDate, Instant baseLineDate, Instant postingDate, Instant docDate, Instant createDate) {
        if (dueDate != null) return dueDate;
        if (baseLineDate != null) return baseLineDate;
        if (postingDate != null) return postingDate;
        if (docDate != null) return docDate;
        return createDate;
    }

    /**
     * Evaluate forecast date with overdue check and optional roll-forward.
     * Returns DateEvaluationResult if eligible, or null if the document should be excluded.
     */
    public static DateEvaluationResult evaluateForecastDate(Instant rawForecastDate, Instant fromDate, Instant toDate,
                                                           boolean includeOverdue, Instant todayStart) {
        if (rawForecastDate == null) {
            return DateEvaluationResult.builder()
                    .effectiveDate(null)
                    .overdue(false)
                    .build();
        }

        Instant fDate = rawForecastDate;
        boolean isPastPeriod = todayStart != null && toDate != null && todayStart.isAfter(toDate);

        boolean isOverdue;
        if (isPastPeriod) {
            // For a past forecast period, documents within [fromDate, toDate] are normal in-period documents.
            // Only documents due before fromDate were overdue for this period.
            isOverdue = fromDate != null && fDate.isBefore(fromDate);
        } else {
            // For current or future periods, any document due before todayStart is overdue.
            isOverdue = todayStart != null && fDate.isBefore(todayStart);
        }

        // 1. If document is due after toDate, it belongs to future periods -> exclude
        if (toDate != null && fDate.isAfter(toDate)) {
            return null;
        }

        // 2. If document is due before fromDate (overdue from prior periods):
        // Only include if genuinely overdue and includeOverdue is enabled, then roll forward to fromDate
        if (fromDate != null && fDate.isBefore(fromDate)) {
            if (isOverdue && includeOverdue) {
                fDate = fromDate;
            } else {
                return null;
            }
        }

        // 3. For in-period documents ([fromDate, toDate]), they are valid forecast documents of this period.
        // Even if fDate < todayStart (overdue in period), they must be retained directly with overdue = true.

        return DateEvaluationResult.builder()
                .effectiveDate(fDate)
                .overdue(isOverdue)
                .build();
    }

    /**
     * Calculate pro-rated remaining amount after subtracting payments.
     * If matchedDetailAmount is specified and represents a partial match of total,
     * payment is pro-rated proportionally.
     */
    public static BigDecimal calculateRemainingAmount(BigDecimal total, BigDecimal paid, BigDecimal matchedDetailAmount) {
        BigDecimal safeTotal = total != null ? total : BigDecimal.ZERO;
        BigDecimal safePaid = paid != null ? paid : BigDecimal.ZERO;
        BigDecimal remaining = safeTotal.subtract(safePaid);

        if (matchedDetailAmount != null && matchedDetailAmount.compareTo(BigDecimal.ZERO) > 0
                && matchedDetailAmount.compareTo(safeTotal) < 0) {
            if (safePaid.compareTo(BigDecimal.ZERO) > 0 && safeTotal.compareTo(BigDecimal.ZERO) > 0) {
                BigDecimal proratedPaid = safePaid.multiply(matchedDetailAmount)
                        .divide(safeTotal, 2, RoundingMode.HALF_UP);
                remaining = matchedDetailAmount.subtract(proratedPaid);
            } else {
                remaining = matchedDetailAmount;
            }
        }
        return remaining;
    }

    /**
     * Handle credit adjustment decrease (postingType = 2 or 3).
     * For decrease adjustments: negates remaining amount to reduce cashflow.
     * For normal invoices: returns remaining amount, or null if remaining <= 0 (fully paid).
     */
    public static BigDecimal applyAdjustmentDecrease(BigDecimal remaining, Integer postingType) {
        if (remaining == null) {
            return null;
        }
        boolean isDecrease = postingType != null && (postingType == 2 || postingType == 3);
        if (isDecrease) {
            return remaining.compareTo(BigDecimal.ZERO) > 0 ? remaining.negate() : remaining;
        } else {
            return remaining.compareTo(BigDecimal.ZERO) <= 0 ? null : remaining;
        }
    }

    /**
     * Filter document against search keyword across docNo, description, and partner name.
     */
    public static boolean matchesKeyword(String keyword, String docNo, String description, String partnerName) {
        if (!StringUtils.hasText(keyword)) {
            return true;
        }
        String kw = keyword.trim().toLowerCase();
        if (docNo != null && docNo.toLowerCase().contains(kw)) {
            return true;
        }
        if (description != null && description.toLowerCase().contains(kw)) {
            return true;
        }
        if (partnerName != null && partnerName.toLowerCase().contains(kw)) {
            return true;
        }
        return false;
    }
}
