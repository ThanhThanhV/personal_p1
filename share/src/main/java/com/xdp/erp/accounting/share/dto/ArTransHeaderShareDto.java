package com.xdp.erp.accounting.share.dto;

import com.xdp.erp.accounting.share.base.XDPBaseDTO;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@Builder
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
public class ArTransHeaderShareDto extends XDPBaseDTO {
    private Long id;

    private Long cashflowTypeId;

    private Long customerId;

    private Long termId;

    private Long transactionTypeId;

    private Long documentTypeId;

    private Long exchangeRateId;

    private BigDecimal exchangeRate;

    private Integer postingType;

    private Long taxId;

    private String documentNumber;

    private String deliveryOrderIds;

    private String billId;

    private String referenceDocument;

    private Integer cancelStatus;

    private String rootDocumentNumber;

    private Instant docDate;

    private Instant postingDate;

    private Instant baseLineDate;

    private Long periodId;


    private String description;


    private Instant dueDate;


    private Long sobId;


    private Integer transStage;


    private BigDecimal debitAmount;


    private BigDecimal creditAmount;


    private Long organizationId;


    private Long moduleId;


    private Integer taxCal; //tu dong tinh thue


    private Long salePersonId;


    private Integer internalTransaction;


    private Long internalUnit;

    private String approvedBy;

    private Instant approvedDate;

    private Long salePersonIdReceive;

    private Long paymentMethod;


    private BigDecimal discountAmount;


    private BigDecimal paymentAmount;


    private Integer arDocType;


    private Long houseBankId;

    private Long invoiceFormatId;

    private Boolean isClearing;

    private Long fromCurrencyId;

    private Long fiscalYearId;

    private Long clearingHeaderId;

    private Long version;

    private String printFormatNumber;

    private Long printFormatId;

    private List<ArTransDetailShareDto> details;

    // invoice
    private String invoiceNo;

    private String invoiceSign;

    private String invoiceFormat;

    private String invoiceNumber;

    private String url;

    private Instant invoiceDate;

    private Long partnerIssueId;

    private Boolean createInvoice;
}
