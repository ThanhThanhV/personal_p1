package com.xdp.erp.accounting.dto;


import com.xdp.erp.accounting.share.dto.GlTransDetailsDTO;
import com.xdp.erp.accounting.share.dto.GlTransDetailsSegmentDTO;
import com.xdp.erp.accounting.share.dto.GlTransHeaderDTO;
import com.xdp.erp.accounting.model.CoElement;
import com.xdp.erp.accounting.model.FaTransDetails;
import com.xdp.md.sdk.dto.erp.AssetDTO;
import com.xdp.md.sdk.dto.erp.XDPBaseDTO;
import com.xdp.md.sdk.dto.erp.AssetDTO;


import com.xdp.lib.utils.MapperUtils;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.util.List;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class FaTransDetailsDTO extends XDPBaseDTO {

    private Long id;

    private Long faTransHeaderId;

    private Long assetId;

    private Long accountId;

    private Integer recordType;

    private BigDecimal transactionAmount;

    private BigDecimal localAmount;

    private String description;

    private Boolean isAuto;

    private Integer indexItem;
    @Builder.Default
    private Long segment01 = 0l;
    @Builder.Default
    private Long segment02 = 0l;
    @Builder.Default
    private Long segment03 = 0l;
    @Builder.Default
    private Long segment04 = 0l;
    @Builder.Default
    private Long segment05 = 0l;
    @Builder.Default
    private Long segment06 = 0l;
    @Builder.Default
    private Long segment07 = 0l;
    @Builder.Default
    private Long segment08 = 0l;
    @Builder.Default
    private Long segment09 = 0l;
    @Builder.Default
    private Long segment10 = 0l;
    private Long activityCenterId;
    private List<GlTransDetailsSegmentDTO> segments;

    private Long controllingAreaId;
    private Long secondaryCostElementId;

    public static FaTransDetailsDTO setSegment(FaTransDetails faTransDetails, CoElement coElement){
        return FaTransDetailsDTO.builder()

                .id(faTransDetails.getId())
                .status(faTransDetails.getStatus())
                .createBy(faTransDetails.getCreateBy())
                .updateBy(faTransDetails.getUpdateBy())
                .modifiedDate(faTransDetails.getModifiedDate())
                .createDate(faTransDetails.getCreateDate())

                .faTransHeaderId(faTransDetails.getFaTransHeaderId())
                .accountId(faTransDetails.getAccountId())
                .recordType(faTransDetails.getRecordType())
                .localAmount(faTransDetails.getLocalAmount())
                .transactionAmount(faTransDetails.getTransactionAmount())
                .description(faTransDetails.getDescription())
                .isAuto(faTransDetails.getIsAuto())
                .indexItem(faTransDetails.getIndexItem())

                .segment01(coElement.getSegment01())
                .segment02(coElement.getSegment02())
                .segment03(coElement.getSegment03())
                .segment04(coElement.getSegment04())
                .segment05(coElement.getSegment05())
                .segment06(coElement.getSegment06())
                .segment07(coElement.getSegment07())
                .segment08(coElement.getSegment08())
                .segment09(coElement.getSegment09())
                .segment10(coElement.getSegment10())
                .controllingAreaId(coElement.getControllingAreaId())
                .secondaryCostElementId(coElement.getSecondaryCostElementId())
                .build();

    }

    public static GlTransDetailsDTO toGlTransDetailsDTO(FaTransDetails request, GlTransHeaderDTO GlTransHeaderDTO) {

        GlTransDetailsDTO result = new GlTransDetailsDTO();

        MapperUtils.copyWithoutAudit(request, result);
        result.setLocalAmount(request.getLocalAmount());
        result.setTransactionAmount(request.getTransactionAmount());
        result.setGlTransHeaderId(GlTransHeaderDTO.getId());

        return result;

    }
    public static FaTransDetailsDTO ofAssetDeprHeader(Long accountId, Integer recordType, BigDecimal localAmount, BigDecimal transactionAmount, Integer indexItem, AssetDTO asset, String description){

        return FaTransDetailsDTO.builder()
                .accountId(accountId)
                .recordType(recordType)
                .localAmount(localAmount)
                .transactionAmount(transactionAmount)
                .isAuto(true)
                .indexItem(indexItem)
                .assetId(asset.getId())
                .description(description)

                .segment01(asset.getSegment01())
                .segment02(asset.getSegment02())
                .segment03(asset.getSegment03())
                .segment04(asset.getSegment04())
                .segment05(asset.getSegment05())
                .segment06(asset.getSegment06())
                .segment07(asset.getSegment07())
                .segment08(asset.getSegment08())
                .segment09(asset.getSegment09())
                .segment10(asset.getSegment10())
                .build();
    }

    public FaTransDetailsDTO(Long faTransHeaderId,BigDecimal localAmount){
        this.faTransHeaderId = faTransHeaderId;
        this.localAmount = localAmount;
    }
}

