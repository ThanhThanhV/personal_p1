package com.xdp.erp.accounting.handler;

import com.xdp.kafka.KafkaDisruptor;
import com.xdp.kafka.handler.HandlerFactory;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class RySyncFactory {
    @Value("${spring.kafka.bootstrap-servers}")
    private String bootstrapServers;
    @Value("${nspace.sync-handle:${applicationName}}")
    private String group;

    @Value("${nspace.sync-handle:${applicationName}}")
    private String topic;

    @Autowired
    private ReSyncHandlerMd reSyncHandlerMd;

    @Autowired
    private ReSyncHandlerAp reSyncHandlerAp;

    @Autowired
    private ReSyncHandlerFA reSyncHandlerFA;

    @Autowired
    private ReSyncHandlerAr reSyncHandlerAr;

    @Autowired
    private ReSyncHandlerPaymentRequest reSyncHandlerPaymentRequest;

//    @Autowired
//    private ReSyncHandlerBank reSyncHandlerBank;

    @PostConstruct
    public void load() {
        HandlerFactory factory = new HandlerFactory();
        factory.addHandlers(reSyncHandlerMd);
        factory.addHandlers(reSyncHandlerAp);
        factory.addHandlers(reSyncHandlerFA);
        factory.addHandlers(reSyncHandlerAr);
        factory.addHandlers(reSyncHandlerPaymentRequest);
//        factory.addHandlers(reSyncHandlerBank);
        KafkaDisruptor.build(topic, bootstrapServers, group, factory);
    }
}
