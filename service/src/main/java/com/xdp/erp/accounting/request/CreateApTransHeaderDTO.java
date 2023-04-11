package com.xdp.erp.accounting.request;

import com.xdp.erp.accounting.dto.ApTransDetailDTO;
import com.xdp.erp.md.share.base.XDPBaseDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class CreateApTransHeaderDTO extends XDPBaseDTO {
    private Long id;

    private Long vendorId;

    private Long termId;

    private Long transactionTypeId;

    private Long documentTypeId;

    private Long exchangeRateId;

    private Integer apType;

    private Integer postingType;

    private Long vatTaxId;

    private Long citTaxId;

    private String documentNumber;

    private String referenceDocument;

    private Date docDate;

    private Date postingDate;

    private Long periodId;

    private String description;

    private Date dueDate;

    private Long sobId;

    private Integer transStage;

    private BigDecimal creditAmount;

    private BigDecimal debitAmount;

    private BigDecimal discountAmount;

    private Long moduleId;

    private Boolean taxCal;

    private Long salePersonId;

    private Boolean internalTransaction;

    private Integer internalUnit;

    private Long houseBankId;

    private BigDecimal paymentAmount;

    private Integer paymentMethod;

    private Long salePersonIdReceive;

    private Date baseLineDate;

    private Long approveBy;

    private Date approveDate;

    private Long invoiceId;

    private List<ApTransDetailDTO> items;

    private String invoiceNo;

    private String invoiceSign;

    private String invoiceFormat;
}
