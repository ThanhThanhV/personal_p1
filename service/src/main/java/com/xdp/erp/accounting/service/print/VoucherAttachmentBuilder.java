package com.xdp.erp.accounting.service.print;

import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.erp.accounting.service.GlTransHeaderService;
import com.xdp.md.sdk.dto.UnitDTO;
import com.xdp.md.sdk.dto.erp.CompanyCodeDTO;
import com.xdp.md.sdk.dto.erp.ErpAccountDTO;
import com.xdp.md.sdk.dto.erp.SetOfBookDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Dựng dữ liệu điền file đính kèm Phiếu chi / Phiếu thu (Mẫu 02-TT) dùng chung cho AP và AR.
 * Service AP/AR tự đọc chứng từ + đối tượng (NCC / khách hàng) rồi truyền vào {@link VoucherSource}.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class VoucherAttachmentBuilder {

    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final ErpMdModuleService erpMdModuleService;

    /** Dữ liệu chứng từ nguồn cần cho phiếu. */
    public record VoucherSource(
            String documentNumber,
            Instant postingDate,
            String description,
            String referenceDocument,
            Long sobId,
            Long currencyId,
            String receiverName,
            String receiverAddress,
            List<Long> debitAccountIds,
            List<Long> creditAccountIds,
            BigDecimal debitTotal
    ) {
    }

    public Map<String, Object> build(Long cid, String uid, VoucherSource src) {
        CompanyCodeDTO companyCode = resolveCompanyCode(cid, uid, src.currencyId());
        String bookName = resolveBookName(cid, uid, src.sobId());
        String currencyName = resolveCurrencyName(cid, uid, src.currencyId());
        Map<Long, ErpAccountDTO> accountById = loadAccounts(cid, uid, src.debitAccountIds(), src.creditAccountIds());
        BigDecimal amount = src.debitTotal() != null ? src.debitTotal() : BigDecimal.ZERO;

        Map<String, Object> props = new HashMap<>();
        props.put("org", companyCode != null ? Objects.toString(companyCode.getCompanyName(), "") : "");
        props.put("address", companyCode != null ? Objects.toString(companyCode.getAddress(), "") : "");
        if (src.postingDate() != null) {
            LocalDate date = src.postingDate().atZone(VN_ZONE).toLocalDate();
            props.put("day", String.format("%02d", date.getDayOfMonth()));
            props.put("month", String.format("%02d", date.getMonthValue()));
            props.put("year", String.valueOf(date.getYear()));
            props.put("postingDate", date.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")));
        } else {
            props.put("day", "");
            props.put("month", "");
            props.put("year", "");
            props.put("postingDate", "");
        }
        props.put("bookName", bookName);
        props.put("documentNumber", Objects.toString(src.documentNumber(), ""));
        props.put("debitAccount", joinAccounts(src.debitAccountIds(), accountById));
        props.put("creditAccount", joinAccounts(src.creditAccountIds(), accountById));
        props.put("receiverName", Objects.toString(src.receiverName(), ""));
        props.put("receiverAddress", Objects.toString(src.receiverAddress(), ""));
        props.put("reason", Objects.toString(src.description(), ""));
        props.put("amount", formatAmount(amount));
        props.put("amountInWords", (GlTransHeaderService.NumberToVietnameseWords.convert(amount) + " " + currencyName).trim());
        props.put("currency", currencyName);
        props.put("attachment", "");
        props.put("originalDocument", Objects.toString(src.referenceDocument(), ""));
        return props;
    }

    // Đơn vị / địa chỉ: tổ chức hạch toán theo đồng tiền chứng từ, fallback theo công ty
    private CompanyCodeDTO resolveCompanyCode(Long cid, String uid, Long currencyId) {
        try {
            List<CompanyCodeDTO> companyCodes = erpMdModuleService.getListCompanyCode(cid, uid);
            if (companyCodes == null || companyCodes.isEmpty()) {
                return null;
            }
            return companyCodes.stream().filter(c -> currencyId != null && currencyId.equals(c.getLocalCurrencyId())).findFirst()
                    .orElse(companyCodes.stream().filter(c -> cid.equals(c.getCompanyId())).findFirst().orElse(companyCodes.get(0)));
        } catch (Exception e) {
            log.warn("voucher attachment: failed to load company code for cid={}", cid, e);
            return null;
        }
    }

    private String resolveBookName(Long cid, String uid, Long sobId) {
        if (sobId == null) {
            return "";
        }
        try {
            SetOfBookDTO sob = erpMdModuleService.getSetOfBookDTO(cid, uid, sobId);
            return sob != null ? Objects.toString(sob.getSobName(), "") : "";
        } catch (Exception e) {
            log.warn("voucher attachment: failed to load set of book {} for cid={}", sobId, cid, e);
            return "";
        }
    }

    private String resolveCurrencyName(Long cid, String uid, Long currencyId) {
        if (currencyId == null) {
            return "";
        }
        try {
            List<UnitDTO> units = erpMdModuleService.getListUnitDTOByIds(cid, uid, List.of(currencyId));
            return units != null && !units.isEmpty() ? Objects.toString(units.get(0).getName(), "") : "";
        } catch (Exception e) {
            log.warn("voucher attachment: failed to load currency {} for cid={}", currencyId, cid, e);
            return "";
        }
    }

    private Map<Long, ErpAccountDTO> loadAccounts(Long cid, String uid, List<Long> debitIds, List<Long> creditIds) {
        Set<Long> accountIds = new LinkedHashSet<>();
        Optional.ofNullable(debitIds).orElse(List.of()).stream().filter(Objects::nonNull).forEach(accountIds::add);
        Optional.ofNullable(creditIds).orElse(List.of()).stream().filter(Objects::nonNull).forEach(accountIds::add);
        Map<Long, ErpAccountDTO> accountById = new HashMap<>();
        if (accountIds.isEmpty()) {
            return accountById;
        }
        try {
            List<ErpAccountDTO> accounts = erpMdModuleService.listAccountByIds(cid, uid, accountIds);
            if (accounts != null) {
                accounts.stream().filter(a -> a.getId() != null).forEach(a -> accountById.putIfAbsent(a.getId(), a));
            }
        } catch (Exception e) {
            log.warn("voucher attachment: failed to load accounts for cid={}", cid, e);
        }
        return accountById;
    }

    // Tài khoản: "mã - tên", không trùng, theo thứ tự dòng chứng từ, nhiều TK cách nhau "; "
    private static String joinAccounts(List<Long> ids, Map<Long, ErpAccountDTO> accountById) {
        return Optional.ofNullable(ids).orElse(List.of()).stream()
                .filter(Objects::nonNull)
                .distinct()
                .map(id -> {
                    ErpAccountDTO a = accountById.get(id);
                    if (a == null) {
                        return String.valueOf(id);
                    }
                    String code = Objects.toString(a.getAccountCode(), "");
                    String name = Objects.toString(a.getAccountName(), "");
                    return name.isEmpty() ? code : code + " - " + name;
                })
                .collect(Collectors.joining("; "));
    }

    /** Định dạng số tiền kiểu Việt Nam: nghìn ".", thập phân ",". */
    private static String formatAmount(BigDecimal amount) {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.US);
        symbols.setGroupingSeparator('.');
        symbols.setDecimalSeparator(',');
        return new DecimalFormat("#,##0.##", symbols).format(amount);
    }
}
