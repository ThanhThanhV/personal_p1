package com.xdp.erp.accounting.new_feature.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.erp.accounting.model.ApTransDetails;
import com.xdp.erp.accounting.model.ApTransHeader;
import com.xdp.erp.accounting.model.ArTransDetails;
import com.xdp.erp.accounting.model.ArTransHeader;
import com.xdp.erp.accounting.model.GlTransDetails;
import com.xdp.erp.accounting.model.GlTransHeader;
import com.xdp.erp.accounting.new_feature.dto.CashflowForecastItemDTO;
import com.xdp.erp.accounting.new_feature.model.CashflowForecastDetail;
import com.xdp.erp.accounting.new_feature.model.TreasuryPayment;
import com.xdp.erp.accounting.new_feature.repo.TreasuryPaymentRepo;
import com.xdp.erp.accounting.new_feature.utils.CashflowCommonUtils;
import com.xdp.erp.accounting.repo.ApTransDetailsRepo;
import com.xdp.erp.accounting.repo.ApTransHeaderRepo;
import com.xdp.erp.accounting.repo.ArTransDetailsRepo;
import com.xdp.erp.accounting.repo.ArTransHeaderRepo;
import com.xdp.erp.accounting.repo.GlTransDetailsRepo;
import com.xdp.erp.accounting.repo.GlTransHeaderRepo;
import com.xdp.erp.accounting.utils.CommonUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Service chuyên trách tính toán số tiền Thực tế (Actual Amount) từ các chứng từ
 * (AR, AP, GL, Treasury, PO, SO) cho các dòng chi tiết dự báo dòng tiền (CashflowForecastDetail).
 */
@Service
@Slf4j
public class CashflowActualAmountService {

    private final ArTransHeaderRepo arTransHeaderRepo;
    private final ApTransHeaderRepo apTransHeaderRepo;
    private final GlTransHeaderRepo glTransHeaderRepo;
    private final TreasuryPaymentRepo treasuryPaymentRepo;
    private final ObjectMapper objectMapper;
    private final ApTransDetailsRepo apTransDetailsRepo;
    private final ArTransDetailsRepo arTransDetailsRepo;
    private final GlTransDetailsRepo glTransDetailsRepo;

    @Autowired
    public CashflowActualAmountService(ArTransHeaderRepo arTransHeaderRepo,
                                       ApTransHeaderRepo apTransHeaderRepo,
                                       GlTransHeaderRepo glTransHeaderRepo,
                                       TreasuryPaymentRepo treasuryPaymentRepo,
                                       ObjectMapper objectMapper,
                                       @Autowired(required = false) ApTransDetailsRepo apTransDetailsRepo,
                                       @Autowired(required = false) ArTransDetailsRepo arTransDetailsRepo,
                                       @Autowired(required = false) GlTransDetailsRepo glTransDetailsRepo) {
        this.arTransHeaderRepo = arTransHeaderRepo;
        this.apTransHeaderRepo = apTransHeaderRepo;
        this.glTransHeaderRepo = glTransHeaderRepo;
        this.treasuryPaymentRepo = treasuryPaymentRepo;
        this.objectMapper = objectMapper;
        this.apTransDetailsRepo = apTransDetailsRepo;
        this.arTransDetailsRepo = arTransDetailsRepo;
        this.glTransDetailsRepo = glTransDetailsRepo;
    }

    public CashflowActualAmountService(ArTransHeaderRepo arTransHeaderRepo,
                                       ApTransHeaderRepo apTransHeaderRepo,
                                       GlTransHeaderRepo glTransHeaderRepo,
                                       TreasuryPaymentRepo treasuryPaymentRepo,
                                       ObjectMapper objectMapper,
                                       ApTransDetailsRepo apTransDetailsRepo,
                                       ArTransDetailsRepo arTransDetailsRepo) {
        this(arTransHeaderRepo, apTransHeaderRepo, glTransHeaderRepo, treasuryPaymentRepo, objectMapper, apTransDetailsRepo, arTransDetailsRepo, null);
    }

    public CashflowActualAmountService(ArTransHeaderRepo arTransHeaderRepo,
                                       ApTransHeaderRepo apTransHeaderRepo,
                                       GlTransHeaderRepo glTransHeaderRepo,
                                       TreasuryPaymentRepo treasuryPaymentRepo,
                                       ObjectMapper objectMapper) {
        this(arTransHeaderRepo, apTransHeaderRepo, glTransHeaderRepo, treasuryPaymentRepo, objectMapper, null, null, null);
    }

