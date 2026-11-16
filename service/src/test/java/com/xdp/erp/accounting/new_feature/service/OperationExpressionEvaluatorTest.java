package com.xdp.erp.accounting.new_feature.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@DisplayName("Unit Tests for OperationExpressionEvaluator")
class OperationExpressionEvaluatorTest {

    private OperationExpressionEvaluator evaluator;

    @BeforeEach
    void setUp() {
        evaluator = new OperationExpressionEvaluator();
    }

    @Test
    @DisplayName("Should return 0 when operation is null or blank")
    void testEvaluate_NullOrBlankOperation() {
        Map<String, BigDecimal> values = Map.of("A", BigDecimal.valueOf(100));

        assertEquals(BigDecimal.ZERO, evaluator.evaluate(null, values));
        assertEquals(BigDecimal.ZERO, evaluator.evaluate("", values));
        assertEquals(BigDecimal.ZERO, evaluator.evaluate("   ", values));
    }

    @Test
    @DisplayName("Should correctly evaluate simple addition [A] + [B]")
    void testEvaluate_SimpleAddition() {
        Map<String, BigDecimal> values = new HashMap<>();
        values.put("THU_BAN_HANG", BigDecimal.valueOf(1000000.0));
        values.put("THU_TAI_CHINH", BigDecimal.valueOf(500000.0));

        String operation = "[THU_BAN_HANG] + [THU_TAI_CHINH]";
        BigDecimal result = evaluator.evaluate(operation, values);

        assertNotNull(result);
        assertEquals(0, BigDecimal.valueOf(1500000.0).compareTo(result));
    }

    @Test
    @DisplayName("Should correctly evaluate subtraction [A] - [B]")
    void testEvaluate_SimpleSubtraction() {
        Map<String, BigDecimal> values = new HashMap<>();
        values.put("TONG_THU", BigDecimal.valueOf(5000000.0));
        values.put("TONG_CHI", BigDecimal.valueOf(3200000.0));

        String operation = "[TONG_THU] - [TONG_CHI]";
        BigDecimal result = evaluator.evaluate(operation, values);

        assertNotNull(result);
        assertEquals(0, BigDecimal.valueOf(1800000.0).compareTo(result));
    }

    @Test
    @DisplayName("Should correctly evaluate complex formula with precedence [A] + [B] - [C]")
    void testEvaluate_ComplexFormula() {
        Map<String, BigDecimal> values = new HashMap<>();
        values.put("A", BigDecimal.valueOf(100));
        values.put("B", BigDecimal.valueOf(200));
        values.put("C", BigDecimal.valueOf(50));

        String operation = "([A] + [B]) - [C]";
        BigDecimal result = evaluator.evaluate(operation, values);

        assertNotNull(result);
        assertEquals(0, BigDecimal.valueOf(250.0).compareTo(result));
    }

    @Test
    @DisplayName("Should default missing variable codes to ZERO")
    void testEvaluate_MissingVariableDefaultsToZero() {
        Map<String, BigDecimal> values = new HashMap<>();
        values.put("A", BigDecimal.valueOf(100));

        String operation = "[A] + [MISSING_CODE]";
        BigDecimal result = evaluator.evaluate(operation, values);

        assertNotNull(result);
        assertEquals(0, BigDecimal.valueOf(100.0).compareTo(result));
    }

    @Test
    @DisplayName("Should handle syntax error gracefully by returning ZERO")
    void testEvaluate_SyntaxErrorGracefulFallback() {
        Map<String, BigDecimal> values = new HashMap<>();
        values.put("A", BigDecimal.valueOf(100));

        String operation = "[A] + * / [B]";
        BigDecimal result = evaluator.evaluate(operation, values);

        assertEquals(BigDecimal.ZERO, result);
    }

    @Test
    @DisplayName("Should handle division by zero safely without throwing NumberFormatException")
    void testEvaluate_DivisionByZeroHandledGracefully() {
        Map<String, BigDecimal> values = new HashMap<>();
        values.put("A", new BigDecimal("1000000.00"));
        values.put("B", BigDecimal.ZERO);

        String operation = "[A] / [B]";
        BigDecimal result = evaluator.evaluate(operation, values);

        assertNotNull(result);
        assertEquals(0, BigDecimal.ZERO.compareTo(result));
    }

    @Test
    @DisplayName("Should preserve exact BigDecimal precision without IEEE-754 double truncation")
    void testEvaluate_HighPrecisionPreserved() {
        Map<String, BigDecimal> values = new HashMap<>();
        values.put("REV", new BigDecimal("12345678901234.56"));
        values.put("EXP", new BigDecimal("10000000000000.12"));

        String operation = "[REV] - [EXP]";
        BigDecimal result = evaluator.evaluate(operation, values);

        assertNotNull(result);
        assertEquals(new BigDecimal("2345678901234.44"), result);
    }

    @Test
    @DisplayName("Should evaluate codes containing hyphens, dots, and commas cleanly")
    void testEvaluate_CodesWithSpecialCharacters() {
        Map<String, BigDecimal> values = new HashMap<>();
        values.put("THU-01", new BigDecimal("1000.50"));
        values.put("1.1.UNGHD", new BigDecimal("250.25"));
        values.put("GTCG,CKHOAN", new BigDecimal("100.00"));

        String operation = "+ [THU-01] + [1.1.UNGHD] + [GTCG,CKHOAN]";
        BigDecimal result = evaluator.evaluate(operation, values);

        assertNotNull(result);
        assertEquals(0, new BigDecimal("1350.75").compareTo(result));
    }
}
