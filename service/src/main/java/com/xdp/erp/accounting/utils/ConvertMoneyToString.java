package com.xdp.erp.accounting.utils;

import java.util.HashMap;
import java.util.Map;

public class ConvertMoneyToString {
    private static final Map<Integer, String> numbersStrMap = new HashMap<>();

    static {
        numbersStrMap.put(0, "");
        numbersStrMap.put(1, "Một");
        numbersStrMap.put(2, "Hai");
        numbersStrMap.put(3, "Ba");
        numbersStrMap.put(4, "Bốn");
        numbersStrMap.put(5, "Năm");
        numbersStrMap.put(6, "Sáu");
        numbersStrMap.put(7, "Bảy");
        numbersStrMap.put(8, "Tám");
        numbersStrMap.put(9, "Chín");
    }

    private static final String[] tensUnitsSpecial = {
            "", "Mười", "Hai Mươi", "Ba Mươi", "Bốn Mươi", "Năm Mươi", "Sáu Mươi", "Bảy Mươi", "Tám Mươi", "Chín Mươi"
    };

    private static final String[] unitValues = {
            "", "Nghìn", "Triệu", "Tỷ", "Nghìn Tỷ", "Triệu Tỷ"
    };

    private static final String[] unitsSpecial = {
            "Không", "Linh", "Mươi", "Không Trăm", "Trăm"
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
                String numWords = "";
                if (Long.parseLong(numberDivided.toString()) != amountStart) {
                    numWords = convertThreeDigitNumberToWords(num, false);
                    if (unitIndex >= 0 && num < 100) {
                        numWords = unitsSpecial[3] + " " + numWords;
                    }
                } else {
                    numWords = convertThreeDigitNumberToWords(num, true);
                }
                words = numWords + " " + unitValues[unitIndex] + " " + words;
            }
            unitIndex++;
            amount /= 1000;
        } while (amount > 0);

        return words.trim() + " " + currency;
    }

    private static String convertThreeDigitNumberToWords(int number, boolean isEqual) {
        String words = "";

        int hundreds = number / 100;
        int tensUnits = number % 100;

        if (hundreds > 0) {
            //if number is greater than 100 and number is equal the number need to convert -> need to add unitSpecial
            //if number is lower than 100 -> don't need to add unitSpecial
            isEqual = false;
            words += numbersStrMap.get(hundreds) + " " + unitsSpecial[4];
        }

        if (tensUnits > 0) {
            if (tensUnits < 10 && !isEqual) {
                words += " " + unitsSpecial[1] + " " + numbersStrMap.get(tensUnits);
            } else {
                int tens = tensUnits / 10;
                int units = tensUnits % 10;
                if (units == 1 && tens > 1) {
                    words += " " + tensUnitsSpecial[tens] + " Mốt";
                } else if (units == 5 && tens > 0) {
                    words += " " + tensUnitsSpecial[tens] + " Lăm";
                } else {
                    words += " " + tensUnitsSpecial[tens] + " " + numbersStrMap.get(units);
                }
            }
        }

        return words.trim();
    }
}
