package com.xdp.erp.accounting.dto;


import lombok.Data;

import java.util.List;

@Data
public class ExportTemplateDropdownRequest {
    private Integer col;          // required (1..20) A..T
    private List<String> values;  // required
}

