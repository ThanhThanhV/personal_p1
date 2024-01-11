package com.xdp.erp.accounting.dto;

import com.xdp.erp.md.share.base.XDPBaseDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import javax.persistence.Column;
import java.math.BigDecimal;
import java.util.Date;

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
}

