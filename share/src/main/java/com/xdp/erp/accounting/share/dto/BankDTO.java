package com.xdp.erp.accounting.share.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class BankDTO extends XDPBaseDTO {

    private Long id;

    private String bankKey;

    private String bankName;

    private String bankBranch;

    private String swiftCode;

    private String bankAddress;

    private Long countryId;

}
