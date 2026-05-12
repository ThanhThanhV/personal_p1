package com.xdp.erp.accounting.request.prePayment;

import com.xdp.erp.accounting.share.dto.CoElementDetailDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class PrepaymentAccountDTO {
    private Long prepaymentAcct;
    private Long referenceId;
    private Integer recordType;
    private Long segment1ObjectId;
    private Long segment2ObjectId;
    private Long segment3ObjectId;
    private Long segment4ObjectId;
    private Long segment5ObjectId;
    private Long segment6ObjectId;
    private Long segment7ObjectId;
    private Long segment8ObjectId;
    private Long segment9ObjectId;
    private Long segment10ObjectId;
    private Long activityCenterObjectId;
    private BigDecimal prepaymentSum = BigDecimal.ZERO;
    private Long controllingAreaId;
    private List<CoElementDetailDTO> coElementDetailDTOS;
}
