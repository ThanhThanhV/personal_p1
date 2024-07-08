package com.xdp.erp.accounting.request.export;

import lombok.*;
import lombok.experimental.FieldDefaults;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class GLReportRequest extends ReportRequest {

    Long sobId;

    Long fiscalYearId;

    Long reportId;

    // Tu ky
    Long fromPeriod;

    // Den ky
    Long toPeriod;

}
