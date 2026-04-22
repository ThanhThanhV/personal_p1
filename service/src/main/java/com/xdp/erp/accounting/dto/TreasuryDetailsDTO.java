package com.xdp.erp.accounting.dto;

import com.xdp.erp.md.share.base.XDPBaseDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class TreasuryDetailsDTO extends XDPBaseDTO {
    private Long id;
    private Long treasuryHeaderId;  // id của treasury header
    private Long accountId;  // tài khoản
    private String description;  // mô tả
    private Integer recordType;  // loại bản ghi (1: nợ, 2: có)
    private BigDecimal transactionAmount;
    private BigDecimal localAmount;
    private BigDecimal baseAmount;
    private Boolean isAuto;
    private Integer indexItem;
}
