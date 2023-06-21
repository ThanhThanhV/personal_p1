package com.xdp.erp.accounting.dto;

import com.xdp.erp.md.share.dto.GlTransDetailsDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Date;
import java.util.List;

@AllArgsConstructor
@NoArgsConstructor
@Data
public class DocumentOffsettingDTO {
    private Long offsettingId;
    private Long transHeaderId;
    private String documentNumber;
    private Long fiscalYearId;
    private Long documentTypeId;
    private Date postingDate;

    private Long periodId;
    private String createdBy;

    private String description;

    private Integer statusOffsetting = 0;

    private Long exchangeRateId;

    private List<GlTransDetailsDTO> transDetailsDTOList;

    private List<OffsettingAccountItemDTO> offsettingAccountItemDTOS;

    public DocumentOffsettingDTO(Long offsettingId, Long transHeaderId, String documentNumber, Long fiscalYearId,
                                 Long documentTypeId, Date postingDate, Long periodId, String createdBy,
                                 String description, Integer statusOffsetting, Long exchangeRateId) {
        this.offsettingId = offsettingId;
        this.transHeaderId = transHeaderId;
        this.documentNumber = documentNumber;
        this.fiscalYearId = fiscalYearId;
        this.documentTypeId = documentTypeId;
        this.postingDate = postingDate;
        this.periodId = periodId;
        this.createdBy = createdBy;
        this.description = description;
        this.statusOffsetting = statusOffsetting;
        this.exchangeRateId = exchangeRateId;
    }
}
