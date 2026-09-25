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
public class EContractBalanceDTO extends BaseDTO {

    private Long id;
    // id hop dong
    private Long contractId;
    // ma hop dong
    private String contractCode;
    // han muc hop dong
    private BigDecimal limitAmount;
    // han muc kha dung con lai
    private BigDecimal balance;
}
