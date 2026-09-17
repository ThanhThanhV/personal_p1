package com.xdp.erp.accounting.job.job;

import com.xdp.erp.accounting.new_feature.service.CashflowForecastService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class CashflowForecastSyncJobClassTest {

    @Mock
    private CashflowForecastService cashflowForecastService;

    @InjectMocks
    private CashflowForecastSyncJobClass jobClass;

    @Test
    @DisplayName("syncActualAmountsJob - Should delegate to syncAllActiveForecastActualAmounts")
    void testSyncActualAmountsJob_DelegatesToService() {
        jobClass.syncActualAmountsJob();
        verify(cashflowForecastService).syncAllActiveForecastActualAmounts();
    }
}
