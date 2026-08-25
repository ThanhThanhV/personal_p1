package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.audit.ApOutgoingPaymentSignFixCandidateDTO;
import com.xdp.erp.accounting.dto.audit.ApOutgoingPaymentSignFixResultDTO;
import com.xdp.erp.accounting.model.ApTransDetails;
import com.xdp.erp.accounting.repo.ApTransDetailsRepo;
import com.xdp.erp.accounting.utils.Constants;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Sửa dữ liệu (KHÔNG chỉ đọc): đảo dấu lại ApTransDetails của các chứng từ thanh toán nhà cung cấp
 * (ApTransHeader.apDocType=3 - thanh toán NCC, postingType=1 - hạch toán bình thường) đang bị SAI
 * DẤU CẢ CHỨNG TỪ: dòng Nợ (recordType=1) đang âm -> trả về dương, và dòng Có (recordType=2) tương
 * ứng trong CÙNG chứng từ đang dương -> trả về âm. Đúng quy ước dùng chung toàn hệ thống: Nợ luôn
 * &gt;=0, Có luôn &lt;=0 (xem GlSignedAmountResolver, ApTransHeaderService#create()).
 * <p>
 * KHÔNG tự sửa GL ở đây. Với các chứng từ ĐÃ DUYỆT (transStage=approved), GlTransDetails tương ứng
 * đã được sinh ra từ dữ liệu AP sai dấu tại thời điểm duyệt, nên sau khi apply(dryRun=false) xong,
 * các dòng GL đó sẽ lệch dấu THUẦN TÚY so với AP vừa sửa (abs khớp, chỉ trái dấu) — đúng tập mà
 * {@link GlSignFixService} (endpoint POST /sign-convention-audit/fix-gl-sign) đã được viết và
 * verify sẵn để xử lý. Danh sách documentNumber cần chạy tiếp được trả về ở
 * {@code approvedDocumentNumbersNeedingGlFix} thay vì viết lại logic sửa GL ở đây.
 * <p>
 * Mặc định luôn dryRun=true (chỉ preview, không ghi DB) trừ khi gọi rõ dryRun=false.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ApPaymentSignFixService {

    private final ApTransDetailsRepo apTransDetailsRepo;

    private static final int DEFAULT_LIMIT = 200;
    private static final int MAX_LIMIT = 2000;

    public List<ApOutgoingPaymentSignFixCandidateDTO> findCandidates(Long cid) {
        return apTransDetailsRepo.findOutgoingPaymentSignFixCandidates(cid);
    }

    @Transactional
    public ApOutgoingPaymentSignFixResultDTO apply(Long cid, String uid, boolean dryRun, Integer limit) {
        int effectiveLimit = normalizeLimit(limit);
        List<ApOutgoingPaymentSignFixCandidateDTO> candidates = findCandidates(cid);

        Set<Long> headerIds = new LinkedHashSet<>();
        Set<String> approvedDocsNeedingGlFix = new LinkedHashSet<>();
        for (ApOutgoingPaymentSignFixCandidateDTO c : candidates) {
            headerIds.add(c.getApTransHeaderId());
            if (Objects.equals(c.getTransStage(), Constants.TRANSACTION_HEADER_STATUS.approved.v())) {
                approvedDocsNeedingGlFix.add(c.getDocumentNumber());
            }
        }

        int updated = 0;
        if (!dryRun && !candidates.isEmpty()) {
            for (ApOutgoingPaymentSignFixCandidateDTO c : candidates) {
                Optional<ApTransDetails> detailOpt = apTransDetailsRepo.findByCompanyIdAndId(cid, c.getApDetailId());
                if (detailOpt.isEmpty()) {
                    log.warn("[AP_PAYMENT_SIGN_FIX] ApTransDetails not found, skip: id={}", c.getApDetailId());
                    continue;
                }
                ApTransDetails detail = detailOpt.get();
                // Re-check ngay trước khi ghi để tránh race condition / dữ liệu đã đổi giữa lúc query
                // candidate và lúc apply (ví dụ đã được fix bởi 1 lần chạy khác).
                if (detail.getLocalAmount() == null || detail.getBaseAmount() == null
                        || c.getLocalAmountCurrent() == null || c.getBaseAmountCurrent() == null
                        || detail.getLocalAmount().compareTo(c.getLocalAmountCurrent()) != 0
                        || detail.getBaseAmount().compareTo(c.getBaseAmountCurrent()) != 0) {
                    log.warn("[AP_PAYMENT_SIGN_FIX] ApTransDetails id={} amount changed since candidate scan, skip", c.getApDetailId());
                    continue;
                }
                detail.setLocalAmount(detail.getLocalAmount().negate());
                detail.setBaseAmount(detail.getBaseAmount().negate());
                detail.setUpdateBy(uid);
                apTransDetailsRepo.save(detail);
                updated++;
            }

            log.info("[AP_PAYMENT_SIGN_FIX] cid={} applied: apDetailsUpdated={}, headersAffected={}, " +
                            "approvedHeadersNeedingGlFix={}",
                    cid, updated, headerIds.size(), approvedDocsNeedingGlFix);
        }

        return ApOutgoingPaymentSignFixResultDTO.builder()
                .companyId(cid)
                .dryRun(dryRun)
                .returnedLimit(effectiveLimit)
                .candidateCount(candidates.size())
                .apDetailsUpdated(updated)
                .headersAffected(headerIds.size())
                .approvedDocumentNumbersNeedingGlFix(new ArrayList<>(approvedDocsNeedingGlFix))
                .candidates(candidates.stream().limit(effectiveLimit).collect(Collectors.toList()))
                .build();
    }

    private int normalizeLimit(Integer limit) {
        if (limit == null || limit <= 0) return DEFAULT_LIMIT;
        return Math.min(limit, MAX_LIMIT);
    }
}
