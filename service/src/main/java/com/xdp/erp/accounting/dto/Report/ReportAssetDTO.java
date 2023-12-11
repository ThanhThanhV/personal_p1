package com.xdp.erp.accounting.dto.Report;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.Date;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ReportAssetDTO {
    private Long id;
    private String assetCode;
    private String assetName;
    private String groupName;
    private String organizationName;
    private BigDecimal currentValue;
    private Integer assetStatus;
    private Integer usefulLife;
    private BigDecimal expiredUl = BigDecimal.ZERO;
    private BigDecimal accDepreciation = BigDecimal.ZERO;
    private BigDecimal residualValue = BigDecimal.ZERO;
    private BigDecimal quantity = BigDecimal.ZERO;
    private Date startDeprDate;
    private Integer deprMethod;
}
