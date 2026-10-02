package com.xdp.erp.accounting.new_feature.provider;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
@Slf4j
public class ForecastDocumentSourceRegistry {

    private final List<ForecastDocumentSourceProvider> providers;

    /**
     * Lấy danh sách các Provider phù hợp với nguồn yêu cầu và tính chất dòng tiền
     *
     * @param source Tên nguồn ("AR", "SO", "AP", "PO", "LOAN"... hoặc null/rỗng nếu lấy tất cả)
     * @param nature Tính chất dòng tiền ("inflow", "outflow" hoặc null/rỗng nếu lấy tất cả)
     * @return Danh sách các Provider thỏa mãn
     */
    public List<ForecastDocumentSourceProvider> getProviders(String source, String nature) {
        return providers.stream()
                .filter(p -> matchesSource(p, source))
                .filter(p -> matchesNature(p, nature))
                .collect(Collectors.toList());
    }

    public List<ForecastDocumentSourceProvider> getProvidersForMethod(com.xdp.md.sdk.enums.ForecastingMethod method) {
        if (method == null) {
            return java.util.Collections.emptyList();
        }
        switch (method) {
            case AP_DIRECT_DUE_DATE:
                return providers.stream()
                        .filter(p -> "AP".equalsIgnoreCase(p.getSource()) || "PO".equalsIgnoreCase(p.getSource()) || "GL".equalsIgnoreCase(p.getSource()))
                        .collect(Collectors.toList());
            case AR_DIRECT_DUE_DATE:
                return providers.stream()
                        .filter(p -> "AR".equalsIgnoreCase(p.getSource()) || "SO".equalsIgnoreCase(p.getSource()) || "GL".equalsIgnoreCase(p.getSource()))
                        .collect(Collectors.toList());
            case LOAN_AMORTIZATION_SCHEDULE:
                return providers.stream()
                        .filter(p -> "LOAN".equalsIgnoreCase(p.getSource()) || "LOAN_SCHEDULE".equalsIgnoreCase(p.getSource()) || "TREASURY".equalsIgnoreCase(p.getSource()))
                        .collect(Collectors.toList());
            case LENDING_AMORTIZATION_SCHEDULE:
                return providers.stream()
                        .filter(p -> "LENDING".equalsIgnoreCase(p.getSource()) || "LENDING_SCHEDULE".equalsIgnoreCase(p.getSource()))
                        .collect(Collectors.toList());
            case HISTORICAL_MOVING_AVERAGE:
            case HISTORICAL_YOY_SAME_PERIOD:
                return providers.stream()
                        .filter(p -> "HISTORICAL".equalsIgnoreCase(p.getSource()))
                        .collect(Collectors.toList());
            case MANUAL:
            default:
                return java.util.Collections.emptyList();
        }
    }

    public boolean matchesSource(ForecastDocumentSourceProvider provider, String source) {
        if (!StringUtils.hasText(source)) {
            return true;
        }
        String s = source.trim().toUpperCase();
        if ("LOAN".equals(s) || "LOAN_SCHEDULE".equals(s)) {
            return "LOAN".equalsIgnoreCase(provider.getSource())
                    || "LOAN_SCHEDULE".equalsIgnoreCase(provider.getSource());
        }
        if ("LENDING".equals(s) || "LENDING_SCHEDULE".equals(s)) {
            return "LENDING".equalsIgnoreCase(provider.getSource())
                    || "LENDING_SCHEDULE".equalsIgnoreCase(provider.getSource());
        }
        if ("TREASURY".equals(s) || "TREASURY_FORECAST".equals(s)) {
            return "LOAN".equalsIgnoreCase(provider.getSource())
                    || "LENDING".equalsIgnoreCase(provider.getSource())
                    || "TREASURY".equalsIgnoreCase(provider.getSource())
                    || "LOAN_SCHEDULE".equalsIgnoreCase(provider.getSource())
                    || "LENDING_SCHEDULE".equalsIgnoreCase(provider.getSource());
        }
        return provider.getSource().equalsIgnoreCase(s);
    }

    private boolean matchesNature(ForecastDocumentSourceProvider provider, String nature) {
        if (!StringUtils.hasText(nature)) {
            return true;
        }
        return provider.supportsNature(nature.trim().toLowerCase());
    }
}
