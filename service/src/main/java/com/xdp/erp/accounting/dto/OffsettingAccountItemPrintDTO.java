package com.xdp.erp.accounting.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class OffsettingAccountItemPrintDTO {
    private Long id;
    private Long offsetHeaderId;
    private Long debitAcct;
    private Long creditAcct;
    private String debitAcctCode;
    private String creditAcctCode;
    private BigDecimal localAmount;
    private BigDecimal transactionAmount;
    private Integer postingType;
    private BigDecimal amountOfMoney2;
    private BigDecimal amountOfMoney3;



}
