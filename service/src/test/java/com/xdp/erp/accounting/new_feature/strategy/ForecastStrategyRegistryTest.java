package com.xdp.erp.accounting.new_feature.strategy;

import com.xdp.erp.accounting.new_feature.dto.AvailableForecastDocumentDTO;
import com.xdp.erp.accounting.new_feature.dto.CashflowForecastItemDTO;
import com.xdp.erp.accounting.new_feature.provider.DocumentSearchCriteria;
import com.xdp.erp.accounting.new_feature.provider.ForecastDocumentSourceProvider;
import com.xdp.erp.accounting.new_feature.provider.ForecastDocumentSourceRegistry;
import com.xdp.md.sdk.dto.erp.CashflowTypeDTO;
import com.xdp.md.sdk.enums.ForecastingMethod;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Unit Tests for ForecastStrategyRegistry")
class ForecastStrategyRegistryTest {

    @Mock
    private ForecastDocumentSourceRegistry documentSourceRegistry;

    @Mock
    private ForecastDocumentSourceProvider arProvider;

    @Mock
    private ForecastDocumentSourceProvider soProvider;

    @Mock
    private ForecastDocumentSourceProvider glProvider;

    private ForecastStrategyRegistry registry;

    private Long companyId = 1L;
    private String uid = "user_test";
    private Instant now = Instant.now();

    @BeforeEach
    void setUp() {
        registry = new ForecastStrategyRegistry(documentSourceRegistry);
    }

    @Test
    @DisplayName("Should filter providers by forecastSources when specified in CashflowTypeDTO")
    void testCollectForecastItems_FiltersByForecastSources() {
        when(arProvider.getSource()).thenReturn("AR");
        when(soProvider.getSource()).thenReturn("SO");
        when(glProvider.getSource()).thenReturn("GL");

        when(documentSourceRegistry.getProvidersForMethod(ForecastingMethod.AR_DIRECT_DUE_DATE))
                .thenReturn(List.of(arProvider, soProvider, glProvider));

        AvailableForecastDocumentDTO doc = AvailableForecastDocumentDTO.builder()
                .documentNo("HD-AR-001")
                .source("AR")
                .amount(BigDecimal.valueOf(500))
                .forecastDate(now)
                .build();
        when(arProvider.fetchDocuments(any())).thenReturn(List.of(doc));

        // Cấu hình chỉ lấy nguồn AR
        CashflowTypeDTO cfType = CashflowTypeDTO.builder()
                .id(10L)
                .cashflowTypeCode("CF_REVENUE")
                .nature("inflow")
                .forecastingMethod(ForecastingMethod.AR_DIRECT_DUE_DATE)
                .forecastSources(List.of("AR"))
                .build();

        Optional<ForecastDataProviderStrategy> strategyOpt = registry.getStrategy(ForecastingMethod.AR_DIRECT_DUE_DATE);
        assertTrue(strategyOpt.isPresent());

        List<CashflowForecastItemDTO> items = strategyOpt.get().collectForecastItems(
                companyId, uid, now, now.plusSeconds(86400), cfType
        );

        assertEquals(1, items.size());
        assertEquals("HD-AR-001", items.get(0).getDocumentNo());
        assertEquals("AR", items.get(0).getSource());

        // AR provider được gọi
        verify(arProvider).fetchDocuments(any());
        // SO và GL provider KHÔNG được gọi vì không nằm trong forecastSources
        verify(soProvider, never()).fetchDocuments(any());
        verify(glProvider, never()).fetchDocuments(any());
    }

    @Test
    @DisplayName("Should query all method providers when forecastSources is empty or null")
    void testCollectForecastItems_QueriesAllProvidersWhenForecastSourcesNull() {
        when(documentSourceRegistry.getProvidersForMethod(ForecastingMethod.AR_DIRECT_DUE_DATE))
                .thenReturn(List.of(arProvider, soProvider));

        when(arProvider.fetchDocuments(any())).thenReturn(Collections.emptyList());
        when(soProvider.fetchDocuments(any())).thenReturn(Collections.emptyList());

        // Không cấu hình forecastSources (null)
        CashflowTypeDTO cfType = CashflowTypeDTO.builder()
                .id(10L)
                .cashflowTypeCode("CF_REVENUE")
                .nature("inflow")
                .forecastingMethod(ForecastingMethod.AR_DIRECT_DUE_DATE)
                .forecastSources(null)
                .build();

        Optional<ForecastDataProviderStrategy> strategyOpt = registry.getStrategy(ForecastingMethod.AR_DIRECT_DUE_DATE);
        assertTrue(strategyOpt.isPresent());

        strategyOpt.get().collectForecastItems(
                companyId, uid, now, now.plusSeconds(86400), cfType
        );

        // Cả 2 đều được gọi
        verify(arProvider).fetchDocuments(any());
        verify(soProvider).fetchDocuments(any());
    }

