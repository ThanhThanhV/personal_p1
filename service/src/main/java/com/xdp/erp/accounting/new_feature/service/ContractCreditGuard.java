package com.xdp.erp.accounting.new_feature.service;

import com.xdp.erp.accounting.dto.EContractCreditFacilityDTO;
import com.xdp.erp.accounting.new_feature.repo.TreasuryProfileRepo;
import com.xdp.erp.accounting.service.ErpContractModuleService;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.lib.exceptions.BusinessException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Kiểm soát hạn mức tín dụng của hợp đồng cho hồ sơ vay (HSV) — chốt nghiệp vụ 20/10/2026.
 *
 * <pre>
 *   Hạn mức khả dụng = Tổng hạn mức tín dụng (contract-service) − Σ đã giải ngân thực tế
 *   Σ đã giải ngân   = Σ treasury_profile.total_disbursed_amount_lcy các HSV còn hiệu lực của hợp đồng
 * </pre>
 *
 * <ul>
 *   <li>Tạo HSV: số tiền đề nghị (bản tệ) ≤ khả dụng tại thời điểm tạo. HSV KHÔNG chiếm hạn mức —
 *       tạo nhiều HSV tổng vượt hạn mức là chấp nhận.</li>
 *   <li>Duyệt HSV / trả gốc: không đụng tới hạn mức.</li>
 *   <li>Giải ngân (duyệt phiếu giải ngân): khoá theo hợp đồng rồi kiểm lại
 *       Σ đã giải ngân + lần này ≤ tổng hạn mức; vượt thì từ chối, kể cả HSV đã duyệt.</li>
 * </ul>
 *
 * <p>Không còn dùng bảng {@code EContractBalance}: con số chụp một lần từ hàng hoá rồi trừ/cộng tay
 * sẽ lệch với hợp đồng ngay khi hàng hoá hoặc TSĐB đổi.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ContractCreditGuard {

    private final TreasuryProfileRepo treasuryProfileRepo;
    private final ErpContractModuleService erpContractModuleService;

    /** Ảnh chụp hạn mức của hợp đồng. */
    public record Snapshot(Long contractId, String contractCode, boolean selectableForLoan, BigDecimal totalLimit,
                           BigDecimal disbursed, BigDecimal available) {
    }

    public Snapshot snapshot(Long cid, String uid, Long contractId) {
        EContractCreditFacilityDTO facility = erpContractModuleService.getCreditFacility(cid, uid, contractId);
        BigDecimal limit = nz(facility.getTotalLimit());
        BigDecimal disbursed = nz(treasuryProfileRepo.sumDisbursedLcyByContract(cid, contractId, Constants.ENTITY_ACTIVE));
        return new Snapshot(contractId, facility.getContractCode(), facility.isSelectableForLoan(),
                limit, disbursed, limit.subtract(disbursed));
    }

    /**
     * Tạo/sửa HSV: hợp đồng phải ở trạng thái Phê duyệt / Hoàn thành ký, và {@code requestedLcy ≤ khả dụng}.
     * Không khoá — đây chỉ là chặn sớm, chốt chặn thật nằm ở lúc giải ngân.
     *
     * @return ảnh chụp đã dùng để kiểm tra (lưu lại limitAmount/balance tham khảo trên HSV).
     */
    public Snapshot assertCanCreateProfile(Long cid, String uid, Long contractId, BigDecimal requestedLcy) {
        // Hạn mức hợp đồng kiểm bằng ContractCreditGuard (số máy chủ tính) trong create()/update(),
        // không so với limitAmount do client gửi lên.
        // Hạn mức: số tiền đề nghị (bản tệ) ≤ khả dụng = tổng hạn mức − Σ đã giải ngân thực tế.
        // limitAmount/balance trên HSV ghi lại số máy chủ tính lúc tạo (chỉ để tham khảo), không tin số client gửi.
        if (contractId == null) return null;
        Snapshot s = snapshot(cid, uid, contractId);
        if (!s.selectableForLoan()) {
            log.info("Chặn tạo HSV: contractId={} không ở trạng thái Phê duyệt / Hoàn thành ký", contractId);
            throw new BusinessException(Constants.ValidationCode.contract_credit_contract_not_selectable);
        }
        if (nz(requestedLcy).compareTo(s.available()) > 0) {
            log.info("Chặn tạo HSV: contractId={} đề nghị={} khả dụng={}", contractId, requestedLcy, s.available());
            throw new BusinessException(Constants.ValidationCode.contract_balance_not_enough);
        }
        return s;
    }

    /**
     * Khoá giao dịch theo hợp đồng (pg_advisory_xact_lock, nhả khi transaction kết thúc). PHẢI gọi
     * TRƯỚC khi nạp entity HSV trong transaction: nạp trước thì entity giữ số đã giải ngân cũ, lần
     * cộng dồn sau đó đè mất phần của giao dịch vừa commit.
     */
    public void lock(Long cid, Long contractId) {
        if (contractId == null) return;
        treasuryProfileRepo.acquireLock(Objects.hash("contract_credit", cid, contractId));
    }

    /** Khoá nhiều hợp đồng theo thứ tự id tăng dần — hai transaction khoá cùng tập không thể chờ nhau vòng tròn. */
    public void lockAll(Long cid, java.util.Collection<Long> contractIds) {
        contractIds.stream().filter(Objects::nonNull).distinct().sorted().forEach(id -> lock(cid, id));
    }

    /**
     * Giải ngân: Σ đã giải ngân (đọc sau khi khoá) + {@code disburseLcy} ≤ tổng hạn mức.
     * Gọi sau {@link #lock(Long, Long)} trong cùng transaction với lần ghi giải ngân.
     */
    public void assertCanDisburse(Long cid, String uid, Long contractId, BigDecimal disburseLcy) {
        if (contractId == null || nz(disburseLcy).signum() <= 0) return;
        Snapshot s = snapshot(cid, uid, contractId);
        if (disburseLcy.compareTo(s.available()) > 0) {
            log.info("Từ chối giải ngân: contractId={} giải ngân={} khả dụng={}", contractId, disburseLcy, s.available());
            throw new BusinessException(Constants.ValidationCode.contract_credit_disbursement_exceeded);
        }
    }

    private static BigDecimal nz(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }
}
