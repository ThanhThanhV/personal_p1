package com.xdp.erp.accounting.dto.request;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class SaveFinancialNoteTabRequest {
    private Long fiscalYearId;
    private Long sobId;
    private String tabCode;
    private List<SaveFinancialNoteRowRequest> rows;
}
