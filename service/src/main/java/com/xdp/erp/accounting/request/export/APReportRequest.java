package com.xdp.erp.accounting.request.export;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.Set;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class APReportRequest extends ReportRequest {

    // Ma nha cung cap
    Long vendorId;

    String vendorIds; // Cac bao cao co san dang dung String de truyen thanh IDs

    Set<Long> apTranHeaderIds;


}
