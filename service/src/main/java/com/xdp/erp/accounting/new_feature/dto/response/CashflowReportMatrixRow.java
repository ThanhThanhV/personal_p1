package com.xdp.erp.accounting.new_feature.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "Dòng chỉ tiêu trong Báo cáo Ma trận Dòng tiền")
public class CashflowReportMatrixRow {

    @Schema(description = "Khóa định danh dòng (VD: OPENING_BALANCE, INFLOW_TOTAL, CHI_01, NET_CASHFLOW)", example = "INFLOW_TOTAL")
    private String rowKey;

    @Schema(description = "Tên hiển thị chỉ tiêu (Cột Diễn giải)", example = "DÒNG TIỀN THU")
    private String displayName;

    @Schema(description = "ID Loại dòng tiền (từ MDM, null đối với dòng tổng hợp/số dư)")
    private Long cashflowTypeId;

    @Schema(description = "ID Loại dòng tiền cha (từ MDM, nếu có)")
    private Long parentId;

    @Schema(description = "Mã Loại dòng tiền")
    private String cashflowTypeCode;

    @Schema(description = "Tính chất dòng tiền (inflow, outflow, opening_balance, closing_balance, net_cashflow)", example = "inflow")
    private String nature;

    @Schema(description = "Mã nhóm loại dòng tiền (KD, DA, TC...)")
    private String cashflowTypeGroup;

    @Schema(description = "Tên nhóm loại dòng tiền (Dòng tiền chi từ KD, Chi phí dự án...)")
    private String cashflowTypeGroupName;

    @Schema(description = "Cấp bậc phân cấp (1: Tổng chính/Số dư, 2: Nhóm con, 3: Chỉ tiêu chi tiết)", example = "1")
    private Integer level;

    @Schema(description = "In đậm chữ", example = "true")
    private Boolean isBold;

    @Schema(description = "Là dòng gom nhóm cha", example = "true")
    private Boolean isGroup;

    @Schema(description = "Phép tính / công thức SpEL (nếu là chỉ tiêu tổng hợp)")
    private String operation;

    @Schema(description = "Loại chỉ tiêu: detail hoặc summary")
    private String type;

    @Schema(description = "Giá trị số tiền theo từng kỳ (Key là periodKey)")
    @Builder.Default
    private Map<String, CashflowPeriodAmountDTO> values = new LinkedHashMap<>();

    @Schema(description = "Danh sách dòng con (phục vụ hiển thị dạng cây lồng nhau)")
    @Builder.Default
    private List<CashflowReportMatrixRow> children = new ArrayList<>();
}
