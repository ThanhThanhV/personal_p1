package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.model.ApTransDetails;
import com.xdp.erp.accounting.model.ArTransDetails;
import com.xdp.erp.accounting.repo.ApTransDetailsRepo;
import com.xdp.erp.accounting.repo.ArTransDetailsRepo;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.erp.accounting.utils.SqlUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Số dư còn lại của dòng công nợ khi cấn trừ / thanh toán một phần.
 * <p>
 * Dòng gốc chỉ đóng (clearingStatus = 0) khi tổng các lần cấn trừ hợp lệ đủ số tiền của dòng; chưa đủ thì vẫn mở
 * để chọn thanh toán tiếp. Lần cấn trừ hợp lệ = dòng AP/AR tham chiếu tới dòng gốc (referenceItemId), thuộc chứng từ
 * đã duyệt, không bị huỷ. So theo nguyên tệ (baseAmount) để chênh lệch tỷ giá không làm dòng không bao giờ đóng.
 */
@Service
@RequiredArgsConstructor
public class ClearingBalanceService {

    private final ApTransDetailsRepo apTransDetailsRepo;
    private final ArTransDetailsRepo arTransDetailsRepo;

    /**
     * Số đã cấn trừ theo dòng gốc.
     *
     * @return rootId -> [nguyên tệ, quy đổi], trị tuyệt đối; dòng chưa cấn trừ không có trong map
     */
    public Map<Long, BigDecimal[]> clearedAmounts(Long cid, Collection<Long> rootIds, Long includeHeaderId, Long excludeHeaderId) {
        Map<Long, BigDecimal[]> result = new HashMap<>();
        if (rootIds == null || rootIds.isEmpty()) {
            return result;
        }
        merge(result, apTransDetailsRepo.sumClearedByRootIds(cid, rootIds, includeHeaderId, excludeHeaderId));
        merge(result, arTransDetailsRepo.sumClearedByRootIds(cid, rootIds, includeHeaderId, excludeHeaderId));
        return result;
    }

    /**
     * Số còn lại, giữ dấu của dòng gốc.
     *
     * @return [nguyên tệ, quy đổi]
     */
    public static BigDecimal[] remaining(BigDecimal rootBase, BigDecimal rootLocal, BigDecimal[] cleared) {
        BigDecimal clearedBase = cleared == null ? BigDecimal.ZERO : cleared[0];
        BigDecimal clearedLocal = cleared == null ? BigDecimal.ZERO : cleared[1];
        return new BigDecimal[]{remainingOf(rootBase, clearedBase), remainingOf(rootLocal, clearedLocal)};
    }

    /**
     * Tính lại trạng thái dòng gốc AP sau khi duyệt / từ chối / huỷ chứng từ cấn trừ.
     */
    public void refreshApRoot(Long cid, String uid, ApTransDetails root, Long includeHeaderId, Long excludeHeaderId) {
        boolean closed = isFullyCleared(cid, root.getId(), root.getBaseAmount(), root.getLocalAmount(), includeHeaderId, excludeHeaderId);
        root.setClearingStatus(closed ? Constants.CONTRA_STATUS_CLOSE : Constants.CONTRA_STATUS_OPEN);
        root.setBlockStatus(closed ? Constants.BLOCK_STATUS_CLOSE : Constants.BLOCK_STATUS_OPEN);
        root.setUpdateBy(uid);
        apTransDetailsRepo.save(root);
    }

    /**
     * Tính lại trạng thái dòng gốc AR (cấn trừ chéo AP-AR).
     */
    public void refreshArRoot(Long cid, String uid, ArTransDetails root, Long includeHeaderId, Long excludeHeaderId) {
        boolean closed = isFullyCleared(cid, root.getId(), root.getBaseAmount(), root.getLocalAmount(), includeHeaderId, excludeHeaderId);
        root.setClearingStatus(closed ? Constants.CONTRA_STATUS_CLOSE : Constants.CONTRA_STATUS_OPEN);
        root.setBlockStatus(closed ? Constants.BLOCK_STATUS_CLOSE : Constants.BLOCK_STATUS_OPEN);
        root.setUpdateBy(uid);
        arTransDetailsRepo.save(root);
    }

    private boolean isFullyCleared(Long cid, Long rootId, BigDecimal rootBase, BigDecimal rootLocal,
                                   Long includeHeaderId, Long excludeHeaderId) {
        BigDecimal[] cleared = clearedAmounts(cid, List.of(rootId), includeHeaderId, excludeHeaderId).get(rootId);
        if (cleared == null) {
            return false;
        }
        // Dòng không có nguyên tệ thì so theo quy đổi
        boolean useBase = rootBase != null && rootBase.signum() != 0;
        BigDecimal root = useBase ? rootBase.abs() : (rootLocal == null ? BigDecimal.ZERO : rootLocal.abs());
        BigDecimal clearedAmount = useBase ? cleared[0] : cleared[1];
        return clearedAmount.compareTo(root) >= 0;
    }

    private static BigDecimal remainingOf(BigDecimal root, BigDecimal cleared) {
        if (root == null) {
            return null;
        }
        BigDecimal left = root.abs().subtract(cleared).max(BigDecimal.ZERO);
        return root.signum() < 0 ? left.negate() : left;
    }

    private static void merge(Map<Long, BigDecimal[]> result, List<Map<String, Object>> rows) {
        for (Map<String, Object> row : rows) {
            Long rootId = SqlUtil.toLong(row.get("rootId"));
            BigDecimal base = SqlUtil.toBigDecimal(row.get("baseAmount"));
            BigDecimal local = SqlUtil.toBigDecimal(row.get("localAmount"));
            result.merge(rootId,
                    new BigDecimal[]{base == null ? BigDecimal.ZERO : base, local == null ? BigDecimal.ZERO : local},
                    (a, b) -> new BigDecimal[]{a[0].add(b[0]), a[1].add(b[1])});
        }
    }
}
