package com.xdp.erp.accounting.request;

import com.xdp.erp.accounting.dto.FaTransDetailsDTO;
import com.xdp.erp.accounting.dto.FaTransHeaderDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.util.List;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class CreateFaTransHeader extends FaTransHeaderDTO {

    private List<FaTransDetailsDTO> items;


}

