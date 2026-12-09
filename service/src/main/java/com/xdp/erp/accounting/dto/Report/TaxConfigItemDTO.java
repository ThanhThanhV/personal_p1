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
public class TaxConfigItemDTO {

    private Long id;

    private String itemCode;

    private String itemName;

    /**
     * TONG_HOP / CHI_TIET
     */
    private String itemType;

    private Integer sortOrder;

    private Boolean bold;

    private Boolean italic;

    private Boolean hidden;

    private Boolean formulaModified;

    private String disclosure;

    private String tabCode;

    private String content;


    /**
     * Tối đa 3 phần tử: BEGINNING_BALANCE, INCURRED_PAYABLE, INCURRED_PAID
     */
    private List<TaxConfigFormulaDTO> formulas;
}
