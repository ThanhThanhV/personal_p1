package com.xdp.erp.accounting.model;



import com.xdp.erp.md.share.base.XDPBasePersistModel;
import com.xdp.erp.md.share.dto.TransactionHeaderDTO;
import com.xdp.erp.md.share.request.CreateTransTypeForward;
import com.xdp.erp.md.share.request.CreateTransactionHeader;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.GenericGenerator;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.Id;
import java.math.BigDecimal;
import java.util.Date;

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class TransactionHeader extends XDPBasePersistModel<Long> {
    @Id
    @GenericGenerator(name = "id",strategy = "com.xdp.lib.generator.SnowflakeId")
    @GeneratedValue(generator = "id")
    private Long id;

    @Column
    private Long transactionTypeId;

    @Column
    private Long sobId;

    @Column
    private Long exchangeRateId;

    @Column
    private Long documentTypeId;
    @Column
    private String referenceDocument;
    @Column
    private String description;

    @Column(length = 10)
    private String documentNumber;

    @Column
    private Date transactionDate;

    @Column
    private Date accountingDate;

    @Column
    private Long periodId;

    @Column
    private Integer transactionStage;

    @Column
    private BigDecimal originalCreditAmount;

    @Column
    private BigDecimal originalDebitAmount;

    @Column
    private Long editFromId;

    @Column
    private Long sequence;

    @Column
    private Long salePersonId;

    @Column
    private BigDecimal exchangeRate;

    @Column
    private Integer postingType;

    @Column
    private Long organizationId;
    @Column
    private Integer transType;

    @Column
    private Long saleApproveId;



    public static TransactionHeaderDTO toDTO( TransactionHeader request){
        return TransactionHeaderDTO.builder()
                .id(request.getId())
                .status(request.getStatus())
                .createBy(request.getCreateBy())
                .updateBy(request.getUpdateBy())
                .modifiedDate(request.getModifiedDate())
                .createDate(request.getCreateDate())

                .transactionTypeId(request.getTransactionTypeId())
                .exchangeRateId(request.getExchangeRateId())
                .documentTypeId(request.getDocumentTypeId())
                .referenceDocument(request.getReferenceDocument())
                .description(request.getDescription())
                .documentNumber(request.getDocumentNumber())
                .transactionDate(request.getTransactionDate())
                .accountingDate(request.getAccountingDate())
                .periodId(request.getPeriodId())
                .transactionStage(request.getTransactionStage())
                .originalCreditAmount(request.getOriginalCreditAmount())
                .originalDebitAmount(request.getOriginalDebitAmount())
                .salePersonId(request.getSalePersonId())
                .editFromId(request.getEditFromId())
                .sobId(request.getSobId())
                .exchangeRate(request.getExchangeRate())
                .postingType(request.getPostingType())
                .organizationId(request.getOrganizationId())
                .transType(request.getTransType())

                .build();
    }

    public static TransactionHeaderDTO toDTOFromCreateTransactionHeader(Long cid, String uid, CreateTransactionHeader request){
        return TransactionHeaderDTO.builder()
                .id(request.getId())
                .status(request.getStatus())
                .createBy(request.getCreateBy())
                .updateBy(request.getUpdateBy())
                .modifiedDate(request.getModifiedDate())
                .createDate(request.getCreateDate())

                .transactionTypeId(request.getTransactionTypeId())
                .exchangeRateId(request.getExchangeRateId())
                .documentTypeId(request.getDocumentTypeId())
                .referenceDocument(request.getReferenceDocument())
                .description(request.getDescription())
                .documentNumber(request.getDocumentNumber())
                .transactionDate(request.getTransactionDate())
                .accountingDate(request.getAccountingDate())
                .periodId(request.getPeriodId())
                .transactionStage(request.getTransactionStage())
                .originalCreditAmount(request.getOriginalCreditAmount())
                .originalDebitAmount(request.getOriginalDebitAmount())
                .salePersonId(request.getSalePersonId())
                .editFromId(request.getEditFromId())
                .sobId(request.getSobId())
                .exchangeRate(request.getExchangeRate())
                .postingType(request.getPostingType())
                .organizationId(request.getOrganizationId())
                .transType(request.getTransType())

                .build();
    }

    ////    public static List<TransactionDTO> toTransactionDTOS(CreateTransactionRequest request){
////        List<TransactionDTO> dtos = new ArrayList<>();
////        for(TransactionItem item : request.getItems()){
////            dtos.add(TransactionDTO.builder()
////                    .id(request.getId())
////                    .status(request.getStatus())
////                    .transactionTypeId(request.getTransactionTypeId())
////                    .totalLocalAmount(item.getTotalLocalAmount())
////                    .totalOriginalAmount(item.getTotalOriginalAmount())
////                    .currencyId(request.getCurrencyId())
////                    .rate(request.getRate())
////                    .description(request.getDescription())
////                    .invoiceNumber(request.getInvoiceNumber())
////                    .recordType(item.getRecordType())
////                    .sequence(request.getSequence())
////                    .transactionDate(request.getTransactionDate())
////                    .periodId(request.getPeriodId())
////                    .projectId(request.getProjectId())
////                    .account(item.getAccount())
////                    .organizationId(request.getOrganizationId())
////                    .batchId(request.getBatchId())
////                    .postingType(request.getPostingType())
////                    .build());
////        }
////        return dtos;
////    }
//
    public static TransactionHeader of(Long cid, String uid, TransactionHeaderDTO request){
        return TransactionHeader.builder()
                .id(request.getId())
                .status(request.getStatus())
                .createBy(request.getCreateBy())
                .updateBy(request.getUpdateBy())
                .modifiedDate(request.getModifiedDate())
                .createDate(request.getCreateDate())

                .transactionTypeId(request.getTransactionTypeId())
                .exchangeRateId(request.getExchangeRateId())
                .documentTypeId(request.getDocumentTypeId())
                .referenceDocument(request.getReferenceDocument())
                .description(request.getDescription())
                .documentNumber(request.getDocumentNumber())
                .transactionDate(request.getTransactionDate())
                .accountingDate(request.getAccountingDate())
                .periodId(request.getPeriodId())
                .transactionDate(request.getTransactionDate())
                .transactionStage(request.getTransactionStage())
                .originalCreditAmount(request.getOriginalCreditAmount())
                .originalDebitAmount(request.getOriginalDebitAmount())
                .sobId(request.getSobId())
                .exchangeRate(request.getExchangeRate())
                .postingType(request.getPostingType())
                .organizationId(request.getOrganizationId())
                .transType(request.getTransType())

                .build();

    }

    public static TransactionHeader ofFromCreateTransTypeForward(CreateTransTypeForward request){
        return TransactionHeader.builder()
                .exchangeRateId(request.getExchangeRateId())
                .description(request.getDescription())
                .transactionDate(request.getTransactionDate())
                .accountingDate(request.getAccountingDate())
                .periodId(request.getPeriodId())
                .salePersonId(request.getSalePersonId())
                .sobId(request.getSobId())
                .exchangeRate(request.getExchangeRate())
                .organizationId(request.getOrganizationId())
                .transType(request.getTransType())

                .build();

    }

    public static TransactionHeaderDTO toDTOFromCreateTransTypeForward(CreateTransTypeForward request){
        return TransactionHeaderDTO.builder()

                .exchangeRateId(request.getExchangeRateId())
                .description(request.getDescription())
                .transactionDate(request.getTransactionDate())
                .accountingDate(request.getAccountingDate())
                .periodId(request.getPeriodId())
                .salePersonId(request.getSalePersonId())
                .sobId(request.getSobId())
                .exchangeRate(request.getExchangeRate())
                .organizationId(request.getOrganizationId())
                .transType(request.getTransType())

                .build();

    }

    public TransactionHeaderDTO toDTO(){
        return toDTO(this);
    }
}


