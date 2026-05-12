package com.xdp.erp.accounting.share.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class CoElementDetailDTO extends XDPBaseDTO {
    private Long id;

    private Long transactionItemId;

    private Long transactionHeaderId;

    private Long coElementId;

    private Long segmentId;

    private Long segmentValueId;

    private String segmentValueName;
}
