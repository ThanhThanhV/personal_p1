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
public class TreasuryProfileReportRequest extends ReportRequest {
    Set<Long> customerIds;
}
