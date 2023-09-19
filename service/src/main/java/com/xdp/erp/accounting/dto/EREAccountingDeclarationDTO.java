package com.xdp.erp.accounting.dto;


import com.xdp.erp.accounting.model.EREAccountingDeclaration;
import com.xdp.erp.md.share.base.XDPBaseDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.util.Date;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class EREAccountingDeclarationDTO extends XDPBaseDTO  {

    private Long id;

    private String accDeclarationCode;

    private String accDeclarationName;

    private Long coaId;

    private Long postingAccountId;

    private Long reEvaluateAccountId;

    private Long exchangeRateTypeId;

    private String description;

}

