package com.xdp.erp.accounting.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class ProfitLossReportDTO {

    private String index;       // 1, 1.1
    private String label;
    private String accountCode;

    private BigDecimal valPre;
    private Double percentPre;

    private BigDecimal valCur;
    private Double percentCur;

    private BigDecimal diffAmount;
    private Double diffRate;

    private Boolean isHeader;
    private Integer level;
}
