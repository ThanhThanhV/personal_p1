package com.xdp.erp.accounting.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class AccountBalanceDTO {
    private Long accountId;
    private Long parentId;
    private Integer level;

    private String accountCode;

    private String accountName;

    private BigDecimal openingBalance;

    private BigDecimal closingBalance;

    private Integer typeAccountBalance;
    //loại dư nợ đầu kỳ
    private Integer obType;
    //loại dự nợ cuối kỳ
    private Integer cbType;
    //phát sinh nợ
    private BigDecimal transactionDrAmount;
    //phát sinh có
    private BigDecimal transactionCrAmount;
}

