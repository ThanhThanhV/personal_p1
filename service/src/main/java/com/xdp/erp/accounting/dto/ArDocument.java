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
public class ArDocument extends XDPBaseDTO {

    private Long id;

    private Integer transStage;

    private String documentNumber;

    private Date docDate;

    private Date postingDate;

    private Long invoiceId;
    private String invoiceNumber;

    private String description;

    private BigDecimal prepaidAmount;

    private BigDecimal totalPaymentAmount;

    private Long termId;

    private Date dueDate;

    private Integer docReportType; //1: Payment, 2: Trans


    public static ArDocument toDTOFromArTrans(ArTransHeaderDTO request){
        return ArDocument.builder()

                .createBy(request.getCreateBy())
                .createDate(request.getCreateDate())
                .updateBy(request.getUpdateBy())
                .modifiedDate(request.getModifiedDate())
                .status(request.getStatus())

                .id(request.getId())
                .transStage(request.getTransStage())
                .documentNumber(request.getDocumentNumber())
                .docDate(request.getDocDate())
                .postingDate(request.getPostingDate())
                .description(request.getDescription())
                .termId(request.getTermId())
                .dueDate(request.getDueDate())
                .docReportType(2)
                .build();
    }

    public static ArDocument toDTOFromArPayment(ArPaymentHeaderDTO request){
        return ArDocument.builder()

                .createBy(request.getCreateBy())
                .createDate(request.getCreateDate())
                .updateBy(request.getUpdateBy())
                .modifiedDate(request.getModifiedDate())
                .status(request.getStatus())

                .id(request.getId())
                .transStage(request.getTransStage())
                .documentNumber(request.getDocumentNumber())
                .docDate(request.getDocDate())
                .postingDate(request.getPostingDate())
                .description(request.getDescription())
                .termId(request.getTermId())
                .dueDate(request.getDueDate())
                .docReportType(1)
                .build();
    }


}

