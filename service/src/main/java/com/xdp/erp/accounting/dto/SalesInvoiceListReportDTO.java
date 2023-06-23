package com.xdp.erp.accounting.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.util.Date;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class SalesInvoiceListReportDTO {

    private Integer level;

    private String invoiceNumber;

    private Date invoiceDate;

    private String salesPersonName;

    private String salesPersonTaxCode;

    private BigDecimal revenueNonTax = BigDecimal.ZERO;

    private BigDecimal gtgtHaveDeducted = BigDecimal.ZERO;

    private String noted;

    private Integer taxCategoryId;

}
