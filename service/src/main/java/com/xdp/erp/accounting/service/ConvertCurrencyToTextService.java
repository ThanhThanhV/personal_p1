package com.xdp.erp.accounting.service;

import lombok.extern.log4j.Log4j2;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

@Service
@Log4j2
public class ConvertCurrencyToTextService {

    private static final Map<Integer, String> numbersStrMap = new HashMap<>();
    private static final String[] tensUnitsSpecial = {
            "", "mười", "hai mươi", "ba mươi", "bốn mươi", "năm mươi", "sáu mươi", "bảy mươi", "tám mươi", "chín mươi"
    };
    private static final String[] unitValues = {
            "", "nghìn", "triệu", "tỷ", "nghìn tỷ", "triệu tỷ"
    };
    private static final String[] unitsSpecial = {
            "không", "linh", "mươi", "không trăm", "trăm"
    };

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
    }

    private static String convertThreeDigitNumberToWords(int number, boolean isEqual) {
        String words = "";

        int hundreds = number / 100;
        int tensUnits = number % 100;

        if (hundreds > 0) {
            isEqual = false;
            words += numbersStrMap.get(hundreds) + " " + unitsSpecial[4];
        }

        if (tensUnits > 0) {
            if (tensUnits < 10 && String.valueOf(number).length() > 1 && !isEqual) {
                words += " " + unitsSpecial[1] + " " + numbersStrMap.get(tensUnits);
            } else {
                int tens = tensUnits / 10;
                int units = tensUnits % 10;
                if (units == 1 && tens > 1) {
                    words += " " + tensUnitsSpecial[tens] + " mốt";
                } else if (units == 5 && tens > 0) {
                    words += " " + tensUnitsSpecial[tens] + " lăm";
                } else {
                    words += " " + tensUnitsSpecial[tens] + " " + numbersStrMap.get(units);
                }
            }
        }

        return words.trim();
    }

    private static String convertNumberToWords(int number) {
        if (number == 0) {
            return "không";
        }

        String words = "";
        int unitIndex = 0;
        do {
            int num = number % 1000;
            if (num != 0) {
                String numWords = convertThreeDigitNumberToWords(num, false);
                words = numWords + " " + unitValues[unitIndex] + " " + words;
            }
            unitIndex++;
            number /= 1000;
        } while (number > 0);

        return words.trim();
    }

    private static String convertTwoDigitNumberToWords(int number) {
        if (number == 0) {
            return "không";
        } else {
            return convertThreeDigitNumberToWords(number, true);
        }
    }

    public static String convertMoneyToString(Double amount, String currency) {
        if (amount == null) {
            return "Không có số tiền";
        }

        String currencyString = "";
        if ("USD".equals(currency.toUpperCase())) {
            currencyString = "đô la Mỹ";
        } else if ("VND".equals(currency.toUpperCase())) {
            currencyString = "đồng";
        } else {
            currencyString = currency; // Sử dụng giá trị currency trực tiếp nếu không phải VND hoặc USD
        }

        int integerPart = (int) Math.floor(amount);
        int decimalPart = (int) Math.round((amount - integerPart) * 100);

        String integerWords = convertNumberToWords(integerPart);
        String decimalWords = convertTwoDigitNumberToWords(decimalPart);

        String result = integerWords + " " + currencyString;
        if (decimalPart != 0 && currency.equals("VND")) {
            result += " phẩy " + decimalWords + " " + currencyString;
        }
        else if(decimalPart != 0 && currency.equals("USD")) {
            result += " và " + decimalWords + " xu ";
        }

        result = result.substring(0, 1).toUpperCase() + result.substring(1);

        return result;
    }

    public static void main(String[] args) {
        Double amount = 1567.89;
        String currency = "VND";

        String text = convertMoneyToString(amount, currency);
        System.out.println("Số tiền bằng chữ: " + text);
    }
}


