package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.ApTransHeaderDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class CreateMultiApTransHeaderWfDTO {
    private Long apTransHeaderId;
    private Integer state;
    private ApTransHeaderDTO apTransHeaderDTO;
}
