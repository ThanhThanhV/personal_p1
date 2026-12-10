package com.xdp.erp.accounting.new_feature.dto;

import com.xdp.md.sdk.dto.erp.XDPBaseDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;


@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class TreasuryProfileDTO extends XDPBaseDTO {

    private Long id;
    // --------------Thong tin chung------------
    // Mã hồ sơ vay/tiền gửi
    private String code;
    // Tên hồ sơ vay/tiền gửi
    private String name;
    // Loại hồ sơ: LOAN, DEPOSIT, CAPITAL_CONTRIBUTION, CAPITAL_CONTRIBUTION_RECEIVED
    @NotNull
    private String profileType;
    // Loại dòng tiền
    @NotNull
    private Long cashflowTypeId;
    // Mã hợp đồng vay/tiền gửi
    //@NotNull
    private String contractCode;
    // id hop dong vay
    //@NotNull
    private Long contractId;
    // Mã loại sản phẩm tài chính
    private Long productTypeId;
    // Ngày hiệu lực
    //@NotNull
    private Instant effectiveDate;
    // Phương thức giải ngân
    private Long disbursementMethod;
    // Thời hạn vay
    //@NotNull
    private Integer term;
    // Đơn vị thời gian
    //@NotNull
    private String termUnit;
    // Loại tiền
    private Long currencyId;
    // Ngày giải ngân / Ngay gop von
    @NotNull
    private Instant disbursementDate;
    // Loại tỷ giá
    private Long exchangeRateTypeId;
    // Ma loai ti gia
    private String exchangeRateType;
    // Ngày đáo hạn
    //@NotNull
    private Instant maturityDate;
    // Tỷ giá
    private BigDecimal exchangeRate;
    // Mô tả
    private String description;
    // Giá trị khoản vay
    @NotNull
    private BigDecimal amount;
    // So ke toan
    @NotNull
    private Long sobId;
    private Integer postingType;

    private Long taxId;

    //@NotNull
    private Boolean useForecast;

    // Loai giao dich
    private Long transactionTypeId;

    // Don vi nhan gop von/ ben gop von
    private Long customerId;
    private Long vendorId;
    // Hình thức đầu tư
    private String investmentType;
    // Tỷ lệ sở hữu cam kết (%)
    private BigDecimal committedOwnershipPercentage;
    // Hạn góp đủ vốn
    private Instant capitalContributionDeadline;

    // config lai suat co anh huong toi ky thanh toan da thanh toan khong
    Boolean allowInterestEffect;

    // --------------Thong tin thanh toan-----------
    // Chu ky tra goc
    private Integer principalRepaymentCycle;
    // Don vi thoi gian tra goc
    private String principalRepaymentUnit;
    // Ngay thanh toan goc dau tien
    private Instant firstPrincipalPaymentDate;
    // Chu ky tra lai
    private Integer interestRepaymentCycle;
    // Don vi thoi gian tra lai
    private String interestRepaymentUnit;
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
    
    private Integer treasuryProfileState;

    // Han muc hop dong
    private BigDecimal limitAmount;
    // Han muc kha dung
    private BigDecimal balance;

    // --------------Thong tin cac ben lien quan-----------
    // Bên cho vay
    private Long lenderId;
    // Tài khoản ngân hàng Bên cho vay
    private String lenderBankAccount;
    // Ngân hàng Bên cho vay
    private String lenderBank;
    // Bên đi vay
    private Long borrowerId;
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
    // Tổng tiền phí phát sinh khác (bản tệ)
    private BigDecimal totalFeePaidLcy;
    // Tổng tiền phí phát sinh khác (nguyên tệ)
    private BigDecimal totalFeePaidFcy;

    // Tổng tiền đã giải ngân
    private BigDecimal totalDisbursedAmountLcy;
    private BigDecimal totalDisbursedAmountFcy;

    // for approval
    private String locale;

    private List<TreasuryInterestDTO> treasuryInterests;
    private Map<String, Object> workflowConfig;
}
