package com.xdp.erp.accounting.dto;

import com.xdp.erp.md.share.base.XDPBaseDTO;
import com.xdp.erp.md.share.dto.GlTransHeaderDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import javax.persistence.Column;
import java.math.BigDecimal;
import java.util.Date;

@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class ApTransHeaderDTO extends XDPBaseDTO {

    private Long id;

    private Long vendorId;

    private Long termId;

    private Long transactionTypeId;

    private Long documentTypeId;

    private Long exchangeRateId;

    private BigDecimal exchangeRate;

    private Integer apType;

    private Integer postingType;

    private Long vatTaxId;

    private Long citTaxId;

    private String documentNumber;

    private String referenceDocument;

    private Integer cancelStatus;

    private String rootDocumentNumber;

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

    private Long internalUnit;

    private Long houseBankId;

    private String accountBank;

    private BigDecimal paymentAmount;

    private Integer paymentMethod;

    private Long salePersonIdReceive;

    private Date baseLineDate;

    private String approveBy;

    private Date approveDate;

    private Long invoiceId;

    private Long invoiceFormatId;

    private Integer apDocType;

    private Boolean isClearing;

    private Boolean isPaymentBlock;

    private Long partnerIssueId;

    private Integer taxCategory;

    private Long fromCurrencyId;

    private Long fiscalYearId;

    private Long clearingHeaderId;

    public static GlTransHeaderDTO toGlTransHeaderDTO(ApTransHeaderDTO request) {
        return GlTransHeaderDTO.builder()
                .transactionTypeId(request.getTransactionTypeId())
                .exchangeRateId(request.getExchangeRateId())
                .documentTypeId(request.getDocumentTypeId())
                .referenceDocument(request.getReferenceDocument())
                .description(request.getDescription())
                .docDate(request.getDocDate())
                .postingDate(request.getPostingDate())
                .periodId(request.getPeriodId())
                .transactionStage(request.getTransStage())
                .salePersonId(request.getSalePersonId())
                .sobId(request.getSobId())
                .postingType(request.getPostingType())
//                .approvedBy(request.getApproveBy())
                .approvedDate(request.getApproveDate())
                .documentNumber(request.getDocumentNumber())
                .moduleId(request.getModuleId())
                .fromCurrencyId(request.getFromCurrencyId())
                .fiscalYearId(request.getFiscalYearId())
                .build();
    }
}
