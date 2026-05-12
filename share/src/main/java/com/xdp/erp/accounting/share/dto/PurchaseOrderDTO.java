package com.xdp.erp.accounting.share.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@Data
@SuperBuilder
@NoArgsConstructor
//@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@EqualsAndHashCode(callSuper = true)
public class PurchaseOrderDTO extends XDPBaseDTO {
    private Long id;
    private Long companyCodeId;
    private String purchaseOrderCode;
    private String purchaseOrderName;
    private Long documentTypeId;
    private Integer objectType;
    //    private Long refId;
    private Long orderTypeId;
    private Integer purchaseOrderStageId;
    private Instant orderDate;
    private Instant documentDate;
    private Long vendorId;
    private Long termId;
    private Instant pricingDate;
    private Long currencyId;
    private BigDecimal exchangeRate;
    private Long requesterId;
    private Long organizationId;
    private Long responsibleId;
    private String description;
    private BigDecimal localTotalPrice;
    private BigDecimal transactionTotalPrice;
    private Long processInstanceId;
    private Integer statusProcessId;
    private String state;
    private List<PurchaseOrderDetailDTO> items;

    private String requesterName;
    private String responsibleName;
    private String currencyName;
    private List<DetailPriceListDTO> detailPriceList;
    private BigDecimal invoiceAmount;
    private BigDecimal paidAmount;
    private Long poRef;
    private Boolean isReturn;

    //fm
    private String requestUnitCode;
    private Long budgetSpendingId;

}
