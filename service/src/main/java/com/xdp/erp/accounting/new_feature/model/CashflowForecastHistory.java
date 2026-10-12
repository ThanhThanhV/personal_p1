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

/**
 * Bản ghi snapshot lịch sử dòng tiền theo Kỳ kế toán (Period History).
 * Lưu trữ trạng thái số liệu theo từng hàng chỉ tiêu (Matrix Row) bao gồm:
 * - Số dư tiền đầu kỳ, cuối kỳ, lưu chuyển tiền thuần
 * - Các dòng tổng hợp thu / chi và từng loại dòng tiền chi tiết (CashflowType)
 * Phục vụ báo cáo dự báo dòng tiền ma trận (cashflow-forecast/report),
 * cột lũy kế đến (PREV_PERIOD / PREV_YEAR) và các báo cáo lưu chuyển tiền tệ có sẵn
 * mà không phải quét lại toàn bộ giao dịch chứng từ trong quá khứ.
 */
@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "cashflow_forecast_history")
@EqualsAndHashCode(callSuper = false)
public class CashflowForecastHistory extends XDPBasePersistModel<Long> {

    @Id
    @IdSnowflake
    @GeneratedValue(generator = "id")
    private Long id;

    @Column(name = "company_id")
    private Long companyId;

    // Kỳ kế toán
    @Column(name = "period_id")
    private Long periodId;

    @Column(name = "month")
    private Integer month;

    @Column(name = "year")
    private Integer year;

    // Link tới bảng kế hoạch dự báo (nếu kỳ này có lập kế hoạch)
    @Column(name = "forecast_header_id")
    private Long forecastHeaderId;

    // Định danh dòng chỉ tiêu
    @Column(name = "row_key")
    private String rowKey;

    // Tên hiển thị chỉ tiêu
    @Column(name = "display_name")
    private String displayName;

    // Phân tích theo Loại dòng tiền (null nếu là dòng số dư / dòng tổng)
    @Column(name = "cashflow_type_id")
    private Long cashflowTypeId;

    @Column(name = "cashflow_type_code")
    private String cashflowTypeCode;

    // Tính chất dòng tiền: opening_balance, inflow, outflow, net_cashflow, closing_balance
    @Column(name = "nature")
    private String nature;

    // Nhóm loại dòng tiền (KD, DA, TC...)
    @Column(name = "cashflow_type_group")
    private String cashflowTypeGroup;

    @Column(name = "cashflow_type_group_name")
    private String cashflowTypeGroupName;

    // Cấp bậc phân cấp (1: Tổng chính/Số dư, 2: Nhóm con, 3: Chỉ tiêu chi tiết)
    @Column(name = "level")
    private Integer level;

    @Column(name = "is_bold")
    private Boolean isBold;

    @Column(name = "is_group")
    private Boolean isGroup;

    // Công thức tính toán SpEL (nếu là chỉ tiêu tổng hợp / công thức)
    @Column(name = "operation", columnDefinition = "TEXT")
    private String operation;

    // Loại chỉ tiêu: detail hoặc summary
    @Column(name = "type")
    private String type;

    // Cặp số liệu Dự báo, Thực tế và Chênh lệch của chỉ tiêu này trong kỳ
    @Column(name = "forecast_amount")
    private BigDecimal forecastAmount;

    @Column(name = "actual_amount")
    private BigDecimal actualAmount;

    @Column(name = "variance")
    private BigDecimal variance;

    // Số dư tiền toàn kỳ (thuận tiện cho việc tra cứu nhanh cấp kỳ)
    @Column(name = "open_forecast_balance")
    private BigDecimal openForecastBalance;

    @Column(name = "open_actual_balance")
    private BigDecimal openActualBalance;

    @Column(name = "close_forecast_balance")
    private BigDecimal closeForecastBalance;

    @Column(name = "close_actual_balance")
    private BigDecimal closeActualBalance;

    // Thứ tự hiển thị
    @Column(name = "sort")
    private Integer sort;

    // Trạng thái chốt kỳ: 1 = Đã chốt (bất biến), 0 = Đang mở
    @Column(name = "is_closed")
    private Integer isClosed;
}
