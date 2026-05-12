package com.xdp.erp.accounting.dto;

import com.xdp.md.sdk.dto.erp.XDPBaseDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;

@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class AccountCustomerHistoryDTO extends XDPBaseDTO {
    private Long id;

    private Long customerId;

    private Long accountId;

    private Long periodId;

    private BigDecimal openCreditBalance;

    private BigDecimal openDebitBalance;

    private BigDecimal endBalance;

    private BigDecimal debitAmount;

    private BigDecimal  creditAmount;
}
