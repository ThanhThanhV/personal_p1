package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.audit.GlSignFixCandidateDTO;
import com.xdp.erp.accounting.dto.audit.GlSignFixResultDTO;
import com.xdp.erp.accounting.model.GlTransDetails;
import com.xdp.erp.accounting.model.OffsettingAccountItem;
import com.xdp.erp.accounting.repo.ApTransDetailsRepo;
import com.xdp.erp.accounting.repo.ArTransDetailsRepo;
import com.xdp.erp.accounting.repo.GlTransDetailsRepo;
import com.xdp.erp.accounting.repo.OffsettingItemRepo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Sửa dữ liệu (KHÔNG chỉ đọc): đảo dấu lại các dòng GlTransDetails đang lệch dấu THUẦN TÚY
 * (abs bằng nhau, chỉ trái dấu) so với dòng ApTransDetails/ArTransDetails nguồn — hệ quả của bug
 * FE gửi sai dấu khi sửa chứng từ GL (xem GlTransHeaderService.update()). AP/AR được coi là
 * nguồn chuẩn, không bị sửa.
 * <p>
 * Chỉ áp dụng cho các dòng lệch dấu thuần túy (magnitude khớp) — dòng lệch cả số tiền bị loại ra
 * ở tầng query (ApTransDetailsRepo/ArTransDetailsRepo#findGlSignFixCandidates), không được tool
 * này đụng vào.
 * <p>
 * Mặc định luôn dryRun=true (chỉ preview, không ghi DB) trừ khi gọi rõ dryRun=false.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GlSignFixService {

    private final ApTransDetailsRepo apTransDetailsRepo;
    private final ArTransDetailsRepo arTransDetailsRepo;
    private final GlTransDetailsRepo glTransDetailsRepo;
    private final OffsettingItemRepo offsettingItemRepo;

    private static final int DEFAULT_LIMIT = 200;
    private static final int MAX_LIMIT = 2000;

    public List<GlSignFixCandidateDTO> findCandidates(Long cid, Instant fromDate, Instant toDate) {
        List<GlSignFixCandidateDTO> result = new ArrayList<>();
        result.addAll(apTransDetailsRepo.findGlSignFixCandidates(cid, fromDate, toDate));
        result.addAll(arTransDetailsRepo.findGlSignFixCandidates(cid, fromDate, toDate));
        return result;
    }

    @Transactional
    public GlSignFixResultDTO apply(Long cid, String uid, Instant fromDate, Instant toDate,
                                     boolean dryRun, Integer limit) {
        int effectiveLimit = normalizeLimit(limit);
        List<GlSignFixCandidateDTO> candidates = findCandidates(cid, fromDate, toDate);

        int glUpdated = 0;
        int offsettingUpdated = 0;

        if (!dryRun && !candidates.isEmpty()) {
            List<Long> glDetailIds = candidates.stream()
                    .map(GlSignFixCandidateDTO::getGlDetailId)
                    .distinct()
                    .collect(Collectors.toList());

            // 1) Đảo dấu gl_trans_details cho từng dòng candidate
            for (GlSignFixCandidateDTO c : candidates) {
                Optional<GlTransDetails> glOpt = glTransDetailsRepo.findByCompanyIdAndId(cid, c.getGlDetailId());
                if (glOpt.isEmpty()) {
                    log.warn("[GL_SIGN_FIX] GlTransDetails not found, skip: id={}", c.getGlDetailId());
                    continue;
                }
                GlTransDetails gl = glOpt.get();
                // Re-check ngay trước khi ghi để tránh race condition / dữ liệu đã đổi giữa lúc
                // query candidate và lúc apply (ví dụ đã được fix bởi 1 lần chạy khác).
                if (gl.getLocalAmount() == null || c.getGlLocalAmountCurrent() == null
                        || gl.getLocalAmount().compareTo(c.getGlLocalAmountCurrent()) != 0) {
                    log.warn("[GL_SIGN_FIX] GlTransDetails id={} amount changed since candidate scan, skip", c.getGlDetailId());
                    continue;
                }
                if (gl.getLocalAmount() != null) {
                    gl.setLocalAmount(gl.getLocalAmount().negate());
                }
                if (gl.getTransactionAmount() != null) {
                    gl.setTransactionAmount(gl.getTransactionAmount().negate());
                }
                gl.setUpdateBy(uid);
                glTransDetailsRepo.save(gl);
                glUpdated++;
            }

            // 2) Recompute lại offsetting_account_item liên quan (localAmount/transactionAmount =
            // abs(gl mới) — về số học không đổi so với trước vì vốn đã lưu abs(), nhưng vẫn recompute
            // tường minh từ gl_trans_details đã sửa để đảm bảo đồng bộ, thay vì giả định.
            List<OffsettingAccountItem> offsettingItems =
                    offsettingItemRepo.findByCompanyIdAndReferenceGlDetailIdIn(cid, glDetailIds);
            for (OffsettingAccountItem oi : offsettingItems) {
                boolean touched = false;
                if (oi.getReferenceDebitId() != null && glDetailIds.contains(oi.getReferenceDebitId())) {
                    Optional<GlTransDetails> gl = glTransDetailsRepo.findByCompanyIdAndId(cid, oi.getReferenceDebitId());
                    if (gl.isPresent()) {
                        oi.setLocalAmount(absOrZero(gl.get().getLocalAmount()));
                        oi.setTransactionAmount(absOrZero(gl.get().getTransactionAmount()));
                        touched = true;
                    }
                }
                if (oi.getReferenceCreditId() != null && glDetailIds.contains(oi.getReferenceCreditId())) {
                    Optional<GlTransDetails> gl = glTransDetailsRepo.findByCompanyIdAndId(cid, oi.getReferenceCreditId());
                    if (gl.isPresent()) {
                        oi.setLocalAmount(absOrZero(gl.get().getLocalAmount()));
                        oi.setTransactionAmount(absOrZero(gl.get().getTransactionAmount()));
                        touched = true;
                    }
                }
                if (touched) {
                    oi.setUpdateBy(uid);
                    offsettingItemRepo.save(oi);
                    offsettingUpdated++;
                }
            }

            log.info("[GL_SIGN_FIX] cid={} applied: glDetailsUpdated={}, offsettingItemsUpdated={}, fromDate={}, toDate={}",
                    cid, glUpdated, offsettingUpdated, fromDate, toDate);
        }

        return GlSignFixResultDTO.builder()
                .companyId(cid)
                .fromDate(fromDate)
                .toDate(toDate)
                .dryRun(dryRun)
                .returnedLimit(effectiveLimit)
                .candidateCount(candidates.size())
                .glDetailsUpdated(glUpdated)
                .offsettingItemsUpdated(offsettingUpdated)
                .candidates(candidates.stream().limit(effectiveLimit).toList())
                .build();
    }

    private BigDecimal absOrZero(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v.abs();
    }

    private int normalizeLimit(Integer limit) {
        if (limit == null || limit <= 0) return DEFAULT_LIMIT;
        return Math.min(limit, MAX_LIMIT);
    }
}
