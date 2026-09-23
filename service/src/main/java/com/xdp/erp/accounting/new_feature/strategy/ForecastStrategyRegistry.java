package com.xdp.erp.accounting.new_feature.strategy;

import com.xdp.erp.accounting.new_feature.dto.AvailableForecastDocumentDTO;
import com.xdp.erp.accounting.new_feature.dto.CashflowForecastItemDTO;
import com.xdp.erp.accounting.new_feature.provider.DocumentSearchCriteria;
import com.xdp.erp.accounting.new_feature.provider.ForecastDocumentSourceProvider;
import com.xdp.erp.accounting.new_feature.provider.ForecastDocumentSourceRegistry;
import com.xdp.md.sdk.dto.erp.CashflowTypeDTO;
import com.xdp.md.sdk.enums.ForecastingMethod;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
@Slf4j
public class ForecastStrategyRegistry {

    private final ForecastDocumentSourceRegistry documentSourceRegistry;

    public Optional<ForecastDataProviderStrategy> getStrategy(ForecastingMethod method) {
        if (method == null) {
            return Optional.empty();
        }
        return Optional.of((companyId, uid, startDate, endDate, cashflowType) -> {
            boolean shouldIncludeOverdue = cashflowType != null && (
                        (!CollectionUtils.isEmpty(cashflowType.getForecastSources())
                                && cashflowType.getForecastSources().stream().anyMatch(s -> s != null && s.toUpperCase().contains("OVERDUE")))
                        || (cashflowType.getCashflowTypeCode() != null && cashflowType.getCashflowTypeCode().toUpperCase().contains("OVERDUE"))
                );

                DocumentSearchCriteria criteria = DocumentSearchCriteria.builder()
                        .companyId(companyId)
                        .uid(uid)
                        .fromDate(startDate)
                        .toDate(endDate)
                        .nature(cashflowType != null ? cashflowType.getNature() : null)
                        .cashflowTypeId(cashflowType != null ? cashflowType.getId() : null)
                        .cashflowTypeCode(cashflowType != null ? cashflowType.getCashflowTypeCode() : null)
                        .forecastingMethod(method)
                        .includeOverdue(shouldIncludeOverdue)
                        .includePaidInPeriod(true)
                        .build();

                List<ForecastDocumentSourceProvider> providers = new ArrayList<>(documentSourceRegistry.getProvidersForMethod(method));
                if (cashflowType != null && !CollectionUtils.isEmpty(cashflowType.getForecastSources())) {
                    Set<String> allowedSources = cashflowType.getForecastSources().stream()
                            .filter(StringUtils::hasText)
                            .flatMap(s -> Arrays.stream(s.split(",")))
                            .map(String::trim)
                            .map(String::toUpperCase)
                            .filter(StringUtils::hasText)
                            .filter(s -> !s.contains("OVERDUE"))
                            .collect(Collectors.toSet());
                    if (!allowedSources.isEmpty()) {
                        providers = providers.stream()
                                .filter(p -> allowedSources.contains(p.getSource().toUpperCase())
                                        || (("LOAN".equalsIgnoreCase(p.getSource()) || "TREASURY".equalsIgnoreCase(p.getSource()))
                                            && allowedSources.stream().anyMatch(s -> s.contains("LOAN") || s.contains("TREASURY"))))
                                .collect(Collectors.toList());
                    }
                }
                List<CashflowForecastItemDTO> items = new ArrayList<>();

                for (ForecastDocumentSourceProvider provider : providers) {
                    try {
                        List<AvailableForecastDocumentDTO> docs = provider.fetchDocuments(criteria);
                        if (!CollectionUtils.isEmpty(docs)) {
                            for (AvailableForecastDocumentDTO doc : docs) {
                                items.add(CashflowForecastItemDTO.builder()
                                        .companyId(companyId)
                                        .cashflowTypeId(cashflowType != null ? cashflowType.getId() : null)
                                        .cashflowTypeCode(cashflowType != null ? cashflowType.getCashflowTypeCode() : null)
                                        .cashflowTypeName(cashflowType != null ? cashflowType.getCashflowTypeName() : null)
                                        .forecastDate(doc.getForecastDate())
                                        .documentNo(doc.getDocumentNo())
                                        .refDocumentId(doc.getRefDocumentId())
                                        .source(doc.getSource())
                                        .forecastingMethod(method.name())
                                        .amount(doc.getAmount())
                                        .description(doc.getDescription())
                                        .currencyId(doc.getCurrencyId())
                                        .currencyCode(doc.getCurrencyCode())
                                        .exchangeRate(doc.getExchangeRate())
                                        .originalAmount(doc.getOriginalAmount())
                                        .overdue(doc.getOverdue())
                                        .status(1)
                                        .build());
                            }
                        }
                    } catch (Exception ex) {
                        log.warn("Collect forecast items from provider [{}] error: {}", provider.getSource(), ex.getMessage());
                    }
                }
                return items;
        });
    }
}
