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
    private BigDecimal openBalance = BigDecimal.ZERO;
    private BigDecimal endBalance = BigDecimal.ZERO;

    private Integer bsType;
    private Integer pnlType;

    private Boolean isBold = false;
    private Boolean isItalic = false;
    List<BalanceSheetDTO> childBalanceSheetDTO = null;

    public BigDecimal calculateOpenBalance() {
        BigDecimal sumOpenBalance = getOpenBalance();

        if (childBalanceSheetDTO != null) {
            for (BalanceSheetDTO child : childBalanceSheetDTO) {
                sumOpenBalance = sumOpenBalance.add(child.calculateOpenBalance());
            }
        }

        return sumOpenBalance;
    }

    public void calculateOpenBalancesRecursive() {
        setOpenBalance(calculateOpenBalance());

        if (childBalanceSheetDTO != null) {
            for (BalanceSheetDTO child : childBalanceSheetDTO) {
                child.calculateOpenBalancesRecursive();
            }
        }
    }


    public BigDecimal calculateEndBalance() {
        BigDecimal sumEndBalance = getEndBalance();

        if (childBalanceSheetDTO != null) {
            for (BalanceSheetDTO child : childBalanceSheetDTO) {
                sumEndBalance = sumEndBalance.add(child.calculateEndBalance());
            }
        }

        return sumEndBalance;
    }

    public void calculateEndBalancesRecursive() {
        setEndBalance(calculateEndBalance());

        if (childBalanceSheetDTO != null) {
            for (BalanceSheetDTO child : childBalanceSheetDTO) {
                child.calculateEndBalancesRecursive();
            }
        }
    }
}
