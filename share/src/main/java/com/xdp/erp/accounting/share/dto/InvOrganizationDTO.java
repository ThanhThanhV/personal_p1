package com.xdp.erp.accounting.share.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
@JsonIgnoreProperties(ignoreUnknown = true)
public class InvOrganizationDTO extends XDPBaseDTO {

    Long id;

    String invOrganizationCode;

    String invOrganizationName;

    Integer type;

    Long parentId;

    Long positionId;

    Long centerId;

    String managerId;

    Long companyCodeId;

//    Integer isInvManagement;

    Integer isPriceManagement;

}

