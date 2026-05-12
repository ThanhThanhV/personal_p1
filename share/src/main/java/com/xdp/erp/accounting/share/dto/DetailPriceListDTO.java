package com.xdp.erp.accounting.share.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.Instant;

@Data
@SuperBuilder
@NoArgsConstructor
//@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@EqualsAndHashCode(callSuper = true)
public class DetailPriceListDTO extends XDPBaseDTO {
    private Long id;
    private Long purchaseOrderId;
    private Long purchaseOrderDetailId;
    private Long priceTypeId;
    private Long unitId;
    private BigDecimal quantity;
    private BigDecimal listPrice;
    private BigDecimal localTotalPrice;
    private BigDecimal transactionTotalPrice;
    private Long currencyId;
    private BigDecimal exchangeRate;
    private Long vendorId;
    private Integer priceType;
    private Integer purpose;
    private Boolean positive;

    private String unitName;
    private String convertUnitName;
    private String currencyName;
}
