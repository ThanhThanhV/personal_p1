package com.xdp.erp.accounting.utils;

import java.util.HashMap;
import java.util.Map;

public class ConvertMoneyToString {
    private static final Map<Integer, String> numbersStrMap = new HashMap<>();

    static {
        numbersStrMap.put(0, "");
        numbersStrMap.put(1, "một");
        numbersStrMap.put(2, "hai");
        numbersStrMap.put(3, "ba");
        numbersStrMap.put(4, "bốn");
        numbersStrMap.put(5, "năm");
        numbersStrMap.put(6, "sáu");
        numbersStrMap.put(7, "bảy");
        numbersStrMap.put(8, "tám");
        numbersStrMap.put(9, "chín");
        numbersStrMap.put(10, "mười");
        numbersStrMap.put(11, "mười một");
        numbersStrMap.put(12, "mười hai");
        numbersStrMap.put(13, "mười ba");
        numbersStrMap.put(14, "mười bốn");
        numbersStrMap.put(15, "mười lăm");
        numbersStrMap.put(16, "mười sáu");
        numbersStrMap.put(17, "mười bảy");
        numbersStrMap.put(18, "mười tám");
        numbersStrMap.put(19, "mười chín");
        numbersStrMap.put(100, "một trăm");
    }

    private static final String[] unitValues = {
            "", "nghìn", "triệu", "tỷ", "nghìn tỷ", "triệu tỷ"
    };

    private static final String[] unitsSpecial = {
            "không", "linh", "mươi", "không trăm", "trăm"
    };

    private static final String[] tensUnitsSpecial = {
            "", "", "hai mươi", "ba mươi", "bốn mươi", "năm mươi", "sáu mươi", "bảy mươi", "tám mươi", "chín mươi"
    };

    public static String convertMoneyToString(long amount, String currency) {
        long amountStart = amount;
        if (amount == 0) {
            return unitsSpecial[0];
        }

        String words = "";
        int unitIndex = 0;
        StringBuilder numberDivided = new StringBuilder();
        do {
            int num = (int) (amount % 1000);
            if (num < 10) {
                String numStr = "00" + num;
                numberDivided.insert(0, numStr);
            } else if (num < 100) {
                String numStr = "0" + num;
                numberDivided.insert(0, numStr);
            } else {
                String numStr = "" + num;
                numberDivided.insert(0, numStr);
            }
            if (num != 0) {
                String numWords = numbersStrMap.get(num);
                if (Long.parseLong(numberDivided.toString()) != amountStart) {
                    numWords = convertThreeDigitNumberToWords(num);
                    if (unitIndex >= 0 && num < 100) {
                        numWords = unitsSpecial[3] + " " + numWords;
                    }
                }
                words = numWords + " " + unitValues[unitIndex] + " " + words;
            }
            unitIndex++;
            amount /= 1000;
        } while (amount > 0);

        return words.trim() + " " + currency;
    }

    private static String convertThreeDigitNumberToWords(int number) {
        String words = "";

        int hundreds = number / 100;
        int tensUnits = number % 100;

        if (hundreds > 0) {
            words += numbersStrMap.get(hundreds) + " " + unitsSpecial[4];
        }

        if (tensUnits > 0) {
            if (tensUnits < 10) {
                words += " " + unitsSpecial[1] + " " + numbersStrMap.get(tensUnits);
            } else if (tensUnits < 20) {
                words += " " + numbersStrMap.get(tensUnits);
            } else {
                int tens = tensUnits / 10;
                int units = tensUnits % 10;
                if (units == 1) {
                    words += " " + tensUnitsSpecial[tens] + " mốt";
                } else if (units == 5) {
                    words += " " + tensUnitsSpecial[tens] + " lăm";
                } else {
                    words += " " + tensUnitsSpecial[tens] + " " + numbersStrMap.get(units);
                }
            }
        }

        return words.trim();
    }
}
