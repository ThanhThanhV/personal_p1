package com.xdp.erp.accounting.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class ExtendTransCoaDTO {
    private Long id;
    private Long sobId;
    private Long transactionTypeId;
    private Long coaId;
    private Integer getAllAccount;
}
