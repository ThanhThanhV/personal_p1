package com.xdp.erp.accounting.request;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class TrialBalanceReport2Request {
    private String accountIds;
    private String customerIds;
    private Long sobId;
    private Instant fromDate;
    private Instant toDate;

}
