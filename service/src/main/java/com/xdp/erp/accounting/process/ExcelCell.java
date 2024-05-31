package com.xdp.erp.accounting.process;

import com.fasterxml.jackson.annotation.JsonIgnore;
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
public class ExcelCell {
    private String code;
    private String name;
    private String value;
    private Map<String, Object> style;
    private Integer mergeRow = 1;
    private Integer mergeColumn = 1;
    private String type;
    private Map<String, Object> props = new ConcurrentHashMap<>();
    @JsonIgnore
    private ExcelCell parent;
    private List<ExcelCell> children;
}
