package com.xdp.erp.accounting.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class LoanItemDetailsDTO {
    private Long id;
    // Tham chieu thong tin chung header
    private Long loanItemHeaderId;
    // 1.No 2.Co
    private Long entryType;
    // Tài khoản
    private String account;
    // Tên tài khoản
    private String accountName;
    // Thuế VAT
    private String vat;
    // Số tiền (nguyên tệ)
    private BigDecimal amountFcy;
    // Số tiền quy đổi
    private BigDecimal amountLcy;
    //Mô tả
    private String description;
}
