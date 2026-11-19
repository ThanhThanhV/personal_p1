package com.xdp.erp.accounting.handler;

import com.xdp.erp.accounting.service.ApInvoicesToPayService;
import com.xdp.erp.accounting.utils.SqlUtil;
import com.xdp.kafka.dto.EventRequest;
import com.xdp.kafka.handler.AbstractHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Map;

/**
 * Nhận trạng thái đề nghị thanh toán (advance_payment) từ eoffice-service-v2.
 * Payload: { paymentRequestId, code, type, status } - status theo eoffice: 5 mới, 2 chờ duyệt, 1 đã duyệt, 3 từ chối, 4 huỷ.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ReSyncHandlerPaymentRequest extends AbstractHandler<Map<String, Object>> {

    public static final String TYPE = "PAYMENT_REQUEST_STATUS";

    private final ApInvoicesToPayService invoicesToPayService;

    @Override
    public String getType() {
        return TYPE;
    }

    @Override
    public Object process(EventRequest<Map<String, Object>> request) {
        log.info("Processing event: {}, payload={}", TYPE, request.getPayload());
        try {
            Map<String, Object> payload = request.getPayload();
            if (payload == null) {
                log.warn("Empty payload received for event: {}", TYPE);
                return null;
            }
            invoicesToPayService.onPaymentRequestStatus(
                    request.getCompanyId(),
                    SqlUtil.toLong(payload.get("paymentRequestId")),
                    SqlUtil.toInteger(payload.get("status")),
                    SqlUtil.toInteger(payload.get("treasuryType")));
        } catch (Exception ex) {
            log.error("Process {} failed, payload={}", TYPE, request.getPayload(), ex);
        }
        return null;
    }
}
