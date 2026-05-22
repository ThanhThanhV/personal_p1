package com.xdp.erp.accounting.dto;

import com.xdp.md.sdk.dto.erp.XDPBaseDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;


@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class LoanProfileHeaderDTO extends XDPBaseDTO {
    private Long id;
    // Mã hồ sơ vay/tiền gửi
    private String code;
    // Mã hợp đồng vay/tiền gửi
    private String contractCode;
    // Loại sản phẩm tài chính
    private String productType;
    // Lãi suất
    private BigDecimal interestRate;
    // Giá trị khoản vay
    private BigDecimal amount;
    // Ngày hiệu lực
    private Instant effectiveDate;
    // Thời hạn vay
    private Integer termDays;
    // Phương pháp tính lãi
    private String interestCalculationMethod;
    // Tổng tiền gốc đã trả
    private BigDecimal totalPayable;
    // Dư nợ gốc còn lại
    private BigDecimal remainingPrincipal;
    // Trạng thái
    private String loanProfileStatus;
    // Loại lãi suất
    private Long interestType;
    // Loại tiền
    private Long currencyId;
    // Phương thức giải ngân
    private Long paymentMethod;
    // Ngày giải ngân
    private Instant disbursementDate;
    //Mô tả
    private String description;

    private String state;
    private Long processInstanceId;

    private List<LoanProfileDetailsDTO> loanProfileDetails;
}
