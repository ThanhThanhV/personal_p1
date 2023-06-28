package com.xdp.erp.accounting.dto;

import com.xdp.erp.md.share.base.XDPBaseDTO;
import com.xdp.erp.md.share.dto.GlTransHeaderDTO;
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
public class ArTransHeaderDTO extends XDPBaseDTO {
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

    private Integer cancelStatus;

    private String rootDocumentNumber;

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

    private String approvedBy;

    private Date approvedDate;

    private Long salePersonIdReceive;
    
    private Integer paymentMethod;

    
    private BigDecimal discountAmount;

    
    private BigDecimal paymentAmount;

    
    private Integer arDocType;

    
    private Long houseBankId;

    private Long invoiceFormatId;

    private Boolean isClearing;

    private Long fromCurrencyId;

    private Long fiscalYearId;

    private Long clearingHeaderId;


    public static GlTransHeaderDTO toGlTransHeaderDTO(ArTransHeaderDTO request){

        return GlTransHeaderDTO.builder()
                .transactionTypeId(request.getTransactionTypeId())
                .exchangeRateId(request.getExchangeRateId())
                .documentTypeId(request.getDocumentTypeId())
                .referenceDocument(request.getReferenceDocument())
                .description(request.getDescription())
                .docDate(request.getDocDate())
                .postingDate(request.getPostingDate())
                .periodId(request.getPeriodId())
                .transactionStage(request.getTransStage())
                .salePersonId(request.getSalePersonId())
                .sobId(request.getSobId())
                .postingType(request.getPostingType())
                .exchangeRate(request.getExchangeRate())
//                .approvedBy(request.getApprovedBy())
                .approvedDate(request.getApprovedDate())
                .documentNumber(request.getDocumentNumber())
                .moduleId(request.getModuleId())
                .fromCurrencyId(request.getFromCurrencyId())
                .fiscalYearId(request.getFiscalYearId())
                .build();
    }

}

