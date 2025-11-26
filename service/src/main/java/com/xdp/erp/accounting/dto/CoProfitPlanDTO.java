package com.xdp.erp.accounting.dto;

import com.xdp.erp.inv.share.base.XDPBaseDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.util.List;

@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class CoProfitPlanDTO extends XDPBaseDTO {
    private Long id;
    private Long controllingAreaId; // Vung quan tri
    private Long fiscalYearId; // Nam ke hoach
    private Long periodId; // Ky ke hoach
    private Long segmentId; // Loai doi tuong
    private Long segmentValueId; // Ma doi tuong
    private String planCode; // Ma ke hoach
    private String planName; // Ten ke hoach
    private Long reportId;
    private List<CoProfitPlanDetailDTO> coProfitPlanDetailList;
}
