//package com.xdp.erp.accounting.event.listener;
//
//import com.xdp.erp.accounting.event.handler.ArInvoiceSyncHandler;
//import com.xdp.kafka.handler.Handler;
//import org.springframework.beans.factory.annotation.Value;
//import org.springframework.stereotype.Service;
//
//@Service
//public class ArInvoiceSyncListener extends BaseListener {
//
//    @Value("${nspace.sync-handler.topic-sync.scm.ar:scm-invoice-ar-sync}")
//    private String topic;
//
//    @Override
//    protected String getTopic() {
//        return topic;
//    }
//
//    @Override
//    protected Handler<?> createHandler() {
//        return new ArInvoiceSyncHandler();
//    }
//}
