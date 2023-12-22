package com.xdp.erp.accounting.request;

import com.xdp.erp.accounting.dto.AssetDeprHeaderDTO;
import com.xdp.erp.accounting.dto.FaTransDetailsDTO;
import com.xdp.erp.accounting.dto.FaTransHeaderDTO;
import com.xdp.erp.accounting.model.AssetDeprHeader;
import com.xdp.erp.accounting.request.oldMd.CreateGlTransHeader;
import com.xdp.erp.md.share.utils.Constants;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.apache.bcel.classfile.ConstantString;

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class CreateFaTransHeader extends FaTransHeaderDTO {

    private List<FaTransDetailsDTO> items;
    private Boolean positive;
    public static CreateFaTransHeader ofAssetDeprHeader(String uid, AssetDeprHeader request, Long assetId, Long currencyId){

        return CreateFaTransHeader.builder()
                .assetId(assetId)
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

