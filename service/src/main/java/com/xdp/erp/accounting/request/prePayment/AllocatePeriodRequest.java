package com.xdp.erp.accounting.request.prePayment;

import lombok.Data;

@Data
public class AllocatePeriodRequest {
    private Long fiscalYearId;
    private Long periodId;
    private Long transactionTypeId;
    private Long documentTypeId;
    private Long prepaymentId;
}
