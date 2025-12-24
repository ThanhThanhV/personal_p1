package com.xdp.erp.accounting.dto;


import lombok.Data;

import java.util.List;

@Data
public class ExportTemplateRequest {
    private String sheetName;     // optional
    private Integer startRow;     // optional (default 3)
    private Integer endRow;       // optional (default 200)
    private List<ExportTemplateDefaultCellRequest> defaults;
    private List<ExportTemplateDropdownRequest> dropdowns;
}