    @Test
    @DisplayName("Should detect includeOverdue when forecastSources contains OVERDUE")
    void testCollectForecastItems_OverdueFromForecastSources() {
        when(documentSourceRegistry.getProvidersForMethod(ForecastingMethod.AR_DIRECT_DUE_DATE))
                .thenReturn(List.of(arProvider));
        when(arProvider.getSource()).thenReturn("AR");
        when(arProvider.fetchDocuments(any())).thenReturn(Collections.emptyList());

        CashflowTypeDTO cfType = CashflowTypeDTO.builder()
                .id(10L)
                .cashflowTypeCode("CF_THU_QUAHAN")
                .forecastingMethod(ForecastingMethod.AR_DIRECT_DUE_DATE)
                .forecastSources(List.of("AR", "OVERDUE"))
                .build();

        Optional<ForecastDataProviderStrategy> strategyOpt = registry.getStrategy(ForecastingMethod.AR_DIRECT_DUE_DATE);
        assertTrue(strategyOpt.isPresent());

        strategyOpt.get().collectForecastItems(companyId, uid, now, now.plusSeconds(86400), cfType);

        ArgumentCaptor<DocumentSearchCriteria> captor = ArgumentCaptor.forClass(DocumentSearchCriteria.class);
        verify(arProvider).fetchDocuments(captor.capture());
        assertTrue(captor.getValue().isIncludeOverdue());
    }

    @Test
    @DisplayName("Should detect includeOverdue when cashflowTypeCode contains OVERDUE")
    void testCollectForecastItems_OverdueFromCashflowTypeCode() {
        when(documentSourceRegistry.getProvidersForMethod(ForecastingMethod.AR_DIRECT_DUE_DATE))
                .thenReturn(List.of(arProvider));
        when(arProvider.getSource()).thenReturn("AR");
        when(arProvider.fetchDocuments(any())).thenReturn(Collections.emptyList());

        CashflowTypeDTO cfType = CashflowTypeDTO.builder()
                .id(10L)
                .cashflowTypeCode("AR_OVERDUE")
                .forecastingMethod(ForecastingMethod.AR_DIRECT_DUE_DATE)
                .forecastSources(List.of("AR"))
                .build();

        Optional<ForecastDataProviderStrategy> strategyOpt = registry.getStrategy(ForecastingMethod.AR_DIRECT_DUE_DATE);
        assertTrue(strategyOpt.isPresent());

        strategyOpt.get().collectForecastItems(companyId, uid, now, now.plusSeconds(86400), cfType);

        ArgumentCaptor<DocumentSearchCriteria> captor = ArgumentCaptor.forClass(DocumentSearchCriteria.class);
        verify(arProvider).fetchDocuments(captor.capture());
        assertTrue(captor.getValue().isIncludeOverdue());
    }

    @Test
    @DisplayName("Should NOT includeOverdue when neither forecastSources nor cashflowTypeCode contains OVERDUE")
    void testCollectForecastItems_NotOverdue() {
        when(documentSourceRegistry.getProvidersForMethod(ForecastingMethod.AR_DIRECT_DUE_DATE))
                .thenReturn(List.of(arProvider));
        when(arProvider.getSource()).thenReturn("AR");
        when(arProvider.fetchDocuments(any())).thenReturn(Collections.emptyList());

        CashflowTypeDTO cfType = CashflowTypeDTO.builder()
                .id(10L)
                .cashflowTypeCode("CF_NORMAL_REVENUE")
                .forecastingMethod(ForecastingMethod.AR_DIRECT_DUE_DATE)
                .forecastSources(List.of("AR"))
                .build();

        Optional<ForecastDataProviderStrategy> strategyOpt = registry.getStrategy(ForecastingMethod.AR_DIRECT_DUE_DATE);
        assertTrue(strategyOpt.isPresent());

        strategyOpt.get().collectForecastItems(companyId, uid, now, now.plusSeconds(86400), cfType);

        ArgumentCaptor<DocumentSearchCriteria> captor = ArgumentCaptor.forClass(DocumentSearchCriteria.class);
        verify(arProvider).fetchDocuments(captor.capture());
        assertFalse(captor.getValue().isIncludeOverdue());
    }
}
