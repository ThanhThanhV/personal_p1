package com.xdp.erp.accounting.event.handler;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.erp.accounting.dto.pos.PosEventConstants;
import com.xdp.erp.accounting.service.pos.PosAccountingService;
import com.xdp.erp.accounting.service.pos.PosStatusProducerService;
import com.xdp.kafka.dto.EventRequest;
import com.xdp.kafka.handler.AbstractHandler;
import com.xdp.lib.tenant.TenantManager;
import com.xdp.lib.tenant.TenantNotFoundException;
import com.xdp.lib.utils.StaticContextAccessor;
import com.xdp.scm_inv.sdk.dto.pos.DoHeaderDTO;
import com.xdp.scm_inv.sdk.dto.pos.PosEventMessage;
import lombok.extern.slf4j.Slf4j;

import java.util.List;
import java.util.Map;

/**
 * Kafka handler nhận POS events từ topic erp.pos.do.event (accounting consumer group).
 */
@Slf4j
public class PosDoHandler extends AbstractHandler<Map<String, Object>> {

    private PosAccountingService getPosAccountingService() {
        return StaticContextAccessor.getBean(PosAccountingService.class);
    }

    private PosStatusProducerService getStatusProducer() {
        return StaticContextAccessor.getBean(PosStatusProducerService.class);
    }

    private ObjectMapper getObjectMapper() {
        return StaticContextAccessor.getBean(ObjectMapper.class);
    }

    @Override
    public String getType() {
        return "PosDoEvent";
    }

    @Override
    public Object process(EventRequest<Map<String, Object>> record) {
        if (record == null) return null;

        Long cid = record.getCompanyId();
        try {
            setTenant(cid);

            Map<String, Object> payload = record.getPayload();
            if (payload == null) {
                log.warn("---> PosDoHandler(accounting).process() ---> payload is null, skip");
                return null;
            }

            PosEventMessage message = getObjectMapper().convertValue(payload, PosEventMessage.class);
            String event = message.getEvent();
            int count = message.getPayloads() != null ? message.getPayloads().size() : 0;

            log.info("---> PosDoHandler(accounting).process() ---> event={}, traceId={}, count={}", event, message.getTraceId(), count);

            if (PosEventConstants.EVENT_CREATE.equals(event)) {
                handleCreate(message);
            } else if (PosEventConstants.EVENT_CANCEL.equals(event)) {
                handleCancel(message);
            } else if (PosEventConstants.SYNC_INVOICE.equals(event)) {
                handleSyncInvoice(message);
            } else {
                log.warn("---> PosDoHandler(accounting).process() ---> Unknown event type: {}", event);
            }

        } catch (TenantNotFoundException e) {
            log.error("---> PosDoHandler(accounting).process() ---> Tenant not found for cid={}: {}", cid, e.getMessage(), e);
        } catch (Exception e) {
            log.error("---> PosDoHandler(accounting).process() ---> Error processing message: {}", e.getMessage(), e);
        }

        return null;
    }

    private void handleCreate(PosEventMessage message) {
        List<DoHeaderDTO> list = message.getPayloads();
        if (list == null || list.isEmpty()) {
            log.warn("---> PosDoHandler(accounting).handleCreate() ---> payloads rỗng, skip. traceId={}", message.getTraceId());
            return;
        }

        Long cid = message.getCompanyId();
        String uid = message.getUserId();

        for (DoHeaderDTO dto : list) {
            boolean alreadySuccess = PosEventConstants.INTEGRATION_STATUS_SUCCESS.equals(dto.getPaymentStatus());
            if (alreadySuccess) {
                log.debug("---> PosDoHandler(accounting).handleCreate() ---> billId={} already SUCCESS, skip", dto.getBillId());
                continue;
            }

            try {
                getPosAccountingService().processCreate(cid, uid, dto);
                getStatusProducer().sendSuccess(cid, dto.getBillId());
            } catch (Exception e) {
                log.error("---> PosDoHandler(accounting).handleCreate() ---> billId={} FAILED: {}", dto.getBillId(), e.getMessage());
                getStatusProducer().sendError(cid, dto.getBillId(), e.getMessage());
            }
        }
    }

    private void handleCancel(PosEventMessage message) {
        List<DoHeaderDTO> payloads = message.getPayloads();
        if (payloads == null || payloads.isEmpty()) return;
        DoHeaderDTO dto = payloads.get(0);

        try {
            getPosAccountingService().processCancel(message.getCompanyId(), message.getUserId(), dto);
            getStatusProducer().sendCancelled(message.getCompanyId(), dto.getBillId());
        } catch (Exception e) {
            log.error("---> PosDoHandler(accounting).handleCancel() ---> billId={} FAILED: {}", dto.getBillId(), e.getMessage());
            getStatusProducer().sendError(message.getCompanyId(), dto.getBillId(), e.getMessage());
        }
    }

    private void handleSyncInvoice(PosEventMessage message) {
        List<DoHeaderDTO> payloads = message.getPayloads();
        if (payloads == null || payloads.isEmpty()) return;
        DoHeaderDTO dto = payloads.get(0);

        try {
            getPosAccountingService().processSyncInvoice(message.getCompanyId(), message.getUserId(), dto);
            getStatusProducer().sendSuccess(message.getCompanyId(), dto.getBillId());
        } catch (Exception e) {
            log.error("---> PosDoHandler(accounting).handleSyncInvoice() ---> billId={} FAILED: {}", dto.getBillId(), e.getMessage());
            getStatusProducer().sendError(message.getCompanyId(), dto.getBillId(), e.getMessage());
        }
    }

    private void setTenant(Long cid) throws TenantNotFoundException {
        StaticContextAccessor.getBean(TenantManager.class).setCurrentTenant(String.valueOf(cid));
    }
}
