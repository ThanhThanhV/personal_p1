package com.xdp.erp.accounting.dto;


import com.xdp.erp.accounting.model.ArTransHeader;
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
public class ArDocDTO {

    private Long arHeaderId;

    private Long transactionTypeId;

    private String referenceDocument;

    private Instant docDate;

    private Instant baseLineDate;

    private Long documentTypeId;

    private Long invoiceId;

    private String invoiceNumber;

    private Integer transStage;

    private String documentNumber;

    private Instant postingDate;

    private Instant dueDate;

    private Long customerId;

    private String customerCode;

    private String customerName;

    private Long exchangeRateId;

    private Long termId;

    private Long sobId;

    private Long  accountId;

    private String accountCode;

    private String accountName;

    private BigDecimal baseAmount;

    private BigDecimal localAmount;

    // Số tiền gốc của dòng; baseAmount/localAmount ở trên là số còn lại sau các lần thu tiền/cấn trừ một phần
    private BigDecimal originalBaseAmount;

    private BigDecimal originalLocalAmount;

    private String description;

    private Integer arDocType;

    private Integer clearingStatus;

    private Boolean isClearing;

    private Long fromCurrencyId;

    private Long itemId;

    private String printFormatNumber;

    private Long printFormatId;


//    public static ArDoc ofFromPaymentHeader(ArPaymentHeader request){
//        return ArDoc.builder()
//
//                .arHeaderId(request.getId())
//                .documentTypeId(request.getDocumentTypeId())
//
//                .transStage(request.getTransStage())
//                .documentNumber(request.getDocumentNumber())
//                .postingDate(request.getPostingDate())
//                .description(request.getDescription())
//                .termId(request.getTermId())
//                .dueDate(request.getDueDate())
//                .customerId(request.getCustomerId())
//                .exchangeRateId(request.getExchangeRateId())
//                .termId(request.getTermId())
//                .baseLineDate(request.getBaseLineDate())
//                .transactionTypeId(request.getTransactionTypeId())
//
//                .build();
//    }

    public static ArDocDTO ofFromTransHeader(ArTransHeader request){
        return ArDocDTO.builder()

                .arHeaderId(request.getId())
                .documentTypeId(request.getDocumentTypeId())

                .transStage(request.getTransStage())
                .documentNumber(request.getDocumentNumber())
                .postingDate(request.getPostingDate())
                .description(request.getDescription())
                .termId(request.getTermId())
                .dueDate(request.getDueDate())
                .referenceDocument(request.getReferenceDocument())
                .docDate(request.getDocDate())
                .customerId(request.getCustomerId())
                .exchangeRateId(request.getExchangeRateId())
                .sobId(request.getSobId())
                .arDocType(request.getArDocType())
                .baseLineDate(request.getBaseLineDate())
                .transactionTypeId(request.getTransactionTypeId())
                .fromCurrencyId(request.getFromCurrencyId())
                .isClearing(request.getIsClearing())
                .referenceDocument(request.getReferenceDocument())
                .printFormatNumber(request.getPrintFormatNumber())
                .printFormatId(request.getPrintFormatId())

                .build();
    }

//
//    public static ArDocHeader toDTOFromArPayment(ArPaymentHeaderDTO request){
//        return ArDocHeader.builder()
//
//                .createBy(request.getCreateBy())
//                .createDate(request.getCreateDate())
//                .updateBy(request.getUpdateBy())
//                .modifiedDate(request.getModifiedDate())
//                .status(request.getStatus())
//
//                .id(request.getId())
//                .transStage(request.getTransStage())
//                .documentNumber(request.getDocumentNumber())
//                .docDate(request.getDocDate())
//                .postingDate(request.getPostingDate())
//                .description(request.getDescription())
//                .termId(request.getTermId())
//                .dueDate(request.getDueDate())
//                .docReportType(1)
//                .customerId(request.getCustomerId())
//                .transactionTypeId(request.getTransactionTypeId())
//                .approvedBy(request.getApprovedBy())
//                .approvedDate(request.getApprovedDate())
//                .build();
//    }


}

