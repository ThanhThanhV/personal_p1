package com.xdp.erp.accounting.dto;


import com.xdp.erp.accounting.share.dto.GlTransDetailsDTO;
import com.xdp.erp.accounting.share.dto.GlTransDetailsSegmentDTO;
import com.xdp.erp.accounting.share.dto.GlTransHeaderDTO;
import com.xdp.erp.accounting.model.ArTransDetails;
import com.xdp.erp.accounting.model.CoElement;

import com.xdp.md.sdk.dto.erp.XDPBaseDTO;
import com.xdp.lib.utils.MapperUtils;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class ArTransDetailsDTO extends XDPBaseDTO {
    private Long id;

    private Long arTransHeaderId;

    private Long accountId;

    private Integer recordType;

    private BigDecimal localAmount;

    private BigDecimal baseAmount;

    private BigDecimal transferAmount;

    private String description;

    private Integer clearingStatus;

    private Integer blockStatus;

    private Long customerId;

    private String documentNumberHeader;

    private Long referenceItemId;

    private Instant dueDate;

    private Long vendorId;

    private Long taxId;

    private Boolean isTax;

    private Long deliveryOrderId;

    private Long deliveryOrderItemId;

    private Integer quantity;;

    private Boolean isMoney;

    private Boolean isExchangeRateDiff;

    @Builder.Default
    private Integer indexItem = 0;
    @Builder.Default
    private Long segment01 = 0L;
    @Builder.Default
    private Long segment02 = 0L;
    @Builder.Default
    private Long segment03 = 0L;
    @Builder.Default
    private Long segment04 = 0L;
    @Builder.Default
    private Long segment05 = 0L;
    @Builder.Default
    private Long segment06 = 0L;
    @Builder.Default
    private Long segment07 = 0L;
    @Builder.Default
    private Long segment08 = 0L;
    @Builder.Default
    private Long segment09 = 0L;
    @Builder.Default
    private Long segment10 = 0L;

    private Long activityCenterId;

    private String printFormatNumberHeader;

    private Long invoiceId;

    private String integrationKey;

    private List<GlTransDetailsSegmentDTO> segments;

    private Long controllingAreaId;
    public static ArTransDetailsDTO setSegment(ArTransDetails arTransDetails, CoElement coElement, List<GlTransDetailsSegmentDTO> coElementDetailDTOS){
        return ArTransDetailsDTO.builder()

                .id(arTransDetails.getId())
                .status(arTransDetails.getStatus())
                .createBy(arTransDetails.getCreateBy())
                .updateBy(arTransDetails.getUpdateBy())
                .modifiedDate(arTransDetails.getModifiedDate())
                .createDate(arTransDetails.getCreateDate())

                .arTransHeaderId(arTransDetails.getArTransHeaderId())
                .accountId(arTransDetails.getAccountId())
                .recordType(arTransDetails.getRecordType())
                .localAmount(arTransDetails.getLocalAmount())
                .baseAmount(arTransDetails.getBaseAmount())
                .transferAmount(arTransDetails.getTransferAmount())
                .description(arTransDetails.getDescription())
                .clearingStatus(arTransDetails.getClearingStatus())
                .blockStatus(arTransDetails.getBlockStatus())
                .customerId(arTransDetails.getCustomerId())
                .documentNumberHeader(arTransDetails.getDocumentNumberHeader())
                .referenceItemId(arTransDetails.getReferenceItemId())
                .dueDate(arTransDetails.getDueDate())
                .vendorId(arTransDetails.getVendorId())
                .taxId(arTransDetails.getTaxId())
                .isTax(arTransDetails.getIsTax())
                .deliveryOrderId(arTransDetails.getDeliveryOrderId())
                .deliveryOrderItemId(arTransDetails.getDeliveryOrderItemId())
                .quantity(arTransDetails.getQuantity())
                .dueDate(arTransDetails.getDueDate())
                .isMoney(arTransDetails.getIsMoney())
                .isExchangeRateDiff(arTransDetails.getIsExchangeRateDiff())
                .indexItem(arTransDetails.getIndexItem())

//                .segment01(coElement.getSegment01())
//                .segment02(coElement.getSegment02())
//                .segment03(coElement.getSegment03())
//                .segment04(coElement.getSegment04())
//                .segment05(coElement.getSegment05())
//                .segment06(coElement.getSegment06())
//                .segment07(coElement.getSegment07())
//                .segment08(coElement.getSegment08())
//                .segment09(coElement.getSegment09())
//                .segment10(coElement.getSegment10())
                .controllingAreaId(coElement.getControllingAreaId())
                .segments(coElementDetailDTOS)

                .printFormatNumberHeader(arTransDetails.getPrintFormatNumberHeader())
                .invoiceId(arTransDetails.getInvoiceId())

                .build();

    }

    public static GlTransDetailsDTO toGlTransDetailsDTO(ArTransDetails request, GlTransHeaderDTO GlTransHeaderDTO){

        GlTransDetailsDTO result = new GlTransDetailsDTO();

        MapperUtils.copyWithoutAudit(request, result);
        result.setLocalAmount(request.getLocalAmount());
        result.setTransactionAmount(request.getBaseAmount());
        result.setGlTransHeaderId(GlTransHeaderDTO.getId());

        return result;

    }

}

