package com.xdp.erp.accounting.new_feature.helper;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Unit Tests for ForecastOrderFilterUtils")
class ForecastOrderFilterUtilsTest {

    @Test
    @DisplayName("Should check order active and approved status")
    void testIsOrderActiveAndApproved() {
        assertTrue(ForecastOrderFilterUtils.isOrderActiveAndApproved(null));
        assertTrue(ForecastOrderFilterUtils.isOrderActiveAndApproved("APPROVED"));
        assertTrue(ForecastOrderFilterUtils.isOrderActiveAndApproved("COMPLETED"));

        assertFalse(ForecastOrderFilterUtils.isOrderActiveAndApproved("CANCELLED"));
        assertFalse(ForecastOrderFilterUtils.isOrderActiveAndApproved("cancelled"));
        assertFalse(ForecastOrderFilterUtils.isOrderActiveAndApproved("REJECTED"));
        assertFalse(ForecastOrderFilterUtils.isOrderActiveAndApproved("DRAFT"));
    }

    @Test
    @DisplayName("Should extract order keys from reference document and delimited IDs")
    void testExtractOrderKeys() {
        Set<String> keys = ForecastOrderFilterUtils.extractOrderKeys("REF-100", "PO-1, PO-2; PO-3");
        assertEquals(4, keys.size());
        assertTrue(keys.contains("REF-100"));
        assertTrue(keys.contains("PO-1"));
        assertTrue(keys.contains("PO-2"));
        assertTrue(keys.contains("PO-3"));

        Set<String> emptyKeys = ForecastOrderFilterUtils.extractOrderKeys(null, "");
        assertTrue(emptyKeys.isEmpty());
    }

    @Test
    @DisplayName("Should index invoices by order key")
    void testIndexInvoicesByOrderKey() {
        Map<String, String> inv1 = Map.of("ref", "ORD-1", "ids", "ID-1, ID-2");
        Map<String, String> inv2 = Map.of("ref", "ORD-2", "ids", "ID-2");

        Map<String, Set<Map<String, String>>> map = ForecastOrderFilterUtils.indexInvoicesByOrderKey(
                List.of(inv1, inv2),
                m -> m.get("ref"),
                m -> m.get("ids")
        );

        assertEquals(2, map.get("ID-2").size());
        assertEquals(1, map.get("ORD-1").size());
        assertEquals(1, map.get("ORD-2").size());
    }

    @Test
    @DisplayName("Should calculate billed amount deducting adjustment decrease")
    void testCalculateBilledAmount() {
        // Standard invoice: 1000 (postingType 1)
        // Decrease invoice: 200 (postingType 2)
        // Decrease invoice: 100 (postingType 3)
        List<Map<String, Object>> invoices = List.of(
                Map.of("amt", BigDecimal.valueOf(1000), "postingType", 1),
                Map.of("amt", BigDecimal.valueOf(200), "postingType", 2),
                Map.of("amt", BigDecimal.valueOf(100), "postingType", 3)
        );

        BigDecimal billed = ForecastOrderFilterUtils.calculateBilledAmount(
                invoices,
                m -> (BigDecimal) m.get("amt"),
                m -> (Integer) m.get("postingType")
        );

        // 1000 - 200 - 100 = 700
        assertEquals(BigDecimal.valueOf(700), billed);
    }

    @Test
    @DisplayName("Should calculate unbilled amount returning null if fully billed")
    void testCalculateUnbilledAmount() {
        // Partially billed: 1000 - 400 = 600
        assertEquals(BigDecimal.valueOf(600), ForecastOrderFilterUtils.calculateUnbilledAmount(BigDecimal.valueOf(1000), BigDecimal.valueOf(400)));

        // Fully billed: 1000 - 1000 = 0 -> null
        assertNull(ForecastOrderFilterUtils.calculateUnbilledAmount(BigDecimal.valueOf(1000), BigDecimal.valueOf(1000)));

        // Over billed: 1000 - 1200 = -200 -> null
        assertNull(ForecastOrderFilterUtils.calculateUnbilledAmount(BigDecimal.valueOf(1000), BigDecimal.valueOf(1200)));

        // Null order amount -> null
        assertNull(ForecastOrderFilterUtils.calculateUnbilledAmount(null, BigDecimal.valueOf(100)));
    }
}
