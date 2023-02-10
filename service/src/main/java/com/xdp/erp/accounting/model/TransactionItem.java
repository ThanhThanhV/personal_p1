package com.xdp.erp.accounting.model;

import com.xdp.erp.md.share.base.XDPBasePersistModel;
import com.xdp.erp.md.share.dto.TransactionItemDTO;
import com.xdp.erp.md.share.request.TransItemTypeForward;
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

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class TransactionItem extends XDPBasePersistModel<Long> {
    @Id
    @GenericGenerator(name = "id",strategy = "com.xdp.lib.generator.SnowflakeId")
    @GeneratedValue(generator = "id")
    private Long id;

    @Column
    private Long transactionHeaderId;

    @Column
    private Long accountId;

    @Column
    private Integer recordType;

    @Column
    private BigDecimal originalAmount;

    @Column
    private BigDecimal localAmount;

    @Column
    private String description;

    @Column
    private Integer sequence;


    @Column
    private String itemUuid;


    public static TransactionItemDTO toDTO(TransactionItem request){
        return TransactionItemDTO.builder()
                .id(request.getId())
                .status(request.getStatus())
                .createBy(request.getCreateBy())
                .updateBy(request.getUpdateBy())
                .modifiedDate(request.getModifiedDate())
                .createDate(request.getCreateDate())

                .transactionHeaderId(request.getTransactionHeaderId())
                .accountId(request.getAccountId())
                .recordType(request.getRecordType())
                .originalAmount(request.getOriginalAmount())
                .localAmount(request.getLocalAmount())
                .description(request.getDescription())
                .build();
    }



    public static TransactionItem of(Long cid, String uid, TransactionItemDTO request){
        TransactionItem object = TransactionItem.builder()
                .id(request.getId())

                .transactionHeaderId(request.getTransactionHeaderId())
                .accountId(request.getAccountId())
                .recordType(request.getRecordType())
                .originalAmount(request.getOriginalAmount())
                .localAmount(request.getLocalAmount())
                .description(request.getDescription())
                .build();
        object.setStatus(request.getStatus());
        return object;
    }

    public static TransactionItem ofFromTransItemTypeForward ( TransItemTypeForward request){
        return TransactionItem.builder()
                .transactionHeaderId(request.getTransactionHeaderId())
                .accountId(request.getAccountId())
                .recordType(request.getRecordType())
                .originalAmount(request.getOriginalAmount())
                .localAmount(request.getLocalAmount())
                .description(request.getDescription())
                .itemUuid(request.getItemUuid())
                .build();

    }

    public static TransactionItemDTO toDTOFromTransItemTypeForward ( TransItemTypeForward request){
        return TransactionItemDTO.builder()
                .transactionHeaderId(request.getTransactionHeaderId())
                .accountId(request.getAccountId())
                .recordType(request.getRecordType())
                .originalAmount(request.getOriginalAmount())
                .localAmount(request.getLocalAmount())
                .description(request.getDescription())
                .build();

    }


    public TransactionItemDTO toDTO(){
        return toDTO(this);
    }
}

