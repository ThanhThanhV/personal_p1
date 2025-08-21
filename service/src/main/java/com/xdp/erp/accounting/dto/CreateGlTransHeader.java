package com.xdp.erp.accounting.dto;

import com.xdp.erp.accounting.dto.oldMd.GlTransHeaderDTO;
import com.xdp.erp.md.share.dto.GlTransDetailsDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.util.List;
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class CreateGlTransHeader extends GlTransHeaderDTO {

    private List<GlTransDetailsDTO> items;


}
