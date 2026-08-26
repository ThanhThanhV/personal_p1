//package com.xdp.erp.accounting.event.handler;
//
//import com.fasterxml.jackson.databind.ObjectMapper;
//import com.xdp.erp.accounting.dto.pos.ArInvoiceSyncMessage;
//import com.xdp.erp.accounting.service.pos.ArInvoiceSyncService;
//import com.xdp.kafka.dto.EventRequest;
//import com.xdp.kafka.handler.AbstractHandler;
//import com.xdp.lib.tenant.TenantManager;
//import com.xdp.lib.tenant.TenantNotFoundException;
//import com.xdp.lib.utils.StaticContextAccessor;
//import lombok.extern.slf4j.Slf4j;
//
//import java.util.Map;
//
//@Slf4j
//public class ArInvoiceSyncHandler extends AbstractHandler<Map<String, Object>> {
//
//    @Override
//    public String getType() {
//        return "CREATE_AR_SCM__POS";
//    }
//
//    @Override
//    public Object process(EventRequest<Map<String, Object>> record) {
//        if (record == null) return null;
//
//        Long cid = record.getCompanyId();
//        try {
//            StaticContextAccessor.getBean(TenantManager.class).setCurrentTenant(String.valueOf(cid));
//
//            Map<String, Object> payload = record.getPayload();
//            if (payload == null) {
//                log.warn("---> ArInvoiceSyncHandler.process() ---> payload is null, skip");
//                return null;
//            }
//
//            ArInvoiceSyncMessage message = StaticContextAccessor.getBean(ObjectMapper.class)
//                    .convertValue(payload, ArInvoiceSyncMessage.class);
//
//            log.info("---> ArInvoiceSyncHandler.process() ---> cid={}, invoiceId={}, docNo={}, detailCount={}",
//                    cid, message.getInvoiceId(), message.getDocNo(),
//                    message.getDetails() != null ? message.getDetails().size() : 0);
//
//            StaticContextAccessor.getBean(ArInvoiceSyncService.class).syncInvoiceToAr(cid, message);
//
//        } catch (TenantNotFoundException e) {
//            log.error("---> ArInvoiceSyncHandler.process() ---> Tenant not found cid={}: {}", cid, e.getMessage(), e);
//        } catch (Exception e) {
//            log.error("---> ArInvoiceSyncHandler.process() ---> ERROR cid={}: {}", cid, e.getMessage(), e);
//        }
//
//        return null;
//    }
//}
