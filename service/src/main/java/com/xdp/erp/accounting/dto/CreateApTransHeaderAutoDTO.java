package com.xdp.erp.accounting.dto;

import com.xdp.erp.accounting.share.dto.VendorDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class CreateApTransHeaderAutoDTO extends ApTransHeaderDTO{
    private Boolean isEmployee;
    private VendorDTO vendorDTO;
    private Long vendorGroupId;

    private Instant docDate;
    private Instant postingDate;
    private Long paymentMethod;
    private BigDecimal baseAmount;
    private String description;
    private Long documentTypeId;
    private Long transactionTypeId;
    private String currency;
    private Long moduleId;
    private Long funcType;
}
