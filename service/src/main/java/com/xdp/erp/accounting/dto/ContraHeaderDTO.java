package com.xdp.erp.accounting.dto;

import com.xdp.erp.md.share.base.XDPBaseDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import javax.persistence.Column;
import java.math.BigDecimal;
import java.util.Date;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class ContraHeaderDTO extends XDPBaseDTO {

    private Long id;

    private Long transactionTypeId;
    
    private Long documentTypeId;
    
    private Long exchangeRateId;
    
    private String documentNumber;

    private Date postingDate;
    
    private Date docDate;
    
    private Long periodId;
    
    private Long sobId;

    private Integer transactionStage;
    
    private BigDecimal creditAmount;
    
    private BigDecimal debitAmount;

    private Long salePersonId;

}

