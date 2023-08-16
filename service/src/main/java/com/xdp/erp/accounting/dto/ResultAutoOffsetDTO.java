package com.xdp.erp.accounting.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Date;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class ResultAutoOffsetDTO {
    private String documentNumber;
    private Long documentTypeId;
    private Long periodId;
    private Long fiscalYearId;
    private Date postingDate;
    private String createdBy;
    private int offsetStatus;
    private String note;
}
