package com.xdp.erp.accounting.utils.excel_helper.dto;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.FieldDefaults;

@Setter
@Getter
@NoArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ExcelRowDTO {

    String code;

    ExcelStyleDTO excelStyleDTO;

    public ExcelRowDTO(String code, ExcelStyleDTO excelStyleDTO) {
        this.code = code;
        this.excelStyleDTO = excelStyleDTO;
    }

}
