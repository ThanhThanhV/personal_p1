package com.xdp.erp.accounting.share.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class ItemGroupDTO extends XDPBaseDTO {
    private Long id;
    private String itemGroupCode;
    private String itemGroupName;
    private Long itemTypeId;
    private Integer itemLevel;
    private Long parentId;
    private String description;
}

