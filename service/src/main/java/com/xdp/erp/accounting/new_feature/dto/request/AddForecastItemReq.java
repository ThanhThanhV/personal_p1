package com.xdp.erp.accounting.new_feature.dto.request;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AddForecastItemReq {
    @JsonAlias({"forecastHeaderId", "headerId"})
    private Long forecastHeaderId;

    private Long cashflowTypeId;

    @Size(max = 50, message = "cashflowTypeCode must not exceed 50 characters")
    private String cashflowTypeCode;

    @Size(max = 50)
    private String forecastingMethod;

    private Instant forecastDate;

    @Size(max = 100)
    private String documentNo;

    @Size(max = 50)
    private String source;

    @Size(max = 100)
    private String refDocumentId;

    @NotNull(message = "amount is required")
    @PositiveOrZero(message = "amount must be greater than or equal to 0")
    private BigDecimal amount;

    @Size(max = 500)
    private String description;

    private Long currencyId;
    private String currencyCode;
    private BigDecimal exchangeRate;
    private BigDecimal originalAmount;
}
