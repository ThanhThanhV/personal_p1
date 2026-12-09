package com.xdp.erp.accounting.dto.request;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.Map;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class SaveFinancialNoteRowRequest {
    private String itemKey;
    private String itemCode;
    private String itemName;
    private Map<String, BigDecimal> values;
    private Map<String, String> texts;
}
