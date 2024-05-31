package com.xdp.erp.accounting.process;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class ExcelRow {

    private Map<String,Object> data;
    private Map<String,Object> style;
    private boolean isHidden = false;
    private Map<String, Object> props = new ConcurrentHashMap<>();
}
