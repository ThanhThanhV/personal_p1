package com.xdp.erp.accounting.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class ManagementAccountingDTO {
    private Long id;
    private Long companyId;
    private Long accountId;
    private Integer role;
    private String accountName;
    private String accountCode;
}
