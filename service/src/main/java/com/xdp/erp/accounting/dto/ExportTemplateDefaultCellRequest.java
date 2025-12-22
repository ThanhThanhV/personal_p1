package com.xdp.erp.accounting.dto;


import lombok.Data;

@Data
public class ExportTemplateDefaultCellRequest {
    private Integer col;   // 1..20 (A..T)
    private String value;  // default text
}

