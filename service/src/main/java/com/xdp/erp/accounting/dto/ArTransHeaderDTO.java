package com.xdp.erp.accounting.dto;

import com.xdp.erp.accounting.share.dto.CreateGlTransHeader;
import com.xdp.md.sdk.dto.erp.XDPBaseDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class ArTransHeaderDTO extends XDPBaseDTO {
    private Long id;

    private Long cashflowTypeId;

    private Long customerId;

    private Long termId;

    private Long transactionTypeId;

    private Long documentTypeId;

    private Long exchangeRateId;

    private BigDecimal exchangeRate = BigDecimal.ZERO;

    private Integer postingType;

    private Long taxId;

    private String documentNumber;

    private String deliveryOrderIds;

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

    private String paymentMethodCode;
    
    private BigDecimal discountAmount;

    private BigDecimal paymentAmount;

    private Integer arDocType;

    private Long houseBankId;

    private Long accountBank;

    private Long invoiceFormatId;

    private Boolean isClearing;

    private Long fromCurrencyId;

    private String fromCurrencyCode;

    private Long fiscalYearId;

    private Long clearingHeaderId;

    private Long version;

    private String printFormatNumber;

    private Long printFormatId;

    private List<ArTransDetailsDTO> arTransDetails;

    

    private String processInstanceName;// giải pháp tạm thời

    private String state;
    private String type;
    private String locale;
    private Integer valid;
    private String objectCode;
    private String exchangeRateType;
    private Map<String, Object> workflowConfig;

    public static CreateGlTransHeader toGlTransHeaderDTO(ArTransHeaderDTO request){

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
                .approvedBy(request.getApprovedBy())
                .approvedDate(request.getApprovedDate())
                .moduleId(request.getModuleId())
                .fiscalYearId(request.getFiscalYearId())
                .printFormatNumber(request.getPrintFormatNumber())
                .printFormatId(request.getPrintFormatId())
                
                .state(request.getState())
                .type(request.getType())
                .locale(request.getLocale())
                .valid(request.getValid())
//                .objectCode(request.getObjectCode())
                .exchangeRateType(request.getExchangeRateType())
                .objectId(request.getCustomerId())
                .objectCode("CUSTOMER")
                .build();
    }

}

