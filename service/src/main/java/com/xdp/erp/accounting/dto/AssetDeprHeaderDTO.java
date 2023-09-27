package com.xdp.erp.accounting.dto;

import com.xdp.erp.md.share.base.XDPBaseDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.util.Date;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class AssetDeprHeaderDTO extends XDPBaseDTO {
    private Long id;
    private Date docDate;
    private Date postingDate;
    private String documentNumber;
    private Long periodId;
    private Long fiscalYearId;
    private String description;
    private Integer deprType;
    private Integer method;
    private Long sobId;
    private Long documentTypeId;
}
