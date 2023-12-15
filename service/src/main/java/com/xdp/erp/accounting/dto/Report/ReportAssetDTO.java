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
    @Builder.Default
    private BigDecimal currentValue = BigDecimal.ZERO;
    private Integer assetStatus;
    private Integer usefulLife;
    @Builder.Default
    private BigDecimal expiredUl = BigDecimal.ZERO;
    @Builder.Default
    private BigDecimal accDepreciation = BigDecimal.ZERO;
    @Builder.Default
    private BigDecimal residualValue = BigDecimal.ZERO;
    @Builder.Default
    private BigDecimal quantity = BigDecimal.ZERO;
    private Date startDeprDate;
    private Integer deprMethod;
}
