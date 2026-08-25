package com.xdp.erp.accounting.new_feature.dto;

import com.xdp.md.sdk.dto.erp.XDPBaseDTO;
import jakarta.validation.Valid;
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
    @NotBlank(message = "Name is required")
    private String name;
    // Loại dòng tiền
    private Long cashFlowTypeId;
    // Mã hợp đồng vay/tiền gửi
    private String contractCode;
    // Mã loại sản phẩm tài chính
    @NotNull(message = "Product type is required")
    private Long productTypeId;
    // Ngày hiệu lực
    @NotNull(message = "Effective date is required")
    private Instant effectiveDate;
    // Phương thức giải ngân
    private Long disbursementMethod;
    // Thời hạn vay
    @NotNull(message = "Term is required")
    @Min(value = 1, message = "Term must be > 0")
    private Integer term;
    // Đơn vị thời gian
    @NotBlank(message = "Term unit is required")
    private String termUnit;
    // Loại tiền
    private Long currencyId;
    // Ngày giải ngân
    @NotNull(message = "Disbursement date is required")
    private Instant disbursementDate;
    // Loại tỷ giá
    private String exchangeRateType;

    private Long exchangeRateTypeId;

    private Long exchangeRateId;
    // Ngày đáo hạn
    @NotNull(message = "Maturity date is required")
    private Instant maturityDate;
    // Tỷ giá
    @NotNull(message = "Exchange Rate is required")
    @DecimalMin(value = "0.0", inclusive = false)
    private BigDecimal exchangeRate;
    // Mô tả
    private String description;
    // Giá trị khoản vay
    @NotNull(message = "Amount is required")
    @DecimalMin(value = "0.0", inclusive = false)
    private BigDecimal amount;
    // So ke toan
    private Long sobId;
    private Integer postingType;

    private Long taxId;

    // --------------Thong tin thanh toan-----------
    // Chu ky tra goc
    @NotNull(message = "Principal repayment cycle is required")
    private Long principalRepaymentCycle;
    // Ngay thanh toan goc dau tien
    @NotNull(message = "First principal payment date is required")
    private Instant firstPrincipalPaymentDate;
    // Chu ky tra lai
    @NotNull(message = "Interest repayment cycle is required")
    private Long interestRepaymentCycle;
    // Ngay thanh toan lai dau tien
    @NotNull(message = "First interest payment date is required")
    private Instant firstInterestPaymentDate;
    // Phương thức thanh toán
    private Long paymentMethod;

    // 360/365
    @NotNull(message = "Base days is required")
    private Integer baseDays;
    // Loại vay/cho vay (vay:0 / cho vay:1)
    private Integer treasuryType;

    // Trạng thái
    private String state;
    // Workflow
    private String type;
    private String documentNumber;
    
    private Integer treasuryProfileState;

    // --------------Thong tin cac ben lien quan-----------
    // Bên cho vay
    @NotNull(message = "Lender is required")
    private Long lenderId;
    // Tài khoản ngân hàng Bên cho vay
    private String lenderBankAccount;
    // Ngân hàng Bên cho vay
    private String lenderBank;
    // Bên đi vay
    @NotNull(message = "Borrower is required")
    private Long borrowerId;
    // Tài khoản ngân hàng Bên đi vay
    private String borrowerBankAccount;
    // Ngân hàng Bên đi vay
    private String borrowerBank;

    // --------------Tong tien-----------
    // Giá trị khoản vay (bản tệ)
    @DecimalMin(value = "0.0")
    private BigDecimal loanAmountLcy;
    // Giá trị khoản vay (nguyên tệ)
    @DecimalMin(value = "0.0")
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

    @NotEmpty(message = "Danh sách cấu hình lãi suất không được để trống")
    @Valid
    private List<TreasuryInterestDTO> treasuryInterests;
    private Map<String, Object> workflowConfig;

    // for approval
    private String locale;
}
