package com.xdp.erp.accounting.integrationBIDV.request;

import lombok.Data;

@Data
public class PayBillRequest {
    private String trans_id;
    private String trans_date;
    private String service_id;
    private String customer_id;
    private String bill_id;
    private Long amount;
    private String checksum;
}
