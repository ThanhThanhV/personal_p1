package com.xdp.erp.accounting.dto;

import com.xdp.erp.accounting.share.dto.CreateGlTransHeader;
import com.xdp.md.sdk.dto.erp.XDPBaseDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;

@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class ApTransHeaderDTO extends XDPBaseDTO {

    private Long id;

    private Long cashflowTypeId;

    private Integer poType;

    private Long assetId;

    private Long vendorId;

    private Long vendorPoId;

    private Long termId;

    private Long transactionTypeId;

    private Long documentTypeId;

    private Long exchangeRateId;

    private BigDecimal exchangeRate = BigDecimal.ZERO;

    private Integer apType;

    private Integer postingType;

    private Long vatTaxId;

    private Long citTaxId;

    private String documentNumber;

    private String purchaseOrderIds;

    private String referenceDocument;

    private Integer cancelStatus;

    private String rootDocumentNumber;

    private Instant docDate;

    private Instant postingDate;

    private Long periodId;

    private String description;

    private Instant dueDate;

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

    private Long accountBank;

    private BigDecimal paymentAmount;

    private Long paymentMethod;

    private Long salePersonIdReceive;

    private Instant baseLineDate;

    private String approveBy;

    private Instant approveDate;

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

    private Long version;

    private Boolean isOrderCost;

    private String printFormatNumber;

    private Long printFormatId;

    

    private String processInstanceName;// giải pháp tạm thời

    private String state;
    private String type;
    private String locale;
    private Integer valid;
    private String objectCode;
    private String exchangeRateType;

    private Map<String, Object> workflowConfig;

    public static CreateGlTransHeader toGlTransHeaderDTO(ApTransHeaderDTO request) {
        return CreateGlTransHeader.builder()
                .cashflowTypeId(request.getCashflowTypeId())
                .transactionTypeId(request.getTransactionTypeId())
                .documentTypeId(request.getDocumentTypeId())
                .exchangeRateId(request.getExchangeRateId())
                .currencyId(request.getFromCurrencyId())
                .exchangeRate(request.getExchangeRate())
                .description(request.getDescription())
                .documentNumber(request.getDocumentNumber())
                .referenceDocument(request.getReferenceDocument())
                .docDate(request.getDocDate())
                .postingDate(request.getPostingDate())
                .sobId(request.getSobId())
                .periodId(request.getPeriodId())
                .transactionStage(request.getTransStage())
                .salePersonId(request.getSalePersonId())
                .postingType(request.getPostingType())
                .approvedBy(request.getApproveBy())
                .approvedDate(request.getApproveDate())
                .moduleId(request.getModuleId())
                .fiscalYearId(request.getFiscalYearId())
                .printFormatNumber(request.getPrintFormatNumber())
                .printFormatId(request.getPrintFormatId())
                
                .state(request.getState())
                .type(request.getType())
                .valid(request.getValid())
//                .objectCode(request.getObjectCode())
                .locale(request.getLocale())
                .exchangeRateType(request.getExchangeRateType())
                .objectId(request.getVendorId())
                .objectCode("VENDOR")
                .build();
    }
}
