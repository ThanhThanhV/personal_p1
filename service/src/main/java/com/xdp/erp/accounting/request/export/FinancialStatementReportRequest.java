package com.xdp.erp.accounting.request.export;

import lombok.*;
import lombok.experimental.FieldDefaults;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class FinancialStatementReportRequest extends ReportRequest {

    // Tu ky (nam nay)
    Long fromPeriodId;

    // Den ky (nam nay)
    Long toPeriodId;

    // Tu ky (nam truoc) - dung cho income-statement
    Long prevFromPeriodId;

    // Den ky (nam truoc) - dung cho income-statement
    Long prevToPeriodId;

    // Sob
    Long sobId;

    // Sob (nam truoc) - dung cho income-statement
    Long prevSobId;
}
