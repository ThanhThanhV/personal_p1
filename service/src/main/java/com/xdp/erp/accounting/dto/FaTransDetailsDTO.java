package com.xdp.erp.accounting.dto;

import com.xdp.erp.accounting.dto.oldMd.GlTransDetailsDTO;
import com.xdp.erp.accounting.dto.oldMd.GlTransHeaderDTO;
import com.xdp.erp.accounting.model.CoElement;
import com.xdp.erp.accounting.model.FaTransDetails;
import com.xdp.erp.md.share.base.XDPBaseDTO;
import com.xdp.lib.utils.MapperUtils;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;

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

    private Long segment01 = 0l;

    private Long segment02 = 0l;

    private Long segment03 = 0l;

    private Long segment04 = 0l;

    private Long segment05 = 0l;

    private Long segment06 = 0l;

    private Long segment07 = 0l;

    private Long segment08 = 0l;

    private Long segment09 = 0l;

    private Long segment10 = 0l;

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
}

