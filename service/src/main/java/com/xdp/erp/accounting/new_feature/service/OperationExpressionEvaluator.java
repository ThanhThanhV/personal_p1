package com.xdp.erp.accounting.new_feature.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.expression.EvaluationContext;
import org.springframework.expression.Expression;
import org.springframework.expression.ExpressionParser;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.expression.spel.support.StandardEvaluationContext;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collections;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
@Slf4j
public class OperationExpressionEvaluator {

    private final ExpressionParser parser = new SpelExpressionParser();
    private final Map<String, Expression> expressionCache = new ConcurrentHashMap<>();
    private static final Pattern CODE_PATTERN = Pattern.compile("\\[([a-zA-Z0-9_]+)\\]");

    public BigDecimal evaluate(String operation, Map<String, BigDecimal> indicatorValues) {
        if (!StringUtils.hasText(operation)) {
            return BigDecimal.ZERO;
        }

        try {
            EvaluationContext context = new StandardEvaluationContext();
            Map<String, BigDecimal> safeValues = indicatorValues != null ? indicatorValues : Collections.emptyMap();

            Matcher matcher = CODE_PATTERN.matcher(operation);
            StringBuffer sb = new StringBuffer();

            while (matcher.find()) {
                String code = matcher.group(1);
                BigDecimal val = safeValues.get(code);
                if (val == null) {
                    val = safeValues.get(code.toUpperCase());
                }
                if (val == null) {
                    val = BigDecimal.ZERO;
                }
                // Retain BigDecimal to avoid IEEE-754 precision loss
                context.setVariable(code, val);
                matcher.appendReplacement(sb, "#" + code);
            }
            matcher.appendTail(sb);

            String spelExpression = sb.toString().trim();
            if (spelExpression.startsWith("+")) {
                spelExpression = spelExpression.substring(1).trim();
            }

            Expression expr = expressionCache.computeIfAbsent(spelExpression, parser::parseExpression);
            Object raw = expr.getValue(context);

            if (raw == null) {
                return BigDecimal.ZERO;
            }

            BigDecimal result;
            if (raw instanceof BigDecimal bd) {
                result = bd;
            } else if (raw instanceof Double d) {
                if (Double.isInfinite(d) || Double.isNaN(d)) {
                    log.warn("Expression '{}' resulted in infinite or NaN (division by zero), returning ZERO", operation);
                    return BigDecimal.ZERO;
                }
                result = BigDecimal.valueOf(d);
            } else if (raw instanceof Float f) {
                if (Float.isInfinite(f) || Float.isNaN(f)) {
                    log.warn("Expression '{}' resulted in infinite or NaN (division by zero), returning ZERO", operation);
                    return BigDecimal.ZERO;
                }
                result = BigDecimal.valueOf(f);
            } else if (raw instanceof Number n) {
                result = new BigDecimal(n.toString());
            } else {
                return BigDecimal.ZERO;
            }

            return result.setScale(2, RoundingMode.HALF_UP);
        } catch (ArithmeticException ex) {
            log.warn("Arithmetic error evaluating operation '{}': {}", operation, ex.getMessage());
            return BigDecimal.ZERO;
        } catch (Exception ex) {
            log.warn("Error evaluating cashflow operation '{}': {}", operation, ex.getMessage());
            return BigDecimal.ZERO;
        }
    }
}
