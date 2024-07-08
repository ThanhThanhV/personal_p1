package com.xdp.erp.accounting.request.export;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.Set;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class GLReportRequest extends ReportRequest {

    Long sobId;

    // Ma khach hang
    Long customerId;

    Set<Long> customerIds;

    Set<Long> arTranHeaderIds;

}
