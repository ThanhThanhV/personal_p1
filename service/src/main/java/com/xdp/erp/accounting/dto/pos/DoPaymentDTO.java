package com.xdp.erp.accounting.dto.pos;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@FieldDefaults(level = AccessLevel.PRIVATE)
public class DoPaymentDTO {
    Long id;
    Long doId;
    String paymentMethod;
    Long paymentMethodId;
    BigDecimal paymentAmt;
}
