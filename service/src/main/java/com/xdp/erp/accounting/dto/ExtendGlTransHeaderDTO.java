package com.xdp.erp.accounting.dto;

import com.xdp.erp.md.share.dto.GlTransHeaderDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.util.List;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class ExtendGlTransHeaderDTO extends GlTransHeaderDTO {

    private String editFromDocumentNumber;

}

