package com.xdp.erp.accounting.request.prePayment;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class PrePaymentReferenceRequest {
    private Long id;
    private Long referenceId;
    private String description;
}
