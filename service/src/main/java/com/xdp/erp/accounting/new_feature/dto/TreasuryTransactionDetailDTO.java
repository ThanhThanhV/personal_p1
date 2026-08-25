package com.xdp.erp.accounting.new_feature.dto;

import com.xdp.md.sdk.dto.BaseDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class TreasuryTransactionDetailDTO extends BaseDTO {
    private Long id;
    private Long treasuryTransactionId;
    private Long accountId;  // tài khoản
    private String description;  // mô tả
    private Integer recordType;  // loại bản ghi (1: nợ, 2: có)
    private BigDecimal transactionAmount;
    private BigDecimal localAmount;
    private BigDecimal baseAmount;
    private Boolean isAuto;
    private Integer indexItem;
    private Long referenceItemId; // id tham chiếu đến bảng khác (nếu có)
    private String exchangeRateType;  // loai ty gia
    private BigDecimal exchangeRate;  // ty gia
    // Có phải dòng thuế hay không
    private Boolean isTax;
    // id loại thuế
    private Long taxId;

}
