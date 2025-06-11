package com.xdp.erp.accounting.model;

import com.xdp.erp.accounting.dto.AssetIncompleteDTO;
import com.xdp.erp.md.share.base.XDPBasePersistModel;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.GenericGenerator;

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class AssetIncomplete extends XDPBasePersistModel<Long> {
    @Id
    @GenericGenerator(name = "id",strategy = "com.xdp.lib.generator.SnowflakeId")
    @GeneratedValue(generator = "id")
    private Long id;
    @Column
    private String assetId; //Ma tai san
    @Column
    private String assetName; //Ten tai san
    @Column
    private Long businessId; //Don vi kinh doanh
    @Column
    private Long departmentId; //Bo phan quan ly

    public static AssetIncomplete of(Long cid, String uid, AssetIncompleteDTO request) {
        return AssetIncomplete.builder()
                .id(request.getId())
                .assetId(request.getAssetId())
                .assetName(request.getAssetName())
                .businessId(request.getBusinessId())
                .departmentId(request.getDepartmentId())
                .build();
    }

    public static AssetIncompleteDTO toDTO(AssetIncomplete request) {
        return AssetIncompleteDTO.builder()
                .id(request.getId())
                .assetId(request.getAssetId())
                .assetName(request.getAssetName())
                .businessId(request.getBusinessId())
                .departmentId(request.getDepartmentId())
                .build();
    }

    public AssetIncompleteDTO toDTO() {
        return toDTO(this);
    }
}
