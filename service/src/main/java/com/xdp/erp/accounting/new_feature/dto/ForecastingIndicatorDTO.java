package com.xdp.erp.accounting.new_feature.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.xdp.md.sdk.enums.ForecastingMethod;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ForecastingIndicatorDTO {
    private Long id;
    private Long companyId;
    private Long forecastHeaderId;
    private String code;
    private String name;
    private String description;
    private Long cashflowTypeId;
    private String cashflowTypeCode;
    private String cashflowTypeName;
    private String cashflowTypeGroup;
    private String cashflowTypeGroupName;
    private String accountCode;
    private String nature;
    private String natureName;
    private String type; // SUMMARY, DETAIL
    private String operation;
    private ForecastingMethod forecastingMethod;
    private Integer sort;
    private Integer isBold;
    private Integer level;
    private Long parentId;
    private String parentCode;
    private Boolean isLeaf;
    private String unit;
    private String paymentMethodType;
    private BigDecimal targetValue;
    private BigDecimal openingBalanceTarget;
    private BigDecimal closingBalanceTarget;
    private BigDecimal inflowTarget;
    private BigDecimal outflowTarget;
    private BigDecimal currentValue;
    private BigDecimal forecastAmount;
    private String forecastPeriod;
    private String periodType;
    private Instant startDate;
    private Instant endDate;
    private String appliedPeriods;
    private Integer applyAllPeriods;
    private String source;
    private List<CashflowForecastItemDTO> items;
    private Boolean isCustom;
    private Integer status;
    private String createBy;
    private Instant createDate;
    private String updateBy;
    private Instant modifiedDate;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class BulkUpdateReq {
        private List<ForecastingIndicatorDTO> indicators;
        private Boolean deleteRemoved;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CopyReq {
        private Long sourceHeaderId;
        private Long targetHeaderId;
        private Boolean isOverride;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ValidateFormulaReq {
        private String operation;
        private List<String> availableCodes;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ValidateFormulaRes {
        private Boolean isValid;
        private String spelExpression;
        private List<String> referencedCodes;
        private List<String> missingCodes;
        private String errorMessage;
    }
}
