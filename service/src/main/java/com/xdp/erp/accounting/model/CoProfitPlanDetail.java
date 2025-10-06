package com.xdp.erp.accounting.model;

import com.xdp.erp.accounting.dto.CoProfitPlanDetailDTO;
import com.xdp.erp.md.share.base.XDPBasePersistModel;
import com.xdp.erp.md.share.utils.Constants;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.GenericGenerator;

import java.math.BigDecimal;

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
@Table(
        name = "CoProfitPlanDetail",
        indexes = {
                @Index(name = "idx_co_profit_plan_id", columnList = "coProfitPlanId")
        }
)
public class CoProfitPlanDetail extends XDPBasePersistModel<Long> {
    @Id
    @GenericGenerator(name = "id", strategy = "com.xdp.lib.generator.SnowflakeId")
    @GeneratedValue(generator = "id")
    private Long id;

    private Long coProfitPlanId;

    private Long profitAnalysisReportId; // Mã hạng mục

    private BigDecimal amt; // Số tiền kế hoạch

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