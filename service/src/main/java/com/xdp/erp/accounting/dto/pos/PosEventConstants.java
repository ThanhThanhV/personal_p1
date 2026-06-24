package com.xdp.erp.accounting.dto.pos;

public final class PosEventConstants {

    private PosEventConstants() {}

    public static final String TOPIC = "erp.pos.do.event";
    public static final String TRANSACTION_CODE = "AR02";

    public static final String EVENT_CREATE = "CREATE";
    public static final String EVENT_CANCEL = "CANCEL";

    public static final String CREDIT = "CREDIT";
    public static final String DEBIT = "DEBIT";
    public static final Integer DEBIT_1 = 1;
    public static final Integer CREDIT_2 = 2;

    public static final String INTEGRATION_STATUS_PENDING   = "PENDING";
    public static final String INTEGRATION_STATUS_SUCCESS   = "SUCCESS";
    public static final String INTEGRATION_STATUS_ERROR     = "ERROR";
    public static final String INTEGRATION_STATUS_CANCELLED = "CANCELLED";

    public static final String DO_STATE_DELETE = "DELETE";
}
