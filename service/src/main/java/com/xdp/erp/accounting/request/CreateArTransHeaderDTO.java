package com.xdp.erp.accounting.request;

import com.xdp.erp.accounting.dto.ArTransDetailsDTO;
import com.xdp.erp.accounting.dto.ArTransHeaderDTO;
import com.xdp.erp.md.share.base.XDPBaseDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class CreateArTransHeaderDTO extends ArTransHeaderDTO {

    private List<ArTransDetailsDTO> items;

    private String invoiceNo;

    private String invoiceSign;

    private String invoiceFormat;

    private Long invoicingPartyId;
    
}

