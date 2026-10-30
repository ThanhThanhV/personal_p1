package com.xdp.erp.accounting.new_feature.dto.request;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.xdp.erp.accounting.request.export.ReportRequest;
import com.xdp.erp.accounting.utils.Constants;
import jakarta.persistence.Temporal;
import jakarta.persistence.TemporalType;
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
    // Bên cho vay / Ngân hàng
    Set<Long> lenderIds;
    // Ngày giải ngân
    @Temporal(TemporalType.TIMESTAMP)
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssZ",
            timezone = "Asia/Ho_Chi_Minh"
    )
    Instant disbursementDateFrom;

    @Temporal(TemporalType.TIMESTAMP)
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssZ",
            timezone = "Asia/Ho_Chi_Minh"
    )
    Instant disbursementDateTo;

    // Ngày đáo hạn
    @Temporal(TemporalType.TIMESTAMP)
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssZ",
            timezone = "Asia/Ho_Chi_Minh"
    )
    Instant maturityDateFrom;

    @Temporal(TemporalType.TIMESTAMP)
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssZ",
            timezone = "Asia/Ho_Chi_Minh"
    )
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
