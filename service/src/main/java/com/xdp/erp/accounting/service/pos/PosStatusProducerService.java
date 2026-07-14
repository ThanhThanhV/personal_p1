package com.xdp.erp.accounting.service.pos;

import com.xdp.erp.accounting.dto.pos.PosEventConstants;
import com.xdp.kafka.dto.EventRequest;
import com.xdp.kafka.service.EventPublish;
import com.xdp.scm_inv.sdk.dto.pos.DoField;
import com.xdp.scm_inv.sdk.dto.pos.PosStatusMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Gửi kết quả xử lý của accounting-service lên topic erp.pos.status.update
 * để scm-inv-service cập nhật paymentStatus / paymentErrors trên DoHeader.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PosStatusProducerService {

    private final EventPublish eventPublish;

    public void sendSuccess(Long companyId, String billId) {
        send(companyId, billId, PosEventConstants.INTEGRATION_STATUS_SUCCESS, null);
    }

    public void sendError(Long companyId, String billId, String errorMessage) {
        send(companyId, billId, PosEventConstants.INTEGRATION_STATUS_ERROR, errorMessage);
    }

    public void sendCancelled(Long companyId, String billId) {
        send(companyId, billId, PosEventConstants.INTEGRATION_STATUS_CANCELLED, null);
    }

    private void send(Long companyId, String billId, String status, String errorMessage) {
        try {
            PosStatusMessage msg = PosStatusMessage.builder()
                    .companyId(companyId)
                    .billId(billId)
                    .field(DoField.PAYMENT)
                    .status(status)
                    .errorMessage(errorMessage)
                    .build();

            eventPublish.publish(
                    PosEventConstants.STATUS_UPDATE_TOPIC,
                    companyId,
                    EventRequest.builder()
                            .companyId(companyId)
                            .event(PosEventConstants.STATUS_UPDATE_EVENT)
                            .payload(msg)
                            .build()
            );

            log.info("---> PosStatusProducerService(accounting).send() ---> billId={}, status={}", billId, status);
        } catch (Exception e) {
            log.error("---> PosStatusProducerService(accounting).send() ---> Error: {}", e.getMessage(), e);
        }
    }
}
