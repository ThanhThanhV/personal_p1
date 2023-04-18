package com.xdp.erp.accounting.request;

import com.xdp.erp.accounting.dto.ClearingDetailsDTO;
import com.xdp.erp.accounting.dto.ClearingHeaderDTO;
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
public class CreateClearingHeaderDTO extends ClearingHeaderDTO {

    private List<ClearingDetailsDTO> items;



}

