package com.xdp.erp.accounting.dto;

import com.xdp.erp.accounting.request.CreateArTransHeaderDTO;
import com.xdp.erp.accounting.request.oldMd.CreateGlTransHeader;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import javax.persistence.MappedSuperclass;

@AllArgsConstructor
@Data
@NoArgsConstructor
@SuperBuilder
@MappedSuperclass
public class ImportArTransResult extends CreateArTransHeaderDTO {
    private String messageError;
}
