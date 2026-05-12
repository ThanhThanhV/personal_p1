package com.xdp.erp.accounting.dto;

import com.xdp.erp.accounting.share.dto.CarryForwardItemDTO;
import com.xdp.md.sdk.dto.erp.XDPBaseDTO;
import com.xdp.erp.accounting.share.dto.CarryForwardDTO;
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

