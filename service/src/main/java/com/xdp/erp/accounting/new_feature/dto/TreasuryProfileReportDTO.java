package com.xdp.erp.accounting.new_feature.dto;


import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class TreasuryProfileReportDTO {
    private Long id;
    // --------------Thong tin chung------------
    // Mã hồ sơ vay/tiền gửi
    private String code;
    // Tên hồ sơ vay/tiền gửi
    private String name;
    // Loại dòng tiền
    private Long cashflowTypeId;
    // ID hợp đồng vay/tiền gửi
    private Long contractId;
    // Mã hợp đồng vay/tiền gửi
    private String contractCode;
    // Mã loại sản phẩm tài chính
    private Long productTypeId;
    private String productType;
    // Ngày hiệu lực
    private Instant effectiveDate;
    // Phương thức giải ngân
    private Long disbursementMethod;
    // Thời hạn vay
    private Integer term;
    // Lai suat
    private String interestRate;
    // Đơn vị thời gian
    private String termUnit;
    // Loại tiền
    private Long currencyId;
    private String currency;
    // Ngày giải ngân
    private Instant disbursementDate;
    // Loại tỷ giá
    private String exchangeRateType;

    private Long exchangeRateTypeId;

    private Long exchangeRateId;
    // Ngày đáo hạn
    private Instant maturityDate;
    // Tỷ giá
    private BigDecimal exchangeRate;
    // Mô tả
    private String description;
    // Giá trị khoản vay
    private BigDecimal amount;

    // So ke toan
    private Long sobId;
    private Integer postingType;

    private Long taxId;

    // --------------Thong tin thanh toan-----------
    // Chu ky tra goc
    private Long principalRepaymentCycle;
    // Ngay thanh toan goc dau tien
    private Instant firstPrincipalPaymentDate;
    // Chu ky tra lai
    private Long interestRepaymentCycle;
    // Ngay thanh toan lai dau tien
    private Instant firstInterestPaymentDate;
    // Phương thức thanh toán
    private Long paymentMethod;

    // 360/365
    private Integer baseDays;
    // Loại vay/cho vay (vay:0 / cho vay:1)
    private Integer treasuryType;

    // Trạng thái
    private String state;
    // Workflow
    private String type;
    private String documentNumber;
    // Trang thai phe duyet
    private Integer treasuryProfileState;

    // --------------Thong tin cac ben lien quan-----------
    // Bên cho vay
    private Long lenderId;
    private String lender;
    // Tài khoản ngân hàng Bên cho vay
    private String lenderBankAccount;
    // Ngân hàng Bên cho vay
    private String lenderBank;
    // Bên đi vay
    private Long borrowerId;
    private String borrower;
    // Tài khoản ngân hàng Bên đi vay
    private String borrowerBankAccount;
    // Ngân hàng Bên đi vay
    private String borrowerBank;

    // --------------Tong tien-----------
    // Giá trị khoản vay (bản tệ)
    private BigDecimal loanAmountLcy;
    // Giá trị khoản vay (nguyên tệ)
    private BigDecimal loanAmountFcy;
    // Tổng tiền gốc đã trả (bản tệ)
    private BigDecimal totalPrincipalPaidLcy;
    // Tổng tiền gốc đã trả (nguyên tệ)
    private BigDecimal totalPrincipalPaidFcy;
    // Số dư nợ gốc còn lại (bản tệ)
    private BigDecimal remainingPrincipalLcy;
    // Số dư nợ gốc còn lại (nguyên tệ)
    private BigDecimal remainingPrincipalFcy;
    // Tổng tiền lãi (bản tệ)
    private BigDecimal totalInterestLcy;
    // Tổng tiền lãi (nguyên tệ)
    private BigDecimal totalInterestFcy;
    // Tổng tiền lãi đã trả (bản tệ)
    private BigDecimal totalInterestPaidLcy;
    // Tổng tiền lãi đã trả (nguyên tệ)
    private BigDecimal totalInterestPaidFcy;
    // Tổng tiền lãi phạt (bản tệ)
    private BigDecimal totalPenaltyInterestLcy;
    // Tổng tiền lãi phạt (nguyên tệ)
    private BigDecimal totalPenaltyInterestFcy;
    // Tổng tiền lãi phạt đã trả (bản tệ)
    private BigDecimal totalPenaltyInterestPaidLcy;
    // Tổng tiền lãi phạt đã trả (nguyên tệ)
    private BigDecimal totalPenaltyInterestPaidFcy;
    // Tổng tiền đã giải ngân
    private BigDecimal totalDisbursedAmountLcy;
    private BigDecimal totalDisbursedAmountFcy;
    // Han muc hop dong
    private BigDecimal limitAmount;
    // Han muc kha dung tại thời điểm tạo HSV (Không phai hạn mưc thực tế)
    private BigDecimal balance;
}
