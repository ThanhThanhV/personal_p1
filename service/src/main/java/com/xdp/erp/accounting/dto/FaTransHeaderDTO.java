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
@AllArgsConstructor
@NoArgsConstructor
public class FaTransHeaderDTO extends XDPBaseDTO {

    private Long id;
    private Long periodId;
    private Long currencyId;
    private BigDecimal exchangeRate;
    private Integer transactionStage;
    private Long moduleId;
    private String description;
    private String documentNumber;
    private String referenceDocument;
    private Integer postingType;
    private Long editFromId;
    private Instant docDate;
    private Instant postingDate;
    private Long sobId;
    private Long transactionTypeId;
    private Integer funcType;
    private Long documentTypeId;
    private Long assetId;
    private Long assetGroupId;
    private Long newAssetGroupId;
    private Long salePersonId;
    private String approvedBy;
    private Instant approvedDate;
    private Long fiscalYearId;
    private Long invoiceFormatId;
    private Integer cancelStatus;
    private Long cancelFromId;
    private Instant startDeprDate;
    private Boolean positive;
    private BigDecimal debitAmount;
    private String printFormatNumber;
    private Long idFrom;
    private String application;
    private String refExportEtc;
    private BigDecimal transactionAmount;
    private Long assetJoinId;
    
    private String state;
    private String type;
    private String locale;
    private String adjustType;
    private String exchangeRateType;

    private Map<String, Object> workflowConfig;
    public static CreateGlTransHeader toGlTransHeaderDTO(FaTransHeaderDTO request){

        return CreateGlTransHeader.builder()
                .transactionTypeId(request.getTransactionTypeId())
                .documentTypeId(request.getDocumentTypeId())
                .currencyId(request.getCurrencyId())
                .exchangeRate(request.getExchangeRate())
                .description(request.getDescription())
                .documentNumber(request.getDocumentNumber())
                .referenceDocument(request.getReferenceDocument())
                .docDate(request.getDocDate())
                .postingDate(request.getPostingDate())
                .sobId(request.getSobId())
                .periodId(request.getPeriodId())
                .transactionStage(request.getTransactionStage())
                .salePersonId(request.getSalePersonId())
                .postingType(request.getPostingType())
                .approvedBy(request.getApprovedBy())
                .approvedDate(request.getApprovedDate())
                .moduleId(request.getModuleId())
                .fiscalYearId(request.getFiscalYearId())
                .funcType(request.getFuncType())
                .printFormatNumber(request.getPrintFormatNumber())
                .application(request.getApplication())
                .build();
    }
}

