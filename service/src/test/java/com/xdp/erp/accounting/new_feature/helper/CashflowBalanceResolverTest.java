package com.xdp.erp.accounting.new_feature.helper;

import com.xdp.erp.accounting.repo.GlTransDetailsRepo;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.md.sdk.dto.erp.ErpAccountDTO;
import com.xdp.md.sdk.dto.erp.SetOfBookDTO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Unit Tests for CashflowBalanceResolver")
class CashflowBalanceResolverTest {

    @Mock
    private ErpMdModuleService erpMdModuleService;

    @Mock
    private GlTransDetailsRepo glTransDetailsRepo;

    private CashflowBalanceResolver balanceResolver;

    @BeforeEach
    void setUp() {
        balanceResolver = new CashflowBalanceResolver(erpMdModuleService, glTransDetailsRepo);
    }

    @Test
    @DisplayName("Should return ZERO when arguments are null or services unavailable")
    void testResolveActualCashBalance_NullArgs() {
        assertEquals(BigDecimal.ZERO, balanceResolver.resolveActualCashBalance(null, "uid", Instant.now()));
        assertEquals(BigDecimal.ZERO, balanceResolver.resolveActualCashBalance(1L, "uid", null));

        CashflowBalanceResolver emptyResolver = new CashflowBalanceResolver(null, null);
        assertEquals(BigDecimal.ZERO, emptyResolver.resolveActualCashBalance(1L, "uid", Instant.now()));
    }

    @Test
    @DisplayName("Should return actual cash balance filtering accounts 111, 112, 128 and accountType 1")
    void testResolveActualCashBalance_Success() {
        Long cid = 137L;
        String uid = "system";
        Instant asOfDate = Instant.now();

        SetOfBookDTO sob = new SetOfBookDTO();
        sob.setId(10L);
        when(erpMdModuleService.getSetOfBookDTOs(cid, uid)).thenReturn(List.of(sob));

        ErpAccountDTO cashAcc1 = new ErpAccountDTO();
        cashAcc1.setId(101L);
        cashAcc1.setAccountCode("111100"); // starts with 111

        ErpAccountDTO cashAcc2 = new ErpAccountDTO();
        cashAcc2.setId(102L);
        cashAcc2.setAccountCode("112200"); // starts with 112

        ErpAccountDTO cashAcc3 = new ErpAccountDTO();
        cashAcc3.setId(103L);
        cashAcc3.setAccountType(1); // ACCOUNT_TYPE_MONEY

        ErpAccountDTO otherAcc = new ErpAccountDTO();
        otherAcc.setId(201L);
        otherAcc.setAccountCode("131000"); // AR
        otherAcc.setAccountType(2);

        when(erpMdModuleService.listAccountBySobId(cid, uid, 10L))
                .thenReturn(List.of(cashAcc1, cashAcc2, cashAcc3, otherAcc));

        when(glTransDetailsRepo.calculateActualCashBalance(eq(cid), argThat(list -> list.containsAll(List.of(101L, 102L, 103L)) && !list.contains(201L)), eq(asOfDate)))
                .thenReturn(new BigDecimal("50000000.00"));

        BigDecimal balance = balanceResolver.resolveActualCashBalance(cid, uid, asOfDate);
        assertEquals(new BigDecimal("50000000.00"), balance);
    }

    @Test
    @DisplayName("Should handle exceptions gracefully returning ZERO")
    void testResolveActualCashBalance_ExceptionFallback() {
        Long cid = 137L;
        String uid = "system";
        Instant asOfDate = Instant.now();

        when(erpMdModuleService.getSetOfBookDTOs(cid, uid)).thenThrow(new RuntimeException("MD connection failed"));

        BigDecimal balance = balanceResolver.resolveActualCashBalance(cid, uid, asOfDate);
        assertEquals(BigDecimal.ZERO, balance);
    }
}
