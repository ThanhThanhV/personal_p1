package com.xdp.erp.accounting.event.listener;

import com.xdp.erp.accounting.event.handler.InvoiceAdjustHandler;
import com.xdp.kafka.handler.Handler;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class InvoiceAdjustListener extends BaseListener {

    @Value("${nspace.sync-handler.topic-sync.inventory.invoice:scm-inv-service-sync-invoice-to-gl}")
    private String topic;

    @Override
    protected String getTopic() {
        return topic;
    }

    @Override
    protected Handler<?> createHandler() {
        return new InvoiceAdjustHandler();
    }

}
