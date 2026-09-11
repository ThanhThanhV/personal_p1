package com.xdp.erp.accounting.new_feature.dto.request;

import com.xdp.erp.accounting.request.export.ReportRequest;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.scm_inv.sdk.utils.ApplicationConstants;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.List;
import java.util.Set;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class TreasuryProfileReportRequest extends ReportRequest {
    // Mã hồ sơ vay
    Set<String> treasuryProfileCodes;
    // Loại sản phẩm tài chính
    Set<Long> productTypeIds;
    //Bên đi vay
    Set<Long> borrowerIds;
    // Ngày giải ngân
    Instant disbursementDateFrom;
    Instant disbursementDateTo;
    // Ngày đáo hạn
    Instant maturityDateFrom;
    Instant maturityDateTo;
    // Loại tiền
    Set<Long> currencyIds;
    // state phe duyet
    List<Integer> treasuryProfileStates;

    public void normalized(){
        if (treasuryProfileStates == null || treasuryProfileStates.isEmpty()){
            treasuryProfileStates = List.of(Constants.WORKFLOW_STATUS.approved.v());
        }
    }
}
