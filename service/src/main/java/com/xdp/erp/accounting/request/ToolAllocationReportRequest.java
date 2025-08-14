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
public class ToolAllocationReportRequest {
    private String fromDate;
    private String toDate;
    private Long sobId;
    private Long companyId;
    private Boolean fullyAllocated = Boolean.FALSE;
    private Integer assetType;
    private List<Long> assetGroup;
    private List<Long> asset;
    private List<Long> valueAccount;
    private List<Long> expenseAccount;
    private List<Long> deprAccount;
}
