package com.xdp.erp.accounting.request;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProfitLossRequest {
    private Long companyId;
    private Instant currentFromDate;
    private Instant currentToDate;
    private Instant previousFromDate;
    private Instant previousToDate;
    // Thêm list accountIds nếu người dùng chọn lọc cụ thể
    private List<Long> accountIds;
    private Long sobId;
}
