package com.xdp.erp.accounting.new_feature.dto.request;

import com.xdp.erp.accounting.request.export.ReportRequest;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class TreasuryTransactionReportRequest extends ReportRequest {

    private Instant fromDate;

    private Instant toDate;

    public void normalized(){

    }
}
