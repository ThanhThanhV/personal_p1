package com.xdp.erp.accounting.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class ArCustomerDTO {
    private Long customerId;
    private String customerCode;
    private String customerName;
    private String taxCode;
    private String address1;
    private String address2;
    private String contactName;
    private String contactPhone;
    private String contactEmail;
    private BigDecimal downPayment = BigDecimal.ZERO;
    private BigDecimal dept = BigDecimal.ZERO;
    private BigDecimal deptRemain = BigDecimal.ZERO;
}
