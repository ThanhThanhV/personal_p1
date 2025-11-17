package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.ArTransHeaderDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class CreateMultiArTransHeaderWfDTO {
    private Long arTransHeaderId;
    private Integer state;
    private ArTransHeaderDTO arTransHeaderDTO;
}
