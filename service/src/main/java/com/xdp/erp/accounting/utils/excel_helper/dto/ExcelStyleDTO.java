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
public class ExcelStyleDTO {

    String align;

    Integer mergeColumn;

    public ExcelStyleDTO(String align) {
        this.align = align;
    }

    public ExcelStyleDTO(String align, Integer mergeColumn) {
        this.align = align;
        this.mergeColumn = mergeColumn;
    }

}
