package com.xdp.erp.accounting.dto.reportDetailAccount;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class ReportDetailAccountDTO {
    private BigDecimal ptdOpenAmount = BigDecimal.ZERO;
    private List<DetailAccountDTO> detailAccountDTOs;
    private BigDecimal totalDebitAmount = BigDecimal.ZERO;
    private BigDecimal totalCreditAmount = BigDecimal.ZERO;
    private BigDecimal ptdEndAmount = BigDecimal.ZERO;

}
