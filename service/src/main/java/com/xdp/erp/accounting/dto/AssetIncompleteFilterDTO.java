package com.xdp.erp.accounting.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.util.List;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class AssetIncompleteFilterDTO {
    private List<String> assetId; //Ma tai san
    private List<String> assetName; //Ten tai san
    private List<Long> businessId; //Don vi kinh doanh
    private List<Long> departmentId; //Bo phan quan ly
}
