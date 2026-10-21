package com.xdp.erp.accounting.new_feature.service;

import com.xdp.erp.accounting.dto.EContractCreditFacilityDTO;
import com.xdp.erp.accounting.new_feature.repo.TreasuryProfileRepo;
import com.xdp.erp.accounting.service.ErpContractModuleService;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.lib.exceptions.BusinessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/**
 * Kịch bản chốt nghiệp vụ 20/10/2026: hợp đồng hạn mức 10 tỷ, HSV không chiếm hạn mức, chỉ giải ngân
 * thực tế mới trừ.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ContractCreditGuardTest {

    private static final Long CID = 1L;
    private static final String UID = "u";
    private static final Long CONTRACT = 100L;
    private static final BigDecimal TY = new BigDecimal("1000000000");

    @Mock
    private TreasuryProfileRepo treasuryProfileRepo;
    @Mock
    private ErpContractModuleService erpContractModuleService;
    @InjectMocks
    private ContractCreditGuard guard;

    /** Σ đã giải ngân hiện tại của hợp đồng (mô phỏng cột total_disbursed_amount_lcy). */
    private BigDecimal disbursed = BigDecimal.ZERO;
    private EContractCreditFacilityDTO facility;

    @BeforeEach
    void setUp() {
        EContractCreditFacilityDTO f = new EContractCreditFacilityDTO();
        f.setContractId(CONTRACT);
        f.setContractCode("HDTD-01");
        f.setStatus(1);
        f.setSelectableForLoan(true);
        f.setTotalLimit(ty(10));
        facility = f;
        when(erpContractModuleService.getCreditFacility(CID, UID, CONTRACT)).thenReturn(f);
        when(treasuryProfileRepo.sumDisbursedLcyByContract(CID, CONTRACT, Constants.ENTITY_ACTIVE))
                .thenAnswer(inv -> disbursed);
    }

    private static BigDecimal ty(long n) {
        return TY.multiply(BigDecimal.valueOf(n));
    }

    private void disburse(BigDecimal amount) {
        guard.lock(CID, CONTRACT);
        guard.assertCanDisburse(CID, UID, CONTRACT, amount);
        disbursed = disbursed.add(amount); // ghi nhận thành công
    }

    @Test
    @DisplayName("Bảng ví dụ: tạo 2 HSV 8 tỷ đều được, giải ngân HSV01 8 tỷ được, HSV02 8 tỷ bị từ chối, 2 tỷ được")
    void exampleScenario() {
        // Tạo HSV01, HSV02 — 8 tỷ mỗi hồ sơ, khả dụng vẫn 10 tỷ
        assertEquals(ty(10), guard.assertCanCreateProfile(CID, UID, CONTRACT, ty(8)).available());
        assertEquals(ty(10), guard.assertCanCreateProfile(CID, UID, CONTRACT, ty(8)).available());

        // Giải ngân HSV01 – 8 tỷ ⇒ còn 2 tỷ
        disburse(ty(8));
        assertEquals(ty(2), guard.snapshot(CID, UID, CONTRACT).available());

        // Giải ngân HSV02 – 8 tỷ ⇒ từ chối, hạn mức giữ 2 tỷ
        assertThrows(BusinessException.class, () -> disburse(ty(8)));
        assertEquals(ty(2), guard.snapshot(CID, UID, CONTRACT).available());

        // Giải ngân một phần HSV02 – 2 tỷ ⇒ cho phép, còn 0
        disburse(ty(2));
        assertEquals(0, guard.snapshot(CID, UID, CONTRACT).available().signum());

        // Hết hạn mức ⇒ tạo HSV mới cũng bị chặn
        assertThrows(BusinessException.class, () -> guard.assertCanCreateProfile(CID, UID, CONTRACT, BigDecimal.ONE));
        verify(treasuryProfileRepo, times(3)).acquireLock(anyLong());
    }

    @Test
    @DisplayName("Hợp đồng không ở trạng thái Phê duyệt / Hoàn thành ký thì không tạo được HSV")
    void createBlockedWhenContractNotSelectable() {
        facility.setStatus(5);
        facility.setSelectableForLoan(false);
        assertThrows(BusinessException.class, () -> guard.assertCanCreateProfile(CID, UID, CONTRACT, BigDecimal.ONE));
    }

    @Test
    @DisplayName("Khoá nhiều hợp đồng theo thứ tự id tăng dần, bỏ null và trùng")
    void lockAllSortedDistinct() {
        guard.lockAll(CID, Arrays.asList(300L, null, 100L, 300L, 200L));
        InOrder order = inOrder(treasuryProfileRepo);
        order.verify(treasuryProfileRepo).acquireLock(Objects.hash("contract_credit", CID, 100L));
        order.verify(treasuryProfileRepo).acquireLock(Objects.hash("contract_credit", CID, 200L));
        order.verify(treasuryProfileRepo).acquireLock(Objects.hash("contract_credit", CID, 300L));
        verify(treasuryProfileRepo, times(3)).acquireLock(anyLong());
    }

    @Test
    @DisplayName("Tạo HSV vượt khả dụng bị chặn")
    void createExceedsAvailable() {
        disbursed = ty(9);
        assertThrows(BusinessException.class, () -> guard.assertCanCreateProfile(CID, UID, CONTRACT, ty(2)));
        assertNotNull(guard.assertCanCreateProfile(CID, UID, CONTRACT, ty(1)));
    }

    @Test
    @DisplayName("HSV không gắn hợp đồng hoặc phiếu huỷ (số âm) không kiểm hạn mức")
    void skipWhenNoContractOrReversal() {
        assertNull(guard.assertCanCreateProfile(CID, UID, null, ty(100)));
        guard.assertCanDisburse(CID, UID, null, ty(100));
        disbursed = ty(10);
        guard.assertCanDisburse(CID, UID, CONTRACT, ty(1).negate());
        verify(erpContractModuleService, never()).getCreditFacility(anyLong(), anyString(), anyLong());
    }
}
