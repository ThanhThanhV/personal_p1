package com.xdp.erp.accounting.new_feature.model;

import com.xdp.erp.accounting.XDPBasePersistModel;
import com.xdp.lib.annotation.IdSnowflake;
import com.xdp.md.sdk.enums.ForecastingMethod;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "cashflow_forecast_detail")
@EqualsAndHashCode(callSuper = false)
public class CashflowForecastDetail extends XDPBasePersistModel<Long> {
    @Id
    @IdSnowflake
    @GeneratedValue(generator = "id")
    private Long id;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "forecast_header_id")
    private Long forecastHeaderId;

    // ID của Loại dòng tiền (CashflowType) từ md-service
    @Column(name = "cashflow_type_id")
    private Long cashflowTypeId;

    // ID loai dong tien parent neu co
    @Column(name = "cashflow_type_parent_id")
    private Long cashflowTypeParentId;

    @Column(name = "cashflow_type_code")
    private String cashflowTypeCode;

    @Column(name = "cashflow_type_name")
    private String cashflowTypeName;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    // Tính chất: INFLOW (Thu), OUTFLOW (Chi), NET (Dòng tiền thuần)...
    @Column(name = "nature")
    private String nature;

    @Column(name = "nature_name")
    private String natureName;

    // Nhóm loại dòng tiền: KD (Kinh doanh), DT (Đầu tư), TC (Tài chính)...
    @Column(name = "cashflow_type_group")
    private String cashflowTypeGroup;

    @Column(name = "cashflow_type_group_name")
    private String cashflowTypeGroupName;

    // Summary (Tổng hợp / Công thức), Detail (Chi tiết quét giao dịch)
    @Column(name = "type")
    private String type;

    // Công thức tính toán (vd: "[THU_01] - [CHI_01]")
    @Column(name = "operation", columnDefinition = "TEXT")
    private String operation;

    // Phương pháp dự báo gắn liền với Loại dòng tiền
    @Enumerated(EnumType.STRING)
    @Column(name = "forecasting_method")
    private ForecastingMethod forecastingMethod;

    @Column(name = "forecast_amount")
    private BigDecimal forecastAmount;

    @Column(name = "actual_amount")
    private BigDecimal actualAmount;

    @Column(name = "sort")
    private Integer sort;

    @Column(name = "is_bold")
    private Integer isBold;

    // Lưu mảng JSON chi tiết các chứng từ / hóa đơn / phụ lục (Audit Breakdown)
    @Column(name = "source", columnDefinition = "TEXT")
    private String source;

    @Column(name = "status")
    private Integer status; // 1: Active, 0: Inactive
}
