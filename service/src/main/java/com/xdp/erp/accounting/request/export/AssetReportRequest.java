package com.xdp.erp.accounting.request.export;


import lombok.*;
import lombok.experimental.FieldDefaults;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class AssetReportRequest {
    private String search;
    private String branchIds;
    private String organizationIds;
    private String groupIds;
    private String assetStatus;
    private String assetTypes;
    private String exportType; // pdf | excel
}
