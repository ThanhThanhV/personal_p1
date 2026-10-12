package com.xdp.erp.accounting.new_feature.dto;

import com.xdp.md.sdk.enums.ForecastingMethod;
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
public class CashflowForecastDetailDTO {
    private Long id;
    private Long companyId;
    private Long forecastHeaderId;
    private Long cashflowTypeId;
    private Long cashflowTypeParentId;
    private String cashflowTypeCode;
    private String cashflowTypeName;
    private String description;
    private String nature;
    private String natureName;
    private String cashflowTypeGroup;
    private String cashflowTypeGroupName;
    private String type;
    private String operation;
    private ForecastingMethod forecastingMethod;
    private BigDecimal forecastAmount;
    private BigDecimal actualAmount;
    private Integer sort;
    private Integer isBold;
    private String source; // Raw JSON String
    private Integer status;

    private List<CashflowForecastItemDTO> items; // Deserialized objects for frontend
}
