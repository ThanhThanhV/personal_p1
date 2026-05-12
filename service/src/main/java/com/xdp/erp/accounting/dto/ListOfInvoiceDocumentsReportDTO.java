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
public class ListOfInvoiceDocumentsReportDTO {

    private Integer level;

    private Long apTransHeaderId;

    private Long transHeaderId;

    private String documentNumber;

    private String invoiceNumber;

    private Instant invoiceDate;

    private Long vendorId;

    private String salesPersonName;

    private String salesPersonTaxCode;

    private BigDecimal revenueNonTax = BigDecimal.ZERO;

    private BigDecimal gtgtHaveDeducted = BigDecimal.ZERO;

    private BigDecimal totalAmount = BigDecimal.ZERO;

    private String address;

    private String noted;

    private Integer taxCategoryId;

    private String taxName;

    private Long taxId;

    private String taxCode;

    private String invoiceFormat;

    private String invoiceSign;

    private BigDecimal taxRate;

    private Integer apDocType;

}
