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
public class TreasuryPaymentDetailReportRequest extends ReportRequest {
    // Mã hồ sơ vay/tiền gửi - rỗng/null = tất cả
    Set<Long> treasuryProfileIds;

    public void normalized() {
        if (treasuryProfileIds == null) {
            treasuryProfileIds = Set.of();
        }
        if (getAccountIds() == null) {
            setAccountIds(Set.of());
        }
        if (getOffsetAccountIds() == null) {
            setOffsetAccountIds(Set.of());
        }
    }
}
