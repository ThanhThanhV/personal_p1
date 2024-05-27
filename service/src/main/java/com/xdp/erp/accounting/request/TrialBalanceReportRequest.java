package com.xdp.erp.accounting.request;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Date;
import java.util.List;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class TrialBalanceReportRequest {

    private List<Long> vendorIds;
    private List<Long> accountIds;
    private Date fromDate;
    private Date toDate;

}
