package com.xdp.bidv.service;

import com.xdp.bidv.model.BidvBalanceTransaction;
import com.xdp.bidv.repo.BidvBalanceTransactionRepo;
import com.xdp.bidv.response.BankTransactionMappedCountResponse;
import com.xdp.erp.accounting.new_feature.service.BankTransactionLinker;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.lib.exceptions.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class BankTransactionPoolService implements BankTransactionLinker {

    private static final int TREASURY_TYPE_DEBIT_NOTE = 3;
    private static final int TREASURY_TYPE_CREDIT_NOTE = 4;
    private static final String DORC_DEBIT = "D";
    private static final String DORC_CREDIT = "C";
    private static final String ALREADY_LINKED = "Giao dịch ngân hàng đã được liên kết với chứng từ khác";
    private static final DateTimeFormatter BIDV_DATE_TIME = DateTimeFormatter.ofPattern("ddMMyyHHmmss");
    private static final ZoneId BIDV_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final BidvBalanceTransactionRepo transactionRepo;

    public Page<Map<String, Object>> search(Long companyId, String search, String dorc, Integer mapped, Pageable pageable) {
        return transactionRepo.searchPool(companyId, search, dorc, mapped, pageable).map(this::withTransactionTime);
    }

    /**
     * Tổng số giao dịch đã liên kết / chưa liên kết treasury_payment, lọc giống màn danh sách.
     *
     * @param dorc D = báo nợ, C = báo có, null = tất cả
     */
    public BankTransactionMappedCountResponse countByMapped(Long companyId, String search, String dorc) {
        Map<String, Object> row = transactionRepo.countPoolByMapped(companyId, search, dorc, -1);
        return BankTransactionMappedCountResponse.builder()
                .totalMapped(toLong(row, "totalMapped"))
                .totalUnmapped(toLong(row, "totalUnmapped"))
                .build();
    }

    private static Long toLong(Map<String, Object> row, String key) {
        Object value = row == null ? null : row.get(key);
        return value instanceof Number number ? number.longValue() : 0L;
    }

    public Map<String, Object> getDetail(Long companyId, Long id) {
        return transactionRepo.findPoolDetail(companyId, id)
                .map(this::withTransactionTime)
                .orElseThrow(() -> new BusinessException(Constants.ValidationCode.data_not_found));
    }

    @Override
    @Transactional
    public void link(Long companyId, Long bankTransactionId, Long treasuryPaymentId, Integer treasuryType) {
        String error = checkLinkable(companyId, bankTransactionId, treasuryType);
        if (error != null) {
            throw new BusinessException(error);
        }
        // Kiểm tra lại trong câu UPDATE để hai người cùng liên kết thì chỉ một người thành công
        if (transactionRepo.linkIfAvailable(companyId, bankTransactionId, treasuryPaymentId) == 0) {
            throw new BusinessException(ALREADY_LINKED);
        }
    }

    @Override
    public String checkLinkable(Long companyId, Long bankTransactionId, Integer treasuryType) {
        BidvBalanceTransaction transaction = transactionRepo.findByIdAndCompanyId(bankTransactionId, companyId).orElse(null);
        if (transaction == null) {
            return "Không tìm thấy giao dịch ngân hàng " + bankTransactionId;
        }
        String dorc = expectedDorc(treasuryType);
        if (dorc == null) {
            return "Chỉ giấy báo nợ và giấy báo có mới được liên kết giao dịch ngân hàng";
        }
        if (!dorc.equals(transaction.getDorc())) {
            return "Giao dịch ngân hàng không đúng loại nợ/có của chứng từ";
        }
        if (transaction.getTreasuryPaymentId() != null) {
            return ALREADY_LINKED;
        }
        return null;
    }

    @Override
    @Transactional
    public void unlink(Long companyId, Long treasuryPaymentId) {
        transactionRepo.unlinkByTreasuryPaymentId(companyId, treasuryPaymentId);
    }

    @Override
    public Long findLinkedTransactionId(Long companyId, Long treasuryPaymentId) {
        return transactionRepo.findIdByTreasuryPaymentId(companyId, treasuryPaymentId).orElse(null);
    }

    private String expectedDorc(Integer treasuryType) {
        if (treasuryType != null && treasuryType == TREASURY_TYPE_DEBIT_NOTE) {
            return DORC_DEBIT;
        }
        if (treasuryType != null && treasuryType == TREASURY_TYPE_CREDIT_NOTE) {
            return DORC_CREDIT;
        }
        return null;
    }

    private Map<String, Object> withTransactionTime(Map<String, Object> row) {
        Map<String, Object> result = new HashMap<>(row);
        result.put("transactionTime", parseTransactionTime(
                (String) row.get("transDate"), (String) row.get("transTime")));
        return result;
    }

    /**
     * BIDV gửi ngày dạng ddMMyy và giờ dạng HHmmss theo giờ Việt Nam.
     *
     * @return null nếu không đọc được, để màn hình hiển thị nguyên giá trị gốc
     */
    private Instant parseTransactionTime(String transDate, String transTime) {
        if (transDate == null || transDate.isBlank()) {
            return null;
        }
        String time = transTime == null || transTime.isBlank() ? "000000" : transTime;
        try {
            return LocalDateTime.parse(transDate + time, BIDV_DATE_TIME).atZone(BIDV_ZONE).toInstant();
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}
