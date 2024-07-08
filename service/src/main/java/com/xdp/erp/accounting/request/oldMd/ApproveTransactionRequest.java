package com.xdp.erp.accounting.request.oldMd;

import lombok.*;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ApproveTransactionRequest {
    @NonNull
    private Long transactionHeaderId;
    @NonNull
    private Integer transactionHeaderStage;
}

