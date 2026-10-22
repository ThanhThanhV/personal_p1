package com.xdp.erp.accounting.request.export;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.*;
import lombok.experimental.FieldDefaults;

import jakarta.persistence.Temporal;
import jakarta.persistence.TemporalType;
import java.time.Instant;
import java.util.Set;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ARReportRequest extends ReportRequest {

    // Ma khach hang
    Long customerId;

    Set<Long> customerIds;

    Set<Long> arTranHeaderIds;

    // Loại tiền — dùng cho Sổ chi tiết công nợ phải thu theo ngoại tệ (null = tất cả)
    Long currencyId;

    // Trạng thái thanh toán — dùng cho báo cáo tuổi nợ phải thu: UNPAID / PAID_LATE (trống = tất cả)
    String paymentStatus;

}
