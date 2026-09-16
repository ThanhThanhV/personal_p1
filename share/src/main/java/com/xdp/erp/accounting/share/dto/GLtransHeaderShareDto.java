package com.xdp.erp.accounting.share.dto;

import com.xdp.erp.accounting.share.base.XDPBaseDTO;
import jakarta.persistence.Column;
import jakarta.validation.constraints.NotEmpty;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@Builder
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
public class GLtransHeaderShareDto extends XDPBaseDTO {
    private Long id;

    private Long cashflowTypeId;

    private Long transactionTypeId;

   
    private Long documentTypeId;

   
    private Long currencyId;

   
    private Long exchangeRateId;

   
    private BigDecimal exchangeRate;

   
    private String description;

    private String documentNumber;

   
    private String referenceDocument; // gencode

   
    private Instant docDate;

   
    private Instant postingDate;

   
    private Long sobId;

   
    private Long periodId;

   
    private Integer transactionStage;

   
    private Long editFromId;

   
    private Long salePersonId;

   
    private Integer postingType;

   
    private Integer funcType;

   
    private Long funcId;

   
    private String approvedBy;

   
    private Instant approvedDate;

   
    private Long moduleId;

   
    private Long fiscalYearId;

   
    private Integer paymentMethod;

   
    private String printFormatNumber;

   
    private Long printFormatId;

   
    private Long taxId;

   
    private Boolean taxCal;

   
    private String namePartner;

   
    private String address;

   
    private Integer cancelStatus;

   
    private Long cancelFromId;
    
    @NotEmpty
    List<GLTransDetailShareDto> details;
}
