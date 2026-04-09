package com.xdp.bidv.response;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class PayBillResponse {
    private String result_code;
    private String result_desc;
}
