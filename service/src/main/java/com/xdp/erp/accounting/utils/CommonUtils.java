package com.xdp.erp.accounting.utils;

import com.fasterxml.jackson.databind.JsonNode;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalTime;
import java.util.*;
import java.time.*;
import java.util.*;
import java.util.function.BiConsumer;
import java.util.function.BinaryOperator;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Collectors;

public class CommonUtils {

    public static String formatAmount(BigDecimal amount) {
        if (ObjectUtils.isEmpty(amount)) {
            return StringUtils.EMPTY;
        }
        // Tạo DecimalFormat với Locale và DecimalFormatSymbols phù hợp
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.GERMANY); // Sử dụng Locale.GERMANY cho ví dụ này
        symbols.setGroupingSeparator('.');
        symbols.setDecimalSeparator(',');

        String pattern = "#,##0.##";
        DecimalFormat decimalFormat = new DecimalFormat(pattern, symbols);

        return decimalFormat.format(amount);
    }

    public static boolean isNumeric(String str) {
        if (str == null || str.isEmpty()) {
            return false;
        }
        return str.chars().allMatch(Character::isDigit);
    }

    public static double round(double number, int decimals) {
        double multiplier = Math.pow(10, decimals);
        return Math.round(number * multiplier) / multiplier;
    }

    public static String convertToCamelCase(String input, char symbol) {
        StringBuilder result = new StringBuilder();
        boolean capitalizeNext = false;

        for (char c : input.toCharArray()) {
            if (c == symbol) {
                capitalizeNext = true;
            } else {
                if (capitalizeNext) {
                    result.append(Character.toUpperCase(c));
                    capitalizeNext = false;
                } else {
                    result.append(Character.toLowerCase(c));
                }
            }
        }

        return result.toString();
    }

    public static String convertToSnakeCase(String input, char symbol) {
        StringBuilder result = new StringBuilder();

        for (int i = 0; i < input.length(); i++) {
            char currentChar = input.charAt(i);
            if (Character.isUpperCase(currentChar)) {
                if (i > 0) {
                    result.append(symbol);
                }
                result.append(Character.toLowerCase(currentChar));
            } else {
                result.append(currentChar);
            }
        }

        return result.toString();
    }

    public static boolean areSetEqual(Set<Long> set1, Set<Long> set2) {
        if (set1.size() != set2.size()) {
            return false;
        }
        return set1.equals(set2);
    }

    public static <T, R> Set<R> extractSetValues(List<T> list, Function<T, R> mapper) {
        return list.stream()
                .map(mapper)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
    }

    public static <T, R> List<R> extractListValues(List<T> list, Function<T, R> mapper) {
        return list.stream()
                .map(mapper)
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
    }

    public static <H, B, Z extends Collection<B>> Z extractDataFlatMap(Collection<H> inputCollection,
                                                                       Function<H, List<B>> extractor,
                                                                       Supplier<Z> collectionFactory) {
        return inputCollection.stream()
                .flatMap(item -> extractor.apply(item).stream())
                .collect(Collectors.toCollection(collectionFactory));
    }

    public static <T> List<T> filterBy(List<T> list, Predicate<T> predicate) {
        return list.stream()
                .filter(predicate)
                .collect(Collectors.toList());
    }

    public static <H, B extends Collection<H>> B filterBy(Collection<H> inputCollection,
                                                          Predicate<H> predicate,
                                                          Supplier<B> collectionFactory) {
        return inputCollection.stream()
                .filter(predicate)
                .collect(Collectors.toCollection(collectionFactory));
    }

    public static <T> T findFirst(List<T> list, Predicate<T> predicate) {
        return list.stream()
                .filter(predicate)
                .findFirst()
                .orElse(null);
    }

    public static <H, B> Map<B, List<H>> filterGroupingBy(Collection<H> inputCollection,
                                                          Predicate<H> predicate,
                                                          Function<H, B> mapper) {
        return inputCollection
                .stream()
                .filter(predicate)
                .collect(Collectors.groupingBy(mapper));
    }

    public static <T, K> Map<K, List<T>> groupingBy(List<T> list, Function<T, K> mapper) {
        return list.stream().collect(Collectors.groupingBy(mapper));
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

    public static <T, U, C extends Collection<U>> C extractCollectionFromField(Collection<T> inputCollection,
                                                                               Predicate<T> filterPredicate,
                                                                               Function<T, U> idExtractor,
                                                                               Supplier<C> collectionFactory) {
        return inputCollection.stream()
                .filter(filterPredicate)
                .map(idExtractor)
                .collect(Collectors.toCollection(collectionFactory));
    }

    public static <T, R extends Collection<T>> R limitAndCollect(Collection<T> inputCollection, Supplier<R> collectionFactory, int limit) {
        return inputCollection.stream()
                .limit(limit)
                .collect(Collectors.toCollection(collectionFactory));
    }

    public static <H> long findCount(Collection<H> collection) {
        return collection.size();
    }

    public static <H> long findCount(Collection<H> collection, Predicate<H> predicate) {
        return collection.stream().filter(predicate).count();
    }

    public static <T extends Number, R> double sumOfList(Collection<T> collection, Function<T, R> mapper) {
        return collection.stream()
                .filter(Objects::nonNull)
                .mapToDouble(item -> Double.parseDouble(mapper.apply(item).toString()))
                .sum();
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

    public static <H> BigDecimal sumValue(Collection<H> inputCollection,
                                          Function<H, BigDecimal> mapper,
                                          BinaryOperator<BigDecimal> binaryOperator) {
        return inputCollection
                .stream()
                .map(item -> Optional.ofNullable(mapper.apply(item)).orElse(BigDecimal.ZERO))
                .reduce(BigDecimal.ZERO, binaryOperator);
    }

    public static <H, B extends Comparable<B>> LocalTime findExtremeLocalTime(
            Collection<H> inputCollection,
            Predicate<H> filterPredicate,
            Function<H, B> mapper,
            BinaryOperator<B> minMaxFunction
    ) {
        return inputCollection.stream()
                .filter(filterPredicate)
                .map(mapper)
                .reduce(minMaxFunction)
                .map(LocalTime.class::cast)
                .orElse(null);
    }

    public static <H, B, Z extends Collection<B>> Z arrayTo(H[] array,
                                                            Function<H, B> mapper,
                                                            Supplier<Z> collectionFactory) {
        return Arrays.stream(array)
                .map(mapper)
                .collect(Collectors.toCollection(collectionFactory));
    }

    public static <T> String arrayToString(T[] array, String delimiter) {
        if (array == null || array.length == 0) {
            return null;
        }
        return Arrays.stream(array)
                .filter(Objects::nonNull)
                .map(Object::toString)
                .collect(Collectors.joining(delimiter));
    }

    /**
     * Gán indexItem cho các item chưa có (null), giữ nguyên item đã được FE truyền sẵn.
     * Bắt đầu từ max(indexItem hiện có) + 1 để không đụng giá trị FE đã gửi.
     */
    public static <T> void assignMissingIndexItems(List<T> items,
                                                    Function<T, Integer> getter,
                                                    BiConsumer<T, Integer> setter) {
        int nextIndex = items.stream()
                .map(getter)
                .filter(Objects::nonNull)
                .mapToInt(Integer::intValue)
                .max()
                .orElse(0) + 1;
        for (T item : items) {
            if (getter.apply(item) == null) {
                setter.accept(item, nextIndex++);
            }
        }
    }

    public static <T> void sortListByField(List<T> reportDTOs,
                                           Function<T, String> keyExtractor,
                                           boolean ascending) {
        reportDTOs.sort(Comparator.comparing(keyExtractor, (s1, s2) -> {
            boolean isS1Numeric = isNumeric(s1);
            boolean isS2Numeric = isNumeric(s2);

            if (ascending) {
                if (isS1Numeric && isS2Numeric) {
                    return Long.compare(Long.parseLong(s1), Long.parseLong(s2));
                }
                return isS1Numeric ? -1 : (isS2Numeric ? 1 : s1.compareTo(s2));
            } else {
                if (isS1Numeric && isS2Numeric) {
                    return Long.compare(Long.parseLong(s2), Long.parseLong(s1));
                }
                return isS1Numeric ? -1 : (isS2Numeric ? 1 : s2.compareTo(s1));
            }
        }));
    }

    public static Long parseLongSafely(String str) {
        if (str == null || str.isBlank()) {
            return null;
        }
        try {
            return Long.parseLong(str.trim());
        } catch (Exception ignored) {
            return null;
        }
    }

    public static BigDecimal parseBigDecimal(JsonNode node) {
        if (node == null || node.isNull()) {
            return null;
        }
        if (node.isNumber()) {
            String text = node.asText();
            if (StringUtils.isNotBlank(text)) {
                try {
                    return new BigDecimal(text.trim());
                } catch (Exception ignored) {
                    double d = node.asDouble();
                    if (Double.isNaN(d) || Double.isInfinite(d)) {
                        return null;
                    }
                    return BigDecimal.valueOf(d);
                }
            }
            double d = node.asDouble();
            if (Double.isNaN(d) || Double.isInfinite(d)) {
                return null;
            }
            return BigDecimal.valueOf(d);
        }
        if (node.isTextual()) {
            String text = node.asText().trim();
            if (text.isEmpty()) {
                return null;
            }
            try {
                return new BigDecimal(text);
            } catch (Exception ignored) {
                return null;
            }
        }
        return null;
    }

}
