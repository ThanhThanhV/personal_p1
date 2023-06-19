package com.xdp.erp.accounting.dto.statementOfIncome;

import com.xdp.erp.accounting.dto.balanceSheet.BalanceSheetDTO;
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
    private BigDecimal totalThisYear = BigDecimal.ZERO;
    private BigDecimal totalPreviousYear = BigDecimal.ZERO;

    private Integer bsType;
    private Integer pnlType;

    private Boolean isBold = false;
    private Boolean isItalic = false;
    List<StatementIncomeDTO> childStatementIncomeDTO = null;

    public BigDecimal calculateTotalThisYear() {
        BigDecimal sumTotalThisYear = getTotalThisYear();

        if (childStatementIncomeDTO != null) {
            for (StatementIncomeDTO child : childStatementIncomeDTO) {
                sumTotalThisYear = sumTotalThisYear.add(child.calculateTotalThisYear());
            }
        }

        return sumTotalThisYear;
    }

    public void calculateTotalThisYearRecursive() {
        setTotalThisYear(calculateTotalThisYear());

        if (childStatementIncomeDTO != null) {
            for (StatementIncomeDTO child : childStatementIncomeDTO) {
                child.calculateTotalThisYearRecursive();
            }
        }
    }


    public BigDecimal calculateTotalPrevYear() {
        BigDecimal sumTotalPrevYear = getTotalPreviousYear();

        if (childStatementIncomeDTO != null) {
            for (StatementIncomeDTO child : childStatementIncomeDTO) {
                sumTotalPrevYear = sumTotalPrevYear.add(child.calculateTotalPrevYear());
            }
        }

        return sumTotalPrevYear;
    }

    public void calculateTotalPrevYearRecursive() {
        setTotalPreviousYear(calculateTotalPrevYear());

        if (childStatementIncomeDTO != null) {
            for (StatementIncomeDTO child : childStatementIncomeDTO) {
                child.calculateTotalPrevYearRecursive();
            }
        }
    }
}
