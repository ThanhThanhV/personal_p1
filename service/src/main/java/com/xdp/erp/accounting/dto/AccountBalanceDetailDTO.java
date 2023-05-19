package com.xdp.erp.accounting.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.lang.String;
import java.util.Date;
import java.lang.Long;


@Data
public class AccountBalanceDetailDTO {
    private String accountIdAdd;
    private Integer obTypeId;
    private Integer cbTypeId;
    private BigDecimal openingBalanceAddFrom;
    private BigDecimal openingBalanceAddTo;
    private BigDecimal closingBalanceAddFrom;
    private BigDecimal closingBalanceAddTo;
//    Phát sinh nợ
    private BigDecimal debtIncurredAddFrom;
    private BigDecimal debtIncurredAddTo;
//    Phát sinh có
    private BigDecimal creIncurredAddFrom;
    private BigDecimal creIncurredAddTo;

    public boolean hasTrueProperty(){
        if (accountIdAdd != null || obTypeId != null || cbTypeId != null ||
                openingBalanceAddFrom != null || openingBalanceAddTo != null ||
                closingBalanceAddFrom != null || closingBalanceAddTo != null ||
                debtIncurredAddFrom != null || debtIncurredAddTo != null ||
                creIncurredAddFrom != null || creIncurredAddTo != null
        ){
            return true;
        }
        else {
            return false;
        }
    }
}
