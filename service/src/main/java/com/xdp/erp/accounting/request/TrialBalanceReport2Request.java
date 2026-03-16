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
public class TrialBalanceReport2Request {
    private String accountIds;
    private String customerIds;
    private Date fromDate;
    private Date toDate;

}
