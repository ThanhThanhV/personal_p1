package com.xdp.erp.accounting.dto;

import com.xdp.erp.accounting.dto.oldMd.GlTransDetailsDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Date;
import java.util.List;

@AllArgsConstructor
@NoArgsConstructor
@Data
public class DocumentOffsettingDTO {
    private Long transHeaderId;
    private String documentNumber;
    private Long fiscalYearId;
    private Long documentTypeId;
    private Date postingDate;

    private Long periodId;
    private String createdBy;

    private String updateBy;

    private String description;

    private Integer statusOffsetting = 0;

    private Long exchangeRateId;

    private Long fromCurrencyId;

    private List<GlTransDetailsDTO> transDetailsDTOList;

    private List<OffsettingAccountItemDTO> offsettingAccountItemDTOS;

    private Date createdDate;

    private Date updateDate;
    public DocumentOffsettingDTO(Long transHeaderId, String documentNumber, Long fiscalYearId,
                                 Long documentTypeId, Date postingDate, Long periodId,
                                 String description, Long exchangeRateId, Long fromCurrencyId,
                                 String updateBy, Date updateDate, String createdBy, Date createdDate) {
        this.transHeaderId = transHeaderId;
        this.documentNumber = documentNumber;
        this.fiscalYearId = fiscalYearId;
        this.documentTypeId = documentTypeId;
        this.postingDate = postingDate;
        this.periodId = periodId;
        this.createdBy = createdBy;
        this.description = description;
        this.exchangeRateId = exchangeRateId;
        this.fromCurrencyId = fromCurrencyId;
        this.updateBy = updateBy;
        this.updateDate = updateDate;
        this.createdDate = createdDate;
    }
}
