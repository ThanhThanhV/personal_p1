package com.xdp.erp.accounting.share.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class AccountForwardDTO extends XDPBaseDTO {
    private Long id;
    private Integer accountForwardType;
    private String accountForwardCode;
    private Integer sequence;
    private Long coaId;
    private String description;
    private Long companyCodeId;
}