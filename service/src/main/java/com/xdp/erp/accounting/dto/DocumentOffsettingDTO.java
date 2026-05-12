package com.xdp.erp.accounting.dto;


import com.xdp.erp.accounting.share.dto.GlTransDetailsDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.time.Instant;
import java.util.List;

@AllArgsConstructor
@NoArgsConstructor
@Data
public class DocumentOffsettingDTO {
    private Long transHeaderId;
    private String documentNumber;
    private Long fiscalYearId;
    private Long documentTypeId;
    private Instant postingDate;

    private Long periodId;
    private String createdBy;

    private String updateBy;

    private String description;

    private Integer statusOffsetting = 0;

    private Long exchangeRateId;

    private Long currencyId;

    private List<GlTransDetailsDTO> transDetailsDTOList;

    private List<OffsettingAccountItemDTO> offsettingAccountItemDTOS;

    private Instant createdDate;

    private Instant updateDate;

    private Integer cancelStatus;

    private String editFromDocNumber;

    private String cancelFromDocNumber;

    public DocumentOffsettingDTO(Long transHeaderId, String documentNumber, Long fiscalYearId,
                                 Long documentTypeId, Instant postingDate, Long periodId,
                                 String description, Long exchangeRateId, Long currencyId,
                                 String updateBy, Instant updateDate, String createdBy, Instant createdDate) {
        this.transHeaderId = transHeaderId;
        this.documentNumber = documentNumber;
        this.fiscalYearId = fiscalYearId;
        this.documentTypeId = documentTypeId;
        this.postingDate = postingDate;
        this.periodId = periodId;
        this.createdBy = createdBy;
        this.description = description;
        this.exchangeRateId = exchangeRateId;
        this.currencyId = currencyId;
        this.updateBy = updateBy;
        this.updateDate = updateDate;
        this.createdDate = createdDate;
    }

    public DocumentOffsettingDTO(Long transHeaderId, String documentNumber, Long fiscalYearId,
                                 Long documentTypeId, Instant postingDate, Long periodId,
                                 String description, Long exchangeRateId, Long currencyId,
                                 String updateBy, Instant updateDate, String createdBy, Instant createdDate,
                                 Integer cancelStatus, String editFromDocNumber, String cancelFromDocNumber) {
        this.transHeaderId = transHeaderId;
        this.documentNumber = documentNumber;
        this.fiscalYearId = fiscalYearId;
        this.documentTypeId = documentTypeId;
        this.postingDate = postingDate;
        this.periodId = periodId;
        this.createdBy = createdBy;
        this.description = description;
        this.exchangeRateId = exchangeRateId;
        this.currencyId = currencyId;
        this.updateBy = updateBy;
        this.updateDate = updateDate;
        this.createdDate = createdDate;
        this.cancelStatus = cancelStatus;
        this.editFromDocNumber = editFromDocNumber;
        this.cancelFromDocNumber = cancelFromDocNumber;
    }

    public DocumentOffsettingDTO(Long transHeaderId, String documentNumber, Long fiscalYearId, Long documentTypeId,
                                 Instant postingDate, Long periodId, String description, Long exchangeRateId, Long currencyId,
                                 String updateBy, Instant updateDate, String createdBy, Instant createdDate, Integer statusOffsetting) {
        this.transHeaderId = transHeaderId;
        this.documentNumber = documentNumber;
        this.fiscalYearId = fiscalYearId;
        this.documentTypeId = documentTypeId;
        this.postingDate = postingDate;
        this.periodId = periodId;
        this.createdBy = createdBy;
        this.description = description;
        this.exchangeRateId = exchangeRateId;
        this.currencyId = currencyId;
        this.updateBy = updateBy;
        this.updateDate = updateDate;
        this.createdDate = createdDate;
        this.statusOffsetting = statusOffsetting;
    }

}
