package com.xdp.erp.accounting.utils;

import java.util.ArrayList;
import java.util.List;

public  class ConstantsAccounting {
    public static final List<Integer> TAX_CATEGORY = new ArrayList<>(List.of(1, 2, 3));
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
}
