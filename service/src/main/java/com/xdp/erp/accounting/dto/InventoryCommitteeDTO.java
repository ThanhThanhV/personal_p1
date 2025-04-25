package com.xdp.erp.accounting.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class InventoryCommitteeDTO {
    private Long id;

    private String name;
    private String position;
    private String representative;
    private String role;
    private Long inventoryId;
    private String application;

}
