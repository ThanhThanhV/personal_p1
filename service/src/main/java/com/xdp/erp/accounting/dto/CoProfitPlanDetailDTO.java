package com.xdp.erp.accounting.dto;

import com.xdp.md.sdk.dto.erp.XDPBaseDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;

@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class CoProfitPlanDetailDTO extends XDPBaseDTO {
    private Long id;
    private Long coProfitPlanId;
    private Long profitAnalysisReportId; // Ma hang muc
    private BigDecimal amt; // So tien ke hoach
}
