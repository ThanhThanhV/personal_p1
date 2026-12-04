package com.xdp.erp.accounting.new_feature.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProfileSnapshot {

    private Long id;

    // -------------- Thông tin chung ------------

    private String code;

    private String name;

    private String profileType;

    private Long cashflowTypeId;

    private String contractCode;

    private Long productTypeId;

    private Instant effectiveDate;

    private Long disbursementMethod;

    private Integer term;

    private String termUnit;

    private Long currencyId;

    private Instant disbursementDate;

    private String exchangeRateType;

    private Long exchangeRateTypeId;

    private Long exchangeRateId;

    private Instant maturityDate;

    private BigDecimal exchangeRate;

    private String description;

    private BigDecimal amount;


    // -------------- Sổ kế toán ------------

    private Long sobId;

    private Integer postingType;

    private Long taxId;


    // -------------- Thông tin thanh toán ------------

    private Integer principalRepaymentCycle;

    private Instant firstPrincipalPaymentDate;

    private Integer interestRepaymentCycle;

    private Instant firstInterestPaymentDate;

    private Long paymentMethod;

    private Integer baseDays;

    private Integer treasuryType;


    // -------------- Trạng thái ------------

    private String state;

    private String type;

    private String documentNumber;

    private Integer treasuryProfileState;


    // -------------- Các bên liên quan ------------

    private Long lenderId;

    private String lenderBankAccount;

    private String lenderBank;

    private Long borrowerId;

    private String borrowerBankAccount;

    private String borrowerBank;


    // -------------- Tổng tiền ------------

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

    private BigDecimal totalPenaltyInterestLcy;

    private BigDecimal totalPenaltyInterestFcy;

    private BigDecimal totalPenaltyInterestPaidLcy;

    private BigDecimal totalPenaltyInterestPaidFcy;
}
