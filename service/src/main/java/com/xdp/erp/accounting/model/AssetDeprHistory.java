package com.xdp.erp.accounting.model;

import com.xdp.erp.accounting.dto.AssetDeprHistoryDTO;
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
public class AssetDeprHistory extends XDPBasePersistModel<Long> {

    @Id
    @GenericGenerator(name = "id",strategy = "com.xdp.lib.generator.SnowflakeId")
    @GeneratedValue(generator = "id")
    private Long id;
    @Column private Long assetDeprHeaderId;
    @Column private Long assetId;
    @Column private Long periodId;
    @Column private BigDecimal deprAmount;
    @Column private BigDecimal accumulatedDepr;
    @Column private Integer expiredUl;

    @Column private BigDecimal remainAmount;
    public static AssetDeprHistory of(Long cid, String uid, AssetDeprHistoryDTO request){
        return AssetDeprHistory.builder()

                .assetDeprHeaderId(request.getAssetDeprHeaderId())
                .assetId(request.getAssetId())
                .periodId(request.getPeriodId())
                .deprAmount(request.getDeprAmount())
                .accumulatedDepr(request.getAccumulatedDepr())
                .expiredUl(request.getExpiredUl())
                .remainAmount(request.getRemainAmount())
                .build();

    }

    public static AssetDeprHistoryDTO toDTO(AssetDeprHistory request){

        return AssetDeprHistoryDTO.builder()
                .id(request.getId())
                .status(request.getStatus())
                .createBy(request.getCreateBy())
                .updateBy(request.getUpdateBy())
                .modifiedDate(request.getModifiedDate())
                .createDate(request.getCreateDate())


                .assetDeprHeaderId(request.getAssetDeprHeaderId())
                .assetId(request.getAssetId())
                .periodId(request.getPeriodId())
                .deprAmount(request.getDeprAmount())
                .accumulatedDepr(request.getAccumulatedDepr())
                .expiredUl(request.getExpiredUl())
                .build();
    }

    public AssetDeprHistoryDTO toDTO(){
        return toDTO(this);
    }
}
