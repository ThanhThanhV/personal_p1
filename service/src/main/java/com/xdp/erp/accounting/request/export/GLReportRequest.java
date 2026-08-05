package com.xdp.erp.accounting.request.export;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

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

    // Nam nay
    Long thisFiscalYearId;

    // Tu ky nam nay
    Long fromPeriodThisYear;

    // Den ky nam nay
    Long toPeriodThisYear;

    // Nam truoc
    Long prevFiscalYearId;

    // Tu ky nam truoc
    Long fromPeriodPrevYear;

    // Den ky nam truoc
    Long toPeriodPrevYear;

    // ID giao dich
    Set<Long> glTransHeaderIds;

    // ID ty gia
    Set<Long> glExRateEvaluateIds;

    // ID but toan
    Set<Long> glAccountingDeclarationIds;

    // ID giao dich ket chuyen
    Set<Long> glCarryForwardIds;

    // ID phan bo
    Set<Long> glPrePaymentIds;

    // sort fields
    String sortField;

    // sort order
    String sortOrder;

    //từ khóa tìm kiếm

    String search = "";
    Integer level = null;
    String strAccountIds;
}
