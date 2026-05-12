package com.xdp.erp.accounting.dto;

import com.xdp.md.sdk.dto.erp.XDPBaseDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import java.time.Instant;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor

public class AssetTransferDTO extends XDPBaseDTO {

    private Long id;

    private String documentNumber;

    private Instant transferDate;

    private Long assetId;

    private Long assetGroupId;

    private Long srcEmployeeId;

    private Long destEmployeeId;

    private Long srcOrgId;

    private Long destOrgId;

    private Long destBranchId;

    private Long newAssetUserId;

    private String reason;
    private Long documentTypeId;

    private Integer transactionHeaderStage;

    private String appication;

    private Long segment01to;


}
