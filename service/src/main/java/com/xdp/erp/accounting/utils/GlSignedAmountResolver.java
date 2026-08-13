package com.xdp.erp.accounting.utils;

import com.xdp.erp.accounting.model.GlTransDetails;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Dùng chung giữa GLGeneralLedger (GlTransHeaderService), reportTrialBalance (TrialBalanceService)
 * và reportDetailAccount (ReportDetailAccountService): tra số tiền CÓ DẤU thật của 1 vế Nợ/Có, ưu
 * tiên GlTransDetails.localAmount (không abs()) thay vì OffsettingAccountItem.localAmount (luôn
 * dương, che mất case hạch toán âm). Mirror của GlTransHeaderService#resolveGlSignedAmount —
 * KHÔNG sửa lại private method đó nữa (đã verify đúng), chỉ dùng class này cho code mới.
 * <p>
 * referenceId (referenceDebitId/referenceCreditId của OffsettingAccountItem) tùy nguồn tạo có thể là
 * referenceItemId (tra qua mapRefItemIdAndRecordType) hoặc là chính id của GlTransDetails (tra trực
 * tiếp qua mapGlDetailsById) — thử lần lượt cả 2, cuối cùng mới rơi về fallback.
 */
public final class GlSignedAmountResolver {

    private GlSignedAmountResolver() {
    }

    public static Map<Long, Map<Integer, GlTransDetails>> buildRefItemIdRecordTypeMap(List<GlTransDetails> glTransDetailsList) {
        Map<Long, Map<Integer, GlTransDetails>> map = new HashMap<>();
        if (glTransDetailsList == null) {
            return map;
        }
        for (GlTransDetails detail : glTransDetailsList) {
            if (detail.getReferenceItemId() == null || detail.getRecordType() == null) {
                continue;
            }
            map.computeIfAbsent(detail.getReferenceItemId(), k -> new HashMap<>())
                    .putIfAbsent(detail.getRecordType(), detail);
        }
        return map;
    }

    public static Map<Long, GlTransDetails> buildGlDetailsByIdMap(List<GlTransDetails> glTransDetailsList) {
        Map<Long, GlTransDetails> map = new HashMap<>();
        if (glTransDetailsList == null) {
            return map;
        }
        for (GlTransDetails detail : glTransDetailsList) {
            if (detail.getId() != null) {
                map.putIfAbsent(detail.getId(), detail);
            }
        }
        return map;
    }

    private static GlTransDetails getByRefAndType(
            Map<Long, Map<Integer, GlTransDetails>> mapRefItemIdAndRecordType,
            Long referenceItemId,
            Integer recordType
    ) {
        if (referenceItemId == null || recordType == null) {
            return null;
        }
        Map<Integer, GlTransDetails> byType = mapRefItemIdAndRecordType.get(referenceItemId);
        return byType == null ? null : byType.get(recordType);
    }

    public static BigDecimal resolveSignedAmount(
            Map<Long, Map<Integer, GlTransDetails>> mapRefItemIdAndRecordType,
            Map<Long, GlTransDetails> mapGlDetailsById,
            Long referenceId,
            Integer recordType,
            BigDecimal fallback
    ) {
        if (referenceId == null) {
            return fallback;
        }
        GlTransDetails byRef = getByRefAndType(mapRefItemIdAndRecordType, referenceId, recordType);
        if (byRef != null && byRef.getLocalAmount() != null) {
            return byRef.getLocalAmount();
        }
        GlTransDetails byId = mapGlDetailsById.get(referenceId);
        if (byId != null && byId.getLocalAmount() != null) {
            return byId.getLocalAmount();
        }
        return fallback;
    }

    /**
     * Trả về magnitude (luôn &gt;=0) DÙNG CHUNG cho cả 2 vế Nợ/Có của CÙNG 1 cặp bút toán — tránh
     * lệch tổng Nợ/Có khi 1 vế tra được GL thật còn vế kia rơi fallback với magnitude khác (xem
     * GlTransHeaderService#GLGeneralLedger) — cùng cờ "hạch toán âm" (dấu ngược quy ước: Nợ phải
     * &gt;=0, Có phải &lt;=0). Bên gọi tự áp dấu hiển thị theo đúng quy ước riêng của report đó
     * (GL journal: Có dương bình thường; báo cáo chi tiết tài khoản: Có âm bình thường — 2 quy ước
     * khác nhau có chủ đích, KHÔNG đồng nhất ở đây).
     */
    public static ResolvedPair resolvePair(
            Map<Long, Map<Integer, GlTransDetails>> mapRefItemIdAndRecordType,
            Map<Long, GlTransDetails> mapGlDetailsById,
            Long referenceDebitId,
            Long referenceCreditId,
            BigDecimal fallbackMagnitude,
            boolean fallbackIsReversed
    ) {
        BigDecimal resolvedDebitLeg = resolveSignedAmount(mapRefItemIdAndRecordType, mapGlDetailsById,
                referenceDebitId, Constants.TRANSACTION_RECORD_TYPE_DEBIT, null);
        BigDecimal resolvedCreditLeg = resolveSignedAmount(mapRefItemIdAndRecordType, mapGlDetailsById,
                referenceCreditId, Constants.TRANSACTION_RECORD_TYPE_CREDIT, null);

        BigDecimal safeFallbackMagnitude = fallbackMagnitude == null ? BigDecimal.ZERO : fallbackMagnitude.abs();

        BigDecimal magnitude = resolvedDebitLeg != null ? resolvedDebitLeg.abs()
                : resolvedCreditLeg != null ? resolvedCreditLeg.abs()
                : safeFallbackMagnitude;

        boolean isReversed = resolvedDebitLeg != null ? resolvedDebitLeg.signum() < 0
                : resolvedCreditLeg != null ? resolvedCreditLeg.signum() > 0
                : fallbackIsReversed;

        return new ResolvedPair(magnitude, isReversed);
    }

    public record ResolvedPair(BigDecimal magnitude, boolean reversed) {
    }
}
