package com.xdp.erp.accounting.request;

import com.xdp.erp.accounting.share.dto.CarryForwardDTO;
import com.xdp.erp.accounting.share.dto.CarryForwardItemDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.util.List;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class CreateCarryForwardDTO extends CarryForwardDTO {
    private List<CarryForwardItemDTO> itemDTOS;
}

