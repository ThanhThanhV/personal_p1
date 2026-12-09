package com.xdp.erp.accounting.dto.Report;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class FinancialNoteTabRowDTO {
    private String itemKey;
    private String itemCode;
    private String itemName;
    private String itemType;
    private Integer sortOrder;
    private Boolean bold;
    private Boolean italic;
    private Boolean hidden;
    private String tabCode;
    private Map<String, BigDecimal> values;
    private Map<String, String> texts;
    private Map<String, List<FinancialNoteSyntheticLineDTO>> syntheticFormulas;
}
