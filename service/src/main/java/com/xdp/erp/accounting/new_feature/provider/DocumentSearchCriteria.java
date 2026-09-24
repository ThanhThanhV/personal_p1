package com.xdp.erp.accounting.new_feature.provider;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.Set;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DocumentSearchCriteria {
    private Long companyId;
    private String uid;
    private Instant fromDate;
    private Instant toDate;
    private String source;              // AR, AP, SO, PO, LOAN, LENDING hoặc null cho tất cả
    private String nature;              // inflow, outflow hoặc null cho tất cả
    private Long cashflowTypeId;        // chỉ định id loại dòng tiền/ loại chỉ tiêu
    private String cashflowTypeCode;    // chỉ định code loại dòng tiền/ loại chỉ tiêu
    private com.xdp.md.sdk.enums.ForecastingMethod forecastingMethod;
    private Integer movingAveragePeriods;
    private Integer yearOffset;
    private java.math.BigDecimal adjustmentRate;
    private Set<String> excludedDocNos;  // Set số chứng từ đã có trong kỳ dự báo (lowercase)
    private Set<String> excludedRefIds;  // Set id chứng từ đã có trong kỳ dự báo
    private String keyword;             // tìm kiếm theo keyword

    // nếu true, gom cả những chứng từ quá hạn (đã quá hạn thanh toán) trong khoảng fromDate - toDate
    @Builder.Default
    private boolean includeOverdue = false;

    // nếu true, gom cả những chứng từ đã tất toán/thanh toán trong kỳ dự báo (amount = 0 để không đội dự báo, nhưng ghi nhận thực tế)
    @Builder.Default
    private boolean includePaidInPeriod = false;
}
