package com.xdp.erp.accounting.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.time.Instant;
import java.util.List;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class InventoryDTO {
    private Long id;

    private String name;
    private Instant inventoryPeriod;
    private List<InventoryDetailDTO> inventoryDetailList;
    private List<InventoryCommitteeDTO> inventoryCommitteeList;

    private Instant createDate;

    private Instant modifiedDate;

    private Long version;

    private Integer status;

    private Long companyId;
    private String createBy;
    private String updateBy;
    private String application;
}
