package com.xdp.erp.accounting.event.listener;

import com.xdp.erp.accounting.event.handler.PosDoHandler;
import com.xdp.kafka.handler.Handler;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class PosDoListener extends BaseListener {

    @Value("${nspace.sync-handler.topic-sync.pos.do:erp.pos.do.event}")
    private String topic;

    @Override
    protected String getTopic() {
        return topic;
    }

    @Override
    protected Handler<?> createHandler() {
        return new PosDoHandler();
    }
}
