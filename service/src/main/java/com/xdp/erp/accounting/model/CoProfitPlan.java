package com.xdp.erp.accounting.model;

import com.xdp.erp.accounting.dto.CoProfitPlanDTO;
import com.xdp.erp.md.share.base.XDPBasePersistModel;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.GenericGenerator;


@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class CoProfitPlan extends XDPBasePersistModel<Long> {
    @Id
    @GenericGenerator(name = "id", strategy = "com.xdp.lib.generator.SnowflakeId")
    @GeneratedValue(generator = "id")
    private Long id;
    private Long controllingAreaId; // Vung quan tri
    private Long fiscalYearId; // Nam ke hoach
    private Long periodId; // Ky ke hoach
    private Long segmentId; // Loai doi tuong
    private Long segmentValueId; // Ma doi tuong
    private String planCode; // Ma ke hoach
    private String planName; // Ten ke hoach
    private Long reportId; //

    public static CoProfitPlanDTO toDto(CoProfitPlan request) {
        return CoProfitPlanDTO.builder()
                .createBy(request.getCreateBy())
                .updateBy(request.getUpdateBy())
                .modifiedDate(request.getModifiedDate())
                .createDate(request.getCreateDate())
                .id(request.getId())
                .status(request.getStatus())
                .controllingAreaId(request.getControllingAreaId())
                .periodId(request.getPeriodId())
                .fiscalYearId(request.getFiscalYearId())
                .segmentId(request.getSegmentId())
                .segmentValueId(request.getSegmentValueId())
                .planCode(request.getPlanCode())
                .planName(request.getPlanName())
                .reportId(request.getReportId())
                .build();
    }

    public CoProfitPlanDTO toDTO() {
        return toDto(this);
    }
}
