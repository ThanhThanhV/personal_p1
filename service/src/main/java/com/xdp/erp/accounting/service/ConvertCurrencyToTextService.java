package com.xdp.erp.accounting.service;

import lombok.extern.log4j.Log4j2;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;


@Service
@Log4j2
public class ConvertCurrencyToTextService {

    private static final String[] ones = {
            "", "một", "hai", "ba", "bốn", "năm", "sáu", "bảy", "tám", "chín", "mười",
            "mười một", "mười hai", "mười ba", "mười bốn", "mười lăm", "mười sáu", "mười bảy", "mười tám", "mười chín"
    };

    private static final String[] tens = {
            "", "", "hai mươi", "ba mươi", "bốn mươi", "năm mươi", "sáu mươi", "bảy mươi", "tám mươi", "chín mươi"
    };

    private static final String[] thousands = {"", "nghìn", "triệu", "tỷ", "nghìn tỷ", "triệu tỷ", "tỷ tỷ"};

    public static String convertToWords(long number) {
        if (number == 0) {
            return "Không";
        }

        int i = 0;
        StringBuilder words = new StringBuilder();

        while (number > 0) {
            if (number % 1000 != 0) {
                words.insert(0, convertLessThanOneThousand(number % 1000) + " " + thousands[i] + " ");
            }
            number /= 1000;
            i++;
        }

        String result = words.toString().substring(0, 1).toUpperCase() + words.toString().substring(1);

        return result;
    }

    private static String convertLessThanOneThousand(long number) {
        StringBuilder current;

        if (number % 100 < 20) {
            current = new StringBuilder(ones[(int) (number % 100)]);
            number /= 100;
        } else {
            current = new StringBuilder(ones[(int) (number % 10)]);
            number /= 10;

            current.insert(0, tens[(int) (number % 10)] + " ");
            number /= 10;
        }

        if (number != 0) {
            current.insert(0, ones[(int) number] + " trăm ");
        }

        return current.toString();
    }
    public static String convertToWordsUSD(String amount) {
        String[] amountPart = amount.split("\\.");

        long integerPart = Long.valueOf(amountPart[0]).longValue();
        long decimalPart = Long.valueOf(amountPart.length == 2 ? amountPart[1] : "0").longValue();

        String integerWords = convertToWords(integerPart);
        String decimalWords = convertToWords(decimalPart);

        String result = integerWords.trim() + " đô la Mỹ";

        if(decimalPart != 0) result += " và " + decimalWords + "xu ";

        result = result.substring(0, 1).toUpperCase() + result.substring(1);

        return result;
    }

    public String convertMoneyToString(String number, String currency) {
        switch (currency) {
            case "VND":
                return convertToWords(Long.parseLong(number)).concat(" đồng");
            case "USD":
                return convertToWordsUSD(number);
            default:
                return null;
        }
    }

    public static void main(String[] args) {
        String amount = "9120345679";

        String text = convertToWords(Long.parseLong(amount));
        System.out.println("Số tiền bằng chữ: " + text);
    }
}


