package com.xdp.erp.accounting.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class SalesInvoiceListReportDTO {

    private Integer level;

    private Long arTransHeaderId;

    private Long transHeaderId;

    private String documentNumber;

    private Long customerId;

    private String invoiceNumber;

    private String invoiceFormat;

    private String invoiceSign;

    private Instant invoiceDate;

    private String salesPersonName;

    private String salesPersonTaxCode;

    private BigDecimal revenueNonTax = BigDecimal.ZERO;

    private BigDecimal gtgtHaveDeducted = BigDecimal.ZERO;

    private BigDecimal totalAmount = BigDecimal.ZERO;

    private String address;

    private String noted;

    private Long taxId;

    private String taxCode;

    private String taxName;

    private BigDecimal TaxRate;

    private Integer arDocType;

}
