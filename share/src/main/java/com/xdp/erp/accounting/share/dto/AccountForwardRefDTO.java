package com.xdp.erp.accounting.share.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class AccountForwardRefDTO extends XDPBaseDTO {
    private Long id;
    private String accountCode;
    private Long accountId;
    private Integer accountType; // 1: bên kết chuyển (sender), 2: bên nhận (receiver)
    private Integer type;
    private Long accountForwardId;
}
