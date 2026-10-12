package com.xdp.erp.accounting.new_feature.dto;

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
public class CashflowForecastHeaderDTO {
    private Long id;
    private Long companyId;
    private String forecastPeriod;
    private String periodType;
    private Instant startDate;
    private Instant endDate;
    private BigDecimal openingBalance;
    private BigDecimal netCashflow;
    private BigDecimal closingBalance;
    private BigDecimal cashOpeningBalance;// Tien mat dau ky
    private BigDecimal bankOpeningBalance;// Tien gui ngan hang dau ky
    private BigDecimal investmentOpeningBalance;// Đầu tư nắm giữ đến ngày đáo hạn
    private String description;
    private Integer status;
    private String createBy;
    private Instant createDate;
    private String updateBy;
    private Instant modifiedDate;

    private List<CashflowForecastDetailDTO> details;
}
