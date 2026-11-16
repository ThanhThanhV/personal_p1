package com.xdp.erp.accounting.new_feature.service;

import com.xdp.md.sdk.dto.erp.CashflowTypeDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.expression.EvaluationContext;
import org.springframework.expression.Expression;
import org.springframework.expression.ExpressionParser;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.expression.spel.support.StandardEvaluationContext;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
@Slf4j
public class OperationExpressionEvaluator {

    private final ExpressionParser parser = new SpelExpressionParser();
    private final Map<String, Expression> expressionCache = new ConcurrentHashMap<>();
    private static final Pattern CODE_PATTERN = Pattern.compile("\\[([^\\[\\]]+)\\]");

    public BigDecimal evaluate(String operation, Map<String, BigDecimal> indicatorValues) {
        if (!StringUtils.hasText(operation)) {
            return BigDecimal.ZERO;
        }

        try {
            EvaluationContext context = new StandardEvaluationContext();
            Map<String, BigDecimal> safeValues = indicatorValues != null ? indicatorValues : Collections.emptyMap();

            Matcher matcher = CODE_PATTERN.matcher(operation);
            StringBuilder sb = new StringBuilder();
            int varIndex = 0;

            while (matcher.find()) {
                String code = matcher.group(1).trim();
                BigDecimal val = safeValues.get(code);
                if (val == null) {
                    val = safeValues.get(code.toUpperCase());
                }
                if (val == null) {
                    val = BigDecimal.ZERO;
                }
                // Bind to safe SpEL identifier so codes with '-', '.', or spaces evaluate cleanly
                String varName = "v" + (varIndex++);
                context.setVariable(varName, val);
                matcher.appendReplacement(sb, Matcher.quoteReplacement("#" + varName));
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

    /**
     * Multi-pass evaluation of summary CashflowTypeDTOs (SpEL operation or parentId child sum).
     */
    public static void evaluateTypeFormulas(List<CashflowTypeDTO> allTypes,
                                            Map<Long, BigDecimal> valById,
                                            Map<String, BigDecimal> valByCode,
                                            OperationExpressionEvaluator evaluator) {
        if (CollectionUtils.isEmpty(allTypes)) {
            return;
        }
        Map<Long, List<CashflowTypeDTO>> childrenByParentId = new HashMap<>();
        for (CashflowTypeDTO t : allTypes) {
            if (t.getParentId() != null) {
                childrenByParentId.computeIfAbsent(t.getParentId(), k -> new ArrayList<>()).add(t);
            }
        }
        List<CashflowTypeDTO> summaryTypes = new ArrayList<>();
        for (CashflowTypeDTO t : allTypes) {
            if (StringUtils.hasText(t.getOperation())
                    || (t.getId() != null && childrenByParentId.containsKey(t.getId()))) {
                summaryTypes.add(t);
            }
        }
        if (summaryTypes.isEmpty()) {
            return;
        }

        int maxPasses = summaryTypes.size();
        for (int pass = 0; pass < maxPasses; pass++) {
            boolean changed = false;
            for (CashflowTypeDTO cf : summaryTypes) {
                BigDecimal computed;
                if (StringUtils.hasText(cf.getOperation())) {
                    computed = evaluator.evaluate(cf.getOperation(), valByCode);
                } else {
                    BigDecimal sum = BigDecimal.ZERO;
                    for (CashflowTypeDTO child : childrenByParentId.getOrDefault(cf.getId(), Collections.emptyList())) {
                        BigDecimal childVal = child.getId() != null ? valById.get(child.getId()) : null;
                        if (childVal == null && StringUtils.hasText(child.getCashflowTypeCode())) {
                            childVal = valByCode.get(child.getCashflowTypeCode().trim().toUpperCase());
                        }
                        if (childVal != null) {
                            sum = sum.add(childVal);
                        }
                    }
                    computed = sum;
                }

                String code = StringUtils.hasText(cf.getCashflowTypeCode()) ? cf.getCashflowTypeCode().trim().toUpperCase() : null;
                BigDecimal prev = cf.getId() != null ? valById.get(cf.getId()) : null;
                if (prev == null && code != null) {
                    prev = valByCode.get(code);
                }
                if (prev == null || computed.compareTo(prev) != 0) {
                    changed = true;
                }
                if (cf.getId() != null) {
                    valById.put(cf.getId(), computed);
                }
                if (code != null) {
                    valByCode.put(code, computed);
                }
            }
            if (!changed) {
                break;
            }
        }
    }
}
