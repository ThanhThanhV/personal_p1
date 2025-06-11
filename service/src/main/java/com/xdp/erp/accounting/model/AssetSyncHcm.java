package com.xdp.erp.accounting.model;

import com.xdp.erp.accounting.dto.AssetSyncHcmDto;
import com.xdp.erp.md.share.base.XDPBasePersistModel;
import com.xdp.lib.converter.HashMapConverter;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.GenericGenerator;

import java.math.BigDecimal;
import java.util.Map;

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class AssetSyncHcm extends XDPBasePersistModel<Long> {
    @Id
    @GenericGenerator(name = "id",strategy = "com.xdp.lib.generator.SnowflakeId")
    @GeneratedValue(generator = "id")
    private Long id;

    private String code;            //ma giao dich
    private Long assetId;       //ma tai san
    private String assetCode;       //ma tai san
    private String assetName;       //ten tai san
    private Long assetGroupId;  //ma nhom tai san
    private String assetType ;      //kieu tai san
    private String appplication;    //ten app
    private Double quantity;    //so luong
    private Long refId;           //id cua giao dich goc
    //TEXT
    @Convert(converter = HashMapConverter.class)
    @Column(columnDefinition = "varchar")
    private Map<String, Object> metaData;       //full json du lieu goc

    public static AssetSyncHcmDto toDTO(AssetSyncHcm entity, Long cid) {
        return AssetSyncHcmDto.builder()
                .id(entity.getId())
                .code(entity.getCode())
                .assetId(entity.getAssetId())
                .assetCode(entity.getAssetCode())
                .assetName(entity.getAssetName())
                .assetGroupId(entity.getAssetGroupId())
                .assetType(entity.getAssetType())
                .appplication(entity.getAppplication())
                .quantity(entity.getQuantity())
                .refId(entity.getRefId())
                .metaData(entity.getMetaData())
                .companyId(cid)
                .status(entity.getStatus()) // nếu cần gán mặc định hoặc xử lý thêm logic thì thay thế chỗ này
                .build();
    }

    public static AssetSyncHcm of(AssetSyncHcmDto entity, Long cid, String uid) {
        return AssetSyncHcm.builder()
                .code(entity.getCode())
                .assetId(entity.getAssetId())
                .assetCode(entity.getAssetCode())
                .assetName(entity.getAssetName())
                .assetGroupId(entity.getAssetGroupId())
                .assetType(entity.getAssetType())
                .appplication(entity.getAppplication())
                .quantity(entity.getQuantity())
                .refId(entity.getRefId())
                .metaData(entity.getMetaData())
                .companyId(cid)
                .status(entity.getStatus()) // nếu cần gán mặc định hoặc xử lý thêm logic thì thay thế chỗ này
                .createBy(uid)
                .build();
    }
}
