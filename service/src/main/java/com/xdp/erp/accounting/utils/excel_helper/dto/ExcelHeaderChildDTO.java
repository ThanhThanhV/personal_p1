package com.xdp.erp.accounting.utils.excel_helper.dto;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.FieldDefaults;

import java.util.Map;

@Setter
@Getter
@NoArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ExcelHeaderChildDTO {

    String key;

    String locate;

    Map<String, Object> styleAlign;

    String typeValue;

    int orderNo;

    public ExcelHeaderChildDTO(String key, String locate) {
        this.key = key;
        this.locate = locate;
    }

    public ExcelHeaderChildDTO(String key, String locate, Map<String, Object> styleAlign) {
        this.key = key;
        this.locate = locate;
        this.styleAlign = styleAlign;
    }

    public ExcelHeaderChildDTO(String key, String locate, Map<String, Object> styleAlign, String typeValue) {
        this.key = key;
        this.locate = locate;
        this.styleAlign = styleAlign;
        this.typeValue = typeValue;
    }

    public ExcelHeaderChildDTO(String key, String locate, Map<String, Object> styleAlign, int orderNo) {
        this.key = key;
        this.locate = locate;
        this.styleAlign = styleAlign;
        this.orderNo = orderNo;
    }

}