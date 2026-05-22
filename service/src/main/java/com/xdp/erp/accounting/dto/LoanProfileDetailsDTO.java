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
public class LoanProfileDetailsDTO {
    private Long id;
    private Long loanProfileHeaderId;
    private String loanProfileStatus;
    private String code;
    private String name;
    private String contractCode;
    private String productType;
    private Instant effectiveDate;
    private Instant disbursementDate;
    private Instant maturityDate;
    private Integer term;
    private String termUnit;
    private String description;
    private Long paymentMethod;
    private Long currencyId;
    private String exchangeRateType;
    private BigDecimal exchangeRate;
    private BigDecimal amount;
    private String lender;
    private String lenderBankAccount;
    private String lenderBank;
    private String borrower;
    private String borrowerBankAccount;
    private String borrowerBank;
    private Long interestType;
    private BigDecimal interestRate;
    private String interestCalculationMethod;
    private Instant interestEffectDate;
    private BigDecimal loanAmountLcy;
    private BigDecimal loanAmountFcy;
    private BigDecimal totalPrincipalPaidLcy;
    private BigDecimal totalPrincipalPaidFcy;
    private BigDecimal remainingPrincipalLcy;
    private BigDecimal remainingPrincipalFcy;
    private BigDecimal totalInterestLcy;
    private BigDecimal totalInterestFcy;
    private BigDecimal totalInterestPaidLcy;
    private BigDecimal totalInterestPaidFcy;
}