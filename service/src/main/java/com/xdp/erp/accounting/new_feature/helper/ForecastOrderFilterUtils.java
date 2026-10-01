package com.xdp.erp.accounting.new_feature.helper;

import com.xdp.erp.accounting.new_feature.provider.DocumentSearchCriteria;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * Reusable utility for PO and SO order filtering, deduction of existing linked invoices
 * to prevent double counting, and conversion between PoForecastSourceProvider and SoForecastSourceProvider.
 */
public final class ForecastOrderFilterUtils {

    public static final Set<String> PO_APPLICABLE_KEYWORDS = Set.of(
            "HDMH", "MUA_HANG", "PURCHASE", "PO", "HANG_HOA", "VAT_TU"
    );

    public static final Set<String> SO_APPLICABLE_KEYWORDS = Set.of(
            "BAN_HANG", "HDKD", "SALE", "SO", "DOANH_THU"
    );

    private ForecastOrderFilterUtils() {
    }

    /**
     * Check if an order provider is applicable for the given criteria and target keywords when order has no cashflow type assigned.
     */
    public static boolean isOrderApplicableForKeywords(DocumentSearchCriteria criteria,
                                                       String expectedSource,
                                                       Collection<String> targetKeywords) {
        if (criteria == null) {
            return true;
        }
        if (StringUtils.hasText(criteria.getSource()) && expectedSource.equalsIgnoreCase(criteria.getSource().trim())) {
            return true;
        }
        if (criteria.getCashflowTypeId() == null && !StringUtils.hasText(criteria.getCashflowTypeCode())) {
            return true;
        }
        if (StringUtils.hasText(criteria.getCashflowTypeCode()) && !CollectionUtils.isEmpty(targetKeywords)) {
            String code = criteria.getCashflowTypeCode().trim().toUpperCase();
            return targetKeywords.stream().anyMatch(code::contains);
        }
        return false;
    }

    /**
     * Check if external order is approved and active (not cancelled, rejected, or draft).
     */
    public static boolean isOrderActiveAndApproved(String status) {
        if (status == null) {
            return true;
        }
        String s = status.trim().toUpperCase();
        return !s.contains("CANCEL")
                && !s.contains("REJECT")
                && !s.contains("DRAFT")
                && !s.contains("VOID")
                && !s.contains("DELETE");
    }

    /**
     * Extract unique order keys from referenceDocument and delimited order IDs string.
     */
    public static Set<String> extractOrderKeys(String referenceDocument, String orderIdsString) {
        Set<String> keys = new HashSet<>();
        if (StringUtils.hasText(referenceDocument)) {
            keys.add(referenceDocument.trim());
        }
        if (StringUtils.hasText(orderIdsString)) {
            for (String part : orderIdsString.split("[,;\\s]+")) {
                if (StringUtils.hasText(part)) {
                    keys.add(part.trim());
                }
            }
        }
        return keys;
    }

    /**
     * Build map of order key to set of linked invoices.
     */
    public static <T> Map<String, Set<T>> indexInvoicesByOrderKey(List<T> invoices,
                                                                   Function<T, String> refDocExtractor,
                                                                   Function<T, String> orderIdsExtractor) {
        if (invoices == null || invoices.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<String, Set<T>> map = new HashMap<>();
        for (T inv : invoices) {
            String refDoc = refDocExtractor.apply(inv);
            String orderIds = orderIdsExtractor.apply(inv);
            Set<String> keys = extractOrderKeys(refDoc, orderIds);
            for (String k : keys) {
                map.computeIfAbsent(k, key -> new HashSet<>()).add(inv);
            }
        }
        return map;
    }

    /**
     * Calculate total billed amount from matched invoices, deducting adjustment decrease invoices.
     */
    public static <T> BigDecimal calculateBilledAmount(Collection<T> invoices,
                                                       Function<T, BigDecimal> amountExtractor,
                                                       Function<T, Integer> postingTypeExtractor) {
        if (invoices == null || invoices.isEmpty()) {
            return BigDecimal.ZERO;
        }
        BigDecimal billed = BigDecimal.ZERO;
        for (T inv : invoices) {
            BigDecimal invAmt = amountExtractor.apply(inv);
            if (invAmt == null) {
                continue;
            }
            Integer postingType = postingTypeExtractor.apply(inv);
            boolean isDecrease = postingType != null && (postingType == 2 || postingType == 3);
            if (isDecrease) {
                billed = billed.subtract(invAmt);
            } else {
                billed = billed.add(invAmt);
            }
        }
        return billed;
    }

    /**
     * Calculate unbilled amount = orderAmount - billedAmount.
     * Returns null if unbilled amount is <= 0 (order is fully billed).
     */
    public static BigDecimal calculateUnbilledAmount(BigDecimal orderAmount, BigDecimal billedAmount) {
        if (orderAmount == null || orderAmount.compareTo(BigDecimal.ZERO) <= 0) {
            return null;
        }
        BigDecimal safeBilled = billedAmount != null ? billedAmount : BigDecimal.ZERO;
        BigDecimal unbilled = orderAmount.subtract(safeBilled);
        return unbilled.compareTo(BigDecimal.ZERO) > 0 ? unbilled : null;
    }
}
