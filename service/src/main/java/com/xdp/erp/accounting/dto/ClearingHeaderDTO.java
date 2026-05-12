package com.xdp.erp.accounting.dto;

import com.xdp.md.sdk.dto.erp.XDPBaseDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class ClearingHeaderDTO extends XDPBaseDTO {

    private Long id;

    private Long transactionTypeId;
    
    private Long documentTypeId;
    
    private Long exchangeRateId;
    
    private String documentNumber;

    private String referenceDocument;

    private Instant postingDate;

    private Integer postingType;
    
    private Instant docDate;
    
    private Long periodId;
    
    private Long sobId;

    private Integer transactionStage;
    
    private BigDecimal creditAmount;
    
    private BigDecimal debitAmount;

    private Long invoiceFormatId;

    private Long salePersonId;

    private String printFormatNumber;

}

