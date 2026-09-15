package com.xdp.erp.accounting.new_feature.dto.request;

import com.xdp.erp.accounting.request.export.ReportRequest;
import com.xdp.erp.accounting.utils.Constants;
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
    // Loại vay: PRINCIPAL/INTEREST/FEE/PENALTY/DISBURSEMENT - rỗng/null = mặc định 4 loại
    // PRINCIPAL/INTEREST/FEE/PENALTY (không lấy DISBURSEMENT trừ khi lọc tường minh), xem normalized().
    private Set<String> types;
    // Trạng thái: PENDING/PARTIAL/PAID/OVERDUE/CANCELLED - rỗng/null = tất cả
    private Set<String> states;

    // search (kế thừa từ ReportRequest) - lọc theo mã chứng từ (documentNumber), diễn giải (tên giao
    // dịch) hoặc ngân hàng, không phân biệt hoa/thường. Rỗng/null = không lọc.

    public void normalized() {
        if (treasuryProfileIds == null) {
            treasuryProfileIds = Set.of();
        }
        // Không lọc tường minh -> chỉ lấy 4 loại PRINCIPAL/INTEREST/FEE/PENALTY, KHÔNG lấy DISBURSEMENT
        // (giao dịch giải ngân không thuộc phạm vi báo cáo giao dịch thanh toán vay/tiền gửi). Mirror
        // TreasuryTransactionFilter#normalize().
        if (types == null || types.isEmpty()) {
            types = Set.of(
                    Constants.TREASURY_TRANSACTION_TYPE.principal.v(),
                    Constants.TREASURY_TRANSACTION_TYPE.interest.v(),
                    Constants.TREASURY_TRANSACTION_TYPE.fee.v(),
                    Constants.TREASURY_TRANSACTION_TYPE.penalty.v()
            );
        }
        if (states == null) {
            states = Set.of();
        }
    }
}
