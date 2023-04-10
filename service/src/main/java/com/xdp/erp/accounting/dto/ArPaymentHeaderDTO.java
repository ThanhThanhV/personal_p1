package com.xdp.erp.accounting.dto;

import com.xdp.erp.md.share.base.XDPBaseDTO;
import com.xdp.erp.md.share.dto.TransactionHeaderDTO;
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
public class ArPaymentHeaderDTO extends XDPBaseDTO {
    private Long id;
     
    private Long customerId;
     
    private Long transactionTypeId;
     
    private Long documentTypeId;
     
    private Long exchangeRateId;

    private BigDecimal exchangeRate;

    private Long salePersonIdReceive;
     
    private Integer paymentMethod;
     
    private String documentNumber;
     
    private String referenceDocument;

     
    private Date docDate;

    private Date postingDate;
     
    private Long periodId;

     
    private String description;

     
    private Long termId;

     
    private Date dueDate;

     
    private BigDecimal discountAmount;

    private BigDecimal paymentAmount;

     
    private Long sobId;

    private BigDecimal debitAmount;
     
    private BigDecimal creditAmount;

     
    private Integer paymentType;

     
    private Long organizationId;

     
    private Long salePersonId;
     
    private Long approvedBy; //saleIdApprove


    private Date approvedDate;

    private Integer transStage;

    private Integer postingType;

    private Long houseBankId;
    private Long moduleId;

}

