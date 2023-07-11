package com.xdp.erp.accounting.request.oldMd;

import lombok.*;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ApproveRequest {
    @NonNull
    private Long headerId;
    @NonNull
    private Integer stage;
}

