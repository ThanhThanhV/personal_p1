package com.xdp.erp.accounting.dto;

import com.xdp.erp.accounting.model.ApTransDetails;
import com.xdp.erp.accounting.model.CoElement;
import com.xdp.erp.md.share.dto.TransactionItemDTO;
import com.xdp.erp.md.share.base.XDPBaseDTO;
import com.xdp.erp.md.share.dto.TransactionHeaderDTO;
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
public class ApTransDetailDTO extends XDPBaseDTO {
    private Long id;

    private Long apTransHeaderId;

    private Long accountId;

    private Integer recordType;

    private BigDecimal localAmount;

    private BigDecimal baseAmount;

    private String description;

    private String itemName;

    private Integer contraStatus;

    private Long vendorId;

    private Long segment01 = 0L;

    private Long segment02 = 0L;

    private Long segment03 = 0L;

    private Long segment04 = 0L;

    private Long segment05 = 0L;

    private Long segment06 = 0L;

    private Long segment07 = 0L;

    private Long segment08 = 0L;

    private Long segment09 = 0L;

    private Long segment10 = 0L;


    public static ApTransDetailDTO setSegment(ApTransDetails apTransDetails, CoElement coElement) {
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
                .description(apTransDetails.getDescription())
                .itemName(apTransDetails.getItemName())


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

    public static TransactionItemDTO toTransactionItemDTO(ApTransDetails request,
                                                          TransactionHeaderDTO transactionHeaderDTO) {

        TransactionItemDTO result = new TransactionItemDTO();

        MapperUtils.copyWithoutAudit(request, result);
        result.setTransactionAmount(request.getBaseAmount());
        result.setTransactionHeaderId(transactionHeaderDTO.getId());

        return result;

    }
}
