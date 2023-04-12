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
    private String documentHeaderText;

    @Column(length = 10)
    private String documentNumber;

    @Column
    private Date docDate;

    @Column
    private Date postingDate;

    @Column
    private String fiscalPeriod;

    @Column
    private Long periodId;

    @Column
    private Integer transactionStage;

    @Column
    private BigDecimal transactionCreditAmount;

    @Column
    private BigDecimal transactionDebitAmount;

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
    private Integer transType;

    @Column
    private Long saleApproveId;

    @Column
    private Date approveDate;

    @Column
    private Long referenceId;

    @Column
    private Long moduleId;

    @Column
    private Long fromCurrencyId;

    @Column
    private Long fiscalYearId;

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
                .documentHeaderText(request.getDocumentHeaderText())
                .documentNumber(request.getDocumentNumber())
                .docDate(request.getDocDate())
                .postingDate(request.getPostingDate())
                .periodId(request.getPeriodId())
                .transactionStage(request.getTransactionStage())
                .transactionCreditAmount(request.getTransactionCreditAmount())
                .transactionDebitAmount(request.getTransactionDebitAmount())
                .fiscalPeriod(request.getFiscalPeriod())
                .salePersonId(request.getSalePersonId())
                .editFromId(request.getEditFromId())
                .sobId(request.getSobId())
                .exchangeRate(request.getExchangeRate())
                .postingType(request.getPostingType())
                .transType(request.getTransType())
                .saleApproveId(request.getSaleApproveId())
                .moduleId(request.getModuleId())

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
                .documentHeaderText(request.getDocumentHeaderText())
                .documentNumber(request.getDocumentNumber())
                .docDate(request.getDocDate())
                .fiscalPeriod(request.getFiscalPeriod())
                .postingDate(request.getPostingDate())
                .periodId(request.getPeriodId())
                .transactionStage(request.getTransactionStage())
                .transactionCreditAmount(request.getTransactionCreditAmount())
                .transactionDebitAmount(request.getTransactionDebitAmount())
                .salePersonId(request.getSalePersonId())
                .editFromId(request.getEditFromId())
                .sobId(request.getSobId())
                .exchangeRate(request.getExchangeRate())
                .postingType(request.getPostingType())
                .transType(request.getTransType())
                .moduleId(request.getModuleId())
                .invoiceFormatId(request.getInvoiceFormatId())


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
                .documentHeaderText(request.getDocumentHeaderText())
                .documentNumber(request.getDocumentNumber())
                .fiscalPeriod(request.getFiscalPeriod())
                .postingDate(request.getPostingDate())
                .periodId(request.getPeriodId())
                .docDate(request.getDocDate())
                .transactionStage(request.getTransactionStage())
                .transactionCreditAmount(request.getTransactionCreditAmount())
                .transactionDebitAmount(request.getTransactionDebitAmount())
                .sobId(request.getSobId())
                .exchangeRate(request.getExchangeRate())
                .postingType(request.getPostingType())
                .transType(request.getTransType())
                .periodId(request.getPeriodId() != null ? request.getPeriodId() : null)
                .saleApproveId(request.getSaleApproveId() != null ? request.getSaleApproveId() : null)
                .salePersonId(request.getSalePersonId() != null ? request.getSalePersonId() : null)
                .approveDate(request.getApproveDate() != null ? request.getApproveDate() : null)
                .moduleId(request.getModuleId())
                .build();

    }

    public TransactionHeaderDTO toDTO(){
        return toDTO(this);
    }
}


