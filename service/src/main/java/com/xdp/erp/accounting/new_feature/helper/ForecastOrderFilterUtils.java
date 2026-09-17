package com.xdp.erp.accounting.new_feature.helper;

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

    private ForecastOrderFilterUtils() {
    }

    /**
     * Check if external order is approved and active (not cancelled, rejected, or draft).
     */
    public static boolean isOrderActiveAndApproved(String status) {
        if (status == null) {
            return true;
        }
        String s = status.trim();
        return !"CANCELLED".equalsIgnoreCase(s)
                && !"REJECTED".equalsIgnoreCase(s)
                && !"DRAFT".equalsIgnoreCase(s);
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
