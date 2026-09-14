package com.xdp.erp.accounting.share.dto;

import com.xdp.erp.accounting.share.base.XDPBaseDTO;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@Builder
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
public class ArTransDetailShareDto  {
    private Long id;

    private Long arTransHeaderId;

    private Long cashflowTypeId;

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

    private Integer quantity;
    ;

    private Boolean isMoney;

    private Boolean isExchangeRateDiff;

    private Integer indexItem = 0;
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

    private Long activityCenterId;

    private String printFormatNumberHeader;

    private Long invoiceId;

    private String integrationKey;

    private Long profitCenter; // segmentId
    private Long profitAccountId;

    List<GlTransDetailsSegmentDTO> segments;
}
