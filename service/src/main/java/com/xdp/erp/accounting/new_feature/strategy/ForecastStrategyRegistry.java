package com.xdp.erp.accounting.new_feature.strategy;

import com.xdp.erp.accounting.new_feature.dto.AvailableForecastDocumentDTO;
import com.xdp.erp.accounting.new_feature.dto.CashflowForecastItemDTO;
import com.xdp.erp.accounting.new_feature.provider.DocumentSearchCriteria;
import com.xdp.erp.accounting.new_feature.provider.ForecastDocumentSourceProvider;
import com.xdp.erp.accounting.new_feature.provider.ForecastDocumentSourceRegistry;
import com.xdp.md.sdk.dto.erp.CashflowTypeDTO;
import com.xdp.md.sdk.dto.erp.TransactionTypeDTO;
import com.xdp.md.sdk.enums.ForecastingMethod;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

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
        return Optional.of(new ForecastDataProviderStrategy() {
            @Override
            public boolean supports(ForecastingMethod m) {
                return method.equals(m);
            }

            @Override
            public List<CashflowForecastItemDTO> collectForecastItems(
                    Long companyId,
                    String uid,
                    Instant startDate,
                    Instant endDate,
                    CashflowTypeDTO cashflowType,
                    List<TransactionTypeDTO> mappedTransactionTypes
            ) {
                Set<Long> transTypeIds = !CollectionUtils.isEmpty(mappedTransactionTypes)
                        ? mappedTransactionTypes.stream().map(TransactionTypeDTO::getId).filter(Objects::nonNull).collect(Collectors.toSet())
                        : Collections.emptySet();

                DocumentSearchCriteria criteria = DocumentSearchCriteria.builder()
                        .companyId(companyId)
                        .uid(uid)
                        .fromDate(startDate)
                        .toDate(endDate)
                        .nature(cashflowType != null ? cashflowType.getNature() : null)
                        .cashflowTypeId(cashflowType != null ? cashflowType.getId() : null)
                        .cashflowTypeCode(cashflowType != null ? cashflowType.getCashflowTypeCode() : null)
                        .transactionTypeIds(transTypeIds)
                        .forecastingMethod(method)
                        .includeOverdue(false)
                        .strictTransactionType(true)
                        .build();

                List<ForecastDocumentSourceProvider> providers = documentSourceRegistry.getProvidersForMethod(method);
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
                                        .transactionTypeId(doc.getTransactionTypeId())
                                        .transactionTypeCode(doc.getTransactionTypeCode())
                                        .transactionTypeName(doc.getTransactionTypeName())
                                        .forecastDate(doc.getForecastDate())
                                        .documentNo(doc.getDocumentNo())
                                        .refDocumentId(doc.getRefDocumentId())
                                        .source(doc.getSource())
                                        .forecastingMethod(method.name())
                                        .amount(doc.getAmount())
                                        .description(doc.getDescription())
                                        .status(1)
                                        .build());
                            }
                        }
                    } catch (Exception ex) {
                        log.warn("Collect forecast items from provider [{}] error: {}", provider.getSource(), ex.getMessage());
                    }
                }
                return items;
            }
        });
    }
}
