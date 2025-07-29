package com.xdp.erp.accounting.dto;

import com.xdp.lib.converter.HashMapConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Lob;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.util.Map;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class AssetSyncHcmDto {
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
    private Map<String, Object> metaData;         //full json du lieu goc

    private Long companyId;
    private Integer status;
}
