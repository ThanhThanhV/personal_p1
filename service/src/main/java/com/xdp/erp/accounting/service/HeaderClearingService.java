package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.model.ApTransDetails;
import com.xdp.erp.accounting.model.ApTransHeader;
import com.xdp.erp.accounting.model.ArTransDetails;
import com.xdp.erp.accounting.model.ArTransHeader;
import com.xdp.erp.accounting.repo.ApTransDetailsRepo;
import com.xdp.erp.accounting.repo.ApTransHeaderRepo;
import com.xdp.erp.accounting.repo.ArTransDetailsRepo;
import com.xdp.erp.accounting.repo.ArTransHeaderRepo;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.erp.accounting.utils.SqlUtil;
import com.xdp.lib.exceptions.BusinessException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

import static com.xdp.erp.accounting.utils.ErrorUtil.errorMessage;

/**
 * Công nợ theo hoá đơn: tính lại tổng công nợ, số đã thanh toán / cấn trừ, trạng thái đóng và khoá ở cấp
 * header AP/AR (ap_trans_header / ar_trans_header). Xem docs/thanh-toan-theo-hoa-don.md.
 * <p>
 * Mọi giá trị được TÍNH LẠI TỪ DỮ LIỆU DÒNG mỗi lần gọi (không cộng dồn), nên gọi lặp lại an toàn và tự sửa sai lệch:
 * <ul>
 *   <li><b>Dòng công nợ</b> của header: dòng hiệu lực, TK thuộc TK công nợ (vendor cho AP, customer cho AR),
 *       cùng đối tượng với header, không tham chiếu dòng AP/AR khác (referenceItemId null, tự tham chiếu,
 *       hoặc trỏ ra ngoài AP/AR như dòng nhập / xuất kho SCM của hoá đơn tạo từ SCM).
 *       Bao gồm cả "dòng còn lại" trên phiếu chi/thu và ứng trước.</li>
 *   <li><b>Số đã thanh toán</b>: tổng các dòng AP/AR tham chiếu tới dòng công nợ, thuộc chứng từ đã duyệt và
 *       không bị huỷ - cùng quy tắc {@link ClearingBalanceService#clearedAmounts}.</li>
 *   <li><b>Đóng</b> khi số đã thanh toán đủ tổng công nợ (so theo nguyên tệ; chứng từ không có nguyên tệ thì so
 *       theo quy đổi). Chứng từ huỷ / bị huỷ luôn đóng.</li>
 *   <li><b>Khoá</b> khi có chứng từ nháp / chờ duyệt (không phải chứng từ huỷ) tham chiếu tới dòng công nợ.</li>
 * </ul>
 * Giai đoạn 2: header là nguồn chính. Trạng thái của chứng từ đã duyệt được đồng bộ xuống mọi dòng công nợ của nó
 * (clearingStatus/blockStatus của dòng = của header), ghi đè kết quả tính theo từng dòng của logic cũ, để các
 * query/báo cáo còn đọc trạng thái dòng vẫn đúng. Không đặt @Transactional ở class: các hàm chạy trong transaction
 * của nơi gọi, riêng {@link #recalcAll} tự mở transaction theo lô.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class HeaderClearingService {

    private static final int RECALC_BATCH_SIZE = 500;
    private static final int APPROVED = 3;
    /** Sai số cho phép khi so số tiền thanh toán với số còn lại (làm tròn). */
    private static final BigDecimal AMOUNT_TOLERANCE = new BigDecimal("0.01");

    private final ApTransHeaderRepo apTransHeaderRepo;
    private final ArTransHeaderRepo arTransHeaderRepo;
    private final ApTransDetailsRepo apTransDetailsRepo;
    private final ArTransDetailsRepo arTransDetailsRepo;
    private final ClearingBalanceService clearingBalanceService;
    private final ErpMdModuleService erpMdModuleService;
    private final PlatformTransactionManager transactionManager;

    public enum Module {AP, AR}

    /** Dòng của chứng từ đang lập: id (null khi thêm mới), TK, dòng tham chiếu. */
    public record LineRef(Long id, Long accountId, Long referenceItemId) {
    }

    /** Một dòng thanh toán / cấn trừ trên chứng từ đang lập: dòng công nợ được tham chiếu và số tiền trả. */
    public record PaymentRef(Long referenceItemId, BigDecimal baseAmount, BigDecimal localAmount) {
    }

    // ------------------------------------------------------------------ tính lại (hook ở các luồng nghiệp vụ)

    /**
     * Các header (AP và AR) bị ảnh hưởng bởi chứng từ: chính nó và các chứng từ mà dòng của nó đang tham chiếu tới.
     * Gọi TRƯỚC khi sửa/xoá dòng nếu dòng cũ có thể bị xoá cứng, rồi truyền kết quả vào {@link #recalc}.
     */
    public Affected collectAffected(Long cid, Module module, Long headerId) {
        Affected affected = new Affected();
        if (cid == null || headerId == null) {
            return affected;
        }
        if (module == Module.AP) {
            affected.apHeaderIds.add(headerId);
        } else {
            affected.arHeaderIds.add(headerId);
        }
        // Cấp 1: chứng từ mà chứng từ này tham chiếu tới (phiếu chi -> hoá đơn)
        Set<Long> apLevel1 = new HashSet<>();
        Set<Long> arLevel1 = new HashSet<>();
        List<Long> referencedItemIds = module == Module.AP
                ? apTransDetailsRepo.findReferencedItemIds(cid, headerId)
                : arTransDetailsRepo.findReferencedItemIds(cid, headerId);
        addHeadersOfItems(cid, referencedItemIds, apLevel1, arLevel1);
        // Chứng từ huỷ: luồng duyệt huỷ tìm chứng từ gốc theo rootDocumentNumber (không theo referenceItemId) rồi
        // đánh dấu bị huỷ. Dòng chứng từ huỷ có thể không tham chiếu dòng AP/AR của chứng từ gốc (vd. hoá đơn tạo từ
        // SCM: tham chiếu dòng nhập kho SCM) nên phải lấy thêm chứng từ gốc theo số chứng từ, như luồng huỷ.
        addCancelledRoots(cid, module, headerId, apLevel1, arLevel1);
        apLevel1.remove(module == Module.AP ? headerId : null);
        arLevel1.remove(module == Module.AR ? headerId : null);
        affected.apHeaderIds.addAll(apLevel1);
        affected.arHeaderIds.addAll(arLevel1);

        // Cấp 2: chứng từ huỷ tham chiếu dòng của phiếu chi/thu gốc (không tham chiếu thẳng hoá đơn) - duyệt huỷ làm
        // phiếu gốc bị huỷ nên hoá đơn mà phiếu gốc trả cũng phải tính lại (mở lại để thanh toán tiếp)
        List<Long> level2ItemIds = new ArrayList<>();
        if (!apLevel1.isEmpty()) {
            level2ItemIds.addAll(apTransDetailsRepo.findReferencedItemIdsByHeaderIds(cid, apLevel1));
        }
        if (!arLevel1.isEmpty()) {
            level2ItemIds.addAll(arTransDetailsRepo.findReferencedItemIdsByHeaderIds(cid, arLevel1));
        }
        addHeadersOfItems(cid, level2ItemIds, affected.apHeaderIds, affected.arHeaderIds);
        return affected;
    }

    private void addCancelledRoots(Long cid, Module module, Long headerId, Set<Long> apHeaderIds, Set<Long> arHeaderIds) {
        Integer cancelStatus;
        String rootDocumentNumber;
        Long periodId;
        if (module == Module.AP) {
            ApTransHeader h = apTransHeaderRepo.findByCompanyIdAndId(cid, headerId).orElse(null);
            if (h == null) {
                return;
            }
            cancelStatus = h.getCancelStatus();
            rootDocumentNumber = h.getRootDocumentNumber();
            periodId = h.getPeriodId();
        } else {
            ArTransHeader h = arTransHeaderRepo.findByCompanyIdAndId(cid, headerId).orElse(null);
            if (h == null) {
                return;
            }
            cancelStatus = h.getCancelStatus();
            rootDocumentNumber = h.getRootDocumentNumber();
            periodId = h.getPeriodId();
        }
        if (!Objects.equals(cancelStatus, Constants.CANCEL_STATUS_OPEN) || rootDocumentNumber == null || rootDocumentNumber.isBlank()) {
            return;
        }
        // Luồng duyệt huỷ (AP/AR changeStage) huỷ cả chứng từ AP lẫn AR cùng số gốc
        apTransHeaderRepo.findByCompanyIdAndDocumentNumberAndPeriodId(cid, rootDocumentNumber, periodId)
                .forEach(root -> apHeaderIds.add(root.getId()));
        arTransHeaderRepo.findByCompanyIdAndDocumentNumberAndPeriodId(cid, rootDocumentNumber, periodId)
                .forEach(root -> arHeaderIds.add(root.getId()));
    }

    private void addHeadersOfItems(Long cid, Collection<Long> itemIds, Set<Long> apHeaderIds, Set<Long> arHeaderIds) {
        if (itemIds == null || itemIds.isEmpty()) {
            return;
        }
        apHeaderIds.addAll(apTransDetailsRepo.findHeaderIdsByItemIds(cid, itemIds));
        arHeaderIds.addAll(arTransDetailsRepo.findHeaderIdsByItemIds(cid, itemIds));
    }

    /**
     * Tính lại header của chứng từ và các chứng từ nó tham chiếu tới (gộp thêm {@code before} nếu có).
     * Lỗi chỉ ghi log, không chặn nghiệp vụ. Ngoại lệ: lỗi phát sinh bên trong một bean @Transactional tham gia
     * transaction của nơi gọi (vd. ErpMdModuleService khi MD service lỗi, lỗi JPA) vẫn đánh dấu rollback-only - trường
     * hợp này luồng nghiệp vụ vốn cũng gọi MD service nên đã lỗi từ trước.
     */
    public void recalcForDocumentSafely(Long cid, String uid, Module module, Long headerId, Affected before) {
        // Không trong transaction (vd. ApTransHeaderService.update/changeStage): mỗi lần save là 1 transaction riêng,
        // xung đột version với request khác (2 phiếu cùng duyệt cho 1 hoá đơn) thì tính lại 1 lần nữa từ dữ liệu mới.
        // Trong transaction thì không thử lại được (transaction đã bị đánh dấu rollback) - để lỗi đi lên như luồng cũ.
        int attempts = TransactionSynchronizationManager.isActualTransactionActive() ? 1 : 2;
        for (int attempt = 1; attempt <= attempts; attempt++) {
            try {
                Affected affected = collectAffected(cid, module, headerId);
                if (before != null) {
                    affected.merge(before);
                }
                recalc(cid, uid, affected);
                return;
            } catch (OptimisticLockingFailureException e) {
                if (attempt == attempts) {
                    log.error("[HEADER_CLEARING] recalc conflict: cid={}, module={}, headerId={}", cid, module, headerId, e);
                }
            } catch (Exception e) {
                log.error("[HEADER_CLEARING] recalc failed: cid={}, module={}, headerId={}", cid, module, headerId, e);
                return;
            }
        }
    }

    public void recalcForDocumentSafely(Long cid, String uid, Module module, Long headerId) {
        recalcForDocumentSafely(cid, uid, module, headerId, null);
    }

    /**
     * Tính lại đúng các header được truyền vào (không lan sang chứng từ được tham chiếu) - dùng cho import hàng loạt
     * ghi thẳng bằng JDBC. Lỗi chỉ ghi log.
     */
    public void recalcHeadersSafely(Long cid, String uid, Module module, Collection<Long> headerIds) {
        if (headerIds == null || headerIds.isEmpty()) {
            return;
        }
        try {
            Affected affected = new Affected();
            (module == Module.AP ? affected.apHeaderIds : affected.arHeaderIds).addAll(headerIds);
            recalc(cid, uid, affected);
        } catch (Exception e) {
            log.error("[HEADER_CLEARING] recalc headers failed: cid={}, module={}, count={}", cid, module, headerIds.size(), e);
        }
    }

    /** Tính lại các header trong {@code affected}. */
    public void recalc(Long cid, String uid, Affected affected) {
        if (affected == null || affected.isEmpty()) {
            return;
        }
        AccountCache accounts = new AccountCache(cid, uid);
        recalcAp(cid, affected.apHeaderIds, accounts);
        recalcAr(cid, affected.arHeaderIds, accounts);
    }

    /**
     * Tính lại toàn bộ chứng từ AP/AR của công ty, mỗi lô một transaction. Dùng sau khi thêm cột (backfill) và để
     * đối soát định kỳ.
     *
     * @return [số header AP, số header AR] đã xử lý
     */
    public int[] recalcAll(Long cid, String uid) {
        TransactionTemplate tx = newTransaction();
        AccountCache accounts = new AccountCache(cid, uid);
        int[] counts = new int[3]; // [AP, AR, số chứng từ thuộc lô lỗi]

        long afterId = 0L;
        while (true) {
            List<Long> ids = apTransHeaderRepo.findActiveIdsAfter(cid, afterId, PageRequest.of(0, RECALC_BATCH_SIZE));
            if (ids.isEmpty()) {
                break;
            }
            runBatch(tx, () -> recalcAp(cid, ids, accounts), ids, Module.AP, cid, accounts, counts);
            counts[0] += ids.size();
            afterId = ids.getLast();
        }

        afterId = 0L;
        while (true) {
            List<Long> ids = arTransHeaderRepo.findActiveIdsAfter(cid, afterId, PageRequest.of(0, RECALC_BATCH_SIZE));
            if (ids.isEmpty()) {
                break;
            }
            runBatch(tx, () -> recalcAr(cid, ids, accounts), ids, Module.AR, cid, accounts, counts);
            counts[1] += ids.size();
            afterId = ids.getLast();
        }
        log.info("[HEADER_CLEARING] recalcAll done: cid={}, ap={}, ar={}, failed={}", cid, counts[0], counts[1], counts[2]);
        return counts;
    }

    /**
     * Mỗi lô 1 transaction; lô lỗi (vd. xung đột version với người dùng đang sửa) thì tính lại từng chứng từ để không
     * bỏ cả lô, chứng từ vẫn lỗi chỉ ghi log và đếm.
     */
    private void runBatch(TransactionTemplate tx, Runnable batch, List<Long> ids, Module module, Long cid,
                          AccountCache accounts, int[] counts) {
        try {
            tx.executeWithoutResult(s -> batch.run());
            return;
        } catch (Exception e) {
            log.warn("[HEADER_CLEARING] recalcAll batch failed, retry one by one: cid={}, module={}, from={}", cid, module, ids.getFirst(), e);
        }
        for (Long id : ids) {
            try {
                tx.executeWithoutResult(s -> {
                    if (module == Module.AP) {
                        recalcAp(cid, List.of(id), accounts);
                    } else {
                        recalcAr(cid, List.of(id), accounts);
                    }
                });
            } catch (Exception e) {
                counts[2]++;
                log.error("[HEADER_CLEARING] recalcAll failed: cid={}, module={}, headerId={}", cid, module, id, e);
            }
        }
    }

    /**
     * Chỉ tính các chứng từ đã duyệt CHƯA có số liệu ở header (payable_base_amount null) của công ty - nhanh hơn
     * {@link #recalcAll} (tính lại toàn bộ). Gọi qua API {@code POST /header-clearing/recalc-missing} ngay sau khi deploy
     * (backfill) và khi nghi có chứng từ ghi ngoài luồng có hook (SQL tay, luồng mới chưa gắn hook). Danh sách chọn thanh
     * toán lọc theo cột ở header nên chứng từ chưa được tính sẽ không hiện.
     *
     * @return [số header AP, số header AR, số chứng từ lỗi]
     */
    public int[] recalcMissing(Long cid, String uid) {
        TransactionTemplate tx = newTransaction();
        AccountCache accounts = new AccountCache(cid, uid);
        int[] counts = new int[3];

        // Keyset theo id: chứng từ lỗi vẫn null nhưng không bị lấy lại trong cùng lần chạy
        long afterId = 0L;
        while (true) {
            List<Long> ids = apTransHeaderRepo.findUncalculatedIdsAfter(cid, afterId, PageRequest.of(0, RECALC_BATCH_SIZE));
            if (ids.isEmpty()) {
                break;
            }
            runBatch(tx, () -> recalcAp(cid, ids, accounts), ids, Module.AP, cid, accounts, counts);
            counts[0] += ids.size();
            afterId = ids.getLast();
        }

        afterId = 0L;
        while (true) {
            List<Long> ids = arTransHeaderRepo.findUncalculatedIdsAfter(cid, afterId, PageRequest.of(0, RECALC_BATCH_SIZE));
            if (ids.isEmpty()) {
                break;
            }
            runBatch(tx, () -> recalcAr(cid, ids, accounts), ids, Module.AR, cid, accounts, counts);
            counts[1] += ids.size();
            afterId = ids.getLast();
        }
        log.info("[HEADER_CLEARING] recalcMissing done: cid={}, ap={}, ar={}, failed={}", cid, counts[0], counts[1], counts[2]);
        return counts;
    }

    /**
     * Transaction riêng (REQUIRES_NEW) cho tính lại theo lô: lỗi của 1 lô không làm hỏng transaction của nơi gọi
     * (vd. API danh sách của ArTransHeaderService chạy trong @Transactional cấp class).
     */
    private TransactionTemplate newTransaction() {
        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        tx.setPropagationBehavior(org.springframework.transaction.TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        return tx;
    }

    // ------------------------------------------------------------------ kiểm tra khi lập chứng từ

    /**
     * Hoá đơn (AP: công nợ phải trả / phải trả PO; AR: công nợ phải thu / phải thu DO) chỉ được có 1 TK công nợ.
     *
     * Dòng tham chiếu dòng AP/AR khác (thanh toán / cấn trừ) không tính; dòng tham chiếu ra ngoài AP/AR (vd. dòng
     * nhập / xuất kho SCM) vẫn là dòng công nợ của chính chứng từ - cùng quy tắc findPayableLines.
     */
    public void validateSinglePayableAccount(Long cid, String uid, Module module, Integer docType, Collection<LineRef> lines) {
        if (!isInvoiceDocType(module, docType) || lines == null || lines.isEmpty()) {
            return;
        }
        Set<Long> refIds = lines.stream()
                .filter(l -> l.referenceItemId() != null && !Objects.equals(l.referenceItemId(), l.id()))
                .map(LineRef::referenceItemId)
                .collect(Collectors.toSet());
        Set<Long> paymentRefIds = new HashSet<>();
        if (!refIds.isEmpty()) {
            paymentRefIds.addAll(toMap(apTransDetailsRepo.findItemHeaderPairs(cid, refIds)).keySet());
            paymentRefIds.addAll(toMap(arTransDetailsRepo.findItemHeaderPairs(cid, refIds)).keySet());
        }
        AccountCache accounts = new AccountCache(cid, uid);
        Set<Long> reconAccounts = module == Module.AP ? accounts.vendorAccountIds() : accounts.customerAccountIds();
        long count = lines.stream()
                .filter(l -> l.referenceItemId() == null || Objects.equals(l.referenceItemId(), l.id())
                        || !paymentRefIds.contains(l.referenceItemId()))
                .map(LineRef::accountId)
                .filter(Objects::nonNull).filter(reconAccounts::contains).distinct().count();
        if (count > 1) {
            throw new BusinessException(errorMessage("invoice-must-have-single-payable-account"));
        }
    }

    /**
     * Kiểm tra các dòng thanh toán / cấn trừ của chứng từ đang lập (thêm mới hoặc sửa nháp), gộp theo hoá đơn được
     * tham chiếu:
     * <ul>
     *   <li>hoá đơn không đang bị chứng từ nháp / chờ duyệt KHÁC thanh toán;</li>
     *   <li>tổng số tiền trả cho hoá đơn không vượt số còn lại.</li>
     * </ul>
     * Bỏ qua: dòng không tham chiếu, dòng tham chiếu chính chứng từ đang lập, hoá đơn chưa duyệt hoặc không có dòng công
     * nợ. Không gọi cho chứng từ huỷ (chứng từ huỷ tham chiếu dòng của chứng từ gốc đã đóng).
     *
     * @param currentHeaderId id chứng từ đang sửa (null khi thêm mới)
     */
    public void validatePayments(Long cid, String uid, Long currentHeaderId, Collection<PaymentRef> refs) {
        if (refs == null || refs.isEmpty()) {
            return;
        }
        Set<Long> rootIds = refs.stream().map(PaymentRef::referenceItemId).filter(Objects::nonNull).collect(Collectors.toSet());
        if (rootIds.isEmpty()) {
            return;
        }
        Map<Long, Long> apHeaderByRoot = toMap(apTransDetailsRepo.findItemHeaderPairs(cid, rootIds));
        Map<Long, Long> arHeaderByRoot = toMap(arTransDetailsRepo.findItemHeaderPairs(cid, rootIds));

        // Tổng số tiền trả theo hoá đơn được tham chiếu
        Map<Long, BigDecimal[]> apRequested = new HashMap<>();
        Map<Long, BigDecimal[]> arRequested = new HashMap<>();
        for (PaymentRef ref : refs) {
            if (ref.referenceItemId() == null) {
                continue;
            }
            Long apHeaderId = apHeaderByRoot.get(ref.referenceItemId());
            Long arHeaderId = arHeaderByRoot.get(ref.referenceItemId());
            BigDecimal[] amount = {nz(ref.baseAmount()).abs(), nz(ref.localAmount()).abs()};
            if (apHeaderId != null && !Objects.equals(apHeaderId, currentHeaderId)) {
                apRequested.merge(apHeaderId, amount, HeaderClearingService::add);
            } else if (arHeaderId != null && !Objects.equals(arHeaderId, currentHeaderId)) {
                arRequested.merge(arHeaderId, amount, HeaderClearingService::add);
            }
        }
        if (apRequested.isEmpty() && arRequested.isEmpty()) {
            return;
        }

        // Chống 2 phiếu cùng lúc trả 1 hoá đơn: khoá ghi các DÒNG của hoá đơn (theo thứ tự id) tới hết transaction của
        // nơi gọi. Phiếu thứ 2 chờ phiếu thứ 1 commit rồi mới kiểm tra, khi đó thấy dòng nháp của phiếu 1 -> báo hoá đơn
        // đang bị giữ. Khoá dòng chứ không khoá header để cùng thứ tự (dòng -> header) với luồng duyệt phiếu khác, tránh
        // deadlock. Không có transaction (vd. ApTransHeaderService.update) thì khoá không có tác dụng - bỏ qua.
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            if (!apRequested.isEmpty()) {
                apTransDetailsRepo.lockByHeaderIds(cid, new TreeSet<>(apRequested.keySet()));
            }
            if (!arRequested.isEmpty()) {
                arTransDetailsRepo.lockByHeaderIds(cid, new TreeSet<>(arRequested.keySet()));
            }
        }

        AccountCache accounts = new AccountCache(cid, uid);
        if (!apRequested.isEmpty()) {
            Loaded<ApTransHeader, ApTransDetails> loaded = loadAp(cid, apRequested.keySet(), accounts);
            RootState state = loadRootState(cid, loaded.lines().values(), currentHeaderId);
            for (ApTransHeader h : loaded.headers()) {
                checkPayment(compute(h.getTransStage(), h.getCancelStatus(), loaded.lines().get(h.getId()), state),
                        apRequested.get(h.getId()), documentLabel(h.getDocumentNumber(), h.getPrintFormatNumber(), h.getId()));
            }
        }
        if (!arRequested.isEmpty()) {
            Loaded<ArTransHeader, ArTransDetails> loaded = loadAr(cid, arRequested.keySet(), accounts);
            RootState state = loadRootState(cid, loaded.lines().values(), currentHeaderId);
            for (ArTransHeader h : loaded.headers()) {
                checkPayment(compute(h.getTransStage(), h.getCancelStatus(), loaded.lines().get(h.getId()), state),
                        arRequested.get(h.getId()), documentLabel(h.getDocumentNumber(), h.getPrintFormatNumber(), h.getId()));
            }
        }
    }

    private static void checkPayment(Result r, BigDecimal[] requested, String document) {
        if (r.clearingStatus == null || requested == null) {
            // Hoá đơn chưa duyệt / không có dòng công nợ: không thuộc phạm vi kiểm tra
            return;
        }
        if (Objects.equals(r.blockStatus, Constants.BLOCK_STATUS_CLOSE)) {
            throw new BusinessException(errorMessage("invoice-pending-in-other-payment", document));
        }
        boolean useBase = r.payableBase.signum() != 0;
        BigDecimal remaining = (useBase ? r.payableBase.subtract(r.clearedBase) : r.payableLocal.subtract(r.clearedLocal))
                .max(BigDecimal.ZERO);
        BigDecimal amount = useBase ? requested[0] : requested[1];
        if (amount.subtract(remaining).compareTo(AMOUNT_TOLERANCE) > 0) {
            throw new BusinessException(errorMessage("payment-exceeds-invoice-remaining", document, remaining.toPlainString()));
        }
    }

    /**
     * Số tiền có dấu cho danh sách chọn thanh toán: dấu theo chiều công nợ của chứng từ (tổng có dấu các dòng công nợ),
     * độ lớn lấy từ header.
     *
     * @return [tổng công nợ nguyên tệ, tổng công nợ quy đổi, còn lại nguyên tệ, còn lại quy đổi] - đều có dấu
     */
    public static BigDecimal[] signedAmounts(BigDecimal signedBase, BigDecimal signedLocal,
                                             BigDecimal payableBase, BigDecimal payableLocal,
                                             BigDecimal clearedBase, BigDecimal clearedLocal) {
        int sign = nz(signedLocal).signum() != 0 ? nz(signedLocal).signum() : nz(signedBase).signum();
        BigDecimal factor = BigDecimal.valueOf(sign == 0 ? 1 : sign);
        BigDecimal remainingBase = nz(payableBase).subtract(nz(clearedBase)).max(BigDecimal.ZERO);
        BigDecimal remainingLocal = nz(payableLocal).subtract(nz(clearedLocal)).max(BigDecimal.ZERO);
        return new BigDecimal[]{
                nz(payableBase).multiply(factor), nz(payableLocal).multiply(factor),
                remainingBase.multiply(factor), remainingLocal.multiply(factor)};
    }

    private static boolean isInvoiceDocType(Module module, Integer docType) {
        if (docType == null) {
            return false;
        }
        if (module == Module.AP) {
            return docType.equals(Constants.AP_DOC_TYPE.vendorInvoice.v()) || docType.equals(Constants.AP_DOC_TYPE.vendorInvoicePo.v());
        }
        return docType.equals(Constants.AR_DOC_TYPE.customerInvoice.v()) || docType.equals(Constants.AR_DOC_TYPE.customerInvoiceDo.v());
    }

    private static String documentLabel(String documentNumber, String printFormatNumber, Long id) {
        if (printFormatNumber != null && !printFormatNumber.isBlank()) {
            return printFormatNumber;
        }
        if (documentNumber != null && !documentNumber.isBlank()) {
            return documentNumber;
        }
        return String.valueOf(id);
    }

    private static Map<Long, Long> toMap(List<Object[]> pairs) {
        Map<Long, Long> map = new HashMap<>();
        for (Object[] row : pairs) {
            Long itemId = SqlUtil.toLong(row[0]);
            Long headerId = SqlUtil.toLong(row[1]);
            if (itemId != null && headerId != null) {
                map.put(itemId, headerId);
            }
        }
        return map;
    }

    // ------------------------------------------------------------------ nạp dữ liệu

    /** Header + dòng công nợ (entity và dạng rút gọn) của một lô chứng từ. */
    private record Loaded<H, D>(List<H> headers, Map<Long, List<D>> entities, Map<Long, List<Line>> lines) {
    }

    private Loaded<ApTransHeader, ApTransDetails> loadAp(Long cid, Collection<Long> headerIds, AccountCache accounts) {
        List<ApTransHeader> headers = apTransHeaderRepo.findAllById(headerIds).stream()
                .filter(h -> Objects.equals(h.getCompanyId(), cid))
                .toList();
        Set<Long> vendorAccountIds = headers.isEmpty() ? Set.of() : requireAccounts(accounts.vendorAccountIds());
        Map<Long, List<ApTransDetails>> linesByHeader = headers.isEmpty()
                ? Map.of()
                : apTransDetailsRepo.findPayableLines(cid, headers.stream().map(ApTransHeader::getId).toList(), vendorAccountIds)
                .stream()
                .collect(Collectors.groupingBy(ApTransDetails::getApTransHeaderId));

        Map<Long, List<ApTransDetails>> entities = new HashMap<>();
        Map<Long, List<Line>> lines = new HashMap<>();
        for (ApTransHeader h : headers) {
            List<ApTransDetails> own = linesByHeader.getOrDefault(h.getId(), List.of()).stream()
                    .filter(d -> h.getVendorId() == null || d.getVendorId() == null || Objects.equals(d.getVendorId(), h.getVendorId()))
                    .toList();
            entities.put(h.getId(), own);
            lines.put(h.getId(), own.stream()
                    .map(d -> new Line(d.getId(), d.getAccountId(), d.getBaseAmount(), d.getLocalAmount()))
                    .toList());
        }
        return new Loaded<>(headers, entities, lines);
    }

    private Loaded<ArTransHeader, ArTransDetails> loadAr(Long cid, Collection<Long> headerIds, AccountCache accounts) {
        List<ArTransHeader> headers = arTransHeaderRepo.findAllById(headerIds).stream()
                .filter(h -> Objects.equals(h.getCompanyId(), cid))
                .toList();
        Set<Long> customerAccountIds = headers.isEmpty() ? Set.of() : requireAccounts(accounts.customerAccountIds());
        Map<Long, List<ArTransDetails>> linesByHeader = headers.isEmpty()
                ? Map.of()
                : arTransDetailsRepo.findPayableLines(cid, headers.stream().map(ArTransHeader::getId).toList(), customerAccountIds)
                .stream()
                .collect(Collectors.groupingBy(ArTransDetails::getArTransHeaderId));

        Map<Long, List<ArTransDetails>> entities = new HashMap<>();
        Map<Long, List<Line>> lines = new HashMap<>();
        for (ArTransHeader h : headers) {
            List<ArTransDetails> own = linesByHeader.getOrDefault(h.getId(), List.of()).stream()
                    .filter(d -> h.getCustomerId() == null || d.getCustomerId() == null || Objects.equals(d.getCustomerId(), h.getCustomerId()))
                    .toList();
            entities.put(h.getId(), own);
            lines.put(h.getId(), own.stream()
                    .map(d -> new Line(d.getId(), d.getAccountId(), d.getBaseAmount(), d.getLocalAmount()))
                    .toList());
        }
        return new Loaded<>(headers, entities, lines);
    }

    /**
     * Không lấy được danh mục TK công nợ (MD lỗi / chưa cấu hình) thì dừng, KHÔNG tính tiếp: nếu tính với danh sách rỗng
     * mọi chứng từ sẽ bị ghi "không có công nợ" (0) và biến mất khỏi danh sách thanh toán.
     */
    private static Set<Long> requireAccounts(Set<Long> accountIds) {
        if (accountIds == null || accountIds.isEmpty()) {
            throw new IllegalStateException("Không lấy được danh mục tài khoản công nợ từ MD service");
        }
        return accountIds;
    }

    /**
     * Số đã cấn trừ và trạng thái khoá của mọi dòng công nợ, tra 1 lần cho cả lô header.
     *
     * @param excludePendingHeaderId chứng từ không tính là đang khoá (chứng từ đang sửa)
     */
    private RootState loadRootState(Long cid, Collection<List<Line>> lineGroups, Long excludePendingHeaderId) {
        Set<Long> rootIds = lineGroups.stream().flatMap(List::stream).map(Line::id).collect(Collectors.toSet());
        if (rootIds.isEmpty()) {
            return new RootState(Map.of(), Set.of());
        }
        Map<Long, BigDecimal[]> cleared = clearingBalanceService.clearedAmounts(cid, rootIds, null, null);
        Set<Long> pending = new HashSet<>(apTransDetailsRepo.findPendingReferenceIds(cid, rootIds, excludePendingHeaderId));
        pending.addAll(arTransDetailsRepo.findPendingReferenceIds(cid, rootIds, excludePendingHeaderId));
        return new RootState(cleared, pending);
    }

    // ------------------------------------------------------------------ AP

    private void recalcAp(Long cid, Collection<Long> headerIds, AccountCache accounts) {
        if (headerIds == null || headerIds.isEmpty()) {
            return;
        }
        Loaded<ApTransHeader, ApTransDetails> loaded = loadAp(cid, headerIds, accounts);
        if (loaded.headers().isEmpty()) {
            return;
        }
        RootState state = loadRootState(cid, loaded.lines().values(), null);

        List<ApTransHeader> changed = new ArrayList<>();
        List<ApTransDetails> changedLines = new ArrayList<>();
        for (ApTransHeader h : loaded.headers()) {
            Result r = compute(h.getTransStage(), h.getCancelStatus(), loaded.lines().get(h.getId()), state);
            if (apply(h, r)) {
                changed.add(h);
            }
            if (r.clearingStatus != null) {
                for (ApTransDetails d : loaded.entities().get(h.getId())) {
                    if (!Objects.equals(d.getClearingStatus(), r.clearingStatus) || !Objects.equals(d.getBlockStatus(), r.blockStatus)) {
                        d.setClearingStatus(r.clearingStatus);
                        d.setBlockStatus(r.blockStatus);
                        changedLines.add(d);
                    }
                }
            }
        }
        if (!changed.isEmpty()) {
            apTransHeaderRepo.saveAll(changed);
        }
        if (!changedLines.isEmpty()) {
            apTransDetailsRepo.saveAll(changedLines);
        }
    }

    private boolean apply(ApTransHeader h, Result r) {
        boolean changed = !Objects.equals(h.getPayableAccountId(), r.accountId)
                || !sameAmount(h.getPayableBaseAmount(), r.payableBase)
                || !sameAmount(h.getPayableLocalAmount(), r.payableLocal)
                || !sameAmount(h.getClearedBaseAmount(), r.clearedBase)
                || !sameAmount(h.getClearedLocalAmount(), r.clearedLocal)
                || !Objects.equals(h.getClearingStatus(), r.clearingStatus)
                || !Objects.equals(h.getBlockStatus(), r.blockStatus);
        if (changed) {
            h.setPayableAccountId(r.accountId);
            h.setPayableBaseAmount(r.payableBase);
            h.setPayableLocalAmount(r.payableLocal);
            h.setClearedBaseAmount(r.clearedBase);
            h.setClearedLocalAmount(r.clearedLocal);
            h.setClearingStatus(r.clearingStatus);
            h.setBlockStatus(r.blockStatus);
        }
        return changed;
    }

    // ------------------------------------------------------------------ AR

    private void recalcAr(Long cid, Collection<Long> headerIds, AccountCache accounts) {
        if (headerIds == null || headerIds.isEmpty()) {
            return;
        }
        Loaded<ArTransHeader, ArTransDetails> loaded = loadAr(cid, headerIds, accounts);
        if (loaded.headers().isEmpty()) {
            return;
        }
        RootState state = loadRootState(cid, loaded.lines().values(), null);

        List<ArTransHeader> changed = new ArrayList<>();
        List<ArTransDetails> changedLines = new ArrayList<>();
        for (ArTransHeader h : loaded.headers()) {
            Result r = compute(h.getTransStage(), h.getCancelStatus(), loaded.lines().get(h.getId()), state);
            if (apply(h, r)) {
                changed.add(h);
            }
            if (r.clearingStatus != null) {
                for (ArTransDetails d : loaded.entities().get(h.getId())) {
                    if (!Objects.equals(d.getClearingStatus(), r.clearingStatus) || !Objects.equals(d.getBlockStatus(), r.blockStatus)) {
                        d.setClearingStatus(r.clearingStatus);
                        d.setBlockStatus(r.blockStatus);
                        changedLines.add(d);
                    }
                }
            }
        }
        if (!changed.isEmpty()) {
            arTransHeaderRepo.saveAll(changed);
        }
        if (!changedLines.isEmpty()) {
            arTransDetailsRepo.saveAll(changedLines);
        }
    }

    private boolean apply(ArTransHeader h, Result r) {
        boolean changed = !Objects.equals(h.getPayableAccountId(), r.accountId)
                || !sameAmount(h.getPayableBaseAmount(), r.payableBase)
                || !sameAmount(h.getPayableLocalAmount(), r.payableLocal)
                || !sameAmount(h.getClearedBaseAmount(), r.clearedBase)
                || !sameAmount(h.getClearedLocalAmount(), r.clearedLocal)
                || !Objects.equals(h.getClearingStatus(), r.clearingStatus)
                || !Objects.equals(h.getBlockStatus(), r.blockStatus);
        if (changed) {
            h.setPayableAccountId(r.accountId);
            h.setPayableBaseAmount(r.payableBase);
            h.setPayableLocalAmount(r.payableLocal);
            h.setClearedBaseAmount(r.clearedBase);
            h.setClearedLocalAmount(r.clearedLocal);
            h.setClearingStatus(r.clearingStatus);
            h.setBlockStatus(r.blockStatus);
        }
        return changed;
    }

    // ------------------------------------------------------------------ tính toán dùng chung

    private static Result compute(Integer transStage, Integer cancelStatus, List<Line> lines, RootState state) {
        Result r = new Result();
        if (lines == null || lines.isEmpty()) {
            // Chứng từ không có dòng công nợ (vd. phiếu chi chỉ trả hoá đơn, không có dòng còn lại): ghi 0 (không để
            // null) để recalcMissing biết chứng từ đã được tính; không có trạng thái thanh toán
            r.payableBase = BigDecimal.ZERO;
            r.payableLocal = BigDecimal.ZERO;
            r.clearedBase = BigDecimal.ZERO;
            r.clearedLocal = BigDecimal.ZERO;
            return r;
        }

        BigDecimal signedBase = BigDecimal.ZERO;
        BigDecimal signedLocal = BigDecimal.ZERO;
        BigDecimal clearedBase = BigDecimal.ZERO;
        BigDecimal clearedLocal = BigDecimal.ZERO;
        boolean blocked = false;
        Set<Long> accountIds = new HashSet<>();
        for (Line line : lines) {
            signedBase = signedBase.add(nz(line.base()));
            signedLocal = signedLocal.add(nz(line.local()));
            BigDecimal[] cleared = state.cleared().get(line.id());
            if (cleared != null) {
                clearedBase = clearedBase.add(nz(cleared[0]));
                clearedLocal = clearedLocal.add(nz(cleared[1]));
            }
            blocked = blocked || state.pending().contains(line.id());
            if (line.accountId() != null) {
                accountIds.add(line.accountId());
            }
        }
        r.accountId = accountIds.size() == 1 ? accountIds.iterator().next() : null;
        r.payableBase = signedBase.abs();
        r.payableLocal = signedLocal.abs();
        r.clearedBase = clearedBase;
        r.clearedLocal = clearedLocal;

        if (!Objects.equals(transStage, APPROVED)) {
            // Chưa duyệt / bị từ chối: chưa là công nợ mở
            return r;
        }
        // Chỉ "huỷ" (1) và "bị huỷ" (2) mới hết công nợ; trạng thái khác (vd. 3 - điều chỉnh, hiện chỉ dùng ở GL) vẫn
        // tính như chứng từ thường - cùng quy ước báo cáo GL (NORMAL + ADJUSTED là chứng từ hiệu lực)
        if (Objects.equals(cancelStatus, Constants.CANCEL_STATUS_OPEN) || Objects.equals(cancelStatus, Constants.CANCEL_STATUS_CANCEL)) {
            // Chứng từ huỷ hoặc đã bị huỷ: không còn thanh toán
            r.clearingStatus = Constants.CONTRA_STATUS_CLOSE;
            r.blockStatus = Constants.BLOCK_STATUS_OPEN;
            return r;
        }
        boolean useBase = r.payableBase.signum() != 0;
        BigDecimal payable = useBase ? r.payableBase : r.payableLocal;
        BigDecimal paid = useBase ? r.clearedBase : r.clearedLocal;
        boolean closed = paid.compareTo(payable) >= 0;
        r.clearingStatus = closed ? Constants.CONTRA_STATUS_CLOSE : Constants.CONTRA_STATUS_OPEN;
        r.blockStatus = blocked && !closed ? Constants.BLOCK_STATUS_CLOSE : Constants.BLOCK_STATUS_OPEN;
        return r;
    }

    private static BigDecimal nz(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }

    private static BigDecimal[] add(BigDecimal[] a, BigDecimal[] b) {
        return new BigDecimal[]{a[0].add(b[0]), a[1].add(b[1])};
    }

    private static boolean sameAmount(BigDecimal a, BigDecimal b) {
        if (a == null || b == null) {
            return a == b;
        }
        return a.compareTo(b) == 0;
    }

    // ------------------------------------------------------------------ kiểu nội bộ

    /** Các header AP/AR cần tính lại. */
    public static class Affected {
        private final Set<Long> apHeaderIds = new HashSet<>();
        private final Set<Long> arHeaderIds = new HashSet<>();

        public Affected merge(Affected other) {
            if (other != null) {
                apHeaderIds.addAll(other.apHeaderIds);
                arHeaderIds.addAll(other.arHeaderIds);
            }
            return this;
        }

        public boolean isEmpty() {
            return apHeaderIds.isEmpty() && arHeaderIds.isEmpty();
        }
    }

    private record Line(Long id, Long accountId, BigDecimal base, BigDecimal local) {
    }

    private record RootState(Map<Long, BigDecimal[]> cleared, Set<Long> pending) {
    }

    private static class Result {
        Long accountId;
        BigDecimal payableBase;
        BigDecimal payableLocal;
        BigDecimal clearedBase;
        BigDecimal clearedLocal;
        Integer clearingStatus;
        Integer blockStatus;
    }

    /** TK công nợ (vendor / customer) lấy từ MD service, tra lười 1 lần cho mỗi lần tính. */
    private class AccountCache {
        private final Long cid;
        private final String uid;
        private Set<Long> vendor;
        private Set<Long> customer;

        AccountCache(Long cid, String uid) {
            this.cid = cid;
            this.uid = uid;
        }

        Set<Long> vendorAccountIds() {
            if (vendor == null) {
                vendor = load(Constants.RECON_ACCOUNT_TYPE.vendor.v());
            }
            return vendor;
        }

        Set<Long> customerAccountIds() {
            if (customer == null) {
                customer = load(Constants.RECON_ACCOUNT_TYPE.customer.v());
            }
            return customer;
        }

        private Set<Long> load(Integer type) {
            String key = cid + ":" + type;
            long now = System.currentTimeMillis();
            CachedAccounts cached = RECON_ACCOUNT_CACHE.get(key);
            if (cached != null && cached.expiresAt() > now) {
                return cached.ids();
            }
            var list = erpMdModuleService.listByReconAccountType(cid, uid, type);
            Set<Long> ids = list == null ? Set.of()
                    : list.stream().map(a -> a.getId()).filter(Objects::nonNull).collect(Collectors.toUnmodifiableSet());
            // Không cache kết quả rỗng (có thể do MD lỗi tạm thời)
            if (!ids.isEmpty()) {
                RECON_ACCOUNT_CACHE.put(key, new CachedAccounts(ids, now + RECON_ACCOUNT_CACHE_TTL_MS));
            }
            return ids;
        }
    }

    /**
     * Cache ngắn hạn danh sách TK công nợ theo công ty: hook được gọi ở mọi lần tạo/sửa/duyệt chứng từ AP/AR, danh
     * mục TK công nợ hiếm khi đổi nên không gọi MD service mỗi lần.
     */
    private static final long RECON_ACCOUNT_CACHE_TTL_MS = 5 * 60 * 1000L;
    private static final ConcurrentHashMap<String, CachedAccounts> RECON_ACCOUNT_CACHE = new ConcurrentHashMap<>();

    private record CachedAccounts(Set<Long> ids, long expiresAt) {
    }
}
