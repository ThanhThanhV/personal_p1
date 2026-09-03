package com.xdp.erp.accounting.new_feature.strategy;

import com.xdp.md.sdk.enums.ForecastingMethod;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@Component
@RequiredArgsConstructor
@Slf4j
public class ForecastStrategyRegistry {

    private final List<ForecastDataProviderStrategy> strategies;

    public Optional<ForecastDataProviderStrategy> getStrategy(ForecastingMethod method) {
        if (method == null) {
            return Optional.empty();
        }
        return strategies.stream()
                .filter(s -> s.supports(method))
                .findFirst();
    }
}
