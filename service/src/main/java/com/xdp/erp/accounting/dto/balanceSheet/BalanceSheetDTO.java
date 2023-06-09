package com.xdp.erp.accounting.dto.balanceSheet;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class BalanceSheetDTO {
    private Long criteriaId;
    private String criteriaName;
    private String criteriaCode;
    private String criteriaDisclosure;
    private BigDecimal openBalance;
    private BigDecimal endBalance;
    private Boolean isNegative;
    List<BalanceSheetDTO> childBalanceSheetDTO = null;

}
