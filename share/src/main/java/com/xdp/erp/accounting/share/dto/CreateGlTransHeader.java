package com.xdp.erp.accounting.share.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.time.Instant;
import java.util.List;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class CreateGlTransHeader extends GlTransHeaderDTO {
    private List<GlTransDetailsDTO> items;
    private List<String> fieldErrors;
    private List<String> errorMessage;
    private String no;
}

