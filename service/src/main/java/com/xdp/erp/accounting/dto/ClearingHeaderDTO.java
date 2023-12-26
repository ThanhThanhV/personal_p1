package com.xdp.erp.accounting.dto;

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
public class ClearingHeaderDTO extends XDPBaseDTO {

    private Long id;

    private Long transactionTypeId;
    
    private Long documentTypeId;
    
    private Long exchangeRateId;
    
    private String documentNumber;

    private String referenceDocument;

    private Date postingDate;

    private Integer postingType;
    
    private Date docDate;
    
    private Long periodId;
    
    private Long sobId;

    private Integer transactionStage;
    
    private BigDecimal creditAmount;
    
    private BigDecimal debitAmount;

    private Long invoiceFormatId;

    private Long salePersonId;

    private String printFormatNumber;

}

