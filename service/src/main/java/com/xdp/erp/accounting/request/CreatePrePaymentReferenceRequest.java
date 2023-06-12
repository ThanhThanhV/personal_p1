package com.xdp.erp.accounting.request;

import lombok.Data;

@Data
public class CreatePrePaymentReferenceRequest {
    private Long prepaymentId;
    private Long referenceId;
    private String description;
}
