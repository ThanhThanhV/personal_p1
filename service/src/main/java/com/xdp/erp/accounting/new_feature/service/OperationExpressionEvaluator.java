package com.xdp.erp.accounting.new_feature.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.expression.EvaluationContext;
import org.springframework.expression.ExpressionParser;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.expression.spel.support.StandardEvaluationContext;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
@Slf4j
public class OperationExpressionEvaluator {

    private final ExpressionParser parser = new SpelExpressionParser();
    private static final Pattern CODE_PATTERN = Pattern.compile("\\[([a-zA-Z0-9_]+)\\]");

    public BigDecimal evaluate(String operation, Map<String, BigDecimal> indicatorValues) {
        if (!StringUtils.hasText(operation)) {
            return BigDecimal.ZERO;
        }

        try {
            EvaluationContext context = new StandardEvaluationContext();

            Matcher matcher = CODE_PATTERN.matcher(operation);
            StringBuffer sb = new StringBuffer();

            while (matcher.find()) {
                String code = matcher.group(1);
                BigDecimal val = indicatorValues.get(code);
                if (val == null) {
                    val = indicatorValues.get(code.toUpperCase());
                }
                if (val == null) {
                    val = BigDecimal.ZERO;
                }
                context.setVariable(code, val.doubleValue());
                matcher.appendReplacement(sb, "#" + code);
            }
            matcher.appendTail(sb);

            String spelExpression = sb.toString().trim();
            if (spelExpression.startsWith("+")) {
                spelExpression = spelExpression.substring(1).trim();
            }
            Double result = parser.parseExpression(spelExpression).getValue(context, Double.class);
            return result != null ? BigDecimal.valueOf(result) : BigDecimal.ZERO;
        } catch (Exception ex) {
            log.warn("Error evaluating cashflow operation '{}': {}", operation, ex.getMessage());
            return BigDecimal.ZERO;
        }
    }
}
