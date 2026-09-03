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
import java.time.Instant;

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "forecasting_indicator")
@EqualsAndHashCode(callSuper = false)
public class ForecastingIndicator extends XDPBasePersistModel<Long> {
    @Id
    @IdSnowflake
    @GeneratedValue(generator = "id")
    @Column(name = "id")
    private Long id;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "forecast_header_id")
    private Long forecastHeaderId;

    // Mã chỉ tiêu dòng tiền (ví dụ: "CF001", "CF002")
    @Column(name = "code")
    private String code;

    // Tên chỉ tiêu dòng tiền
    @Column(name = "name")
    private String name;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    // ID loại dòng tiền liên kết (CashflowType)
    @Column(name = "cashflow_type_id")
    private Long cashflowTypeId;

    @Column(name = "cashflow_type_code")
    private String cashflowTypeCode;

    @Column(name = "cashflow_type_name")
    private String cashflowTypeName;

    @Column(name = "cashflow_type_group")
    private String cashflowTypeGroup;

    @Column(name = "cashflow_type_group_name")
    private String cashflowTypeGroupName;

    @Column(name = "account_code")
    private String accountCode;

    // Tính chất: inflow, outflow, net, summary...
    @Column(name = "nature")
    private String nature;

    @Column(name = "nature_name")
    private String natureName;

    @Column(name = "type") // Loại chỉ tiêu: SUMMARY, DETAIL
    private String type;

    @Column(name = "operation", columnDefinition = "TEXT") // Phép tính / Công thức SpEL
    private String operation;

    @Enumerated(EnumType.STRING)
    @Column(name = "forecasting_method") // Phương pháp dự báo
    private ForecastingMethod forecastingMethod;

    @Column(name = "sort") // Thứ tự sắp xếp
    private Integer sort;

    @Column(name = "is_bold") // 1 có in đậm, 0 không in đậm
    private Integer isBold;

    @Column(name = "level")
    private Integer level;

    @Column(name = "parent_id")
    private Long parentId;

    @Column(name = "parent_code")
    private String parentCode;

    @Column(name = "is_leaf")
    private Boolean isLeaf;

    @Column(name = "unit")
    private String unit;

    @Column(name = "payment_method_type")
    private String paymentMethodType;

    // Các trường Target / Mục tiêu
    @Column(name = "target_value")
    private BigDecimal targetValue;

    @Column(name = "opening_balance_target")
    private BigDecimal openingBalanceTarget;

    @Column(name = "closing_balance_target")
    private BigDecimal closingBalanceTarget;

    @Column(name = "inflow_target")
    private BigDecimal inflowTarget;

    @Column(name = "outflow_target")
    private BigDecimal outflowTarget;

    @Column(name = "current_value")
    private BigDecimal currentValue;

    @Column(name = "forecast_amount")
    private BigDecimal forecastAmount;

    // Kỳ dự báo (vd: "01/2026", "02/2026", "Q1/2026")
    @Column(name = "forecast_period")
    private String forecastPeriod;

    // Loại kỳ: "MONTH", "QUARTER", "YEAR"
    @Column(name = "period_type")
    private String periodType;

    @Column(name = "start_date", columnDefinition = "TIMESTAMP WITH TIME ZONE")
    private Instant startDate;

    @Column(name = "end_date", columnDefinition = "TIMESTAMP WITH TIME ZONE")
    private Instant endDate;

    @Column(name = "applied_periods", columnDefinition = "TEXT")
    private String appliedPeriods;

    @Column(name = "apply_all_periods")
    private Integer applyAllPeriods;

    // Audit Breakdown JSON nếu có
    @Column(name = "source", columnDefinition = "TEXT")
    private String source;

    // true: Tự tạo bằng tay / Custom, false: Sinh tự động từ CashflowType
    @Column(name = "is_custom")
    private Boolean isCustom;

    @Column(name = "status")
    private Integer status; // 1: Active, 0: Inactive/Deleted
}
