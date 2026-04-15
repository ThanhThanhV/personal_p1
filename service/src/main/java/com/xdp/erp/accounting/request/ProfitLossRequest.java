package com.xdp.erp.accounting.request;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Date;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProfitLossRequest {
    private Long companyId;
    private Date currentFromDate;
    private Date currentToDate;
    private Date previousFromDate;
    private Date previousToDate;
    // Thêm list accountIds nếu người dùng chọn lọc cụ thể
    private List<Long> accountIds;
    private Long sobId;
}
