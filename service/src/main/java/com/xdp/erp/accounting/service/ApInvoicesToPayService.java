package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.ApInvoiceToPayDTO;
import com.xdp.erp.accounting.dto.ApVendorInvoicesToPayDTO;
import com.xdp.erp.accounting.repo.ApTransHeaderRepo;
import com.xdp.erp.accounting.request.ApInvoicesToPayRequest;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.erp.accounting.utils.DateTimeUtils;
import com.xdp.erp.accounting.utils.SqlUtil;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Màn "Danh sách hoá đơn cần thanh toán": hoá đơn NCC còn phải trả (chưa thanh toán hoặc thanh toán một phần),
 * nhóm theo nhà cung cấp.
 */
@Service
@RequiredArgsConstructor
public class ApInvoicesToPayService {

    private static final List<Integer> INVOICE_DOC_TYPES = List.of(
            Constants.AP_DOC_TYPE.vendorInvoice.v(),
            Constants.AP_DOC_TYPE.vendorInvoicePo.v());

    private final ApTransHeaderRepo apTransHeaderRepo;
    private final ErpMdModuleService erpMdModuleService;
    private final ClearingBalanceService clearingBalanceService;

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

        var cleared = clearingBalanceService.clearedAmounts(cid,
                rows.stream().map(r -> SqlUtil.toLong(r.get("item_id"))).collect(Collectors.toSet()), null, null);
        LocalDate today = LocalDate.now(DateTimeUtils.DEFAULT_ZONE);

        List<ApInvoiceToPayDTO> invoices = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            ApInvoiceToPayDTO invoice = toInvoice(row, cleared.get(SqlUtil.toLong(row.get("item_id"))), today);
            if (invoice == null) {
                continue;
            }
            if (StringUtils.isNotBlank(filter.getPaymentStatus())
                    && !filter.getPaymentStatus().equalsIgnoreCase(invoice.getPaymentStatus())) {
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
