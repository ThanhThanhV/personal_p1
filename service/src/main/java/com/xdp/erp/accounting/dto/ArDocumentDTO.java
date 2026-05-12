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
public class ArDocumentDTO extends XDPBaseDTO {

    private Long id;

    private Integer transStage;

    private String documentNumber;

    private String referenceDocument;

    private String rootDocumentNumber;

    private Integer cancelStatus;

    private Instant docDate;

    private Instant postingDate;

    private Long invoiceId;

    private String invoiceNumber;

    private Long documentTypeId;

    private Long sobId;

    private String description;

    private BigDecimal prepaidAmount;

    private BigDecimal totalPaymentAmount;

    private BigDecimal remainingAmount;

    private Long termId;

    private Instant dueDate;

    private Long customerId;

    private Long transactionTypeId;

    private Integer arDocType;

    private Boolean isClearing;

    private String approvedBy;

    private Instant approvedDate;

    private Long version;

    private String printFormatNumber;

    private Long printFormatId;

    private Long processInstanceId;

    private String processInstanceName;


    public static ArDocumentDTO toDTOFromArTrans(ArTransHeaderDTO request){
        return ArDocumentDTO.builder()

                .createBy(request.getCreateBy())
                .createDate(request.getCreateDate())
                .updateBy(request.getUpdateBy())
                .modifiedDate(request.getModifiedDate())
                .status(request.getStatus())

                .id(request.getId())
                .transStage(request.getTransStage())
                .documentNumber(request.getDocumentNumber())
                .referenceDocument(request.getReferenceDocument())
                .docDate(request.getDocDate())
                .documentTypeId(request.getDocumentTypeId())
                .sobId(request.getSobId())
                .postingDate(request.getPostingDate())
                .description(request.getDescription())
                .termId(request.getTermId())
                .dueDate(request.getDueDate())
                .customerId(request.getCustomerId())
                .transactionTypeId(request.getTransactionTypeId())
                .approvedBy(request.getApprovedBy())
                .approvedDate(request.getApprovedDate())
                .arDocType(request.getArDocType())
                .rootDocumentNumber(request.getRootDocumentNumber())
                .cancelStatus(request.getCancelStatus())
                .isClearing(request.getIsClearing())
                .version(request.getVersion())
                .processInstanceId(request.getProcessInstanceId())
                .printFormatNumber(request.getPrintFormatNumber())
                .printFormatId(request.getPrintFormatId())
                .processInstanceName(request.getProcessInstanceName())

                .build();
    }


}

