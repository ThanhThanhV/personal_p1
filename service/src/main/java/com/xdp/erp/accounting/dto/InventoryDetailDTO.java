package com.xdp.erp.accounting.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class InventoryDetailDTO {
    private Long id;

    private Long assetId;
    //tu assetId
    // dien Ma tai san
    // dien bo phan su dung
    // so luong
    // organizationId;  bo phan su dung
    private Long assetAccountId;
    //Theo kiem ke
    private BigDecimal quantityInventory;
    private BigDecimal initialValueInventory;
    private BigDecimal currentValueInventory;
    //Chenh lech
    private BigDecimal quantityDifference;
    private BigDecimal initialValueDifference;
    private BigDecimal currentValueDifference;
    private String note;
    private Long inventoryId;
    private Long organizationId;        //Bo phan su dung
    private Long companyCodeId;             //Don vi kinh doanh
    private Long managermentId;
    private String application;

}
