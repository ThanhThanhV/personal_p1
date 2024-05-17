package com.xdp.erp.accounting.utils;

import com.xdp.lib.utils.MessageContext;

import java.util.ArrayList;
import java.util.List;

public  class ConstantsAccounting {
    public static final List<Integer> TAX_CATEGORY = new ArrayList<>(List.of(1, 2, 3));

    public static final String DATE_IMPORT_FORMAT = "dd/MM/yyyy";
    public enum PREPAYMENT_TYPE {
        REVENUE(1), COST(2), OTHER(3);
        Integer value;
        PREPAYMENT_TYPE(Integer v){
            this.value = v;
        }
        public Integer v(){return value;}
    }
    public enum PREPAYMENT_METHOD {
        FULL_MONTH(1), START_DATE(2);
        Integer value;
        PREPAYMENT_METHOD(Integer v){
            this.value = v;
        }
        public Integer v(){return value;}
    }

    public enum ALLOW_STATUS {
        OPEN(1), CLOSE(2);
        Integer value;
        ALLOW_STATUS(Integer v){
            this.value = v;
        }
        public Integer v(){return value;}
    }

    public enum TRANSACTION_PERIOD {
        OPEN_BALANCE("1"), ARISED_AMOUNT("2"), END_BALANCE("3");
        String value;
        TRANSACTION_PERIOD(String v){
            this.value = v;
        }
        public String v(){return value;}
    }

    public static String genKeyAccount(Long accountId, Long customerId) {
        StringBuilder genKey = new StringBuilder();
        genKey.append(accountId);
        genKey.append("-");
        genKey.append(customerId);
        return genKey.toString();
    }

    public static String getLocalisedText(String code) {
        return MessageContext.getMessage(code);
    }

    public static String getLocalisedText(String code,Object[] args) {
        return MessageContext.getMessage(code,args);
    }
}
