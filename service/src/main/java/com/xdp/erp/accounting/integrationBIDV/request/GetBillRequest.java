package com.xdp.erp.accounting.integrationBIDV.request;

import lombok.Data;

@Data
public class GetBillRequest {
    private String bill_id;
    private String service_id;
    private String checksum;
}
