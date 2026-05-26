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
public class TaxConfigFormulaDTO {

    private Long id;

    /**
     * BEGINNING_BALANCE / INCURRED_PAYABLE / INCURRED_PAID
     */
    private String columnType;

    /**
     * Chuỗi hiển thị công thức, VD: "[11]+[12]" hoặc "PSNO_DU(112)_LOAI(NộpThuế)"
     */
    private String formulaText;

    private List<TaxConfigFormulaLineDTO> lines;
}
