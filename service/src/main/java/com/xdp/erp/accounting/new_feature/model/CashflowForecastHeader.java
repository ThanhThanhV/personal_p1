package com.xdp.erp.accounting.new_feature.model;

import com.xdp.erp.accounting.XDPBasePersistModel;
import com.xdp.lib.annotation.IdSnowflake;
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
@Table(name = "cashflow_forecast_header")
@EqualsAndHashCode(callSuper = false)
public class CashflowForecastHeader extends XDPBasePersistModel<Long> {
    @Id
    @IdSnowflake
    @GeneratedValue(generator = "id")
    private Long id;

    @Column(name = "company_id")
    private Long companyId;

    // Kỳ dự báo (vd: "01/2026", "02/2026", "Q1/2026")
    @Column(name = "forecast_period")
    private String forecastPeriod;

    // Loại kỳ: "MONTH", "QUARTER"
    @Column(name = "period_type")
    private String periodType;

    @Column(name = "start_date", columnDefinition = "TIMESTAMP WITH TIME ZONE")
    private Instant startDate;

    @Column(name = "end_date", columnDefinition = "TIMESTAMP WITH TIME ZONE")
    private Instant endDate;

    // Số dư tiền đầu kỳ
    @Column(name = "opening_balance")
    private BigDecimal openingBalance;

    // Tien mat dau ky
    @Column(name = "cash_opening_balance")
    private BigDecimal cashOpeningBalance;

    // Tien gui ngan hang dau ky
    @Column(name = "bank_opening_balance")
    private BigDecimal bankOpeningBalance;

    // Đầu tư nắm giữ đến ngày đáo hạn
    @Column(name = "investment_opening_balance")
    private BigDecimal investmentOpeningBalance;

    // Dòng tiền thuần trong kỳ
    @Column(name = "net_cashflow")
    private BigDecimal netCashflow;

    // Số dư tiền cuối kỳ
    @Column(name = "closing_balance")
    private BigDecimal closingBalance;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "status")
    private Integer status; // 1: Active, 0: Inactive
}
