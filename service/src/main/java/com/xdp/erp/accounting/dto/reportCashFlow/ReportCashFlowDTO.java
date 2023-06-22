package com.xdp.erp.accounting.dto.reportCashFlow;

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
public class ReportCashFlowDTO {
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
    List<ReportCashFlowDTO> childReportCashFlowDTO = null;

    public BigDecimal calculateTotalThisYear() {
        BigDecimal sumTotalThisYear = getTotalThisYear();

        if (childReportCashFlowDTO != null) {
            for (ReportCashFlowDTO child : childReportCashFlowDTO) {
                sumTotalThisYear = sumTotalThisYear.add(child.calculateTotalThisYear());
            }
        }

        return sumTotalThisYear;
    }

    public void calculateTotalThisYearRecursive() {
        setTotalThisYear(calculateTotalThisYear());

        if (childReportCashFlowDTO != null) {
            for (ReportCashFlowDTO child : childReportCashFlowDTO) {
                child.calculateTotalThisYearRecursive();
            }
        }
    }


    public BigDecimal calculateTotalPrevYear() {
        BigDecimal sumTotalPrevYear = getTotalPreviousYear();

        if (childReportCashFlowDTO != null) {
            for (ReportCashFlowDTO child : childReportCashFlowDTO) {
                sumTotalPrevYear = sumTotalPrevYear.add(child.calculateTotalPrevYear());
            }
        }

        return sumTotalPrevYear;
    }

    public void calculateTotalPrevYearRecursive() {
        setTotalPreviousYear(calculateTotalPrevYear());

        if (childReportCashFlowDTO != null) {
            for (ReportCashFlowDTO child : childReportCashFlowDTO) {
                child.calculateTotalPrevYearRecursive();
            }
        }
    }
}
