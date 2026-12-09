package com.xdp.erp.accounting.dto.Report;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class FinancialNoteSyntheticLineDTO {
    private String operation;
    private String refItemCode;
}
