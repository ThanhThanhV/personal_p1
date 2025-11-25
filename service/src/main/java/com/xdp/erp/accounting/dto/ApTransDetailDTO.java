package com.xdp.erp.accounting.dto;

import com.xdp.erp.md.share.dto.GlTransDetailsDTO;
import com.xdp.erp.accounting.share.dto.GlTransHeaderDTO;
import com.xdp.erp.accounting.model.ApTransDetails;
import com.xdp.erp.accounting.model.CoElement;
import com.xdp.erp.md.share.base.XDPBaseDTO;
import com.xdp.erp.md.share.dto.GlTransDetailsSegmentDTO;
import com.xdp.lib.utils.MapperUtils;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class ApTransDetailDTO extends XDPBaseDTO {
    private Long id;

    private Long assetId;

    private Long apTransHeaderId;

    private Long accountId;

    private Integer recordType;

    private BigDecimal localAmount;

    private BigDecimal baseAmount;

    private Long taxId;

    private Boolean isTax;

    private Long purchaseOrderId;

    private Long purchaseOrderItemId;

    private Integer quantity;

    private BigDecimal transferAmount;

    private String description;

    private Integer clearingStatus;

    private Integer blockStatus;

    private Long vendorId;

    private String documentNumberHeader;

    private Long referenceItemId;

    private Date dueDate;

    private Long customerId;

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
    private BigDecimal taxAmount;

    private String printFormatNumberHeader;

    private Long invoiceId;

    private String integrationKey;
    private Long budgetTransactionId;
    private List<GlTransDetailsSegmentDTO> segments;

    private Long controllingAreaId;


    public static ApTransDetailDTO setSegment(ApTransDetails apTransDetails, CoElement coElement, List<GlTransDetailsSegmentDTO> coElementDetailDTOS) {
        return ApTransDetailDTO.builder()
                .id(apTransDetails.getId())
                .status(apTransDetails.getStatus())
                .createBy(apTransDetails.getCreateBy())
                .updateBy(apTransDetails.getUpdateBy())
                .createDate(apTransDetails.getCreateDate())
                .modifiedDate(apTransDetails.getModifiedDate())
                .apTransHeaderId(apTransDetails.getApTransHeaderId())
                .accountId(apTransDetails.getAccountId())
                .recordType(apTransDetails.getRecordType())
                .localAmount(apTransDetails.getLocalAmount())
                .baseAmount(apTransDetails.getBaseAmount())
                .taxId(apTransDetails.getTaxId())
                .isTax(apTransDetails.getIsTax())
                .purchaseOrderId(apTransDetails.getPurchaseOrderId())
                .purchaseOrderItemId(apTransDetails.getPurchaseOrderItemId())
                .quantity(apTransDetails.getQuantity())
                .transferAmount(apTransDetails.getTransferAmount())
                .description(apTransDetails.getDescription())
                .clearingStatus(apTransDetails.getClearingStatus())
                .blockStatus(apTransDetails.getBlockStatus())
                .vendorId(apTransDetails.getVendorId())
                .dueDate(apTransDetails.getDueDate())
                .documentNumberHeader(apTransDetails.getDocumentNumberHeader())
                .referenceItemId(apTransDetails.getReferenceItemId())
                .dueDate(apTransDetails.getDueDate())
                .customerId(apTransDetails.getCustomerId())
                .isMoney(apTransDetails.getIsMoney())
                .isExchangeRateDiff(apTransDetails.getIsExchangeRateDiff())
                .indexItem(apTransDetails.getIndexItem())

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
                .activityCenterId(coElement.getActivityCenterId())
                .taxAmount(apTransDetails.getTaxAmount())
                .printFormatNumberHeader(apTransDetails.getPrintFormatNumberHeader())
                .build();
    }

    public static GlTransDetailsDTO toGlTransDetailsDTO(ApTransDetails request,
                                                        GlTransHeaderDTO glTransHeaderDTO) {

        GlTransDetailsDTO result = new GlTransDetailsDTO();

        MapperUtils.copyWithoutAudit(request, result);
        result.setLocalAmount(request.getLocalAmount());
        result.setTransactionAmount(request.getBaseAmount());
        result.setGlTransHeaderId(glTransHeaderDTO.getId());

        return result;

    }
}
