package com.xdp.erp.accounting.request;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AssetAccountingPageRequest {

    private List<Integer> assetStatus;

    private List<Long> assetIds;

    // Lọc theo khoảng startDeprDate (ngày bắt đầu khấu hao). Null -> không lọc theo field này,
    // mirror convention fromDate/toDate ở các report khác trong project.
    private Instant startDeprDateFrom;

    private Instant startDeprDateTo;

}
