package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.repo.ApTransHeaderRepo;
import com.xdp.erp.accounting.repo.ArTransHeaderRepo;
import com.xdp.erp.accounting.repo.GlTransHeaderRepo;
import com.xdp.erp.accounting.utils.ConvertMoneyToString;
import com.xdp.erp.md.share.utils.Constants;
import lombok.extern.log4j.Log4j2;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;

@Service
@Transactional
@Log4j2
public class CountService {

    private final GlTransHeaderRepo glTransHeaderRepo;

    private final ArTransHeaderRepo arTransHeaderRepo;

    private final ApTransHeaderRepo apTransHeaderRepo;

    private final ErpMdModuleService  erpMdModuleService;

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
    }

    private static final String[] tensUnitsSpecial = {
            "", "mười", "hai mươi", "ba mươi", "bốn mươi", "năm mươi", "sáu mươi", "bảy mươi", "tám mươi", "chín mươi"
    };

    private static final String[] unitValues = {
            "", "nghìn", "triệu", "tỷ", "nghìn tỷ", "triệu tỷ"
    };

    private static final String[] unitsSpecial = {
            "không", "linh", "mươi", "không trăm", "trăm"
    };


    public CountService(GlTransHeaderRepo glTransHeaderRepo, ArTransHeaderRepo arTransHeaderRepo, ApTransHeaderRepo apTransHeaderRepo, ErpMdModuleService erpMdModuleService) {
        this.glTransHeaderRepo = glTransHeaderRepo;
        this.arTransHeaderRepo = arTransHeaderRepo;
        this.apTransHeaderRepo = apTransHeaderRepo;
        this.erpMdModuleService = erpMdModuleService;
    }


    public Long countSalePerson(Long cid, String personIds) {

        var salePersonIds = new ArrayList<Long>();

        for (String personId : personIds.split(",")) {
            salePersonIds.add(Long.parseLong(personId));
        }

        long isUsed = 0L;

        var countGL = glTransHeaderRepo.countByCompanyIdAndSalePersonIdInAndStatus(cid, salePersonIds, Constants.ENTITY_ACTIVE);

        if (countGL > 0) {
            isUsed = 1L;
        }

        var countAr = arTransHeaderRepo.countByCompanyIdAndSalePersonIdInAndStatus(cid, salePersonIds, Constants.ENTITY_ACTIVE);

        if (countAr > 0) {
            isUsed = 1L;
        }

        return isUsed;
    }

    public Long countExchangeRate(Long cid, String exchangeRateIds) {

        var exRateIds = new ArrayList<Long>();

        for (String personId : exchangeRateIds.split(",")) {
            exRateIds.add(Long.parseLong(personId));
        }

        long isUsed = 0L;

        var countGL = glTransHeaderRepo.countByCompanyIdAndExchangeRateIdInAndStatus(cid, exRateIds, Constants.ENTITY_ACTIVE);

        if (countGL > 0) {
            isUsed = 1L;
        }

        var countAr = arTransHeaderRepo.countByCompanyIdAndExchangeRateIdInAndStatus(cid, exRateIds, Constants.ENTITY_ACTIVE);

        if (countAr > 0) {
            isUsed = 1L;
        }

        return isUsed;
    }


    public String currency(Long cid, String uid) {

        var ar = arTransHeaderRepo.findByTransStage(3);

        var ap = apTransHeaderRepo.findByTransStage(3);

        var gl = glTransHeaderRepo.findByTransactionStage(3);

        var exchangeRate = new HashSet<Long>();

        for (var item : ar ) {
            exchangeRate.add(item.getExchangeRateId());
        }

        for (var item : ap ) {
            exchangeRate.add(item.getExchangeRateId());
        }

        for (var item : gl ) {
            exchangeRate.add(item.getExchangeRateId());
        }

        var exchangeRateDTO = erpMdModuleService.listExchangeRateByIds(cid, uid, new ArrayList<>(exchangeRate));

        for (var item : ar ) {
            var c = exchangeRateDTO.stream().filter(x -> x.getId().equals(item.getExchangeRateId())).findAny().orElse(null);

            if (c != null) {

              item.setFromCurrencyId(c.getFromCurrency());
              arTransHeaderRepo.save(item);
            }
        }


        if (ap.size() != 0) {

            for (var item : ap) {
                var c = exchangeRateDTO.stream().filter(x -> x.getId().equals(item.getExchangeRateId())).findAny().orElse(null);

                if (c != null) {

                    item.setFromCurrencyId(c.getFromCurrency());
                    apTransHeaderRepo.save(item);
                }
            }
        }

        for (var item : gl ) {
            var c = exchangeRateDTO.stream().filter(x -> x.getId().equals(item.getExchangeRateId())).findAny().orElse(null);

            if (c != null) {
//                item.setFromCurrencyId(c.getFromCurrency());
                glTransHeaderRepo.save(item);
            }
        }


        return "DONE";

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

    public static String convertMoneyToString(Double amount, String currency) {
        Double amountStart = amount;
        if (amount == null) {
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

        var result = words.trim() + " " + currency;
        //uppercase first character
        result = result.substring(0, 1).toUpperCase() + result.substring(1);

        return result;
    }

}
