package com.xdp.erp.accounting.process;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class ExcelSheet {

    private String code;
    private String name;
    private List<ExcelHeader> headers;
    private List<ExcelRow> body;
    private Map<String, Object> props = new ConcurrentHashMap<>();
    //private Boolean autoGenerate = true;
    private Map<String,Object> style;
}
