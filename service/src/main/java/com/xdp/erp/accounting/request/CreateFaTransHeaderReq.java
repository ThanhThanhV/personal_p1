package com.xdp.erp.accounting.request;

import com.xdp.erp.accounting.dto.FaTransDetailsDTO;
import com.xdp.erp.accounting.dto.FaTransHeaderDTO;
import com.xdp.erp.accounting.model.AssetDeprHeader;
import com.xdp.erp.md.share.utils.Constants;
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
public class CreateFaTransHeaderReq {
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
    private Date docDate;
    private Date postingDate;
    private Long sobId;
    private Long transactionTypeId;
    private Integer funcType;
    private Long documentTypeId;
    private Long assetId;
    private Long assetGroupId;
    private Long newAssetGroupId;
    private Long salePersonId;
    private String approvedBy;
    private Date approvedDate;
    private Long fiscalYearId;
    private Long invoiceFormatId;
    private Integer cancelStatus;
    private Date startDeprDate;
    private Boolean positive;
    private BigDecimal debitAmount;

    private FaTransHeaderDTO  faTransHeaderDTO;
    private List<FaTransDetailsDTO> items;

    public static CreateFaTransHeader ofAssetDeprHeader(String uid, AssetDeprHeader request, Long currencyId){

        return CreateFaTransHeader.builder()
//                .assetId(assetId)
//                .transactionTypeId(request.getTransactionTypeId())
                .documentTypeId(request.getDocumentTypeId())
                .currencyId(currencyId)
                .exchangeRate(BigDecimal.valueOf(1))
                .description(request.getDescription())
                .documentNumber(request.getDocumentNumber())
//                .referenceDocument(request.getReferenceDocument())
                .docDate(request.getDocDate())
                .postingDate(request.getPostingDate())
                .sobId(request.getSobId())
                .periodId(request.getPeriodId())
                .transactionStage(Constants.TRANSACTION_HEADER_STATUS.approved.v())
//                .salePersonId(request.getSalePersonId())
//                .postingType(request.getPostingType())
                .approvedBy(uid)
                .approvedDate(new Date())
                .moduleId(Constants.MODULE_ID.FA.v())
                .fiscalYearId(request.getFiscalYearId())
                .funcType(null)
                .cancelStatus(Constants.CANCEL_STATUS_NORMAL)
                .build();
    }
}
