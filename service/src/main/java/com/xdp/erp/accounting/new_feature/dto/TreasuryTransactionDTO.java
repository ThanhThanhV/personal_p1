package com.xdp.erp.accounting.new_feature.dto;

import com.xdp.md.sdk.dto.BaseDTO;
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
    // Mã hồ sơ vay
    private String treasuryProfileCode;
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
    // Loại thu/chi   (thu:1/chi:2)
    private Integer treasuryType;
    // Tên khách hàng
    private String customer;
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
    // Tổng phải thu
    private BigDecimal totalDue;
    // Thu phạt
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
