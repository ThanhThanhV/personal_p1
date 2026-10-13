package com.xdp.erp.accounting.new_feature.service;

import com.xdp.erp.accounting.new_feature.model.CashflowForecastHistory;
import com.xdp.erp.accounting.new_feature.repo.CashflowForecastHistoryRepo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Unit tests for CashflowForecastHistoryService")
class CashflowForecastHistoryServiceTest {

    @Mock
    private CashflowForecastHistoryRepo historyRepo;

    @InjectMocks
    private CashflowForecastHistoryService historyService;

    private final Long CID = 137L;

    @Test
    @DisplayName("getActiveHistoryUpToPeriod - returns data from repo")
    void testGetActiveHistoryUpToPeriod() {
        CashflowForecastHistory h = CashflowForecastHistory.builder()
                .companyId(CID).year(2025).month(12).rowKey("NET_CASHFLOW").actualAmount(BigDecimal.TEN).status(1).build();
        when(historyRepo.findAllActiveUpToPeriod(CID, 2025, 12, 1)).thenReturn(List.of(h));

        List<CashflowForecastHistory> result = historyService.getActiveHistoryUpToPeriod(CID, 2025, 12);
        assertEquals(1, result.size());
        assertEquals("NET_CASHFLOW", result.get(0).getRowKey());
    }

    @Test
    @DisplayName("saveSnapshotsForHeader - deletes old and saves with status 1")
    void testSaveSnapshotsForHeader() {
        Long headerId = 999L;
        CashflowForecastHistory h1 = CashflowForecastHistory.builder().companyId(CID).rowKey("INFLOW_TOTAL").status(null).build();
        CashflowForecastHistory h2 = CashflowForecastHistory.builder().companyId(CID).rowKey("OUTFLOW_TOTAL").status(0).build();

        historyService.saveSnapshotsForHeader(CID, headerId, List.of(h1, h2));

        verify(historyRepo, times(1)).deleteByCompanyIdAndForecastHeaderId(CID, headerId);
        ArgumentCaptor<List<CashflowForecastHistory>> captor = ArgumentCaptor.forClass(List.class);
        verify(historyRepo, times(1)).saveAll(captor.capture());

        List<CashflowForecastHistory> saved = captor.getValue();
        assertEquals(2, saved.size());
        assertEquals(1, saved.get(0).getStatus());
        assertEquals(1, saved.get(1).getStatus());
        assertNotNull(saved.get(0).getCreateDate());
    }

    @Test
    @DisplayName("saveSnapshotsForPastMonth - deletes by month and saves with status 1")
    void testSaveSnapshotsForPastMonth() {
        int year = 2025;
        int month = 7;
        CashflowForecastHistory h1 = CashflowForecastHistory.builder().companyId(CID).year(year).month(month).rowKey("CLOSING_BALANCE").build();

        historyService.saveSnapshotsForPastMonth(CID, year, month, List.of(h1));

        verify(historyRepo, times(1)).deleteByCompanyIdAndYearAndMonth(CID, year, month);
        ArgumentCaptor<List<CashflowForecastHistory>> captor = ArgumentCaptor.forClass(List.class);
        verify(historyRepo, times(1)).saveAll(captor.capture());

        List<CashflowForecastHistory> saved = captor.getValue();
        assertEquals(1, saved.size());
        assertEquals(1, saved.get(0).getStatus());
    }

    @Test
    @DisplayName("getHistoryByPeriodAndRowKey - returns matching row")
    void testGetHistoryByPeriodAndRowKey() {
        CashflowForecastHistory h = CashflowForecastHistory.builder()
                .companyId(CID).periodId(101L).rowKey("CLOSING_CASH").status(1).build();
        when(historyRepo.findByCompanyIdAndPeriodIdAndRowKeyAndStatus(CID, 101L, "CLOSING_CASH", 1))
                .thenReturn(Optional.of(h));

        Optional<CashflowForecastHistory> result = historyService.getHistoryByPeriodAndRowKey(CID, 101L, "CLOSING_CASH");
        assertTrue(result.isPresent());
        assertEquals("CLOSING_CASH", result.get().getRowKey());
    }
}
