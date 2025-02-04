package com.xdp.erp.accounting.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.util.Date;
import java.util.List;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class InventoryDetailsFilterDTO {

    private List<Long> organizationId;        //Bo phan su dung
    private List<Long> companyCodeId;             //Don vi kinh doanh
    private List<Long> managermentId;         //Bo phan quan ly
    private Date inventoryPeriod;           //ky
    private String query;                   //ten
}
