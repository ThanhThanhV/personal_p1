package com.xdp.erp.accounting.dto.statementOfIncome;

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
public class StatementIncomeDTO {
    private Long criteriaId;
    private String criteriaName;
    private String criteriaCode;
    private String criteriaDisclosure;
    private BigDecimal totalThisYear;
    private BigDecimal totalPreviousYear;
    private Boolean isNegative;
    List<StatementIncomeDTO> childStatementIncomeDTO = null;

}
