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

    Set<Long> vendorIds;

    Set<Long> apTranHeaderIds;

    // Loại tiền — dùng cho Sổ chi tiết công nợ phải trả theo ngoại tệ (null = tất cả)
    Long currencyId;

    // Trạng thái thanh toán — dùng cho báo cáo tuổi nợ phải trả: UNPAID / PAID_LATE (trống = tất cả)
    String paymentStatus;


}
