package com.xdp.erp.accounting.model;

import com.xdp.erp.accounting.dto.FaTransDetailsDTO;
import com.xdp.erp.md.share.base.XDPBasePersistModel;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.GenericGenerator;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import java.math.BigDecimal;

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class FaTransDetails extends XDPBasePersistModel<Long> {
    @Id
    @GenericGenerator(name = "id",strategy = "com.xdp.lib.generator.SnowflakeId")
    @GeneratedValue(generator = "id")
    private Long id;

    @Column
    private Long faTransHeaderId;

    @Column
    private Long assetId;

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
    private Boolean isAuto;
    @Column
    private Integer indexItem;

    public static FaTransDetails of(Long cid, String uid, FaTransDetailsDTO request){
        return FaTransDetails.builder()

                .faTransHeaderId(request.getFaTransHeaderId())
                .accountId(request.getAccountId())
                .assetId(request.getAssetId())
                .recordType(request.getRecordType())
                .localAmount(request.getLocalAmount())
                .transactionAmount(request.getTransactionAmount())
                .description(request.getDescription())
                .isAuto(request.getIsAuto())
                .indexItem(request.getIndexItem())
                .build();

    }

    public static FaTransDetailsDTO toDTO(FaTransDetails request){

        return FaTransDetailsDTO.builder()
                .id(request.getId())
                .status(request.getStatus())
                .createBy(request.getCreateBy())
                .updateBy(request.getUpdateBy())
                .modifiedDate(request.getModifiedDate())
                .createDate(request.getCreateDate())


                .faTransHeaderId(request.getFaTransHeaderId())
                .accountId(request.getAccountId())
                .assetId(request.getAssetId())
                .recordType(request.getRecordType())
                .localAmount(request.getLocalAmount())
                .transactionAmount(request.getTransactionAmount())
                .description(request.getDescription())
                .isAuto(request.getIsAuto())
                .build();
    }

    public FaTransDetailsDTO toDTO(){
        return toDTO(this);
    }

}

