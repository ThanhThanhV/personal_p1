package com.xdp.erp.accounting.dto;

import com.xdp.erp.accounting.share.dto.GlTransHeaderDTO;
import com.xdp.erp.accounting.share.dto.GlTransDetailsDTO;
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
