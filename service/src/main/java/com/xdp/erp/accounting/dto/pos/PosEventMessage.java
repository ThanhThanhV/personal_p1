package com.xdp.erp.accounting.dto.pos;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@FieldDefaults(level = AccessLevel.PRIVATE)
public class PosEventMessage {

    String event;

    @Builder.Default
    String source = "POS";

    String traceId;

    Instant eventTime;

    Long companyId;

    String userId;

    DoHeaderDTO payload;

    boolean warehouse;
    boolean invoice;
    boolean payment;
    boolean bom;
}
