package com.xdp.erp.accounting.share.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class OrganizationDTO extends XDPBaseDTO {
    private Long id;
    private String organizationCode;
    private String organizationName;
    private String taxCode;
    private String representative;
    private String address;
    private String telephone;
    private String fax;
    private String description;
    private Long parentId;
    private Long companyCodeId;
    private String organizationPath;
    private Integer category;
    private String representId;
    private String role;
}
