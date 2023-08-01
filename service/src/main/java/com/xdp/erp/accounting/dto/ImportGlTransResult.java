package com.xdp.erp.accounting.dto;

import com.xdp.erp.accounting.request.oldMd.CreateGlTransHeader;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import javax.persistence.MappedSuperclass;

@AllArgsConstructor
@Data
@NoArgsConstructor
public class ImportGlTransResult {
    private Long glTransId;
    private String messageError;
}
