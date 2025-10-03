package com.xdp.erp.accounting.model;

import com.xdp.erp.accounting.dto.CoProfitPlanDetailDTO;
import com.xdp.erp.md.share.base.XDPBasePersistModel;
import com.xdp.erp.md.share.utils.Constants;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.GenericGenerator;

import java.math.BigDecimal;

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class CoProfitPlanDetail extends XDPBasePersistModel<Long> {
    @Id
    @GenericGenerator(name = "id", strategy = "com.xdp.lib.generator.SnowflakeId")
    @GeneratedValue(generator = "id")
    private Long id;
    private Long coProfitPlanId;
    private Long profitAnalysisReportId; // Ma hang muc
    private BigDecimal amt; // So tien ke hoach

    public static CoProfitPlanDetail of(Long cid, String uid, Long id, CoProfitPlanDetailDTO request) {
        return CoProfitPlanDetail.builder()
                .companyId(cid)
                .createBy(uid)
                .updateBy(uid)
                .id(request.getId())
                .status(request.getStatus() != null ? request.getStatus() : Constants.STATUS_ACTIVE)
                .coProfitPlanId(id)
                .profitAnalysisReportId(request.getProfitAnalysisReportId())
                .amt(request.getAmt())
                .build();
    }
}
