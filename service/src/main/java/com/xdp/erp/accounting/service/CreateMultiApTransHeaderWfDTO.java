package com.xdp.erp.accounting.service;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class CreateMultiApTransHeaderWfDTO {
    private Long headerId;
    private Integer state;
//    private ApTransHeaderDTO apTransHeaderDTO;
}
