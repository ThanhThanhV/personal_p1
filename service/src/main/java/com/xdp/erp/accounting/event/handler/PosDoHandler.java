package com.xdp.erp.accounting.event.handler;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.erp.accounting.dto.pos.PosEventConstants;
import com.xdp.erp.accounting.dto.pos.PosEventMessage;
import com.xdp.erp.accounting.service.pos.PosAccountingService;
import com.xdp.kafka.dto.EventRequest;
import com.xdp.kafka.handler.AbstractHandler;
import com.xdp.lib.tenant.TenantManager;
import com.xdp.lib.tenant.TenantNotFoundException;
import com.xdp.lib.utils.StaticContextAccessor;
import lombok.extern.slf4j.Slf4j;

import java.util.Map;

@Slf4j
public class PosDoHandler extends AbstractHandler<Map<String, Object>> {

    private PosAccountingService getPosAccountingService() {
        return StaticContextAccessor.getBean(PosAccountingService.class);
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
        if (record == null) {
            return null;
        }

        Long cid = record.getCompanyId();
        try {
            setTenant(cid);

            Map<String, Object> payload = record.getPayload();
            if (payload == null) {
                log.warn("---> PosDoHandler.process() ---> payload is null, skip");
                return null;
            }

            PosEventMessage message = getObjectMapper().convertValue(payload, PosEventMessage.class);

            if (!message.isPayment()) {
                log.info("---> PosDoHandler.process() ---> payment flag is false, skip. traceId={}", message.getTraceId());
                return null;
            }

            log.info("---> PosDoHandler.process() ---> event={}, traceId={}, billId={}",
                    message.getEvent(),
                    message.getTraceId(),
                    message.getPayload() != null ? message.getPayload().getBillId() : "N/A"
            );

            String event = message.getEvent();

            if (PosEventConstants.EVENT_CREATE.equals(event)) {
                return getPosAccountingService().processCreate(message);
            } else if (PosEventConstants.EVENT_CANCEL.equals(event)) {
                getPosAccountingService().processCancel(message);
                return null;
            } else {
                log.warn("---> PosDoHandler.process() ---> Unknown event type: {}", event);
            }

        } catch (TenantNotFoundException e) {
            log.error("---> PosDoHandler.process() ---> Tenant not found for cid={}: {}", cid, e.getMessage(), e);
        } catch (Exception e) {
            log.error("---> PosDoHandler.process() ---> Error processing message: {}", e.getMessage(), e);
        }

        return null;
    }

    private void setTenant(Long cid) throws TenantNotFoundException {
        StaticContextAccessor.getBean(TenantManager.class).setCurrentTenant(String.valueOf(cid));
    }
}
