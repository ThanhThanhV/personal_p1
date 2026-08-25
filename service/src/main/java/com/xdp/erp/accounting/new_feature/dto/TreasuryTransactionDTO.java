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
import java.util.List;
import java.util.Map;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class TreasuryTransactionDTO extends BaseDTO {
    private Long id;
    private String code;
    private Long forecastId;

    @NotNull(message = "Treasury Profile is required")
    private Long treasuryProfileId;

    // Diễn giải
    private String description;
    // Mã loại sản phẩm tài chính
    @NotNull(message = "Product type is required")
    private Long productTypeId;
    // Loại dòng tiền
    private Long cashFlowTypeId;
    // Loại tiền
    @NotNull(message = "currency is required")
    private Long currencyId;
    // Loại tỷ giá
    @NotNull(message = "Exchange Rate Type is required")
    private String exchangeRateType;
    // Tỷ giá
    @NotNull(message = "Exchange Rate is required")
    private BigDecimal exchangeRate;

    private Long exchangeRateId;

    private Long exchangeRateTypeId;

    private Long taxId;

    @NotNull(message = "Treasury type is required")
    @Min(value = 1, message = "Invalid treasury type")
    @Max(value = 2, message = "Invalid treasury type")
    private Integer treasuryType; // 1=thu, 2=chi

    // Kỳ hạch toán
    private Long periodId;
    // nam tai chinh
    private Long fiscalYearId;
    // So ke toan
    private Long sobId;
    private Integer postingType;

    private Long customerId;
    private Long vendorId;
    // Tài khoản ngân hàng
    @NotNull(message = "Bank Account is required")
    private String bankAccount;
    // Ngân hàng
    @NotNull(message = "Bank is required")
    private String bank;
    // Ngày bắt đầu kỳ tính lãi
    private Instant periodFrom;
    // Ngày kết thúc kỳ tính lãi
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
    // Thu phạt
    private BigDecimal feeDue;
    // So ngay qua han
    private Long overdueDays;
    // Tổng phải thu
    private BigDecimal totalDue;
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
    // So tien thanh toan
    private BigDecimal payAmount;
    // Tong so tien phai tra
    private BigDecimal totalAmount;
    // Trạng thái
    private String state;
    // Loai giao dich: PRINCIPAL/INTEREST/FEE
    private String type;
    // Trang thai phe duyet
    private Integer treasuryTransactionState;
    // id thanh toán
    private Long treasuryPaymentId;
    // Flag period
    private Long refForecastId;
    // Phuc vu phe duyet
    private String rootType;
    // Phuc vu phe duyet
    private String locale;

    List<TreasuryTransactionDetailDTO> treasuryTransactionDetailDTOS;

    Map<String, Object> workflowConfig;

}
