package com.xdp.erp.accounting.request;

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
public class CreateArTransHeaderDTO extends XDPBaseDTO {
    private Long id;

    private Long customerId;

    private Long termId;

    private Long transactionTypeId;

    private Long documentTypeId;

    private Long exchangeRateId;

    private BigDecimal exchangeRate;

    private Integer postingType;

    private Long taxId;

    private String documentNumber;

    private String referenceDocument;

    private Date docDate;

    private Date postingDate;

    private Date baseLineDate;

    private Long periodId;


    private String description;


    private Date dueDate;


    private Long sobId;


    private Integer transStage;


    private BigDecimal debitAmount;


    private BigDecimal creditAmount;


    private Long organizationId;


    private Long moduleId;


    private Integer taxCal; //tu dong tinh thue


    private Long salePersonId;


    private Integer internalTransaction;


    private Long internalUnit;

    private Long approvedBy;

    private Date approvedDate;



    private List<ArTransDetailsDTO> items;

    private String invoiceNo;

    private String invoiceSign;

    private String invoiceFormat;


    private Long salePersonIdReceive;


    private Integer paymentMethod;


    private BigDecimal discountAmount;


    private BigDecimal paymentAmount;


    private Integer arDocType;


    private Long houseBankId;

    private Long invoiceFormatId;
}

