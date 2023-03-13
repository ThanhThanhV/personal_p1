package com.xdp.erp.accounting.model;

import com.xdp.erp.accounting.dto.ArPaymentHeaderDTO;
import com.xdp.erp.accounting.dto.ArTransHeaderDTO;
import com.xdp.erp.accounting.request.CreateArPaymentHeaderDTO;
import com.xdp.erp.accounting.request.CreateArTransHeaderDTO;
import com.xdp.erp.md.share.base.XDPBasePersistModel;
import com.xdp.erp.md.share.dto.TransactionHeaderDTO;
import com.xdp.erp.md.share.request.CreateTransactionHeader;
import com.xdp.erp.md.share.utils.Constants;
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
public class ArPaymentHeader extends XDPBasePersistModel<Long> {
    @Id
    @GenericGenerator(name = "id",strategy = "com.xdp.lib.generator.SnowflakeId")
    @GeneratedValue(generator = "id")
    private Long id;
    @Column
    private Long customerId;
    @Column
    private Long transactionTypeId;
    @Column
    private Long documentTypeId;
    @Column
    private Long exchangeRateId;

    @Column
    private BigDecimal exchangeRate;
    @Column
    private Long salePersonIdReceive;
    @Column
    private Integer paymentMethod;
    @Column
    private String documentNumber;
    @Column
    private String referenceDocument;

    @Column
    private Date docDate;

    private Date postingDate;
    @Column
    private Long periodId;

    @Column
    private String description;

    @Column
    private Long termId;

    @Column
    private Date dueDate;

    @Column
    private BigDecimal discountAmount;

    @Column
    private BigDecimal paymentAmount;

    @Column
    private Long sobId;

    @Column
    private BigDecimal debitAmount;
    @Column
    private BigDecimal creditAmount;

    @Column
    private Integer paymentType;

    @Column
    private Long organizationId;

    @Column
    private Long salePersonId;
    @Column
    private Long approvedBy; //saleIdApprove
    @Column
    private Date approvedDate;

    @Column
    private Integer transStage;

    @Column
    private Integer postingType;

    @Column
    private Long houseBankId;


    public static ArPaymentHeader of(Long cid, String uid, ArPaymentHeaderDTO request){
        return ArPaymentHeader.builder()

                .customerId(request.getCustomerId())
                .transactionTypeId(request.getTransactionTypeId())
                .documentTypeId(request.getDocumentTypeId())
                .exchangeRateId(request.getExchangeRateId())
                .salePersonIdReceive(request.getSalePersonIdReceive())
                .paymentMethod(request.getPaymentMethod())
                .documentNumber(request.getDocumentNumber())
                .referenceDocument(request.getReferenceDocument())
                .docDate(request.getDocDate())
                .postingDate(request.getPostingDate())
                .periodId(request.getPeriodId())
                .description(request.getDescription())
                .termId(request.getTermId())
                .dueDate(request.getDueDate())
                .discountAmount(request.getDiscountAmount())
                .paymentAmount(request.getPaymentAmount())
                .sobId(request.getSobId())
                .debitAmount(request.getDebitAmount())
                .creditAmount(request.getCreditAmount())
                .organizationId(request.getOrganizationId())
                .paymentType(request.getPaymentType())
                .salePersonId(request.getSalePersonId())
                .approvedBy(request.getApprovedBy())
                .approvedDate(request.getApprovedDate())
                .transStage(request.getTransStage())
                .houseBankId(request.getHouseBankId())
                .exchangeRate(request.getExchangeRate())

                .build();

    }

    public static ArPaymentHeaderDTO toDTO(ArPaymentHeader request){
        return ArPaymentHeaderDTO.builder()

                .id(request.getId())
                .status(request.getStatus())
                .createBy(request.getCreateBy())
                .updateBy(request.getUpdateBy())
                .modifiedDate(request.getModifiedDate())
                .createDate(request.getCreateDate())

                .customerId(request.getCustomerId())
                .transactionTypeId(request.getTransactionTypeId())
                .documentTypeId(request.getDocumentTypeId())
                .exchangeRateId(request.getExchangeRateId())
                .salePersonIdReceive(request.getSalePersonIdReceive())
                .paymentMethod(request.getPaymentMethod())
                .documentNumber(request.getDocumentNumber())
                .referenceDocument(request.getReferenceDocument())
                .docDate(request.getDocDate())
                .postingDate(request.getPostingDate())
                .periodId(request.getPeriodId())
                .description(request.getDescription())
                .termId(request.getTermId())
                .dueDate(request.getDueDate())
                .discountAmount(request.getDiscountAmount())
                .paymentAmount(request.getPaymentAmount())
                .sobId(request.getSobId())
                .debitAmount(request.getDebitAmount())
                .creditAmount(request.getCreditAmount())
                .organizationId(request.getOrganizationId())
                .paymentType(request.getPaymentType())
                .salePersonId(request.getSalePersonId())
                .approvedBy(request.getApprovedBy())
                .approvedDate(request.getApprovedDate())
                .transStage(request.getTransStage())
                .houseBankId(request.getHouseBankId())
                .exchangeRate(request.getExchangeRate())


                .build();
    }

    public static ArPaymentHeaderDTO toDTOFromCreateArPaymentHeaderDTO(CreateArPaymentHeaderDTO request){
        return ArPaymentHeaderDTO.builder()

                .id(request.getId())
                .status(request.getStatus())
                .createBy(request.getCreateBy())
                .updateBy(request.getUpdateBy())
                .modifiedDate(request.getModifiedDate())
                .createDate(request.getCreateDate())

                .customerId(request.getCustomerId())
                .transactionTypeId(request.getTransactionTypeId())
                .documentTypeId(request.getDocumentTypeId())
                .exchangeRateId(request.getExchangeRateId())
                .salePersonIdReceive(request.getSalePersonIdReceive())
                .paymentMethod(request.getPaymentMethod())
                .documentNumber(request.getDocumentNumber())
                .referenceDocument(request.getReferenceDocument())
                .docDate(request.getDocDate())
                .postingDate(request.getPostingDate())
                .periodId(request.getPeriodId())
                .description(request.getDescription())
                .termId(request.getTermId())
                .dueDate(request.getDueDate())
                .discountAmount(request.getDiscountAmount())
                .paymentAmount(request.getPaymentAmount())
                .sobId(request.getSobId())
                .debitAmount(request.getDebitAmount())
                .creditAmount(request.getCreditAmount())
                .organizationId(request.getOrganizationId())
                .paymentType(request.getPaymentType())
                .salePersonId(request.getSalePersonId())
                .approvedBy(request.getApprovedBy())
                .approvedDate(request.getApprovedDate())
                .transStage(request.getTransStage())
                .houseBankId(request.getHouseBankId())
                .exchangeRate(request.getExchangeRate())


                .build();
    }

    public ArPaymentHeaderDTO toDTO(){
        return toDTO(this);
    }



}

