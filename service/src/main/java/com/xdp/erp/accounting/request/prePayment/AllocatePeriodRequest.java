package com.xdp.erp.accounting.request.prePayment;

import lombok.Data;

@Data
public class AllocatePeriodRequest {
    private Integer month;
    private Integer year;
    private Long transactionTypeId;
    private Long documentTypeId;
}
