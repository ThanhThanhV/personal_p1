package com.xdp.erp.accounting.share.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class GlTransDetailsSegmentDTO extends XDPBaseDTO {
    private Long id;
    private Long glTransHeaderId;
    private Long transDetailId;
    private Long segmentId;
    private Long segmentValueId;
    private String segmentValueName;
}
