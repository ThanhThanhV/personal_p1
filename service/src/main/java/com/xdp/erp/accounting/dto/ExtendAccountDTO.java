package com.xdp.erp.accounting.dto;

import lombok.Data;

@Data
public class ExtendAccountDTO {
    private Long id;
    private String accountCode;
    private Long refAccountCode;
    private String accountName;
    private Long accountClassId;
    private Long currencyId;
    private Integer accountType;
    private Long accountParentId;
    private Integer reconAccountType;
    private Long houseBankId;
    private Integer isEvaluateAccount;
    private Long sobId;
    private Long transactionTypeId;
}
