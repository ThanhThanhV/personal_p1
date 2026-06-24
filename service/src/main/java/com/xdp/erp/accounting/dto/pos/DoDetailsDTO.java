package com.xdp.erp.accounting.dto.pos;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@FieldDefaults(level = AccessLevel.PRIVATE)
public class DoDetailsDTO {
    Long id;
    Long itemId;
    Long centerId;
    Long invOrgId;
    Long storeInvOrgId;
    Long invOrganizationId;
    Long segmentValueId;
    BigDecimal itemConvertUnitQuantity;
    Long convertUnitId;
    Boolean gift;
    Double quantity;
    BigDecimal discount;
    BigDecimal unitPrice;
    BigDecimal discountAmt;
    BigDecimal price;
    Long taxId;
    BigDecimal totalPrice;
    Long doId;
    Long lotId;
    Long lotItemId;
    Long positionId;
    Long valuationClassId;
    BigDecimal totalPriceFromTax;
    Integer indexItem;
    Long profitCenter;

    String itemCode;
    String invOrganizationCode;
    String convertUnitCode;
    String taxCode;
    BigDecimal taxAmount;
    String profitCenterCode;
    String detailError;
}
