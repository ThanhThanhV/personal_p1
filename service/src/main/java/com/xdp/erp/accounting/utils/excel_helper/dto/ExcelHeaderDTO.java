package com.xdp.erp.accounting.utils.excel_helper.dto;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.List;
import java.util.Map;

@Setter
@Getter
@NoArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ExcelHeaderDTO {

    String locate;

    List<ExcelHeaderChildDTO> children;

    Map<String, Object> styleAlign;

    String typeValue;

    int orderNo;

    public ExcelHeaderDTO(String locate, List<ExcelHeaderChildDTO> children) {
        this.locate = locate;
        this.children = children;
    }

    public ExcelHeaderDTO(String locate, Map<String, Object> styleAlign) {
        this.locate = locate;
        this.styleAlign = styleAlign;
    }

    public ExcelHeaderDTO(String locate, List<ExcelHeaderChildDTO> children, Map<String, Object> styleAlign) {
        this.locate = locate;
        this.children = children;
        this.styleAlign = styleAlign;
    }

    public ExcelHeaderDTO(String locate, List<ExcelHeaderChildDTO> children, Map<String, Object> styleAlign, String typeValue) {
        this.locate = locate;
        this.children = children;
        this.styleAlign = styleAlign;
        this.typeValue = typeValue;
    }

    public ExcelHeaderDTO(String locate, List<ExcelHeaderChildDTO> children,
                          Map<String, Object> styleAlign, int orderNo) {
        this.locate = locate;
        this.children = children;
        this.styleAlign = styleAlign;
        this.orderNo = orderNo;
    }

}