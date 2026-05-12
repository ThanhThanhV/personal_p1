package com.xdp.erp.accounting.dto;
import com.xdp.md.sdk.dto.erp.XDPBaseDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class EREAccountDTO extends XDPBaseDTO {

    private Long id;
    private Long accountingDeclarationId;
    private Long accountId;

}

