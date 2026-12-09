package com.xdp.erp.accounting.dto.Report;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class FinancialNoteTabResponseDTO {
    private String reportCode;
    private Long fiscalYearId;
    private Long sobId;
    private String tabCode;
    private Boolean hasSavedData;
    private List<FinancialNoteTabRowDTO> rows;
}
