package com.xdp.erp.accounting.dto;

import com.xdp.erp.md.share.base.XDPBaseDTO;
import com.xdp.erp.md.share.dto.CarryForwardDTO;
import com.xdp.erp.md.share.dto.CarryForwardItemDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.util.List;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class ResultForwardDTO extends XDPBaseDTO {
    private CarryForwardDTO carryForwardDTO;
    private List<CarryForwardItemDTO> itemDTOS;

}

