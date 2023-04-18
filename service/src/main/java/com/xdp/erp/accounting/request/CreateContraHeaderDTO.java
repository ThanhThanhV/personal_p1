package com.xdp.erp.accounting.request;

import com.xdp.erp.accounting.dto.ArTransDetailsDTO;
import com.xdp.erp.accounting.dto.ArTransHeaderDTO;
import com.xdp.erp.accounting.dto.ContraDetailsDTO;
import com.xdp.erp.accounting.dto.ContraHeaderDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.util.List;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class CreateContraHeaderDTO extends ContraHeaderDTO {

    private List<ContraDetailsDTO> items;



}

