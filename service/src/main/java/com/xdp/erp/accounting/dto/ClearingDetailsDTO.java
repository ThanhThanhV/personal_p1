package com.xdp.erp.accounting.dto;

import com.xdp.erp.md.share.base.XDPBaseDTO;
import com.xdp.erp.md.share.dto.GlTransDetailsSegmentDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import jakarta.persistence.Column;
import java.math.BigDecimal;
import java.util.Date;
import java.util.List;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class ClearingDetailsDTO extends XDPBaseDTO {

    private Long id;

    private Long ClearingHeaderId;

    private Long accountId;

    private Integer recordType;

    private BigDecimal baseAmount;

    private BigDecimal localAmount;

    private BigDecimal transferAmount;

    private String description;

    private Long referenceItemId;

    private Integer clearingStatus;

    private String documentNumberHeader;

    private Date dueDate;

    private Long itemId;

    private Long customerId;

    private Long vendorId;

    private Long invoiceId;

    private Long segment01;

    private Long segment02;

    private Long segment03;

    private Long segment04;

    private Long segment05;

    private Long segment06;

    private Long segment07;

    private Long segment08;

    private Long segment09;

    private Long segment10;

    private List<GlTransDetailsSegmentDTO> segments;

    private Long controllingAreaId;
}

