package com.xdp.erp.accounting.model;

import com.xdp.erp.md.share.base.XDPBasePersistModel;
import com.xdp.erp.md.share.dto.GlTransDetailsDTO;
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
public class GlTransDetails extends XDPBasePersistModel<Long> {
    @Id
    @GenericGenerator(name = "id",strategy = "com.xdp.lib.generator.SnowflakeId")
    @GeneratedValue(generator = "id")
    private Long id;

    @Column
    private Long glTransHeaderId;

    @Column
    private Long accountId;

    @Column
    private Integer recordType;

    @Column
    private BigDecimal transactionAmount;

    @Column
    private BigDecimal localAmount;

    @Column
    private String description;

    @Column
    private Integer sequence;

    @Column
    private Integer accountForwardType;


    public static GlTransDetailsDTO toDTO(GlTransDetails request){
        return GlTransDetailsDTO.builder()
                .id(request.getId())
                .status(request.getStatus())
                .createBy(request.getCreateBy())
                .updateBy(request.getUpdateBy())
                .modifiedDate(request.getModifiedDate())
                .createDate(request.getCreateDate())

                .glTransHeaderId(request.getGlTransHeaderId())
                .accountId(request.getAccountId())
                .recordType(request.getRecordType())
                .transactionAmount(request.getTransactionAmount())
                .localAmount(request.getLocalAmount())
                .description(request.getDescription())
                .build();
    }



    public static GlTransDetails of(Long cid, String uid, GlTransDetailsDTO request){
        GlTransDetails object = GlTransDetails.builder()
                .id(request.getId())

                .glTransHeaderId(request.getGlTransHeaderId())
                .accountId(request.getAccountId())
                .recordType(request.getRecordType())
                .transactionAmount(request.getTransactionAmount())
                .localAmount(request.getLocalAmount())
                .description(request.getDescription())
                .build();
        object.setStatus(request.getStatus());
        return object;
    }

//    public static TransactionItem ofFromTransItemTypeForward (TransItemTypeForward request){
//        return TransactionItem.builder()
//                .glTransHeaderId(request.getglTransHeaderId())
//                .accountId(request.getAccountId())
//                .recordType(request.getRecordType())
//                .originalAmount(request.getOriginalAmount())
//                .localAmount(request.getLocalAmount())
//                .description(request.getDescription())
//                .itemUuid(request.getItemUuid())
//                .build();
//
//    }




    public GlTransDetailsDTO toDTO(){
        return toDTO(this);
    }
}

