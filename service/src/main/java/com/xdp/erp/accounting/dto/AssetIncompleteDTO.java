package com.xdp.erp.accounting.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class AssetIncompleteDTO {
    private Long id;
    private String assetId;
    private String assetName;
    private Long businessId;
    private Long departmentId;
}
