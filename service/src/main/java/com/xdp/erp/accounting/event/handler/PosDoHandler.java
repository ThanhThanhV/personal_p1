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

        int success = 0, failed = 0;
        for (DoHeaderDTO dto : list) {
            try {
                if (PosEventConstants.INTEGRATION_STATUS_SUCCESS.equals(dto.getPaymentStatus())) continue;
                getPosAccountingService().processCreate(cid, uid, dto);
                getStatusProducer().sendSuccess(cid, dto.getBillId());
                success++;
            } catch (Exception e) {
                String errorMsg = "Luồng payment: " + e.getMessage();
                log.error("---> PosDoHandler(accounting).handleCreate() ---> billCode={} failed, skip: {}", dto.getBillId(), errorMsg);
                getStatusProducer().sendError(cid, dto.getBillId(), errorMsg);
                failed++;
            }
        }
        if (list.size() > 1) {
            log.info("---> PosDoHandler(accounting).handleCreate() ---> batch done: success={}, failed={}, traceId={}", success, failed, message.getTraceId());
        }
    }

    private void handleCancel(PosEventMessage message) {
        DoHeaderDTO dto = getFirstPayload(message);
        if (dto == null) return;

        Long cid = message.getCompanyId();
        try {
            getPosAccountingService().processCancel(cid, message.getUserId(), dto);
            getStatusProducer().sendCancelled(cid, dto.getBillId());
        } catch (Exception e) {
            String errorMsg = "Luồng hủy payment: " + e.getMessage();
            log.error("---> PosDoHandler(accounting).handleCancel() ---> billCode={} failed: {}", dto.getBillId(), errorMsg);
            getStatusProducer().sendError(cid, dto.getBillId(), errorMsg);
        }
    }

    private void handleSyncInvoice(PosEventMessage message) {
        DoHeaderDTO dto = getFirstPayload(message);
        if (dto == null) return;

        try {
            getPosAccountingService().processSyncInvoice(message.getCompanyId(), message.getUserId(), dto);
        } catch (Exception e) {
            log.error("---> PosDoHandler(accounting).handleSyncInvoice() ---> billCode={} failed: Luồng sync invoice: {}", dto.getBillId(), e.getMessage());
        }
    }

    private DoHeaderDTO getFirstPayload(PosEventMessage message) {
        List<DoHeaderDTO> list = message.getPayloads();
        if (list == null || list.isEmpty()) {
            log.warn("---> PosDoHandler(accounting) ---> payloads null/rỗng, skip. traceId={}", message.getTraceId());
            return null;
        }
        return list.get(0);
    }

    private void setTenant(Long cid) throws TenantNotFoundException {
        StaticContextAccessor.getBean(TenantManager.class).setCurrentTenant(String.valueOf(cid));
    }
}
