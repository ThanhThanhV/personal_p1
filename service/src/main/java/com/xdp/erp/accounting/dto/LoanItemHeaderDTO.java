package com.xdp.erp.accounting.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class LoanItemHeaderDTO {
    private Long id;
    // Mã hồ sơ vay/tiền gửi
    private String loanProfileCode;
    // Loại sản phẩm tài chính
    private String productType;
    // Loại giao dịch
    private Long transactionTypeId;
    // Phương thức giải ngân
    private Long paymentMethod;
    // Số chứng từ
    private String documentNumber;
    // Ngày chứng từ
    private Instant docDate;
    // Ngày hạch toán
    private Instant postingDate;
    // kỳ hạch toán
    private Long periodId;
    // Mã đối tượng đi vay
    private String companyCode;
    // Ten tượng đi vay
    private String companyName;
    // Mô tả
    private String description;
    // Loại tiền
    private Long currencyId;
    // Loại tỷ giá
    private String exchangeRateType;
    // Tỷ giá
    private BigDecimal exchangeRate;
    // Tài khoản ngân hàng
    private String lenderBankAccount;
    // Ngân hàng
    private String bank;
    // Tổng số tiền
    private BigDecimal amount;
    // Tham chiếu TODO

    //  LENDING(1L) BORROWING(2L)
    private Long profileType;

    // Trạng thái
    private String state;
    private Long processInstanceId;

    List<LoanItemDetailsDTO> loanItemDetails;
}
