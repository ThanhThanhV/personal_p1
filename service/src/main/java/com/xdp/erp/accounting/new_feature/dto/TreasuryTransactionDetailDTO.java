package com.xdp.erp.accounting.new_feature.dto;

import com.xdp.erp.accounting.dto.ApTransDetailDTO;
import com.xdp.erp.accounting.model.ApTransDetails;
import com.xdp.erp.accounting.model.CoElement;
import com.xdp.erp.accounting.share.dto.GlTransDetailsSegmentDTO;
import com.xdp.md.sdk.dto.BaseDTO;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.util.List;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class TreasuryTransactionDetailDTO extends BaseDTO {
    private Long id;
    private Long treasuryTransactionId;
    private Long accountId;  // tài khoản
    private String description;  // mô tả
    private Integer recordType;  // loại bản ghi (1: nợ, 2: có)
    private BigDecimal transactionAmount;
    private BigDecimal localAmount;
    private BigDecimal baseAmount;
    private Boolean isAuto;
    private Long referenceItemId; // id tham chiếu đến bảng khác (nếu có)
    private String exchangeRateType;  // loai ty gia
    private BigDecimal exchangeRate;  // ty gia
    // Có phải dòng thuế hay không
    private Boolean isTax;
    // id loại thuế
    private Long taxId;
    // Trạng thái block: OPEN (1)/CLOSE (0) - xem Constants.BLOCK_STATUS_*
    private Integer blockStatus;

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
    private Long controllingAreaId;
    private Long secondaryCostElementId;

    private List<GlTransDetailsSegmentDTO> segments;

    public static TreasuryTransactionDetailDTO setSegment(TreasuryTransactionDetailDTO transDetails, CoElement coElement, List<GlTransDetailsSegmentDTO> coElementDetailDTOS) {
        return TreasuryTransactionDetailDTO.builder()
                .id(transDetails.getId())
                .status(transDetails.getStatus())
                .createBy(transDetails.getCreateBy())
                .updateBy(transDetails.getUpdateBy())
                .createDate(transDetails.getCreateDate())
                .modifiedDate(transDetails.getModifiedDate())
                .treasuryTransactionId(transDetails.getTreasuryTransactionId())
                .accountId(transDetails.getAccountId())
                .recordType(transDetails.getRecordType())
                .localAmount(transDetails.getLocalAmount())
                .transactionAmount(transDetails.getTransactionAmount())
                .baseAmount(transDetails.getBaseAmount())
                .taxId(transDetails.getTaxId())
                .isTax(transDetails.getIsTax())
                .blockStatus(transDetails.getBlockStatus())
                .description(transDetails.getDescription())
                .referenceItemId(transDetails.getReferenceItemId())
                .indexItem(transDetails.getIndexItem())
                .controllingAreaId(coElement.getControllingAreaId())
                .secondaryCostElementId(coElement.getSecondaryCostElementId())
                .segments(coElementDetailDTOS)
                .activityCenterId(coElement.getActivityCenterId())
                .build();
    }

}
