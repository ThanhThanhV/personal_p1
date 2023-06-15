package com.xdp.erp.accounting.dto;


import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.util.List;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class UpdateAccountHistoryDTO {
    private Long id; //accountId
    private BigDecimal endBalance;

}

