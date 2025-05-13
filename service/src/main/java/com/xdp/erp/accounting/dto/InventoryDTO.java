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
public class InventoryDTO {
    private Long id;

    private String name;
    private Date inventoryPeriod;
    private List<InventoryDetailDTO> inventoryDetailList;
    private List<InventoryCommitteeDTO> inventoryCommitteeList;

    private Date createDate;

    private Date modifiedDate;

    private Long version;

    private Integer status;

    private Long companyId;
    private String createBy;
    private String updateBy;
    private String application;
}
