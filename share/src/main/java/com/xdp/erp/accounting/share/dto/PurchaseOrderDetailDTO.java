package com.xdp.erp.accounting.share.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.erp.accounting.share.UnitDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.util.List;

@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@EqualsAndHashCode(callSuper = true)
public class PurchaseOrderDetailDTO extends XDPBaseDTO {
    private Long id;
    private Long purchaseOrderId;
    private Long purchaseRequestId;
    private Long purchaseRequestDetailId;
    private Integer indexItem;
    private Integer flow;
    private Long assetId;
    private Long activityCenter;
    private Long segment01;
    private Long segment05;
    private Long segment07;
    private Long itemId;
    private Long itemGroupId;
    private Long centerId;
    private Long invOrganizationId;
    private Long unitId;
    private Long convertUnitId;
    private BigDecimal importedQuantity;
    private BigDecimal quantity;
    private BigDecimal listPriceQuantity;
    private BigDecimal listPrice;
    private BigDecimal discountPercent;
    private BigDecimal discount;
    private BigDecimal totalPrice;
    private BigDecimal purchaseCost;
    private Long taxId;
    private BigDecimal localTotalPrice;
    private BigDecimal transactionTotalPrice;
    private BigDecimal tolerance;
    private BigDecimal onhandQuantity;
    private BigDecimal invoiceQuantity;
    private BigDecimal itemConvertUnitQuantity;
    private List<UnitDTO> unitList;
    private List<InvOrganizationDTO> listCenter;
    private List<InvOrganizationDTO> listPosition;
    private String itemCode;
    private String itemName;
    private String unitName;
    private String assetCode;
    private String assetName;
    private String segmentValueName;
    private Long accountId;
    private String accountCode;
    private String accountName;
    private String purchaseOrderCode;
    private String purchaseOrderName;
    private BigDecimal subListPrice;
    private BigDecimal subtotal;
    private String convertUnitName;
    private BigDecimal taxRate;
    private Long poRefDetail;
    private Integer grQuantity;
    private Integer irQuantity;
    private BigDecimal irLocalAmount;
    private BigDecimal irBaseAmount;
    private BigDecimal irTaxMount;
    private BigDecimal subListLocalPrice;
    private List<DetailPriceListDTO> detailPriceList;
    private InvOrganizationDTO invOrganization;
    private String description;
    private String itemGroupCode;
    private String commitmentItemCode;
    private String integrationKey;
    private Long budgetTransactionId;

}