    /**
     * Tính toán Số Thực tế từ chứng từ trong trường source của từng detail:
     * - AR: paymentAmount hoặc thanh toán thực tế thời gian thực từ ArTransHeader đã phê duyệt (transStage = 3)
     * - AP: paymentAmount hoặc thanh toán thực tế thời gian thực từ ApTransHeader đã phê duyệt (transStage = 3)
     * - GL: amount của GlTransHeader đã phê duyệt (transactionStage = 3)
     * - LOAN / TREASURY: localAmount/transactionAmount của TreasuryPayment đã phê duyệt (transactionStage = 3)
     * - PO: tổng thanh toán thực tế từ các hóa đơn AP gắn với PO
     * - SO: tổng thu tiền thực tế từ các hóa đơn AR gắn với SO
     */
    public Map<Long, BigDecimal> calculateActualAmountsForDetails(Long cid, List<CashflowForecastDetail> details) {
        Map<Long, BigDecimal> resultMap = new HashMap<>();
        if (CollectionUtils.isEmpty(details)) {
            return resultMap;
        }

        Set<Long> arIds = new HashSet<>();
        Set<String> arDocNos = new HashSet<>();
        Set<Long> apIds = new HashSet<>();
        Set<String> apDocNos = new HashSet<>();
        Set<Long> glIds = new HashSet<>();
        Set<String> glDocNos = new HashSet<>();
        Set<Long> treasuryIds = new HashSet<>();
        Set<String> treasuryDocNos = new HashSet<>();
        Set<String> poRefs = new HashSet<>();
        Set<String> soRefs = new HashSet<>();

        Map<CashflowForecastDetail, List<CashflowForecastItemDTO>> itemsByDetail = new IdentityHashMap<>();

        for (CashflowForecastDetail d : details) {
            List<CashflowForecastItemDTO> items = CashflowCommonUtils.parseItemsJson(objectMapper, d.getSource());
            itemsByDetail.put(d, items);

            for (CashflowForecastItemDTO item : items) {
                String src = item.getSource() != null ? item.getSource().trim().toUpperCase() : "";
                String docNo = item.getDocumentNo();
                String refId = item.getRefDocumentId();
                Long numId = CommonUtils.parseLongSafely(refId);

                if ("AR".equals(src)) {
                    if (numId != null) arIds.add(numId);
                    if (StringUtils.hasText(docNo)) arDocNos.add(docNo.trim());
                } else if ("AP".equals(src)) {
                    if (numId != null) apIds.add(numId);
                    if (StringUtils.hasText(docNo)) apDocNos.add(docNo.trim());
                } else if ("GL".equals(src)) {
                    if (numId != null) glIds.add(numId);
                    if (StringUtils.hasText(docNo)) glDocNos.add(docNo.trim());
                } else if ("LOAN".equals(src) || "LENDING".equals(src) || "TREASURY".equals(src)
                        || "LOAN_SCHEDULE".equals(src) || "LENDING_SCHEDULE".equals(src)) {
                    if (numId != null) treasuryIds.add(numId);
                    if (StringUtils.hasText(docNo)) treasuryDocNos.add(docNo.trim());
                } else if ("PO".equals(src)) {
                    if (StringUtils.hasText(docNo)) poRefs.add(docNo.trim().toLowerCase());
                    if (StringUtils.hasText(refId)) poRefs.add(refId.trim().toLowerCase());
                } else if ("SO".equals(src)) {
                    if (StringUtils.hasText(docNo)) soRefs.add(docNo.trim().toLowerCase());
                    if (StringUtils.hasText(refId)) soRefs.add(refId.trim().toLowerCase());
                }
            }
        }

        // Batch Query AR
        Map<Long, ArTransHeader> arById = new HashMap<>();
        Map<String, ArTransHeader> arByDocNo = new HashMap<>();
        if (!arIds.isEmpty()) {
            List<ArTransHeader> list = arTransHeaderRepo.findAllById(arIds);
            for (ArTransHeader a : list) {
                if (CashflowCommonUtils.isApprovedAr(a)) {
                    arById.put(a.getId(), a);
                    if (StringUtils.hasText(a.getDocumentNumber())) arByDocNo.put(a.getDocumentNumber().trim().toLowerCase(), a);
                }
            }
        }
        if (!arDocNos.isEmpty()) {
            List<ArTransHeader> list = arTransHeaderRepo.findByCompanyIdAndDocumentNumberIn(cid, arDocNos);
            for (ArTransHeader a : list) {
                if (CashflowCommonUtils.isApprovedAr(a)) {
                    if (a.getId() != null) arById.put(a.getId(), a);
                    if (StringUtils.hasText(a.getDocumentNumber())) arByDocNo.put(a.getDocumentNumber().trim().toLowerCase(), a);
                }
            }
        }

        // Batch Query AP
        Map<Long, ApTransHeader> apById = new HashMap<>();
        Map<String, ApTransHeader> apByDocNo = new HashMap<>();
        if (!apIds.isEmpty()) {
            List<ApTransHeader> list = apTransHeaderRepo.findAllById(apIds);
            for (ApTransHeader a : list) {
                if (CashflowCommonUtils.isApprovedAp(a)) {
                    apById.put(a.getId(), a);
                    if (StringUtils.hasText(a.getDocumentNumber())) apByDocNo.put(a.getDocumentNumber().trim().toLowerCase(), a);
                }
            }
        }
        if (!apDocNos.isEmpty()) {
            List<ApTransHeader> list = apTransHeaderRepo.findByCompanyIdAndDocumentNumberIn(cid, apDocNos);
            for (ApTransHeader a : list) {
                if (CashflowCommonUtils.isApprovedAp(a)) {
                    if (a.getId() != null) apById.put(a.getId(), a);
                    if (StringUtils.hasText(a.getDocumentNumber())) apByDocNo.put(a.getDocumentNumber().trim().toLowerCase(), a);
                }
            }
        }

        // Batch Query GL
        Map<Long, GlTransHeader> glById = new HashMap<>();
        Map<String, GlTransHeader> glByDocNo = new HashMap<>();
        if (!glIds.isEmpty()) {
            List<GlTransHeader> list = glTransHeaderRepo.findAllById(glIds);
            for (GlTransHeader g : list) {
                if (CashflowCommonUtils.isApprovedGl(g)) {
                    glById.put(g.getId(), g);
                    if (StringUtils.hasText(g.getDocumentNumber())) glByDocNo.put(g.getDocumentNumber().trim().toLowerCase(), g);
                }
            }
        }
        if (!glDocNos.isEmpty()) {
            List<GlTransHeader> list = glTransHeaderRepo.findAllByCompanyIdAndDocumentNumberInAndStatus(cid, glDocNos, 1);
            for (GlTransHeader g : list) {
                if (CashflowCommonUtils.isApprovedGl(g)) {
                    if (g.getId() != null) glById.put(g.getId(), g);
                    if (StringUtils.hasText(g.getDocumentNumber())) glByDocNo.put(g.getDocumentNumber().trim().toLowerCase(), g);
                }
            }
        }

        // Batch Query Treasury
        Map<Long, TreasuryPayment> treasuryById = new HashMap<>();
        Map<String, TreasuryPayment> treasuryByDocNo = new HashMap<>();
        if (!treasuryIds.isEmpty()) {
            List<TreasuryPayment> list = treasuryPaymentRepo.findAllById(treasuryIds);
            for (TreasuryPayment t : list) {
                if (CashflowCommonUtils.isApprovedTreasury(t)) {
                    treasuryById.put(t.getId(), t);
                    if (StringUtils.hasText(t.getDocumentNumber())) treasuryByDocNo.put(t.getDocumentNumber().trim().toLowerCase(), t);
                }
            }
        }
        if (!treasuryDocNos.isEmpty()) {
            List<TreasuryPayment> list = treasuryPaymentRepo.findByCompanyIdAndDocumentNumberInAndStatus(cid, treasuryDocNos, 1);
            for (TreasuryPayment t : list) {
                if (CashflowCommonUtils.isApprovedTreasury(t)) {
                    if (t.getId() != null) treasuryById.put(t.getId(), t);
                    if (StringUtils.hasText(t.getDocumentNumber())) treasuryByDocNo.put(t.getDocumentNumber().trim().toLowerCase(), t);
                }
            }
        }

        // Tra cứu hóa đơn AP liên quan đến các PO
        Map<String, Set<ApTransHeader>> apByPoRef = new HashMap<>();
        if (!poRefs.isEmpty()) {
            try {
                List<ApTransHeader> poInvoices = apTransHeaderRepo.findApprovedInvoicesForForecast(cid, null, null);
                if (!CollectionUtils.isEmpty(poInvoices)) {
                    for (ApTransHeader inv : poInvoices) {
                        String refDoc = inv.getReferenceDocument() != null ? inv.getReferenceDocument().trim().toLowerCase() : null;
                        if (refDoc != null && poRefs.contains(refDoc)) {
                            apByPoRef.computeIfAbsent(refDoc, k -> new HashSet<>()).add(inv);
                            if (inv.getId() != null) apById.put(inv.getId(), inv);
                        }
                        if (StringUtils.hasText(inv.getPurchaseOrderIds())) {
                            for (String poId : inv.getPurchaseOrderIds().split("[,;\\s]+")) {
                                String clean = poId.trim().toLowerCase();
                                if (poRefs.contains(clean)) {
                                    apByPoRef.computeIfAbsent(clean, k -> new HashSet<>()).add(inv);
                                    if (inv.getId() != null) apById.put(inv.getId(), inv);
                                }
                            }
                        }
                    }
                }
            } catch (Exception ex) {
                log.debug("Error looking up AP invoices for PO actual amounts: {}", ex.getMessage());
            }
        }

        // Tra cứu hóa đơn AR liên quan đến các SO
        Map<String, Set<ArTransHeader>> arBySoRef = new HashMap<>();
        if (!soRefs.isEmpty()) {
            try {
                List<ArTransHeader> soInvoices = arTransHeaderRepo.findApprovedInvoicesForForecast(cid, null, null);
                if (!CollectionUtils.isEmpty(soInvoices)) {
                    for (ArTransHeader inv : soInvoices) {
                        String refDoc = inv.getReferenceDocument() != null ? inv.getReferenceDocument().trim().toLowerCase() : null;
                        if (refDoc != null && soRefs.contains(refDoc)) {
                            arBySoRef.computeIfAbsent(refDoc, k -> new HashSet<>()).add(inv);
                            if (inv.getId() != null) arById.put(inv.getId(), inv);
                        }
                        if (StringUtils.hasText(inv.getDeliveryOrderIds())) {
                            for (String doId : inv.getDeliveryOrderIds().split("[,;\\s]+")) {
                                String clean = doId.trim().toLowerCase();
                                if (soRefs.contains(clean)) {
                                    arBySoRef.computeIfAbsent(clean, k -> new HashSet<>()).add(inv);
                                    if (inv.getId() != null) arById.put(inv.getId(), inv);
                                }
                            }
                        }
                    }
                }
            } catch (Exception ex) {
                log.debug("Error looking up AR invoices for SO actual amounts: {}", ex.getMessage());
            }
        }

        // Tra cứu số tiền thu thực tế thời gian thực cho AR từ ArTransDetailsRepo
        Map<Long, BigDecimal> arRealtimePaidByHeaderId = new HashMap<>();
        if (arTransDetailsRepo != null && !arById.isEmpty()) {
            try {
                List<ArTransDetails> arDetails = arTransDetailsRepo.findAllByCompanyIdAndArTransHeaderIdInAndStatus(
                        cid, new ArrayList<>(arById.keySet()), 1
                );
                if (!CollectionUtils.isEmpty(arDetails)) {
                    List<Long> detailIds = arDetails.stream().map(ArTransDetails::getId).filter(Objects::nonNull).collect(Collectors.toList());
                    if (!detailIds.isEmpty()) {
                        List<Object[]> paidRows = arTransDetailsRepo.sumPaidAmountByReferenceItemIds(cid, detailIds);
                        Map<Long, BigDecimal> paidByDetailId = new HashMap<>();
                        if (!CollectionUtils.isEmpty(paidRows)) {
                            for (Object[] r : paidRows) {
                                if (r != null && r.length >= 2 && r[0] != null && r[1] != null) {
                                    paidByDetailId.put((Long) r[0], (BigDecimal) r[1]);
                                }
                            }
                        }
                        for (ArTransDetails d : arDetails) {
                            if (d.getArTransHeaderId() != null && d.getId() != null && paidByDetailId.containsKey(d.getId())) {
                                arRealtimePaidByHeaderId.merge(d.getArTransHeaderId(), paidByDetailId.get(d.getId()), BigDecimal::add);
                            }
                        }
                    }
                }
            } catch (Exception ex) {
                log.debug("Error querying AR real-time receipts: {}", ex.getMessage());
            }
        }

        // Tra cứu số tiền thanh toán thực tế thời gian thực cho AP từ ApTransDetailsRepo
        Map<Long, BigDecimal> apRealtimePaidByHeaderId = new HashMap<>();
        if (apTransDetailsRepo != null && !apById.isEmpty()) {
            try {
                List<ApTransDetails> apDetails = apTransDetailsRepo.findAllByCompanyIdAndApTransHeaderIdInAndStatus(
                        cid, new ArrayList<>(apById.keySet()), 1
                );
                if (!CollectionUtils.isEmpty(apDetails)) {
                    List<Long> detailIds = apDetails.stream().map(ApTransDetails::getId).filter(Objects::nonNull).collect(Collectors.toList());
                    if (!detailIds.isEmpty()) {
                        List<Object[]> paidRows = apTransDetailsRepo.sumPaidAmountByReferenceItemIds(cid, detailIds);
                        Map<Long, BigDecimal> paidByDetailId = new HashMap<>();
                        if (!CollectionUtils.isEmpty(paidRows)) {
                            for (Object[] r : paidRows) {
                                if (r != null && r.length >= 2 && r[0] != null && r[1] != null) {
                                    paidByDetailId.put((Long) r[0], (BigDecimal) r[1]);
                                }
                            }
                        }
                        for (ApTransDetails d : apDetails) {
                            if (d.getApTransHeaderId() != null && d.getId() != null && paidByDetailId.containsKey(d.getId())) {
                                apRealtimePaidByHeaderId.merge(d.getApTransHeaderId(), paidByDetailId.get(d.getId()), BigDecimal::add);
                            }
                        }
                    }
                }
            } catch (Exception ex) {
                log.debug("Error querying AP real-time payments: {}", ex.getMessage());
            }
        }

        // Tính tổng số thực tế cho từng CashflowForecastDetail
        for (CashflowForecastDetail d : details) {
            List<CashflowForecastItemDTO> items = itemsByDetail.getOrDefault(d, Collections.emptyList());
            BigDecimal totalActual = BigDecimal.ZERO;

            for (CashflowForecastItemDTO item : items) {
                BigDecimal itemActual = resolveItemActualAmount(
                        item, arById, arByDocNo, arRealtimePaidByHeaderId,
                        apById, apByDocNo, apRealtimePaidByHeaderId,
                        glById, glByDocNo, treasuryById, treasuryByDocNo,
                        apByPoRef, arBySoRef
                );
                if (itemActual != null && itemActual.compareTo(BigDecimal.ZERO) != 0) {
                    totalActual = totalActual.add(itemActual);
                }
            }

            d.setActualAmount(totalActual);
            if (d.getId() != null) {
                resultMap.put(d.getId(), totalActual);
            }
        }

        return resultMap;
    }

