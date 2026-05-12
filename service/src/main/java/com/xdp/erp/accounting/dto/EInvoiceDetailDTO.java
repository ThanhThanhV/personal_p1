package com.xdp.erp.accounting.dto;

import com.xdp.md.sdk.dto.erp.XDPBaseDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class EInvoiceDetailDTO extends XDPBaseDTO {
    private Long id;
    private Integer itemTypeId;
    private String itemName;
    private String unitName;
    private Double qty;
    private Double price;
    private Double amount;
    private Integer taxRateId;
    private Double taxAmount;
    private Boolean isDiscount;
    private String userDefineDetails;
    private Boolean isIncrease;

}

