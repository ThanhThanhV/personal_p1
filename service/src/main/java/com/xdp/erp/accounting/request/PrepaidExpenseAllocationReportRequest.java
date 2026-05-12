package com.xdp.erp.accounting.request;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.time.Instant;
import java.util.List;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class PrepaidExpenseAllocationReportRequest {
    private Instant fromDate; // fromDate
    private Instant toDate; // toDate
    private Long sobId; // id sổ kế toán
    private Long companyId; // Công Ty
    private String type;

    private String exportType; // (pdf || excel)
    private List<Integer> prepaymentTypes; // Loại phân bổ
    private List<Long> prepaymentAccS; // tai khoan phan bo
    private List<Long> acctReceivedIds; // Tài khoản nhận phân bổ
}
