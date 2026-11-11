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

    @NotNull
    private Long treasuryProfileId;

    // Diễn giải
    private String description;
    // Mã loại sản phẩm tài chính
    private Long productTypeId;
    // Loại dòng tiền
    @NotNull
    private Long cashflowTypeId;
    // Loại tiền
    @NotNull
    private Long currencyId;
    // Tỷ giá
    @NotNull
    private BigDecimal exchangeRate;
    // Loại tỷ giá
    private Long exchangeRateTypeId;
    // Ma loai ti gia
    private String exchangeRateType;

    private Long taxId;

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
    private String bankAccount;
    // Ngân hàng
    private String bank;
    // Ngày bắt đầu kỳ tính lãi
    private Instant periodFrom;
    // Ngày kết thúc kỳ tính lãi
    private Instant periodTo;
    // Phương thức giải ngân
    private Long paymentMethod;
    // Số tiền quy đổi
    private BigDecimal profileAmount;
    // Gốc phải thu kỳ này
    private BigDecimal principalDue;
    // Lãi phải thu kỳ này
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
    @NotNull
    private Instant docDate;
    // Ngày hạch toán
    @NotNull
    private Instant postingDate;
    // So tien da thanh toan
    private BigDecimal paidAmount;
    // So tien thanh toan
    @NotNull
    private BigDecimal payAmount;
    // Tong so tien phai tra
    private BigDecimal totalAmount;
    // Trạng thái
    private String state;
    // Loai giao dich: PRINCIPAL/INTEREST/FEE
    @NotNull
    private String type;
    // Trang thai phe duyet
    private Integer treasuryTransactionState;
    // id thanh toán
    private Long treasuryPaymentId;
    // Flag to find period
    private Long refForecastId;
    // Phuc vu phe duyet
    private String rootType;
    // Phuc vu phe duyet
    private String locale;

    // Hủy chứng từ - xem Constants.CANCEL_STATUS_*, TreasuryTransaction#cancelStatus/cancelFromId/rootDocumentNumber.
    // rootDocumentNumber do client truyền vào khi tạo giao dịch hủy (documentNumber của giao dịch gốc);
    // cancelStatus/cancelFromId được service tự set khi tạo (xem TreasuryTransactionService#create).
    private Integer cancelStatus;
    private Long cancelFromId;
    private String rootDocumentNumber;

    List<TreasuryTransactionDetailDTO> treasuryTransactionDetailDTOS;

    Map<String, Object> workflowConfig;

}
