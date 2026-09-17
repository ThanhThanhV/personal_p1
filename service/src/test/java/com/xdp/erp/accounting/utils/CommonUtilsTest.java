package com.xdp.erp.accounting.utils;

import com.fasterxml.jackson.databind.node.DecimalNode;
import com.fasterxml.jackson.databind.node.DoubleNode;
import com.fasterxml.jackson.databind.node.TextNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Unit Tests for CommonUtils")
class CommonUtilsTest {

    @Test
    @DisplayName("Should parse BigDecimal from JsonNode without double precision loss")
    void testParseBigDecimal_JsonNode() {
        assertNull(CommonUtils.parseBigDecimal((com.fasterxml.jackson.databind.JsonNode) null));

        BigDecimal exact = new BigDecimal("123456789012345.67");
        BigDecimal fromDecimal = CommonUtils.parseBigDecimal(new DecimalNode(exact));
        assertEquals(0, exact.compareTo(fromDecimal));

        BigDecimal fromText = CommonUtils.parseBigDecimal(new TextNode("9876543210.55"));
        assertEquals(0, new BigDecimal("9876543210.55").compareTo(fromText));

        assertNull(CommonUtils.parseBigDecimal(new TextNode("")));
        assertNull(CommonUtils.parseBigDecimal(new TextNode("not-a-number")));
        assertNull(CommonUtils.parseBigDecimal(new DoubleNode(Double.NaN)));
        assertNull(CommonUtils.parseBigDecimal(new DoubleNode(Double.POSITIVE_INFINITY)));
    }

    @Test
    @DisplayName("Should parse Long safely")
    void testParseLongSafely() {
        assertNull(CommonUtils.parseLongSafely(null));
        assertNull(CommonUtils.parseLongSafely(""));
        assertNull(CommonUtils.parseLongSafely("invalid"));

        assertEquals(100L, CommonUtils.parseLongSafely("100"));
        assertEquals(-50L, CommonUtils.parseLongSafely(" -50 "));
    }
}
