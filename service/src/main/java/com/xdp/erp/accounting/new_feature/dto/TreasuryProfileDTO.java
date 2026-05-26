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



@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class TreasuryProfileDTO extends XDPBaseDTO {

    private Long id;

    // --------------------Thông tin chung

    // Mã hồ sơ vay/tiền gửi
    @NotBlank(message = "Mã hồ sơ không được để trống")
    @Size(max = 100, message = "Mã hồ sơ tối đa 100 ký tự")
    private String code;

    // Tên hồ sơ vay/tiền gửi
    @NotBlank(message = "Tên hồ sơ không được để trống")
    @Size(max = 255, message = "Tên hồ sơ tối đa 255 ký tự")
    private String name;

    // Mã hợp đồng vay/tiền gửi
    @Size(max = 100)
    private String contractCode;

    // Mã loại sản phẩm tài chính
    @NotBlank(message = "Loại sản phẩm không được để trống")
    private String productType;

    // Ngày hiệu lực
    @NotNull(message = "Ngày hiệu lực không được để trống")
    private Instant effectiveDate;

    // Ngày giải ngân
    @NotNull(message = "Ngày giải ngân không được để trống")
    private Instant disbursementDate;

    // Ngày đáo hạn
    @NotNull(message = "Ngày đáo hạn không được để trống")
    private Instant maturityDate;

    // Thời hạn vay
    @NotNull(message = "Thời hạn vay không được để trống")
    @Positive(message = "Thời hạn vay phải lớn hơn 0")
    private Integer term;

    // Đơn vị thời gian
    @NotBlank(message = "Đơn vị thời gian không được để trống")
    private String termUnit;

    // Mô tả
    @Size(max = 2000)
    private String description;

    // Phương thức giải ngân
    @NotNull(message = "Phương thức giải ngân không được để trống")
    private Long paymentMethod;

    // Loại tiền
    @NotNull(message = "Loại tiền không được để trống")
    private Long currencyId;

    // Loại tỷ giá
    private String exchangeRateType;

    // Tỷ giá
    @DecimalMin(value = "0", inclusive = false,
            message = "Tỷ giá phải lớn hơn 0")
    private BigDecimal exchangeRate;

    // Giá trị khoản vay
    @NotNull(message = "Giá trị khoản vay không được để trống")
    @DecimalMin(value = "0", inclusive = false,
            message = "Giá trị khoản vay phải lớn hơn 0")
    private BigDecimal amount;

    // Trạng thái
    private String state;

    private Long processInstanceId;

    // --------------------Thông tin các bên liên quan

    // Bên cho vay
    @NotBlank(message = "Bên cho vay không được để trống")
    private String lender;

    // Tài khoản ngân hàng Bên cho vay
    private String lenderBankAccount;

    // Ngân hàng Bên cho vay
    private String lenderBank;

    // Bên đi vay
    @NotBlank(message = "Bên đi vay không được để trống")
    private String borrower;

    // Tài khoản ngân hàng Bên đi vay
    private String borrowerBankAccount;

    // Ngân hàng Bên đi vay
    private String borrowerBank;

    // --------------------Thông tin lãi suất

    // Loại lãi suất
    @NotNull(message = "Loại lãi suất không được để trống")
    private Long interestType;

    // Lãi suất
    @DecimalMin(value = "0", inclusive = false,
            message = "Lãi suất phải lớn hơn 0")
    private BigDecimal interestRate;

    // Phương pháp tính lãi
    private String interestCalculationMethod;

    // Ngày tính lãi
    private Instant interestEffectDate;

    // --------------------Tổng tiền

    // Giá trị khoản vay (bản tệ)
    @DecimalMin(value = "0", message = "LoanAmountLCY không hợp lệ")
    private BigDecimal loanAmountLcy;

    // Giá trị khoản vay (nguyên tệ)
    @DecimalMin(value = "0", message = "LoanAmountFCY không hợp lệ")
    private BigDecimal loanAmountFcy;

    // Tổng tiền gốc đã trả (bản tệ)
    @DecimalMin(value = "0")
    private BigDecimal totalPrincipalPaidLcy;

    // Tổng tiền gốc đã trả (nguyên tệ)
    @DecimalMin(value = "0")
    private BigDecimal totalPrincipalPaidFcy;

    // Số dư nợ gốc còn lại (bản tệ)
    @DecimalMin(value = "0")
    private BigDecimal remainingPrincipalLcy;

    // Số dư nợ gốc còn lại (nguyên tệ)
    @DecimalMin(value = "0")
    private BigDecimal remainingPrincipalFcy;

    // Tổng tiền lãi (bản tệ)
    @DecimalMin(value = "0")
    private BigDecimal totalInterestLcy;

    // Tổng tiền lãi (nguyên tệ)
    @DecimalMin(value = "0")
    private BigDecimal totalInterestFcy;

    // Tổng tiền lãi đã trả (bản tệ)
    @DecimalMin(value = "0")
    private BigDecimal totalInterestPaidLcy;

    // Tổng tiền lãi đã trả (nguyên tệ)
    @DecimalMin(value = "0")
    private BigDecimal totalInterestPaidFcy;

    // for approval
    private String locale;
}
