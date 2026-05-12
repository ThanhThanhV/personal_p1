package com.xdp.erp.accounting.request;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.xdp.erp.accounting.dto.FaTransDetailsDTO;
import com.xdp.erp.accounting.dto.FaTransHeaderDTO;
import jakarta.persistence.Temporal;
import jakarta.persistence.TemporalType;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@Setter
@Getter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class FaTransHeaderBatch {
    Long id;
    Long periodId;
    Long currencyId;
    BigDecimal exchangeRate;
    Integer transactionStage;
    Long moduleId;
    String description;
    String documentNumber;
    String referenceDocument;
    Integer postingType;
    Long editFromId;
    @Temporal(TemporalType.TIMESTAMP)
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ssZ", timezone = "Asia/Ho_Chi_Minh")
    Instant docDate;
    @Temporal(TemporalType.TIMESTAMP)
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ssZ", timezone = "Asia/Ho_Chi_Minh")
    Instant postingDate;
    Long sobId;
    Long transactionTypeId;
    Integer funcType;
    Long documentTypeId;
    Long assetId;
    Long assetGroupId;
    Long newAssetGroupId;
    Long salePersonId;
    String approvedBy;
    @Temporal(TemporalType.TIMESTAMP)
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ssZ", timezone = "Asia/Ho_Chi_Minh")
    Instant approvedDate;
    Long fiscalYearId;
    Long invoiceFormatId;
    Integer cancelStatus;
    Long cancelFromId;
    @Temporal(TemporalType.TIMESTAMP)
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ssZ", timezone = "Asia/Ho_Chi_Minh")
    Instant startDeprDate;
    Boolean positive;
    BigDecimal debitAmount;
    String printFormatNumber;
    Long idFrom;
    String application;
    String refExportEtc;
    BigDecimal transactionAmount;
    Long assetJoinId;
    Integer adjustType;
    List<FaTransDetailsDTO> items;

    public FaTransHeaderDTO toDTO() {
        return FaTransHeaderDTO.builder()
                .id(id)
                .periodId(periodId)
                .currencyId(currencyId)
                .exchangeRate(exchangeRate)
                .transactionStage(transactionStage)
                .moduleId(moduleId)
                .description(description)
                .documentNumber(documentNumber)
                .referenceDocument(referenceDocument)
                .postingType(postingType)
                .editFromId(editFromId)
                .docDate(docDate)
                .postingDate(postingDate)
                .sobId(sobId)
                .transactionTypeId(transactionTypeId)
                .funcType(funcType)
                .documentTypeId(documentTypeId)
                .assetId(assetId)
                .assetGroupId(assetGroupId)
                .newAssetGroupId(newAssetGroupId)
                .salePersonId(salePersonId)
                .approvedBy(approvedBy)
                .approvedDate(approvedDate)
                .fiscalYearId(fiscalYearId)
                .invoiceFormatId(invoiceFormatId)
                .cancelStatus(cancelStatus)
                .cancelFromId(cancelFromId)
                .startDeprDate(startDeprDate)
                .positive(positive)
                .debitAmount(debitAmount)
                .printFormatNumber(printFormatNumber)
                .idFrom(idFrom)
                .application(application)
                .refExportEtc(refExportEtc)
                .transactionAmount(transactionAmount)
                .assetJoinId(assetJoinId)
                .build();
    }
}
