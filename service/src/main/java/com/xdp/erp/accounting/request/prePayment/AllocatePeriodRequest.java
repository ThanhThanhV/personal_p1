package com.xdp.erp.accounting.request.prePayment;

import lombok.Data;

import java.util.List;

@Data
public class AllocatePeriodRequest {
    private Long fiscalYearId;
    private Long periodId;
    private List<Long> prepaymentIds;
}
