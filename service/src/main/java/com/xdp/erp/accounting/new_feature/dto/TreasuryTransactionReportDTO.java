package com.xdp.erp.accounting.new_feature.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class TreasuryTransactionReportDTO {
    private Long id;

    private BigDecimal amount;
}
