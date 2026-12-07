package com.xdp.erp.accounting.utils;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Chuyển số tiền (VNĐ) thành chữ tiếng Việt chuẩn chứng từ / biên bản đối chiếu công nợ. */
public final class VietnameseCurrencyWordsUtils {

    private static final String[] DIGITS = {
            "không", "một", "hai", "ba", "bốn", "năm", "sáu", "bảy", "tám", "chín"
    };
    private static final String[] SCALES = {
            "", "nghìn", "triệu", "tỷ", "nghìn tỷ", "triệu tỷ"
    };

    private VietnameseCurrencyWordsUtils() {
    }

    public static String toVietnameseWords(BigDecimal amount) {
        if (amount == null) {
            return "Không đồng chẵn./.";
        }
        BigDecimal rounded = amount.setScale(0, RoundingMode.HALF_UP);
        if (rounded.compareTo(BigDecimal.ZERO) == 0) {
            return "Không đồng chẵn./.";
        }
        boolean negative = rounded.compareTo(BigDecimal.ZERO) < 0;
        String absStr = rounded.abs().toPlainString();

        // Chia thành từng nhóm 3 chữ số từ phải sang trái
        int len = absStr.length();
        int groupCount = (len + 2) / 3;
        int[] groups = new int[groupCount];
        for (int i = 0; i < groupCount; i++) {
            int end = len - i * 3;
            int start = Math.max(0, end - 3);
            groups[groupCount - 1 - i] = Integer.parseInt(absStr.substring(start, end));
        }

        StringBuilder sb = new StringBuilder();
        boolean started = false;
        for (int i = 0; i < groupCount; i++) {
            int val = groups[i];
            int scaleIdx = groupCount - 1 - i;
            if (val == 0) {
                continue;
            }
            String block = readThreeDigits(val, started);
            if (!sb.isEmpty()) {
                sb.append(' ');
            }
            sb.append(block);
            if (scaleIdx < SCALES.length && !SCALES[scaleIdx].isEmpty()) {
                sb.append(' ').append(SCALES[scaleIdx]);
            }
            started = true;
        }

        String words = sb.toString().trim();
        if (words.isEmpty()) {
            return "Không đồng chẵn./.";
        }
        if (negative) {
            return "Âm " + words + " đồng chẵn./.";
        }
        return Character.toUpperCase(words.charAt(0)) + words.substring(1) + " đồng chẵn./.";
    }

    private static String readThreeDigits(int number, boolean readZeroHundred) {
        int hundreds = number / 100;
        int tens = (number % 100) / 10;
        int ones = number % 10;

        StringBuilder sb = new StringBuilder();
        if (hundreds > 0 || readZeroHundred) {
            sb.append(DIGITS[hundreds]).append(" trăm");
        }

        if (tens > 1) {
            if (!sb.isEmpty()) sb.append(' ');
            sb.append(DIGITS[tens]).append(" mươi");
            if (ones == 1) {
                sb.append(" mốt");
            } else if (ones == 5) {
                sb.append(" lăm");
            } else if (ones > 0) {
                sb.append(' ').append(DIGITS[ones]);
            }
        } else if (tens == 1) {
            if (!sb.isEmpty()) sb.append(' ');
            sb.append("mười");
            if (ones == 5) {
                sb.append(" lăm");
            } else if (ones > 0) {
                sb.append(' ').append(DIGITS[ones]);
            }
        } else if (ones > 0) {
            if (!sb.isEmpty()) {
                sb.append(" linh ");
            }
            sb.append(DIGITS[ones]);
        }
        return sb.toString();
    }
}
