package com.xdp.erp.accounting.share.dto;

import com.xdp.erp.accounting.share.base.XDPBaseDTO;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class GLTransDetailShareDto extends XDPBaseDTO {
    private Long id;
    private Long glTransHeaderId;
    private Long cashflowTypeId;
    private Long accountId;
    private Integer recordType;
    private BigDecimal transactionAmount;
    private BigDecimal localAmount;
    private String description;
    private Long referenceItemId;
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
    private Long taxId;
    private Boolean isTax;
    private Long activityCenterId;
    private Long itemId;
    private Long poHeaderId;
    private Long poDetailId;
    private Long doHeaderId;
    private Long doDetailId;
    private Integer srcApp;

}
