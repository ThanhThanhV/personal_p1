package com.xdp.erp.accounting.dto;

import com.xdp.md.sdk.dto.erp.XDPBaseDTO;
import com.xdp.md.sdk.dto.erp.AssetDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class FaDocumentDTO extends XDPBaseDTO {

    private Long id;
    private Long periodId;
    private Long currencyId;
    private BigDecimal exchangeRate;
    private Integer transactionStage;
    private Long moduleId;
    private String description;
    private String documentNumber;
    private String referenceDocument;
    private BigDecimal originalCreditAmount;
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
    private Instant startDeprDate;
    private Long assetDeprHeaderId;
    private String printFormatNumber;
    private Long cancelFromId;
    private String documentCancel;
    private List<AssetDTO> assets;

    public static FaDocumentDTO toDTOFromApTrans(FaTransHeaderDTO request){
        return FaDocumentDTO.builder()

                .createBy(request.getCreateBy())
                .createDate(request.getCreateDate())
                .updateBy(request.getUpdateBy())
                .modifiedDate(request.getModifiedDate())
                .status(request.getStatus())

                .id(request.getId())
                .periodId(request.getPeriodId())
                .currencyId(request.getCurrencyId())
                .exchangeRate(request.getExchangeRate())
                .transactionStage(request.getTransactionStage())
                .moduleId(request.getModuleId())
                .description(request.getDescription())
                .documentNumber(request.getDocumentNumber())
                .referenceDocument(request.getReferenceDocument())
                .postingType(request.getPostingType())
                .editFromId(request.getEditFromId())
                .docDate(request.getDocDate())
                .postingDate(request.getPostingDate())
                .sobId(request.getSobId())
                .transactionTypeId(request.getTransactionTypeId())
                .funcType(request.getFuncType())
                .documentTypeId(request.getDocumentTypeId())
                .assetId(request.getAssetId())
                .assetGroupId(request.getAssetGroupId())
                .newAssetGroupId(request.getNewAssetGroupId())
                .salePersonId(request.getSalePersonId())
                .approvedBy(request.getApprovedBy())
                .approvedDate(request.getApprovedDate())
                .fiscalYearId(request.getFiscalYearId())
                .cancelStatus(request.getCancelStatus())
                .startDeprDate(request.getStartDeprDate())
                .printFormatNumber(request.getPrintFormatNumber())
                .cancelFromId(request.getCancelFromId())
                .build();
    }
}
