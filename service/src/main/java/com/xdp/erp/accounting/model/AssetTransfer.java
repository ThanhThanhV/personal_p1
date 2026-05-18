package com.xdp.erp.accounting.model;

import com.xdp.erp.accounting.dto.AssetTransferDTO;
import com.xdp.erp.accounting.share.dto.XDPBasePersistModel;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import com.xdp.lib.annotation.IdSnowflake;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import org.springframework.data.annotation.LastModifiedDate;

import java.time.Instant;

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class AssetTransfer extends XDPBasePersistModel<Long> {
    @Id
    @IdSnowflake
    @GeneratedValue(generator = "id")
    private Long id;

    @Column
    private String documentNumber;

    @LastModifiedDate
    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    private Instant transferDate;

    @Column
    private Long assetId;

    @Column
    private Long assetGroupId;

    @Column
    private Long srcEmployeeId;

    @Column
    private Long destEmployeeId;

    @Column
    private Long srcOrgId;

    @Column
    private Long destOrgId;

    @Column
    private Long newAssetUserId;

    @Column
    private String reason;

    @Column
    private Long documentTypeId;

    @Column
    private Integer transactionHeaderStage;

    private String appication;

    private Long segment01to;

    public static AssetTransfer of(Long cid, String uid, AssetTransferDTO request){
        return AssetTransfer.builder()
                .documentNumber(request.getDocumentNumber())
                .transferDate(request.getTransferDate())
                .assetId(request.getAssetId())
                .assetGroupId(request.getAssetGroupId())
                .srcEmployeeId(request.getSrcEmployeeId())
                .destEmployeeId(request.getDestEmployeeId())
                .srcOrgId(request.getSrcOrgId())
                .destOrgId(request.getDestOrgId())
                .reason(request.getReason())
                .documentTypeId(request.getDocumentTypeId())
                .transactionHeaderStage(request.getTransactionHeaderStage())
                .newAssetUserId(request.getNewAssetUserId())
                .appication(request.getAppication())
                .segment01to(request.getSegment01to())
                .build();
    }

    public static AssetTransferDTO toDTO(AssetTransfer request){
        return AssetTransferDTO.builder()

                .id(request.getId())
                .status(request.getStatus())
                .createBy(request.getCreateBy())
                .updateBy(request.getUpdateBy())
                .modifiedDate(request.getModifiedDate())
                .createDate(request.getCreateDate())

                .documentNumber(request.getDocumentNumber())
                .transferDate(request.getTransferDate())
                .assetId(request.getAssetId())
                .assetGroupId(request.getAssetGroupId())
                .srcEmployeeId(request.getSrcEmployeeId())
                .destEmployeeId(request.getDestEmployeeId())
                .srcOrgId(request.getSrcOrgId())
                .destOrgId(request.getDestOrgId())
                .reason(request.getReason())
                .documentTypeId(request.getDocumentTypeId())
                .transactionHeaderStage(request.getTransactionHeaderStage())
                .newAssetUserId(request.getNewAssetUserId())
                .appication(request.getAppication())
                .segment01to(request.getSegment01to())
                .build();
    }

    public AssetTransferDTO toDTO(){
        return toDTO(this);
    }
}
