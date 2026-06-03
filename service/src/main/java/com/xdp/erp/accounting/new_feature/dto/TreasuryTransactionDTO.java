package com.xdp.erp.accounting.new_feature.dto;

import com.xdp.md.sdk.dto.BaseDTO;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class TreasuryTransactionDTO extends BaseDTO {
    private Long id;
    private Long forecastId;

    @NotNull(message = "Treasury Profile is required")
    private Long treasuryProfileId;

    // Diễn giải
    private String description;
    // Mã loại sản phẩm tài chính
    private Long productTypeId;
    // Loại tiền
    private Long currencyId;
    // Loại tỷ giá
    private Long exchangeRateTypeId;
    // Tỷ giá
    private BigDecimal exchangeRate;

    @NotNull(message = "Treasury type is required")
    @Min(value = 1, message = "Invalid treasury type")
    @Max(value = 2, message = "Invalid treasury type")
    private Integer treasuryType; // 1=thu, 2=chi

    private String customer;
    // Tài khoản ngân hàng
    private String bankAccount;
    // Ngân hàng
    private String bank;
    // Ngày bắt đầu kỳ tính lãi
    @NotNull(message = "Period from is required")
    private Instant periodFrom;
    // Ngày kết thúc kỳ tính lãi
    @NotNull(message = "Period to is required")
    private Instant periodTo;
    // Phương thức giải ngân
    @NotNull(message = "Payment Method is required")
    private Long paymentMethod;
    // Số tiền quy đổi
    @NotNull(message = "Profile amount is required")
    @DecimalMin(value = "0.0", inclusive = false, message = "Profile amount must be > 0")
    private BigDecimal profileAmount;
    // Gốc phải thu kỳ này
    @DecimalMin(value = "0.0", message = "Principal due cannot be negative")
    private BigDecimal principalDue;
    // Lãi phải thu kỳ này
    @DecimalMin(value = "0.0", message = "Interest due cannot be negative")
    private BigDecimal interestDue;
    // Tổng phải thu
    @DecimalMin(value = "0.0", message = "Total due cannot be negative")
    private BigDecimal totalDue;
    // Thu phạt
    @DecimalMin(value = "0.0", message = "Fee due cannot be negative")
    private BigDecimal feeDue;
    // So chung tu
    private String documentNumber;
    // Loai giao dich
    private Long transactionTypeId;
    // Ngay chứng tu
    private Instant docDate;
    // Ngày hạch toán
    private Instant postingDate;
    // So tien da thanh toan
    private BigDecimal paidAmount;
    // Trạng thái
    private String state;
}
