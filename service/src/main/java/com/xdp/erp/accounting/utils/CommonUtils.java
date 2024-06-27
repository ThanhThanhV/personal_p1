package com.xdp.erp.accounting.utils;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.BinaryOperator;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;

public class CommonUtils {

    public static String formatAmount(BigDecimal amount) {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols();
        symbols.setGroupingSeparator(',');
        symbols.setDecimalSeparator('.');

        String pattern = "#,##0";
        DecimalFormat decimalFormat = new DecimalFormat(pattern, symbols);

        return decimalFormat.format(amount);
    }

    public static <T, K, V> Map<K, V> collectToMap(List<T> items,
                                                   Function<T, K> keyMapper,
                                                   Function<T, V> valueMapper,
                                                   Comparator<V> comparator) {
        return items.stream()
                .collect(Collectors.toMap(
                        keyMapper,
                        valueMapper,
                        BinaryOperator.maxBy(comparator)
                ));
    }

    public static <H> double sumByDouble(Collection<H> inputCollection,
                                         Predicate<H> filterPredicate,
                                         Function<H, Double> extractor) {
        return inputCollection
                .stream()
                .filter(filterPredicate)
                .mapToDouble(extractor::apply)
                .sum();
    }

}
