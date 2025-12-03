package com.xdp.erp.accounting.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.erp.md.share.base.XDPBaseDTO;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;

@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = false)
@JsonIgnoreProperties(ignoreUnknown = true)
public class CustomerDTO extends XDPBaseDTO {
    private Long id;
    private Long companyId;
    private String accountName;
    private Long accountTypeId;
    private String accountPhone;
    private String accountEmail;
    private String genderCode;
    private Long industryId;
    private String accountDescription;
    private Long parentAccountId;
    private Long ownerEmployeeId;
    private Integer isActive;
    private String accountCode;
    private Long sequence;
    private String accountPhoneSecond;
    private String accountUUID;
    private BigDecimal accountBalance;
    private String accountShortName;
    private Date birthDay;
    private Date foundationDate;
    private String fax;
    private String website;
    private String identificationNumber;
    private String taxCode;
    private String customerGroupId;
    private String countryCode;
    private String accountAddress;
    private String nationalityCodes;
    private String regionCode;
    private String provinceCode;
    private List<String> fieldErrors;
    private List<String> errorMessage;
    private Boolean isPersonal;
    private String originalCompanyId;
    private BigDecimal creditLimit;
    private Integer creditLine;
    private BigDecimal creditExposure;
}