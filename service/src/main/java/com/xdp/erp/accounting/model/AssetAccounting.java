package com.xdp.erp.accounting.model;

import com.xdp.erp.accounting.dto.AssetAccountingDTO;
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

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class AssetAccounting extends XDPBasePersistModel<Long> {
    @Id
    @IdSnowflake
    @GeneratedValue(generator = "id")
    private Long id;
    @Column
    private Long assetId;
    @Column
    private Integer assetStatus;
    @LastModifiedDate
    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    private Instant startDeprDate;
    @Column
    private Integer expiredUl;
    @Column
    private BigDecimal initialValue;
    @Column
    private BigDecimal currentValue;
    @Column
    private BigDecimal accumulatedDepr;
    @LastModifiedDate
    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    private Instant liquidatedDate;
    @Column
    private Integer liquidateValue;
    @Column
    private String liquidateReason;

    public static AssetAccounting of(Long cid, String uid, AssetAccountingDTO request){
        return AssetAccounting.builder()
                .id(request.getId())

                .assetId(request.getAssetId())
                .assetStatus(request.getAssetStatus())
                .startDeprDate(request.getStartDeprDate())
                .expiredUl(request.getExpiredUl())
                .initialValue(request.getInitialValue())
                .currentValue(request.getCurrentValue())
                .accumulatedDepr(request.getAccumulatedDepr())
                .liquidatedDate(request.getLiquidatedDate())
                .liquidateValue(request.getLiquidateValue())
                .liquidateReason(request.getLiquidateReason())
                .build();

    }

    public static AssetAccountingDTO toDTO(AssetAccounting request){
        return AssetAccountingDTO.builder()
                .id(request.getId())
                .status(request.getStatus())
                .createBy(request.getCreateBy())
                .updateBy(request.getUpdateBy())
                .modifiedDate(request.getModifiedDate())
                .createDate(request.getCreateDate())

                .assetId(request.getAssetId())
                .assetStatus(request.getAssetStatus())
                .startDeprDate(request.getStartDeprDate())
                .expiredUl(request.getExpiredUl())
                .initialValue(request.getInitialValue())
                .currentValue(request.getCurrentValue())
                .accumulatedDepr(request.getAccumulatedDepr())
                .liquidatedDate(request.getLiquidatedDate())
                .liquidateValue(request.getLiquidateValue())
                .liquidateReason(request.getLiquidateReason())
                .build();
    }

    public AssetAccountingDTO toDTO(){
        return toDTO(this);
    }
}
