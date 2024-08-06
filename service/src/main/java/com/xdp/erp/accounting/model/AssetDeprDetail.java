package com.xdp.erp.accounting.model;

import com.xdp.erp.accounting.dto.AssetDeprDetailDTO;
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
public class AssetDeprDetail extends XDPBasePersistModel<Long> {

    @Id
    @GenericGenerator(name = "id",strategy = "com.xdp.lib.generator.SnowflakeId")
    @GeneratedValue(generator = "id")
    private Long id;
    @Column private Long assetDeprHeaderId;
    @Column private Long assetId;
    @Column private Integer sequence;
    @Column private BigDecimal deprAmount;
    @Column private Long segmentValueId;

    public static AssetDeprDetail of(Long cid, String uid, AssetDeprDetailDTO request){
        return AssetDeprDetail.builder()

                .assetDeprHeaderId(request.getAssetDeprHeaderId())
                .assetId(request.getAssetId())
                .sequence(request.getSequence())
                .deprAmount(request.getDeprAmount())
                .segmentValueId(request.getSegmentValueId())
                .build();

    }

    public static AssetDeprDetailDTO toDTO(AssetDeprDetail request){

        return AssetDeprDetailDTO.builder()
                .id(request.getId())
                .status(request.getStatus())
                .createBy(request.getCreateBy())
                .updateBy(request.getUpdateBy())
                .modifiedDate(request.getModifiedDate())
                .createDate(request.getCreateDate())


                .assetDeprHeaderId(request.getAssetDeprHeaderId())
                .assetId(request.getAssetId())
                .sequence(request.getSequence())
                .deprAmount(request.getDeprAmount())
                .segmentValueId(request.getSegmentValueId())
                .build();
    }

    public AssetDeprDetailDTO toDTO(){
        return toDTO(this);
    }
}