    private BigDecimal resolveItemActualAmount(CashflowForecastItemDTO item,
                                                Map<Long, ArTransHeader> arById, Map<String, ArTransHeader> arByDocNo, Map<Long, BigDecimal> arRealtimePaidByHeaderId,
                                                Map<Long, ApTransHeader> apById, Map<String, ApTransHeader> apByDocNo, Map<Long, BigDecimal> apRealtimePaidByHeaderId,
                                                Map<Long, GlTransHeader> glById, Map<String, GlTransHeader> glByDocNo,
                                                Map<Long, TreasuryPayment> treasuryById, Map<String, TreasuryPayment> treasuryByDocNo,
                                                Map<String, Set<ApTransHeader>> apByPoRef, Map<String, Set<ArTransHeader>> arBySoRef) {
        String src = item.getSource() != null ? item.getSource().trim().toUpperCase() : "";
        String docNo = item.getDocumentNo();
        String docNoNorm = docNo != null ? docNo.trim().toLowerCase() : null;
        Long numId = CommonUtils.parseLongSafely(item.getRefDocumentId());

        if ("AR".equals(src)) {
            ArTransHeader ar = numId != null ? arById.get(numId) : null;
            if (ar == null && docNoNorm != null) ar = arByDocNo.get(docNoNorm);
            if (ar != null) {
                BigDecimal headerPaid = ar.getPaymentAmount() != null ? ar.getPaymentAmount() : BigDecimal.ZERO;
                BigDecimal rtPaid = ar.getId() != null ? arRealtimePaidByHeaderId.getOrDefault(ar.getId(), BigDecimal.ZERO) : BigDecimal.ZERO;
                BigDecimal paid = headerPaid.max(rtPaid);
                if (paid.compareTo(BigDecimal.ZERO) <= 0 && Boolean.TRUE.equals(ar.getIsClearing())) {
                    paid = ar.getDebitAmount() != null && ar.getDebitAmount().compareTo(BigDecimal.ZERO) > 0
                            ? ar.getDebitAmount() : (ar.getCreditAmount() != null ? ar.getCreditAmount() : BigDecimal.ZERO);
                }
                return paid;
            }
        } else if ("AP".equals(src)) {
            ApTransHeader ap = numId != null ? apById.get(numId) : null;
            if (ap == null && docNoNorm != null) ap = apByDocNo.get(docNoNorm);
            if (ap != null) {
                BigDecimal headerPaid = ap.getPaymentAmount() != null ? ap.getPaymentAmount() : BigDecimal.ZERO;
                BigDecimal rtPaid = ap.getId() != null ? apRealtimePaidByHeaderId.getOrDefault(ap.getId(), BigDecimal.ZERO) : BigDecimal.ZERO;
                BigDecimal paid = headerPaid.max(rtPaid);
                if (paid.compareTo(BigDecimal.ZERO) <= 0 && Boolean.TRUE.equals(ap.getIsClearing())) {
                    paid = ap.getCreditAmount() != null && ap.getCreditAmount().compareTo(BigDecimal.ZERO) > 0
                            ? ap.getCreditAmount() : (ap.getDebitAmount() != null ? ap.getDebitAmount() : BigDecimal.ZERO);
                }
                return paid;
            }
        } else if ("GL".equals(src)) {
            GlTransHeader gl = numId != null ? glById.get(numId) : null;
            if (gl == null && docNoNorm != null) gl = glByDocNo.get(docNoNorm);
            if (gl != null) {
                if (glTransDetailsRepo != null && gl.getId() != null) {
                    try {
                        List<GlTransDetails> gldList = glTransDetailsRepo.findByCompanyIdAndGlTransHeaderIdInAndStatus(
                                gl.getCompanyId() != null ? gl.getCompanyId() : 0L, List.of(gl.getId()), 1
                        );
                        if (!CollectionUtils.isEmpty(gldList)) {
                            BigDecimal debitSum = gldList.stream()
                                    .filter(d -> d.getRecordType() != null && d.getRecordType() == 1)
                                    .map(d -> d.getLocalAmount() != null ? d.getLocalAmount().abs()
                                            : (d.getTransactionAmount() != null ? d.getTransactionAmount().abs() : BigDecimal.ZERO))
                                    .reduce(BigDecimal.ZERO, BigDecimal::add);
                            BigDecimal actualGl = debitSum.compareTo(BigDecimal.ZERO) > 0 ? debitSum : gldList.stream()
                                    .map(d -> d.getLocalAmount() != null ? d.getLocalAmount().abs()
                                            : (d.getTransactionAmount() != null ? d.getTransactionAmount().abs() : BigDecimal.ZERO))
                                    .reduce(BigDecimal.ZERO, BigDecimal::add);
                            if (actualGl.compareTo(BigDecimal.ZERO) > 0) {
                                return actualGl;
                            }
                        }
                    } catch (Exception ignored) {
                    }
                }
                return item.getAmount() != null ? item.getAmount() : BigDecimal.ZERO;
            }
        } else if ("LOAN".equals(src) || "LENDING".equals(src) || "TREASURY".equals(src)
                || "LOAN_SCHEDULE".equals(src) || "LENDING_SCHEDULE".equals(src)) {
            TreasuryPayment tp = numId != null ? treasuryById.get(numId) : null;
            if (tp == null && docNoNorm != null) tp = treasuryByDocNo.get(docNoNorm);
            if (tp != null) {
                return tp.getLocalAmount() != null ? tp.getLocalAmount()
                        : (tp.getTransactionAmount() != null ? tp.getTransactionAmount() : BigDecimal.ZERO);
            }
        } else if ("PO".equals(src)) {
            Set<ApTransHeader> matchedInvs = new HashSet<>();
            if (docNoNorm != null && apByPoRef.containsKey(docNoNorm)) {
                matchedInvs.addAll(apByPoRef.get(docNoNorm));
            }
            String refNorm = item.getRefDocumentId() != null ? item.getRefDocumentId().trim().toLowerCase() : null;
            if (refNorm != null && apByPoRef.containsKey(refNorm)) {
                matchedInvs.addAll(apByPoRef.get(refNorm));
            }
            BigDecimal poActual = BigDecimal.ZERO;
            for (ApTransHeader inv : matchedInvs) {
                BigDecimal headerPaid = inv.getPaymentAmount() != null ? inv.getPaymentAmount() : BigDecimal.ZERO;
                BigDecimal rtPaid = inv.getId() != null ? apRealtimePaidByHeaderId.getOrDefault(inv.getId(), BigDecimal.ZERO) : BigDecimal.ZERO;
                poActual = poActual.add(headerPaid.max(rtPaid));
            }
            return poActual;
        } else if ("SO".equals(src)) {
            Set<ArTransHeader> matchedInvs = new HashSet<>();
            if (docNoNorm != null && arBySoRef.containsKey(docNoNorm)) {
                matchedInvs.addAll(arBySoRef.get(docNoNorm));
            }
            String refNorm = item.getRefDocumentId() != null ? item.getRefDocumentId().trim().toLowerCase() : null;
            if (refNorm != null && arBySoRef.containsKey(refNorm)) {
                matchedInvs.addAll(arBySoRef.get(refNorm));
            }
            BigDecimal soActual = BigDecimal.ZERO;
            for (ArTransHeader inv : matchedInvs) {
                BigDecimal headerPaid = inv.getPaymentAmount() != null ? inv.getPaymentAmount() : BigDecimal.ZERO;
                BigDecimal rtPaid = inv.getId() != null ? arRealtimePaidByHeaderId.getOrDefault(inv.getId(), BigDecimal.ZERO) : BigDecimal.ZERO;
                soActual = soActual.add(headerPaid.max(rtPaid));
            }
            return soActual;
        }
        return BigDecimal.ZERO;
    }

