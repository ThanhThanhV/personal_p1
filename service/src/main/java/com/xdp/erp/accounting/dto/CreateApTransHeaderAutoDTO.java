package com.xdp.erp.accounting.dto;

import com.xdp.erp.md.share.dto.VendorDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.util.Date;

@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class CreateApTransHeaderAutoDTO extends ApTransHeaderDTO{
    private Boolean isEmployee;
    private VendorDTO vendorDTO;
    private Long vendorGroupId;

    private Date docDate;
    private Date postingDate;
    private Integer paymentMethod;
    private BigDecimal baseAmount;
    private String description;
    private Long documentTypeId;
    private Long transactionTypeId;
    private String currency;
    private Long moduleId;
    private Long funcType;
}
