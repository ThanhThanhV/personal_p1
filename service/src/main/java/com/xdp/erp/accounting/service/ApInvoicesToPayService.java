package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.ApInvoiceToPayDTO;
import com.xdp.erp.accounting.dto.ApVendorInvoicesToPayDTO;
import com.xdp.erp.accounting.dto.PaymentRequestPaymentStatusDTO;
import com.xdp.erp.accounting.model.ApTransHeader;
import com.xdp.erp.accounting.new_feature.repo.TreasuryPaymentRepo;
import com.xdp.erp.accounting.model.ApInvoicePaymentRequest;
import com.xdp.erp.accounting.model.ApTransDetails;
import com.xdp.erp.accounting.repo.ApInvoicePaymentRequestRepo;
import com.xdp.erp.accounting.repo.ApTransDetailsRepo;
import com.xdp.erp.accounting.repo.ApTransHeaderRepo;
import com.xdp.erp.accounting.request.ApInvoicePaymentRequestLinkRequest;
import com.xdp.erp.accounting.request.ApInvoicesToPayRequest;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.erp.accounting.utils.DateTimeUtils;
import com.xdp.erp.accounting.utils.SqlUtil;
import com.xdp.lib.exceptions.BusinessException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Màn "Danh sách hoá đơn cần thanh toán": hoá đơn NCC còn phải trả (chưa thanh toán hoặc thanh toán một phần),
 * nhóm theo nhà cung cấp; liên kết hoá đơn với đề nghị thanh toán bên eoffice.
 * <p>
 * Số còn có thể đề nghị = còn phải thanh toán - đã đề nghị nhưng chưa được thanh toán. Phần "chưa được thanh toán"
 * ước tính bằng: tổng đề nghị còn hiệu lực - phần thanh toán phát sinh sau lúc tạo đề nghị (so với paidAmountAtLink).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ApInvoicesToPayService {

    private static final List<Integer> INVOICE_DOC_TYPES = List.of(
            Constants.AP_DOC_TYPE.vendorInvoice.v(),
            Constants.AP_DOC_TYPE.vendorInvoicePo.v());
    private static final String PAY_SUPPLIER_TYPE = "PAY_SUPPLIER";
    // Trạng thái đề nghị bên eoffice làm liên kết hết hiệu lực
    private static final Set<Integer> REQUEST_RELEASED_STATUSES = Set.of(3, 4); // từ chối, huỷ
    // Vỏ chứng từ thanh toán hợp lệ: 1 = phiếu chi, 3 = giấy báo nợ
    public static final Set<Integer> PAYMENT_TREASURY_TYPES = Set.of(1, 3);

    private final ApTransHeaderRepo apTransHeaderRepo;
    private final ApTransDetailsRepo apTransDetailsRepo;
    private final ApInvoicePaymentRequestRepo linkRepo;
    private final ErpMdModuleService erpMdModuleService;
    private final ClearingBalanceService clearingBalanceService;
    private final TreasuryPaymentRepo treasuryPaymentRepo;

    public List<ApVendorInvoicesToPayDTO> search(Long cid, String uid, ApInvoicesToPayRequest request) {
        ApInvoicesToPayRequest filter = request == null ? new ApInvoicesToPayRequest() : request;

        // Không chọn tài khoản thì lấy mọi tài khoản công nợ NCC
        var reconAccounts = erpMdModuleService.listByReconAccountType(cid, uid, Constants.RECON_ACCOUNT_TYPE.vendor.v());
        var accountById = reconAccounts.stream().collect(Collectors.toMap(x -> x.getId(), Function.identity(), (a, b) -> a));
        List<Long> accountIds = filter.getAccountIds() == null || filter.getAccountIds().isEmpty()
                ? new ArrayList<>(accountById.keySet())
                : filter.getAccountIds();
        if (accountIds.isEmpty()) {
            return List.of();
        }
        List<Long> vendorIds = filter.getVendorIds() == null || filter.getVendorIds().isEmpty()
                ? List.of(0L)
                : filter.getVendorIds();

        var rows = apTransHeaderRepo.listInvoicesToPay(cid, INVOICE_DOC_TYPES, accountIds, vendorIds,
                filter.getCurrencyId() == null ? 0L : filter.getCurrencyId(),
                DateTimeUtils.normalizeFromDate(filter.getFromDate()),
                DateTimeUtils.normalizeToDateExclusive(filter.getToDate()),
                DateTimeUtils.normalizeFromDate(filter.getDueFromDate()),
                DateTimeUtils.normalizeToDateExclusive(filter.getDueToDate()),
                escapeLike(filter.getKeyword()));

        Set<Long> itemIds = rows.stream().map(r -> SqlUtil.toLong(r.get("item_id"))).collect(Collectors.toSet());
        var cleared = clearingBalanceService.clearedAmounts(cid, itemIds, null, null);
        var linksByItem = activeLinksByItem(cid, itemIds);
        LocalDate today = LocalDate.now(DateTimeUtils.DEFAULT_ZONE);
        boolean includeFullyRequested = Boolean.TRUE.equals(filter.getIncludeFullyRequested());

        List<ApInvoiceToPayDTO> invoices = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            Long itemId = SqlUtil.toLong(row.get("item_id"));
            ApInvoiceToPayDTO invoice = toInvoice(row, cleared.get(itemId), today);
            if (invoice == null) {
                continue;
            }
            if (StringUtils.isNotBlank(filter.getPaymentStatus())
                    && !filter.getPaymentStatus().equalsIgnoreCase(invoice.getPaymentStatus())) {
                continue;
            }
            List<ApInvoicePaymentRequest> links = linksByItem.getOrDefault(itemId, List.of());
            BigDecimal pending = pendingRequested(links, invoice.getPaidAmount());
            invoice.setPaymentRequests(links.stream().map(ApInvoicesToPayService::toRef).toList());
            invoice.setRequestedAmount(sumAmount(links));
            invoice.setPendingRequestedAmount(pending);
            invoice.setAvailableAmount(invoice.getRemainingAmount().subtract(pending).max(BigDecimal.ZERO));
            // Đã đề nghị đủ số còn phải trả thì ẩn, trừ khi người dùng muốn xem
            if (!includeFullyRequested && invoice.getAvailableAmount().signum() == 0) {
                continue;
            }
            var account = accountById.get(invoice.getAccountId());
            if (account != null) {
                invoice.setAccountCode(account.getAccountCode());
                invoice.setAccountName(account.getAccountName());
            }
            invoices.add(invoice);
        }
        return groupByVendor(cid, uid, invoices);
    }

    /**
     * Kiểm tra trước khi tạo đề nghị bên eoffice: hoá đơn còn mở, số tiền không vượt số còn có thể đề nghị.
     */
    public void checkPaymentRequest(Long cid, ApInvoicePaymentRequestLinkRequest request) {
        validateItems(cid, request, null);
    }

    /**
     * Lưu liên kết hoá đơn - đề nghị thanh toán sau khi eoffice tạo đề nghị. Gọi lại với cùng paymentRequestId
     * thì thay toàn bộ liên kết cũ của đề nghị đó.
     */
    @Transactional
    public List<ApInvoiceToPayDTO.PaymentRequestRef> linkPaymentRequest(Long cid, String uid, ApInvoicePaymentRequestLinkRequest request) {
        if (request == null || request.getPaymentRequestId() == null) {
            throw new BusinessException("Thiếu id đề nghị thanh toán");
        }
        if (request.getTreasuryType() != null && !PAYMENT_TREASURY_TYPES.contains(request.getTreasuryType())) {
            throw new BusinessException("Hình thức chứng từ phải là phiếu chi (1) hoặc giấy báo nợ (3)");
        }
        ValidatedItems validated = validateItems(cid, request, request.getPaymentRequestId());

        Map<Long, Long> currencyByHeaderId = new HashMap<>();
        validated.detailById().values().forEach(d -> currencyByHeaderId.computeIfAbsent(d.getApTransHeaderId(),
                headerId -> apTransHeaderRepo.findByCompanyIdAndId(cid, headerId).map(h -> h.getFromCurrencyId()).orElse(null)));

        // Thay liên kết cũ của cùng đề nghị (gọi lại khi lưu lại đề nghị)
        List<ApInvoicePaymentRequest> old = linkRepo.findByCompanyIdAndPaymentRequestIdAndStatus(cid, request.getPaymentRequestId(), Constants.ENTITY_ACTIVE);
        old.forEach(x -> deactivate(x, uid));
        linkRepo.saveAll(old);

        String type = StringUtils.defaultIfBlank(request.getPaymentRequestType(), PAY_SUPPLIER_TYPE);
        List<ApInvoicePaymentRequest> links = request.getItems().stream().map(item -> {
            ApTransDetails detail = validated.detailById().get(item.getItemId());
            BigDecimal[] clearedAmount = validated.cleared().get(detail.getId());
            ApInvoicePaymentRequest link = ApInvoicePaymentRequest.builder()
                    .itemId(detail.getId())
                    .apHeaderId(detail.getApTransHeaderId())
                    .vendorId(detail.getVendorId())
                    .currencyId(currencyByHeaderId.get(detail.getApTransHeaderId()))
                    .paymentRequestId(request.getPaymentRequestId())
                    .paymentRequestCode(request.getPaymentRequestCode())
                    .paymentRequestType(type)
                    .amount(item.getAmount())
                    .paidAmountAtLink(clearedAmount == null ? BigDecimal.ZERO : clearedAmount[0])
                    .paymentRequestStatus(Constants.EOFFICE_REQUEST_STATUS_NEW)
                    .treasuryType(request.getTreasuryType())
                    .build();
            link.setCompanyId(cid);
            link.setStatus(Constants.ENTITY_ACTIVE);
            link.setCreateBy(uid);
            link.setUpdateBy(uid);
            link.setCreateDate(Instant.now());
            link.setModifiedDate(Instant.now());
            return link;
        }).toList();
        return linkRepo.saveAll(links).stream().map(ApInvoicesToPayService::toRef).toList();
    }

    /**
     * Nhận trạng thái đề nghị từ eoffice (Kafka PAYMENT_REQUEST_STATUS). Từ chối / huỷ thì gỡ liên kết để hoá đơn
     * được đề nghị lại; trạng thái khác chỉ cập nhật để hiển thị.
     */
    @Transactional
    public void onPaymentRequestStatus(Long cid, Long paymentRequestId, Integer status, Integer treasuryType) {
        if (cid == null || paymentRequestId == null || status == null) {
            log.warn("PAYMENT_REQUEST_STATUS thiếu dữ liệu cid={}, paymentRequestId={}, status={}", cid, paymentRequestId, status);
            return;
        }
        List<ApInvoicePaymentRequest> links = linkRepo.findByCompanyIdAndPaymentRequestIdAndStatus(cid, paymentRequestId, Constants.ENTITY_ACTIVE);
        if (links.isEmpty()) {
            return;
        }
        boolean released = REQUEST_RELEASED_STATUSES.contains(status);
        links.forEach(link -> {
            link.setPaymentRequestStatus(status);
            // Người dùng có thể đổi phiếu chi / giấy báo nợ trên eoffice
            if (treasuryType != null && PAYMENT_TREASURY_TYPES.contains(treasuryType)) {
                link.setTreasuryType(treasuryType);
            }
            if (released) {
                deactivate(link, "eoffice");
            } else {
                link.setUpdateBy("eoffice");
                link.setModifiedDate(Instant.now());
            }
        });
        linkRepo.saveAll(links);
        log.info("PAYMENT_REQUEST_STATUS cid={}, paymentRequestId={}, status={}, links={}, released={}",
                cid, paymentRequestId, status, links.size(), released);
    }

    /**
     * Liên kết còn hiệu lực của đề nghị để tạo chứng từ thanh toán; chặn nếu đã tạo rồi.
     */
    public List<ApInvoicePaymentRequest> linksForPayment(Long cid, Long paymentRequestId) {
        List<ApInvoicePaymentRequest> links = linkRepo.findByCompanyIdAndPaymentRequestIdAndStatus(cid, paymentRequestId, Constants.ENTITY_ACTIVE);
        if (links.isEmpty()) {
            throw new BusinessException("Đề nghị thanh toán " + paymentRequestId + " không có hoá đơn nào còn liên kết (chưa liên kết, hoặc đã bị từ chối/huỷ)");
        }
        // Chỉ chặn khi chứng từ đã tạo còn hiệu lực; đã bị xoá / huỷ thì cho tạo lại
        Long createdHeaderId = links.stream().map(ApInvoicePaymentRequest::getApPaymentHeaderId)
                .filter(Objects::nonNull).findFirst().orElse(null);
        if (createdHeaderId != null) {
            ApTransHeader created = alivePayment(cid, createdHeaderId);
            if (created != null) {
                throw new BusinessException("Đề nghị thanh toán "
                        + StringUtils.defaultString(links.getFirst().getPaymentRequestCode(), String.valueOf(paymentRequestId))
                        + " đã được tạo chứng từ thanh toán "
                        + StringUtils.defaultString(created.getDocumentNumber(), String.valueOf(createdHeaderId)));
            }
        }
        return links;
    }

    /**
     * Trạng thái tạo chứng từ thanh toán của nhiều đề nghị (danh sách đề nghị đã phê duyệt bên eoffice).
     * Đề nghị không có trong ERP (không liên kết hoá đơn) vẫn được trả về với canCreate = false.
     */
    public List<PaymentRequestPaymentStatusDTO> paymentRequestStatuses(Long cid, List<Long> paymentRequestIds) {
        if (paymentRequestIds == null || paymentRequestIds.isEmpty()) {
            return List.of();
        }
        Set<Long> ids = paymentRequestIds.stream().filter(Objects::nonNull)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        Map<Long, List<ApInvoicePaymentRequest>> linksByRequest = linkRepo
                .findByCompanyIdAndPaymentRequestIdInAndStatus(cid, ids, Constants.ENTITY_ACTIVE).stream()
                .collect(Collectors.groupingBy(ApInvoicePaymentRequest::getPaymentRequestId));

        List<PaymentRequestPaymentStatusDTO> result = new ArrayList<>();
        for (Long id : ids) {
            List<ApInvoicePaymentRequest> links = linksByRequest.getOrDefault(id, List.of());
            var status = PaymentRequestPaymentStatusDTO.builder().paymentRequestId(id).created(false).canCreate(false);
            if (links.isEmpty()) {
                result.add(status.reason("Đề nghị không có hoá đơn liên kết trong ERP: không tạo từ danh sách hoá đơn cần thanh toán, hoặc đã bị từ chối / huỷ").build());
                continue;
            }
            var firstLink = links.getFirst();
            status.paymentRequestCode(firstLink.getPaymentRequestCode())
                    .treasuryType(firstLink.getTreasuryType())
                    .invoiceCount(links.size())
                    .totalAmount(sumAmount(links));

            Long headerId = links.stream().map(ApInvoicePaymentRequest::getApPaymentHeaderId)
                    .filter(Objects::nonNull).findFirst().orElse(null);
            ApTransHeader payment = headerId == null ? null : alivePayment(cid, headerId);
            if (payment != null) {
                status.created(true)
                        .apPaymentHeaderId(payment.getId())
                        .apDocumentNumber(payment.getDocumentNumber())
                        .apTransStage(payment.getTransStage());
                Long treasuryId = links.stream().map(ApInvoicePaymentRequest::getTreasuryPaymentId)
                        .filter(Objects::nonNull).findFirst().orElse(null);
                if (treasuryId != null) {
                    treasuryPaymentRepo.findByCompanyIdAndId(cid, treasuryId)
                            .filter(t -> Objects.equals(t.getStatus(), Constants.ENTITY_ACTIVE))
                            .ifPresent(t -> status.treasuryPaymentId(t.getId())
                                    .treasuryDocumentNumber(t.getDocumentNumber())
                                    .treasuryTransactionStage(t.getTransactionStage()));
                }
            } else if (firstLink.getTreasuryType() == null || !PAYMENT_TREASURY_TYPES.contains(firstLink.getTreasuryType())) {
                status.reason("Đề nghị chưa chọn hình thức: phiếu chi hoặc giấy báo nợ");
            } else {
                // Chưa tạo, hoặc chứng từ đã tạo trước đó bị xoá / huỷ
                status.canCreate(true);
            }
            result.add(status.build());
        }
        return result;
    }

    /**
     * Chứng từ AP thanh toán đã tạo còn hiệu lực: còn tồn tại, chưa xoá, không phải chứng từ huỷ / bị huỷ.
     * Nháp, chờ duyệt, từ chối, đã duyệt đều tính là còn hiệu lực.
     *
     * @return null nếu đã bị xoá / huỷ
     */
    private ApTransHeader alivePayment(Long cid, Long apPaymentHeaderId) {
        return apTransHeaderRepo.findByCompanyIdAndId(cid, apPaymentHeaderId)
                .filter(h -> Objects.equals(h.getStatus(), Constants.ENTITY_ACTIVE))
                .filter(h -> h.getCancelStatus() == null || Objects.equals(h.getCancelStatus(), Constants.CANCEL_STATUS_NORMAL))
                .orElse(null);
    }

    @Transactional
    public void markPaymentCreated(String uid, List<ApInvoicePaymentRequest> links, Long apPaymentHeaderId, Long treasuryPaymentId) {
        links.forEach(link -> {
            link.setApPaymentHeaderId(apPaymentHeaderId);
            link.setTreasuryPaymentId(treasuryPaymentId);
            link.setUpdateBy(uid);
            link.setModifiedDate(Instant.now());
        });
        linkRepo.saveAll(links);
    }

    private record ValidatedItems(Map<Long, ApTransDetails> detailById, Map<Long, BigDecimal[]> cleared) {
    }

    /**
     * @param replacingRequestId đề nghị đang được lưu lại: liên kết cũ của nó không tính vào số đã đề nghị
     */
    private ValidatedItems validateItems(Long cid, ApInvoicePaymentRequestLinkRequest request, Long replacingRequestId) {
        if (request == null || request.getItems() == null || request.getItems().isEmpty()) {
            throw new BusinessException("Chưa có hoá đơn nào để đề nghị thanh toán");
        }
        Set<Long> itemIds = request.getItems().stream()
                .map(ApInvoicePaymentRequestLinkRequest.Item::getItemId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, ApTransDetails> detailById = apTransDetailsRepo.findByCompanyIdAndIdIn(cid, itemIds).stream()
                .collect(Collectors.toMap(ApTransDetails::getId, Function.identity()));
        if (itemIds.size() != request.getItems().size() || detailById.size() != itemIds.size()) {
            throw new BusinessException("Có hoá đơn không tồn tại hoặc bị lặp trong danh sách");
        }
        var cleared = clearingBalanceService.clearedAmounts(cid, itemIds, null, null);
        var linksByItem = activeLinksByItem(cid, itemIds);

        List<String> errors = new ArrayList<>();
        for (var item : request.getItems()) {
            ApTransDetails detail = detailById.get(item.getItemId());
            String label = StringUtils.defaultIfBlank(detail.getDocumentNumberHeader(), String.valueOf(detail.getId()));
            if (!Objects.equals(detail.getClearingStatus(), Constants.CONTRA_STATUS_OPEN)) {
                errors.add(label + ": hoá đơn đã thanh toán xong");
                continue;
            }
            BigDecimal amount = item.getAmount();
            if (amount == null || amount.signum() <= 0) {
                errors.add(label + ": số tiền đề nghị phải lớn hơn 0");
                continue;
            }
            BigDecimal paid = cleared.get(detail.getId()) == null ? BigDecimal.ZERO : cleared.get(detail.getId())[0];
            BigDecimal remaining = abs(detail.getBaseAmount()).subtract(paid).max(BigDecimal.ZERO);
            List<ApInvoicePaymentRequest> otherLinks = linksByItem.getOrDefault(detail.getId(), List.of()).stream()
                    .filter(x -> !Objects.equals(x.getPaymentRequestId(), replacingRequestId))
                    .toList();
            BigDecimal available = remaining.subtract(pendingRequested(otherLinks, paid)).max(BigDecimal.ZERO);
            if (amount.compareTo(available) > 0) {
                errors.add(label + ": số tiền đề nghị " + amount.stripTrailingZeros().toPlainString()
                        + " vượt số còn có thể đề nghị " + available.stripTrailingZeros().toPlainString());
            }
        }
        if (!errors.isEmpty()) {
            throw new BusinessException(String.join("; ", errors));
        }
        return new ValidatedItems(detailById, cleared);
    }

    /**
     * Phần đã đề nghị nhưng chưa được thanh toán: tổng đề nghị trừ phần thanh toán phát sinh sau lúc tạo đề nghị sớm nhất.
     */
    private static BigDecimal pendingRequested(List<ApInvoicePaymentRequest> links, BigDecimal paidNow) {
        if (links.isEmpty()) {
            return BigDecimal.ZERO;
        }
        BigDecimal paidAtLink = links.stream()
                .map(x -> x.getPaidAmountAtLink() == null ? BigDecimal.ZERO : x.getPaidAmountAtLink())
                .min(BigDecimal::compareTo)
                .orElse(BigDecimal.ZERO);
        BigDecimal paidSince = (paidNow == null ? BigDecimal.ZERO : paidNow).subtract(paidAtLink).max(BigDecimal.ZERO);
        return sumAmount(links).subtract(paidSince).max(BigDecimal.ZERO);
    }

    private Map<Long, List<ApInvoicePaymentRequest>> activeLinksByItem(Long cid, Collection<Long> itemIds) {
        if (itemIds.isEmpty()) {
            return Map.of();
        }
        return linkRepo.findByCompanyIdAndItemIdInAndStatus(cid, itemIds, Constants.ENTITY_ACTIVE).stream()
                .collect(Collectors.groupingBy(ApInvoicePaymentRequest::getItemId));
    }

    private static void deactivate(ApInvoicePaymentRequest link, String uid) {
        link.setStatus(Constants.ENTITY_INACTIVE);
        link.setUpdateBy(uid);
        link.setModifiedDate(Instant.now());
    }

    private static ApInvoiceToPayDTO.PaymentRequestRef toRef(ApInvoicePaymentRequest x) {
        return new ApInvoiceToPayDTO.PaymentRequestRef(x.getPaymentRequestId(), x.getPaymentRequestCode(),
                x.getPaymentRequestType(), x.getAmount(), x.getPaymentRequestStatus());
    }

    private static BigDecimal sumAmount(List<ApInvoicePaymentRequest> links) {
        return links.stream().map(ApInvoicePaymentRequest::getAmount).filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /**
     * @return null nếu dòng đã thanh toán hết (không còn phải trả)
     */
    private ApInvoiceToPayDTO toInvoice(Map<String, Object> row, BigDecimal[] cleared, LocalDate today) {
        BigDecimal total = abs(SqlUtil.toBigDecimal(row.get("base_amount")));
        BigDecimal totalLocal = abs(SqlUtil.toBigDecimal(row.get("local_amount")));
        BigDecimal paid = cleared == null ? BigDecimal.ZERO : cleared[0];
        BigDecimal paidLocal = cleared == null ? BigDecimal.ZERO : cleared[1];
        // Dòng không có nguyên tệ thì xét theo quy đổi
        boolean useBase = total.signum() != 0;
        BigDecimal remaining = total.subtract(paid).max(BigDecimal.ZERO);
        BigDecimal remainingLocal = totalLocal.subtract(paidLocal).max(BigDecimal.ZERO);
        if ((useBase ? remaining : remainingLocal).signum() == 0) {
            return null;
        }

        Instant dueDate = SqlUtil.toInstant(row.get("due_date"));
        Instant docDate = SqlUtil.toInstant(row.get("doc_date"));
        Instant invoiceDate = SqlUtil.toInstant(row.get("invoice_date"));
        boolean partial = (useBase ? paid : paidLocal).signum() > 0;

        return ApInvoiceToPayDTO.builder()
                .itemId(SqlUtil.toLong(row.get("item_id")))
                .apHeaderId(SqlUtil.toLong(row.get("ap_header_id")))
                .apDocType(SqlUtil.toInteger(row.get("ap_doc_type")))
                .documentNumber((String) row.get("document_number"))
                .invoiceId(SqlUtil.toLong(row.get("invoice_id")))
                .invoiceNumber((String) row.get("invoice_number"))
                .invoiceDate(invoiceDate != null ? invoiceDate : docDate)
                .docDate(docDate)
                .postingDate(SqlUtil.toInstant(row.get("posting_date")))
                .dueDate(dueDate)
                .description((String) row.get("description"))
                .vendorId(SqlUtil.toLong(row.get("vendor_id")))
                .accountId(SqlUtil.toLong(row.get("account_id")))
                .currencyId(SqlUtil.toLong(row.get("currency_id")))
                .exchangeRateId(SqlUtil.toLong(row.get("exchange_rate_id")))
                .exchangeRate(SqlUtil.toBigDecimal(row.get("exchange_rate")))
                .totalAmount(total)
                .paidAmount(paid)
                .remainingAmount(remaining)
                .totalLocalAmount(totalLocal)
                .paidLocalAmount(paidLocal)
                .remainingLocalAmount(remainingLocal)
                .paymentStatus(partial ? ApInvoiceToPayDTO.STATUS_PARTIAL : ApInvoiceToPayDTO.STATUS_UNPAID)
                .overdue(dueDate != null && dueDate.atZone(DateTimeUtils.DEFAULT_ZONE).toLocalDate().isBefore(today))
                .build();
    }

    private List<ApVendorInvoicesToPayDTO> groupByVendor(Long cid, String uid, List<ApInvoiceToPayDTO> invoices) {
        Map<Long, List<ApInvoiceToPayDTO>> byVendor = invoices.stream()
                .filter(x -> x.getVendorId() != null)
                .collect(Collectors.groupingBy(ApInvoiceToPayDTO::getVendorId, LinkedHashMap::new, Collectors.toList()));
        if (byVendor.isEmpty()) {
            return List.of();
        }
        var vendorById = erpMdModuleService.findByVendorIds(cid, uid, byVendor.keySet()).stream()
                .filter(v -> v.getId() != null)
                .collect(Collectors.toMap(v -> v.getId(), Function.identity(), (a, b) -> a));

        List<ApVendorInvoicesToPayDTO> result = new ArrayList<>();
        byVendor.forEach((vendorId, list) -> {
            var vendor = vendorById.get(vendorId);
            result.add(ApVendorInvoicesToPayDTO.builder()
                    .vendorId(vendorId)
                    .vendorCode(vendor == null ? null : vendor.getVendorCode())
                    .vendorName(vendor == null ? null : vendor.getVendorName())
                    .totalLocalAmount(sum(list, ApInvoiceToPayDTO::getTotalLocalAmount))
                    .paidLocalAmount(sum(list, ApInvoiceToPayDTO::getPaidLocalAmount))
                    .remainingLocalAmount(sum(list, ApInvoiceToPayDTO::getRemainingLocalAmount))
                    .invoices(list)
                    .build());
        });
        // Sắp theo mã NCC cho dễ dò
        result.sort((a, b) -> StringUtils.compare(a.getVendorCode(), b.getVendorCode(), false));
        return result;
    }

    private static BigDecimal sum(List<ApInvoiceToPayDTO> list, Function<ApInvoiceToPayDTO, BigDecimal> getter) {
        return list.stream().map(getter).filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static BigDecimal abs(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value.abs();
    }

    private static String escapeLike(String keyword) {
        if (StringUtils.isBlank(keyword)) {
            return null;
        }
        return keyword.trim().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
