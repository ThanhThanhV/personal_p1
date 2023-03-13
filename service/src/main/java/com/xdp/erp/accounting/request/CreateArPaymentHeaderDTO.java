package com.xdp.erp.accounting.request;

import com.xdp.erp.accounting.dto.ArPaymentDetailsDTO;
import com.xdp.erp.accounting.dto.ArTransDetailsDTO;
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
public class CreateArPaymentHeaderDTO extends XDPBaseDTO {
    private Long id;

    private Long customerId;

    private Long transactionTypeId;

    private Long documentTypeId;

    private Long exchangeRateId;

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

    private List<ArPaymentDetailsDTO> items;

    private Long houseBankId;

    private BigDecimal exchangeRate;




}

