package com.xdp.erp.accounting.new_feature.dto.request;

import com.xdp.erp.accounting.request.export.ReportRequest;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.Set;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class TreasuryTransactionReportRequest extends ReportRequest {
    // Mã hồ sơ vay/tiền gửi - rỗng/null = tất cả
    private Set<Long> treasuryProfileIds;
    // Loại vay: PRINCIPAL/INTEREST/FEE/PENALTY/DISBURSEMENT - rỗng/null = tất cả
    private Set<String> types;
    // Trạng thái: PENDING/PARTIAL/PAID/OVERDUE/CANCELLED - rỗng/null = tất cả
    private Set<String> states;

    // search (kế thừa từ ReportRequest) - lọc theo mã chứng từ (documentNumber), diễn giải (tên giao
    // dịch) hoặc ngân hàng, không phân biệt hoa/thường. Rỗng/null = không lọc.

    public void normalized() {
        if (treasuryProfileIds == null) {
            treasuryProfileIds = Set.of();
        }
        if (types == null) {
            types = Set.of();
        }
        if (states == null) {
            states = Set.of();
        }
    }
}
