package com.xdp.erp.accounting.config.module;

import com.fasterxml.jackson.databind.module.SimpleModule;
import com.xdp.erp.accounting.config.deserializer.DurationDeserializer;
import com.xdp.erp.accounting.config.serializer.DurationSerializer;
import java.time.Duration;


public class DurationModule extends SimpleModule {

    public DurationModule() {
        super("DurationModule");

        addSerializer(
                Duration.class,
                new DurationSerializer()
        );

        addDeserializer(
                Duration.class,
                new DurationDeserializer()
        );
    }

}