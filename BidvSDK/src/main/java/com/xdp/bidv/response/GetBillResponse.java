package com.xdp.bidv.response;


import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class GetBillResponse {
    private String result_code;
    private String result_desc;
    private String service_profile;
    private String customer_id;
    private String customer_name;
    private String customer_addr;
    private String customer_code;
    private Integer type;
    private String bill_id;
    private Long amount;
    private String remark;
}