    /**
     * Tính toán tổng số phát sinh thực tế trực tiếp từ chứng từ kế toán trong khoảng thời gian [fromDate, toDate]
     * theo từng loại dòng tiền (CashflowType ID).
     * Đảm bảo các cột Thực tế trên Báo cáo Dòng tiền luôn hiển thị đầy đủ ngay cả khi kỳ đó chưa tạo dự báo
     * hoặc chứng từ phát sinh ngoài danh mục dự báo ban đầu.
     */
    public Map<Long, BigDecimal> calculateDirectActualAmounts(Long cid, Instant fromDate, Instant toDate) {
        Map<Long, BigDecimal> resultMap = new HashMap<>();
        if (cid == null || fromDate == null || toDate == null) {
            return resultMap;
        }

        try {
            // 1. AP Invoices (Chi tiền mua hàng / nhà cung cấp)
            List<ApTransHeader> apInvoices = apTransHeaderRepo.findApprovedInvoicesForForecast(cid, fromDate, toDate);
            if (!CollectionUtils.isEmpty(apInvoices)) {
                List<Long> apHeaderIds = apInvoices.stream().map(ApTransHeader::getId).filter(Objects::nonNull).collect(Collectors.toList());
                Map<Long, List<ApTransDetails>> apDetailsByHeader = new HashMap<>();
                Map<Long, BigDecimal> apPaidByDetailId = new HashMap<>();

                if (apTransDetailsRepo != null && !apHeaderIds.isEmpty()) {
                    try {
                        List<ApTransDetails> apDetails = apTransDetailsRepo.findAllByCompanyIdAndApTransHeaderIdInAndStatus(cid, apHeaderIds, 1);
                        if (!CollectionUtils.isEmpty(apDetails)) {
                            apDetailsByHeader = apDetails.stream()
                                    .filter(d -> d.getApTransHeaderId() != null)
                                    .collect(Collectors.groupingBy(ApTransDetails::getApTransHeaderId));

                            List<Long> apDetailIds = apDetails.stream().map(ApTransDetails::getId).filter(Objects::nonNull).collect(Collectors.toList());
                            if (!apDetailIds.isEmpty()) {
                                List<Object[]> paidRows = apTransDetailsRepo.sumPaidAmountByReferenceItemIds(cid, apDetailIds);
                                if (!CollectionUtils.isEmpty(paidRows)) {
                                    for (Object[] r : paidRows) {
                                        if (r != null && r.length >= 2 && r[0] != null && r[1] != null) {
                                            apPaidByDetailId.put((Long) r[0], (BigDecimal) r[1]);
                                        }
                                    }
                                }
                            }
                        }
                    } catch (Exception ex) {
                        log.debug("Get AP details for direct actual error: {}", ex.getMessage());
                    }
                }

                for (ApTransHeader ap : apInvoices) {
                    List<ApTransDetails> details = apDetailsByHeader.getOrDefault(ap.getId(), Collections.emptyList());
                    BigDecimal rtPaid = BigDecimal.ZERO;
                    for (ApTransDetails d : details) {
                        if (d.getId() != null && apPaidByDetailId.containsKey(d.getId())) {
                            rtPaid = rtPaid.add(apPaidByDetailId.get(d.getId()));
                        }
                    }
                    BigDecimal headerPaid = ap.getPaymentAmount() != null ? ap.getPaymentAmount() : BigDecimal.ZERO;
                    BigDecimal paid = headerPaid.max(rtPaid);
                    if (paid.compareTo(BigDecimal.ZERO) <= 0 && Boolean.TRUE.equals(ap.getIsClearing())) {
                        paid = ap.getCreditAmount() != null && ap.getCreditAmount().compareTo(BigDecimal.ZERO) > 0
                                ? ap.getCreditAmount() : (ap.getDebitAmount() != null ? ap.getDebitAmount() : BigDecimal.ZERO);
                    }

                    if (paid.compareTo(BigDecimal.ZERO) > 0) {
                        if (ap.getCashflowTypeId() != null) {
                            resultMap.merge(ap.getCashflowTypeId(), paid, BigDecimal::add);
                        } else {
                            for (ApTransDetails d : details) {
                                if (d.getCashflowTypeId() != null) {
                                    BigDecimal lineAmt = d.getLocalAmount() != null ? d.getLocalAmount().abs()
                                            : (d.getBaseAmount() != null ? d.getBaseAmount().abs() : BigDecimal.ZERO);
                                    if (lineAmt.compareTo(BigDecimal.ZERO) > 0) {
                                        resultMap.merge(d.getCashflowTypeId(), lineAmt.min(paid), BigDecimal::add);
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } catch (Exception ex) {
            log.warn("Calculate direct AP actual error: {}", ex.getMessage());
        }

        try {
            // 2. AR Invoices (Thu tiền bán hàng / khách hàng)
            List<ArTransHeader> arInvoices = arTransHeaderRepo.findApprovedInvoicesForForecast(cid, fromDate, toDate);
            if (!CollectionUtils.isEmpty(arInvoices)) {
                List<Long> arHeaderIds = arInvoices.stream().map(ArTransHeader::getId).filter(Objects::nonNull).collect(Collectors.toList());
                Map<Long, List<ArTransDetails>> arDetailsByHeader = new HashMap<>();
                Map<Long, BigDecimal> arPaidByDetailId = new HashMap<>();

                if (arTransDetailsRepo != null && !arHeaderIds.isEmpty()) {
                    try {
                        List<ArTransDetails> arDetails = arTransDetailsRepo.findAllByCompanyIdAndArTransHeaderIdInAndStatus(cid, arHeaderIds, 1);
                        if (!CollectionUtils.isEmpty(arDetails)) {
                            arDetailsByHeader = arDetails.stream()
                                    .filter(d -> d.getArTransHeaderId() != null)
                                    .collect(Collectors.groupingBy(ArTransDetails::getArTransHeaderId));

                            List<Long> arDetailIds = arDetails.stream().map(ArTransDetails::getId).filter(Objects::nonNull).collect(Collectors.toList());
                            if (!arDetailIds.isEmpty()) {
                                List<Object[]> paidRows = arTransDetailsRepo.sumPaidAmountByReferenceItemIds(cid, arDetailIds);
                                if (!CollectionUtils.isEmpty(paidRows)) {
                                    for (Object[] r : paidRows) {
                                        if (r != null && r.length >= 2 && r[0] != null && r[1] != null) {
                                            arPaidByDetailId.put((Long) r[0], (BigDecimal) r[1]);
                                        }
                                    }
                                }
                            }
                        }
                    } catch (Exception ex) {
                        log.debug("Get AR details for direct actual error: {}", ex.getMessage());
                    }
                }

                for (ArTransHeader ar : arInvoices) {
                    List<ArTransDetails> details = arDetailsByHeader.getOrDefault(ar.getId(), Collections.emptyList());
                    BigDecimal rtPaid = BigDecimal.ZERO;
                    for (ArTransDetails d : details) {
                        if (d.getId() != null && arPaidByDetailId.containsKey(d.getId())) {
                            rtPaid = rtPaid.add(arPaidByDetailId.get(d.getId()));
                        }
                    }
                    BigDecimal headerPaid = ar.getPaymentAmount() != null ? ar.getPaymentAmount() : BigDecimal.ZERO;
                    BigDecimal paid = headerPaid.max(rtPaid);
                    if (paid.compareTo(BigDecimal.ZERO) <= 0 && Boolean.TRUE.equals(ar.getIsClearing())) {
                        paid = ar.getDebitAmount() != null && ar.getDebitAmount().compareTo(BigDecimal.ZERO) > 0
                                ? ar.getDebitAmount() : (ar.getCreditAmount() != null ? ar.getCreditAmount() : BigDecimal.ZERO);
                    }

                    if (paid.compareTo(BigDecimal.ZERO) > 0) {
                        if (ar.getCashflowTypeId() != null) {
                            resultMap.merge(ar.getCashflowTypeId(), paid, BigDecimal::add);
                        } else {
                            for (ArTransDetails d : details) {
                                if (d.getCashflowTypeId() != null) {
                                    BigDecimal lineAmt = d.getLocalAmount() != null ? d.getLocalAmount().abs()
                                            : (d.getBaseAmount() != null ? d.getBaseAmount().abs() : BigDecimal.ZERO);
                                    if (lineAmt.compareTo(BigDecimal.ZERO) > 0) {
                                        resultMap.merge(d.getCashflowTypeId(), lineAmt.min(paid), BigDecimal::add);
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } catch (Exception ex) {
            log.warn("Calculate direct AR actual error: {}", ex.getMessage());
        }

        try {
            // 3. GL Journals (Sổ cái / Các phiếu thu chi tiền mặt, tiền gửi)
            List<GlTransHeader> glHeaders = glTransHeaderRepo.findApprovedGlTransactionsForForecast(cid, fromDate, toDate);
            if (!CollectionUtils.isEmpty(glHeaders)) {
                List<Long> glHeaderIds = glHeaders.stream().map(GlTransHeader::getId).filter(Objects::nonNull).collect(Collectors.toList());
                Map<Long, List<GlTransDetails>> glDetailsByHeader = new HashMap<>();
                if (glTransDetailsRepo != null && !glHeaderIds.isEmpty()) {
                    try {
                        List<GlTransDetails> gldList = glTransDetailsRepo.findByCompanyIdAndGlTransHeaderIdInAndStatus(cid, glHeaderIds, 1);
                        if (!CollectionUtils.isEmpty(gldList)) {
                            glDetailsByHeader = gldList.stream()
                                    .filter(d -> d.getGlTransHeaderId() != null)
                                    .collect(Collectors.groupingBy(GlTransDetails::getGlTransHeaderId));
                        }
                    } catch (Exception ex) {
                        log.debug("Get GL details for direct actual error: {}", ex.getMessage());
                    }
                }

                for (GlTransHeader gl : glHeaders) {
                    List<GlTransDetails> details = glDetailsByHeader.getOrDefault(gl.getId(), Collections.emptyList());
                    if (!details.isEmpty()) {
                        for (GlTransDetails d : details) {
                            Long cfId = d.getCashflowTypeId() != null ? d.getCashflowTypeId() : gl.getCashflowTypeId();
                            if (cfId != null) {
                                // Tránh nhân đôi (2x) Nợ/Có khi kế thừa cashflowTypeId từ Header
                                if (d.getCashflowTypeId() == null && d.getRecordType() != null && d.getRecordType() != 1) {
                                    continue;
                                }
                                BigDecimal lineAmt = d.getLocalAmount() != null ? d.getLocalAmount().abs()
                                        : (d.getTransactionAmount() != null ? d.getTransactionAmount().abs() : BigDecimal.ZERO);
                                if (lineAmt.compareTo(BigDecimal.ZERO) > 0) {
                                    resultMap.merge(cfId, lineAmt, BigDecimal::add);
                                }
                            }
                        }
                    }
                }
            }
        } catch (Exception ex) {
            log.warn("Calculate direct GL actual error: {}", ex.getMessage());
        }

        try {
            // 4. Treasury Payments (Tiền vay, cho vay, nợ gốc/lãi)
            List<TreasuryPayment> treasuryPayments = treasuryPaymentRepo.findApprovedPaymentsInDateRange(cid, fromDate, toDate);
            if (!CollectionUtils.isEmpty(treasuryPayments)) {
                for (TreasuryPayment tp : treasuryPayments) {
                    if (tp.getCashFlowTypeId() != null) {
                        BigDecimal amt = tp.getLocalAmount() != null ? tp.getLocalAmount().abs()
                                : (tp.getTransactionAmount() != null ? tp.getTransactionAmount().abs() : BigDecimal.ZERO);
                        if (amt.compareTo(BigDecimal.ZERO) > 0) {
                            resultMap.merge(tp.getCashFlowTypeId(), amt, BigDecimal::add);
                        }
                    }
                }
            }
        } catch (Exception ex) {
            log.warn("Calculate direct Treasury actual error: {}", ex.getMessage());
        }

        return resultMap;
    }
}
