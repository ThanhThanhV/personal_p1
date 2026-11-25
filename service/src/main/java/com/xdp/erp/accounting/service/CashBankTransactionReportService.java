package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.CashBookDTO;
import com.xdp.erp.accounting.dto.CustomerDTO;
import com.xdp.erp.accounting.dto.request.CashBankReportFilterReq;
import com.xdp.erp.accounting.model.ApTransDetails;
import com.xdp.erp.accounting.model.ArTransDetails;
import com.xdp.erp.accounting.model.GlTransDetails;
import com.xdp.erp.accounting.new_feature.model.TreasuryDetails;
import com.xdp.erp.accounting.new_feature.model.TreasuryHeader;
import com.xdp.erp.accounting.new_feature.model.TreasuryPayment;
import com.xdp.erp.accounting.new_feature.repo.TreasuryDetailsRepo;
import com.xdp.erp.accounting.new_feature.repo.TreasuryHeaderRepo;
import com.xdp.erp.accounting.new_feature.repo.TreasuryPaymentRepo;
import com.xdp.erp.accounting.repo.ApTransDetailsRepo;
import com.xdp.erp.accounting.repo.ArTransDetailsRepo;
import com.xdp.erp.accounting.repo.GlTransDetailsRepo;
import com.xdp.erp.accounting.share.dto.VendorDTO;
import com.xdp.erp.accounting.utils.CommonDataUtils;
import com.xdp.erp.accounting.utils.DateTimeUtils;
import com.xdp.md.sdk.dto.UnitDTO;
import com.xdp.md.sdk.dto.erp.CashflowTypeDTO;
import com.xdp.md.sdk.dto.erp.ErpAccountDTO;
import com.xdp.md.sdk.dto.erp.HouseBankDTO;
import com.xdp.md.sdk.dto.erp.SetOfBookDTO;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Dịch vụ "Báo cáo giao dịch tiền và ngân hàng" tổng hợp trực tiếp từ cổng thanh toán TreasuryPayment
 * (kết hợp các chứng từ chi tiết từ AP, AR, GL và TreasuryDetails).
 *
 * Quy tắc nghiệp vụ bắt buộc:
 * 1. Kiểm tra cân số: Tổng Nợ = Tổng Có cho từng chứng từ. Nếu không cân số, bỏ qua để tránh sai lệch số tồn.
 * 2. Quy tắc đối ứng: Chỉ cho phép 1 Nợ - Nhiều Có hoặc 1 Có - Nhiều Nợ (bao gồm 1 Nợ - 1 Có).
 *    Tuyệt đối không cho phép Nhiều Nợ - Nhiều Có (Many-to-Many).
 * 3. Hỗ trợ đầy đủ bộ lọc đa tầng và tính số tồn lũy kế liên tục.
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class CashBankTransactionReportService {

    private final TreasuryHeaderRepo treasuryHeaderRepo;
    private final TreasuryDetailsRepo treasuryDetailsRepo;
    private final TreasuryPaymentRepo treasuryPaymentRepo;
    private final ApTransDetailsRepo apTransDetailsRepo;
    private final ArTransDetailsRepo arTransDetailsRepo;
    private final GlTransDetailsRepo glTransDetailsRepo;
    private final ErpMdModuleService erpMdModuleService;

    public static final String STATUS_ALL = "ALL";
    public static final String STATUS_DRAFT = "DRAFT";
    public static final String STATUS_WAITING = "WAITING";
    public static final String STATUS_APPROVED = "APPROVED";
    public static final String STATUS_REJECT = "REJECT";
    public static final String STATUS_CANCELLED = "CANCELLED";

    public static final String ACCOUNT_TYPE_ALL = "ALL";
    public static final String ACCOUNT_TYPE_CASH = "CASH";
    public static final String ACCOUNT_TYPE_BANK = "BANK";

    public static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    public record DocumentStatusInfo(int code, String name, String nameVi) {}

    public static DocumentStatusInfo resolveStatus(Integer transactionStage, Integer cancelStatus) {
        if (cancelStatus != null && cancelStatus == 1) {
            return new DocumentStatusInfo(5, STATUS_CANCELLED, "Đã hủy");
        }
        if (transactionStage != null) {
            if (transactionStage == 1) return new DocumentStatusInfo(1, STATUS_DRAFT, "Nháp");
            if (transactionStage == 2) return new DocumentStatusInfo(2, STATUS_WAITING, "Chờ duyệt");
            if (transactionStage == 3) return new DocumentStatusInfo(3, STATUS_APPROVED, "Đã duyệt");
            if (transactionStage == 4) return new DocumentStatusInfo(4, STATUS_REJECT, "Từ chối");
        }
        return new DocumentStatusInfo(1, STATUS_DRAFT, "Nháp");
    }

    public static boolean matchStatusFilter(DocumentStatusInfo info, String statusFilter, List<Integer> statusCodes) {
        if (!CollectionUtils.isEmpty(statusCodes)) {
            return statusCodes.contains(info.code());
        }
        if (!StringUtils.hasText(statusFilter) || STATUS_ALL.equalsIgnoreCase(statusFilter.trim()) || "0".equals(statusFilter.trim())) {
            return true;
        }
        String sanitized = statusFilter.trim().toUpperCase()
                .replace("ĐÃ DUYỆT", "APPROVED")
                .replace("CHỜ DUYỆT", "WAITING")
                .replace("TỪ CHỐI", "REJECT")
                .replace("ĐÃ HỦY", "CANCEL")
                .replace("DA DUYET", "APPROVED")
                .replace("CHO DUYET", "WAITING")
                .replace("TU CHOI", "REJECT")
                .replace("DA HUY", "CANCEL");
        String[] tokens = sanitized.split("[,;\\s]+");
        for (String token : tokens) {
            String normalized = token.trim();
            boolean match = switch (normalized) {
                case "1", STATUS_DRAFT, "NHAP", "NHÁP" -> info.code() == 1;
                case "2", STATUS_WAITING, "CHO_DUYET", "CHỜ_DUYỆT" -> info.code() == 2;
                case "3", STATUS_APPROVED, "DA_DUYET", "ĐÃ_DUYỆT" -> info.code() == 3;
                case "4", STATUS_REJECT, "REJECTED", "TU_CHOI", "TỪ_CHỐI" -> info.code() == 4;
                case "5", STATUS_CANCELLED, "CANCEL", "CANCELED", "DA_HUY", "ĐÃ_HỦY" -> info.code() == 5;
                case "ALL", "0" -> true;
                default -> {
                    try {
                        yield Integer.parseInt(normalized) == info.code();
                    } catch (NumberFormatException e) {
                        yield false;
                    }
                }
            };
            if (match) {
                return true;
            }
        }
        return false;
    }

    @Data
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class ReportHeaderWrapper {
        private Long id;
        private String documentNumber;
        private Instant docDate;
        private Instant postingDate;
        private Integer transDocType;
        private String description;
        private Integer treasuryType;
        private Long currencyId;
        private BigDecimal exchangeRate;
        private BigDecimal transactionAmount;
        private Long customerId;
        private Long vendorId;
        private Long houseBankId;
        private Long cashflowTypeId;
        private Long transactionTypeId;
        private Long sobId;
        private Integer transactionStage;
        private Integer cancelStatus;
        private String sourceModule;
        private Long referenceTransactionId;
    }

    @Data
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class ReportDetailWrapper {
        private Long id;
        private Long headerId;
        private Long accountId;
        private Integer recordType;
        private BigDecimal baseAmount;
        private BigDecimal localAmount;
        private BigDecimal transactionAmount;
        private Long vendorId;
        private Long customerId;
        private Long cashflowTypeId;
        private String description;
        private Integer status;
    }

    /**
     * Tạo báo cáo giao dịch tiền và ngân hàng từ cổng thanh toán TreasuryPayment (Master Header)
     * kết hợp dòng chi tiết từ các phân hệ AP, AR, GL và TreasuryDetails.
     */
    public List<CashBookDTO> generateReport(Long cid, String uid, CashBankReportFilterReq req) {
        final CashBankReportFilterReq filterReq = req != null ? req : new CashBankReportFilterReq();
        filterReq.normalize();
        log.info("Generating Cash & Bank Transaction Report cid={}, uid={}, filter={}", cid, uid, filterReq);

        Instant fromInstant = filterReq.getFromDateInstant() != null ? filterReq.getFromDateInstant() : parseDateTime(filterReq.getFromDate(), true);
        Instant toInstant = filterReq.getToDateInstant() != null ? filterReq.getToDateInstant() : parseDateTime(filterReq.getToDate(), false);

        Long effectiveSobId = filterReq.getSobId();
        if (effectiveSobId == null) {
            try {
                List<SetOfBookDTO> sobs = erpMdModuleService.getSetOfBookDTOs(cid, uid);
                if (!CollectionUtils.isEmpty(sobs)) {
                    effectiveSobId = sobs.get(0).getId();
                }
            } catch (Exception ex) {
                log.debug("Get default Sob error: {}", ex.getMessage());
            }
        }

        // 1. Lấy danh sách tài khoản COA từ Master Data
        // Chỉ lọc tài khoản theo 1 sổ khi người dùng truyền sobId; nếu không truyền sobId thì lấy toàn bộ TK theo cid để không bỏ sót chứng từ thuộc sổ khác
        List<ErpAccountDTO> allAccounts = Collections.emptyList();
        try {
            if (filterReq.getSobId() != null) {
                allAccounts = erpMdModuleService.listAccountBySobId(cid, uid, effectiveSobId);
            }
            if (CollectionUtils.isEmpty(allAccounts)) {
                allAccounts = erpMdModuleService.getAllAccountByCid(cid, uid);
            }
        } catch (Exception ex) {
            log.warn("Could not retrieve accounts for cid={}, sobId={}: {}", cid, effectiveSobId, ex.getMessage());
        }

        if (allAccounts == null) {
            allAccounts = Collections.emptyList();
        }

        Map<Long, ErpAccountDTO> accountMap = allAccounts.stream()
                .filter(a -> a != null && a.getId() != null)
                .collect(Collectors.toMap(ErpAccountDTO::getId, a -> a, (a, b) -> a));

        Map<Long, String> accountCodeMap = allAccounts.stream()
                .filter(a -> a != null && a.getId() != null && a.getAccountCode() != null)
                .collect(Collectors.toMap(ErpAccountDTO::getId, ErpAccountDTO::getAccountCode, (a, b) -> a));

        // 2. Xác định tập Tài khoản tiền mục tiêu theo bộ lọc (CASH, BANK, hoặc ALL)
        Set<Long> targetCashAccountIds = resolveTargetCashAccounts(allAccounts, filterReq);

        // 3. Cache danh mục hỗ trợ hiển thị
        Map<Long, String> houseBankMap = getHouseBankMap(cid, uid);
        Map<Long, CashflowTypeDTO> cashflowTypeMap = getCashflowTypeMap(cid, uid);
        Map<Long, CustomerDTO> customerDtoMap = getCustomerDtoMap(cid, uid);
        Map<Long, VendorDTO> vendorDtoMap = getVendorDtoMap(cid, uid);
        Map<Long, String> currencyMap = getCurrencyMap(cid, uid);

        // 4. Lấy danh sách chứng từ trực tiếp từ cổng thanh toán TreasuryPayment (ở tất cả các trạng thái)
        List<TreasuryPayment> payments = Collections.emptyList();
        try {
            payments = treasuryPaymentRepo.findPaymentsForCashBankReport(cid, fromInstant, toInstant);
        } catch (Exception ex) {
            log.warn("Error querying TreasuryPayment for cash-bank report cid={}: {}", cid, ex.getMessage());
        }

        if (CollectionUtils.isEmpty(payments)) {
            return buildFinalReportWithRunningBalance(Collections.emptyList(), filterReq.getOpeningBalance(), filterReq, currencyMap, effectiveSobId, accountCodeMap, houseBankMap);
        }

        // 4A. Gom nhóm các mã chứng từ tham chiếu theo từng phân hệ nguồn (AP, AR, GL, TREASURY)
        Set<Long> apHeaderIds = new HashSet<>();
        Set<Long> arHeaderIds = new HashSet<>();
        Set<Long> glHeaderIds = new HashSet<>();
        Set<Long> thHeaderIds = new HashSet<>();

        for (TreasuryPayment p : payments) {
            String refType = resolveReferenceType(p);
            Long refId = resolveReferenceId(p);
            if (refId == null) {
                continue;
            }
            switch (refType) {
                case "AP" -> apHeaderIds.add(refId);
                case "AR" -> arHeaderIds.add(refId);
                case "GL" -> glHeaderIds.add(refId);
                default -> thHeaderIds.add(refId);
            }
        }

        // 4B. Truy vấn batch các dòng chi tiết từ các bảng tương ứng (AP, AR, GL, TH)
        Map<Long, List<ReportDetailWrapper>> apDetailsMap = loadApDetails(cid, apHeaderIds);
        Map<Long, List<ReportDetailWrapper>> arDetailsMap = loadArDetails(cid, arHeaderIds);
        Map<Long, List<ReportDetailWrapper>> glDetailsMap = loadGlDetails(cid, glHeaderIds);
        Map<Long, List<ReportDetailWrapper>> thDetailsMap = loadTreasuryDetails(thHeaderIds);

        // 4C. Khởi tạo header wrapper từ TreasuryPayment và gán dòng chi tiết tương ứng
        List<ReportHeaderWrapper> allHeaders = new ArrayList<>();
        Map<Long, List<ReportDetailWrapper>> detailsByHeader = new HashMap<>();

        for (TreasuryPayment p : payments) {
            String refType = resolveReferenceType(p);
            Long refId = resolveReferenceId(p);
            List<ReportDetailWrapper> details = switch (refType) {
                case "AP" -> apDetailsMap.get(refId);
                case "AR" -> arDetailsMap.get(refId);
                case "GL" -> glDetailsMap.get(refId);
                default -> thDetailsMap.get(refId);
            };

            if (CollectionUtils.isEmpty(details)) {
                continue;
            }

            Integer trType = p.getTreasuryType();
            if (trType == null) {
                if ("AP".equalsIgnoreCase(refType)) trType = 2; // Chi
                else if ("AR".equalsIgnoreCase(refType)) trType = 1; // Thu
                else {
                    boolean hasCashDebit = details.stream().anyMatch(d -> Integer.valueOf(1).equals(d.getRecordType()) && targetCashAccountIds.contains(d.getAccountId()));
                    boolean hasCashCredit = details.stream().anyMatch(d -> Integer.valueOf(2).equals(d.getRecordType()) && targetCashAccountIds.contains(d.getAccountId()));
                    if (hasCashDebit && !hasCashCredit) trType = 1;
                    else if (hasCashCredit && !hasCashDebit) trType = 2;
                    else trType = 1;
                }
            }

            Long customerId = p.getCustomerId();
            Long vendorId = p.getVendorId();
            Long cashflowTypeId = p.getCashflowTypeId();

            if (customerId == null || vendorId == null || cashflowTypeId == null) {
                for (ReportDetailWrapper d : details) {
                    if (customerId == null && d.getCustomerId() != null) customerId = d.getCustomerId();
                    if (vendorId == null && d.getVendorId() != null) vendorId = d.getVendorId();
                    if (cashflowTypeId == null && d.getCashflowTypeId() != null) cashflowTypeId = d.getCashflowTypeId();
                }
            }

            ReportHeaderWrapper hw = ReportHeaderWrapper.builder()
                    .id(p.getId())
                    .documentNumber(p.getDocumentNumber())
                    .docDate(p.getDocDate())
                    .postingDate(p.getPostingDate() != null ? p.getPostingDate() : p.getDocDate())
                    .transDocType(p.getPaymentMethod() != null ? p.getPaymentMethod().intValue() : null)
                    .description(p.getDescription())
                    .treasuryType(trType)
                    .currencyId(p.getCurrencyId())
                    .exchangeRate(null)
                    .transactionAmount(p.getTransactionAmount())
                    .customerId(customerId)
                    .vendorId(vendorId)
                    .houseBankId(null)
                    .cashflowTypeId(cashflowTypeId)
                    .transactionTypeId(p.getTransactionTypeId())
                    .sobId(effectiveSobId)
                    .transactionStage(p.getTransactionStage())
                    .cancelStatus(p.getStatus() != null && p.getStatus() == 0 ? 1 : 0)
                    .sourceModule(refType)
                    .referenceTransactionId(refId)
                    .build();

            allHeaders.add(hw);
            detailsByHeader.put(hw.getId(), details);
        }

        if (allHeaders.isEmpty()) {
            return buildFinalReportWithRunningBalance(Collections.emptyList(), filterReq.getOpeningBalance(), filterReq, currencyMap, effectiveSobId, accountCodeMap, houseBankMap);
        }

        // 5. Duyệt từng chứng từ, lọc, kiểm tra cân số và thực hiện ghép đối ứng
        List<CashBookDTO> transactionRows = new ArrayList<>();

        for (ReportHeaderWrapper header : allHeaders) {
            // Lọc theo trạng thái chứng từ
            DocumentStatusInfo statusInfo = resolveStatus(header.getTransactionStage(), header.getCancelStatus());
            if (!matchStatusFilter(statusInfo, filterReq.getDocumentStatus(), filterReq.getDocumentStatuses())) {
                continue;
            }

            // Lọc theo Loại dòng tiền (cashflowTypeId)
            if (!matchesId(header.getCashflowTypeId(), filterReq.getCashflowTypeIds())) {
                continue;
            }

            // Lọc theo Loại tiền (currencyId)
            if (!matchesId(header.getCurrencyId(), filterReq.getCurrencyIds())) {
                continue;
            }

            // Lọc theo Loại chứng từ ngân hàng (3: Giấy báo nợ, 4: Giấy báo có);
            // với 1 (Thu) / 2 (Chi) sẽ lọc theo chiều thực tế của dòng tiền sau khi ghép đối ứng để tránh lệch mã với treasury_payment (1: Phiếu chi, 2: Phiếu thu, 3: Giấy báo nợ, 4: Giấy báo có)
            if (filterReq.getTreasuryType() != null
                    && (filterReq.getTreasuryType() == 3 || filterReq.getTreasuryType() == 4)
                    && !filterReq.getTreasuryType().equals(header.getTreasuryType())) {
                continue;
            }

            // Lọc theo Loại giao dịch (transactionTypeId)
            if (!matchesId(header.getTransactionTypeId(), filterReq.getTransactionTypeIds())) {
                continue;
            }

            // (Từ khóa tìm kiếm và houseBankId được lọc sau khi ghép đối ứng vì houseBankId được xác định từ tài khoản tiền)

            List<ReportDetailWrapper> details = detailsByHeader.getOrDefault(header.getId(), Collections.emptyList());
            if (CollectionUtils.isEmpty(details)) {
                continue;
            }

            // Phân loại dòng Nợ (recordType == 1) và dòng Có (recordType == 2)
            List<ReportDetailWrapper> debits = details.stream()
                    .filter(d -> Integer.valueOf(1).equals(d.getRecordType()))
                    .filter(d -> d.getLocalAmount() != null || d.getTransactionAmount() != null || d.getBaseAmount() != null)
                    .toList();

            List<ReportDetailWrapper> credits = details.stream()
                    .filter(d -> Integer.valueOf(2).equals(d.getRecordType()))
                    .filter(d -> d.getLocalAmount() != null || d.getTransactionAmount() != null || d.getBaseAmount() != null)
                    .toList();

            boolean isDraft = statusInfo.code() == 1;
            if (!isDraft && (debits.isEmpty() || credits.isEmpty())) {
                log.warn("Chứng từ {} thiếu dòng Nợ hoặc Có (Nợ: {}, Có: {}), bỏ qua", header.getDocumentNumber(), debits.size(), credits.size());
                continue;
            }
            if (debits.isEmpty() && credits.isEmpty()) {
                continue;
            }

            // KIỂM TRA CÂN SỐ (Balance Check): chỉ bỏ qua chứng từ đã trình/duyệt không cân số; chứng từ Nháp (DRAFT) vẫn cho phép lên báo cáo
            BigDecimal totalDr = debits.stream()
                    .map(d -> d.getLocalAmount() != null ? d.getLocalAmount().abs() : (d.getTransactionAmount() != null ? d.getTransactionAmount().abs() : (d.getBaseAmount() != null ? d.getBaseAmount().abs() : BigDecimal.ZERO)))
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            BigDecimal totalCr = credits.stream()
                    .map(d -> d.getLocalAmount() != null ? d.getLocalAmount().abs() : (d.getTransactionAmount() != null ? d.getTransactionAmount().abs() : (d.getBaseAmount() != null ? d.getBaseAmount().abs() : BigDecimal.ZERO)))
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            if (!isDraft && totalDr.compareTo(totalCr) != 0) {
                log.warn("Chứng từ {} không cân số (Tổng Nợ: {}, Tổng Có: {}), bỏ qua không đưa lên báo cáo", header.getDocumentNumber(), totalDr, totalCr);
                continue;
            }

            // THỰC HIỆN GHÉP ĐỐI ỨNG VÀ TRÍCH XUẤT CÁC DÒNG TIỀN MẶT / NGÂN HÀNG (hỗ trợ cả 1-N, N-1 và Nhiều Nợ - Nhiều Có như giải ngân gián tiếp)
            List<CashBookDTO> pairedRows = pairContraTransactions(
                    header, debits, credits, targetCashAccountIds, accountCodeMap, accountMap, houseBankMap,
                    cashflowTypeMap, customerDtoMap, vendorDtoMap, currencyMap, statusInfo, filterReq
            );

            transactionRows.addAll(pairedRows);
        }

        // Lọc theo Quỹ tiền mặt / Ngân hàng (houseBankId) và Loại thu/chi (1: Thu, 2: Chi) trên các dòng đã ghép
        if (!CollectionUtils.isEmpty(filterReq.getHouseBankIds())) {
            transactionRows.removeIf(r -> r == null || !matchesId(r.getHouseBankId(), filterReq.getHouseBankIds()));
        }
        if (filterReq.getTreasuryType() != null && (filterReq.getTreasuryType() == 1 || filterReq.getTreasuryType() == 2)) {
            boolean wantReceipt = filterReq.getTreasuryType() == 1;
            transactionRows.removeIf(r -> r == null || wantReceipt != (StringUtils.hasText(r.getReceiptNumber())
                    || (r.getTransactionDrAmount() != null && r.getTransactionDrAmount().compareTo(BigDecimal.ZERO) > 0)));
        }

        // Lọc theo từ khóa tìm kiếm (search keyword: Số chứng từ, Diễn giải, Mã TK, TK đối ứng, Mã đối tượng, Tên đối tượng)
        if (StringUtils.hasText(filterReq.getSearch())) {
            String keyword = filterReq.getSearch().trim().toLowerCase();
            transactionRows = transactionRows.stream()
                    .filter(r -> {
                        if (r == null) return false;
                        if (r.getReceiptNumber() != null && r.getReceiptNumber().toLowerCase().contains(keyword)) return true;
                        if (r.getPaymentNumber() != null && r.getPaymentNumber().toLowerCase().contains(keyword)) return true;
                        if (r.getDescription() != null && r.getDescription().toLowerCase().contains(keyword)) return true;
                        if (r.getAccountCode() != null && r.getAccountCode().toLowerCase().contains(keyword)) return true;
                        if (r.getContraAccount() != null && r.getContraAccount().toLowerCase().contains(keyword)) return true;
                        if (r.getObjectCode() != null && r.getObjectCode().toLowerCase().contains(keyword)) return true;
                        if (r.getObjectName() != null && r.getObjectName().toLowerCase().contains(keyword)) return true;
                        return false;
                    })
                    .collect(Collectors.toList());
        }

        // 6. Sắp xếp thứ tự giao dịch theo Ngày hạch toán -> Ngày chứng từ -> Số chứng từ -> ID
        transactionRows.sort(Comparator
                .comparing(CashBookDTO::getPostingDate, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(CashBookDTO::getDocDate, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(CashBookDTO::getReceiptNumber, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(CashBookDTO::getPaymentNumber, Comparator.nullsLast(Comparator.naturalOrder()))
        );

        // 7. Tính toán số tồn lũy kế liên tục (Running Balance) và tạo dòng Đầu kỳ, Tổng cộng
        return buildFinalReportWithRunningBalance(transactionRows, filterReq.getOpeningBalance(), filterReq, currencyMap, effectiveSobId, accountCodeMap, houseBankMap);
    }

    private String resolveReferenceType(TreasuryPayment p) {
        if (p == null) return "TREASURY_HEADER";
        if (StringUtils.hasText(p.getReferenceTransaction())) {
            return p.getReferenceTransaction().trim().toUpperCase();
        }
        if (StringUtils.hasText(p.getType())) {
            return p.getType().trim().toUpperCase();
        }
        return "TREASURY_HEADER";
    }

    private Long resolveReferenceId(TreasuryPayment p) {
        if (p == null) return null;
        if (p.getReferenceTransactionId() != null) {
            return p.getReferenceTransactionId();
        }
        return p.getId();
    }

    private Map<Long, List<ReportDetailWrapper>> loadApDetails(Long cid, Collection<Long> apHeaderIds) {
        if (CollectionUtils.isEmpty(apHeaderIds)) return Collections.emptyMap();
        try {
            List<ReportDetailWrapper> all = apTransDetailsRepo.findByCompanyIdAndApTransHeaderIdIn(cid, apHeaderIds).stream()
                    .filter(d -> d != null && d.getApTransHeaderId() != null)
                    .map(d -> ReportDetailWrapper.builder()
                            .id(d.getId())
                            .headerId(d.getApTransHeaderId())
                            .accountId(d.getAccountId())
                            .recordType(d.getRecordType())
                            .localAmount(d.getLocalAmount())
                            .baseAmount(d.getBaseAmount())
                            .transactionAmount(d.getBaseAmount() != null ? d.getBaseAmount() : d.getLocalAmount())
                            .vendorId(d.getVendorId())
                            .customerId(d.getCustomerId())
                            .cashflowTypeId(d.getCashflowTypeId())
                            .description(d.getDescription())
                            .status(d.getStatus())
                            .build())
                    .toList();
            return groupAndPreferActiveDetails(all);
        } catch (Exception ex) {
            log.warn("Error loading ApTransDetails via repo: {}", ex.getMessage());
            return Collections.emptyMap();
        }
    }

    private Map<Long, List<ReportDetailWrapper>> loadArDetails(Long cid, Collection<Long> arHeaderIds) {
        if (CollectionUtils.isEmpty(arHeaderIds)) return Collections.emptyMap();
        try {
            List<ReportDetailWrapper> all = arTransDetailsRepo.findByCompanyIdAndArTransHeaderIdIn(cid, arHeaderIds).stream()
                    .filter(d -> d != null && d.getArTransHeaderId() != null)
                    .map(d -> ReportDetailWrapper.builder()
                            .id(d.getId())
                            .headerId(d.getArTransHeaderId())
                            .accountId(d.getAccountId())
                            .recordType(d.getRecordType())
                            .localAmount(d.getLocalAmount())
                            .baseAmount(d.getBaseAmount())
                            .transactionAmount(d.getBaseAmount() != null ? d.getBaseAmount() : d.getLocalAmount())
                            .customerId(d.getCustomerId())
                            .cashflowTypeId(d.getCashflowTypeId())
                            .description(d.getDescription())
                            .status(d.getStatus())
                            .build())
                    .toList();
            return groupAndPreferActiveDetails(all);
        } catch (Exception ex) {
            log.warn("Error loading ArTransDetails via repo: {}", ex.getMessage());
            return Collections.emptyMap();
        }
    }

    private Map<Long, List<ReportDetailWrapper>> loadGlDetails(Long cid, Collection<Long> glHeaderIds) {
        if (CollectionUtils.isEmpty(glHeaderIds)) return Collections.emptyMap();
        try {
            List<ReportDetailWrapper> all = glTransDetailsRepo.findAllByCompanyIdAndGlTransHeaderIdIn(cid, new ArrayList<>(glHeaderIds)).stream()
                    .filter(d -> d != null && d.getGlTransHeaderId() != null)
                    .map(d -> ReportDetailWrapper.builder()
                            .id(d.getId())
                            .headerId(d.getGlTransHeaderId())
                            .accountId(d.getAccountId())
                            .recordType(d.getRecordType())
                            .localAmount(d.getLocalAmount())
                            .baseAmount(d.getTransactionAmount() != null ? d.getTransactionAmount() : d.getLocalAmount())
                            .transactionAmount(d.getTransactionAmount() != null ? d.getTransactionAmount() : d.getLocalAmount())
                            .cashflowTypeId(d.getCashflowTypeId())
                            .description(d.getDescription())
                            .status(d.getStatus())
                            .build())
                    .toList();
            return groupAndPreferActiveDetails(all);
        } catch (Exception ex) {
            log.warn("Error loading GlTransDetails via repo: {}", ex.getMessage());
            return Collections.emptyMap();
        }
    }

    private Map<Long, List<ReportDetailWrapper>> loadTreasuryDetails(Collection<Long> thHeaderIds) {
        if (CollectionUtils.isEmpty(thHeaderIds)) return Collections.emptyMap();
        try {
            // Giải ngân gián tiếp (transDocType == 3): chỉ giữ dòng của disbursementVendorId, bỏ các dòng phân bổ vendorIds (tách AP riêng)
            List<TreasuryHeader> headers = treasuryHeaderRepo.findAllById(thHeaderIds);
            Map<Long, Long> indirectDisbursementVendorMap = CollectionUtils.isEmpty(headers) ? Collections.emptyMap() : headers.stream()
                    .filter(th -> th != null && th.getId() != null && Integer.valueOf(3).equals(th.getTransDocType()) && th.getDisbursementVendorId() != null)
                    .collect(Collectors.toMap(TreasuryHeader::getId, TreasuryHeader::getDisbursementVendorId, (a, b) -> a));

            List<ReportDetailWrapper> all = treasuryDetailsRepo.findByTreasuryHeaderIdIn(new ArrayList<>(thHeaderIds)).stream()
                    .filter(d -> d != null && d.getTreasuryHeaderId() != null)
                    .filter(d -> {
                        Long disbursementVendorId = indirectDisbursementVendorMap.get(d.getTreasuryHeaderId());
                        return disbursementVendorId == null || disbursementVendorId.equals(d.getVendorId());
                    })
                    .map(d -> ReportDetailWrapper.builder()
                            .id(d.getId())
                            .headerId(d.getTreasuryHeaderId())
                            .accountId(d.getAccountId())
                            .recordType(d.getRecordType())
                            .localAmount(d.getLocalAmount())
                            .baseAmount(d.getBaseAmount())
                            .transactionAmount(d.getTransactionAmount())
                            .vendorId(d.getVendorId())
                            .description(d.getDescription())
                            .status(d.getStatus())
                            .build())
                    .toList();
            return groupAndPreferActiveDetails(all);
        } catch (Exception ex) {
            log.warn("Error loading TreasuryDetails: {}", ex.getMessage());
            return Collections.emptyMap();
        }
    }

    private Map<Long, List<ReportDetailWrapper>> groupAndPreferActiveDetails(List<ReportDetailWrapper> all) {
        if (CollectionUtils.isEmpty(all)) {
            return Collections.emptyMap();
        }
        return all.stream().collect(Collectors.groupingBy(
                ReportDetailWrapper::getHeaderId,
                Collectors.collectingAndThen(Collectors.toList(), lines -> {
                    List<ReportDetailWrapper> activeOrNull = lines.stream()
                            .filter(d -> d.getStatus() == null || !Integer.valueOf(0).equals(d.getStatus()))
                            .toList();
                    return activeOrNull.isEmpty() ? lines : activeOrNull;
                })
        ));
    }

    private BigDecimal resolveLineAmount(ReportHeaderWrapper header, ReportDetailWrapper line, CashBankReportFilterReq req) {
        if (line == null) return BigDecimal.ZERO;
        boolean isSingleForeignCurrencyFilter = req != null
                && !CollectionUtils.isEmpty(req.getCurrencyIds())
                && req.getCurrencyIds().size() == 1;

        if (isSingleForeignCurrencyFilter) {
            if (line.getTransactionAmount() != null && line.getTransactionAmount().compareTo(BigDecimal.ZERO) != 0) {
                return line.getTransactionAmount().abs();
            }
            if (header != null && header.getExchangeRate() != null && header.getExchangeRate().compareTo(BigDecimal.ZERO) > 0 && line.getLocalAmount() != null) {
                return line.getLocalAmount().abs().divide(header.getExchangeRate(), 2, RoundingMode.HALF_UP);
            }
            if (header != null && header.getTransactionAmount() != null && header.getTransactionAmount().compareTo(BigDecimal.ZERO) != 0) {
                return header.getTransactionAmount().abs();
            }
        }
        if (line.getLocalAmount() != null) {
            return line.getLocalAmount().abs();
        }
        if (line.getTransactionAmount() != null) {
            return line.getTransactionAmount().abs();
        }
        if (line.getBaseAmount() != null) {
            return line.getBaseAmount().abs();
        }
        return BigDecimal.ZERO;
    }

    private List<CashBookDTO> pairContraTransactions(
            ReportHeaderWrapper header,
            List<ReportDetailWrapper> debits,
            List<ReportDetailWrapper> credits,
            Set<Long> targetCashAccountIds,
            Map<Long, String> accountCodeMap,
            Map<Long, ErpAccountDTO> accountMap,
            Map<Long, String> houseBankMap,
            Map<Long, CashflowTypeDTO> cashflowTypeMap,
            Map<Long, CustomerDTO> customerDtoMap,
            Map<Long, VendorDTO> vendorDtoMap,
            Map<Long, String> currencyMap,
            DocumentStatusInfo statusInfo,
            CashBankReportFilterReq req
    ) {
        List<CashBookDTO> rows = new ArrayList<>();

        // Trường hợp 1: 1 Nợ - N Có (bao gồm cả 1 Nợ - 1 Có)
        if (debits.size() == 1 && !credits.isEmpty()) {
            ReportDetailWrapper dr = debits.get(0);
            Long drAccId = dr.getAccountId();
            boolean isDrCash = isTargetCashAccount(drAccId, targetCashAccountIds);

            for (ReportDetailWrapper cr : credits) {
                Long crAccId = cr.getAccountId();
                boolean isCrCash = isTargetCashAccount(crAccId, targetCashAccountIds);
                BigDecimal amount = resolveLineAmount(header, cr, req);

                // Dòng Thu tiền: TK tiền nằm bên Nợ
                if (isDrCash) {
                    CashBookDTO row = createRow(
                            header, dr, cr, crAccId, amount, true, accountCodeMap, accountMap, houseBankMap,
                            cashflowTypeMap, customerDtoMap, vendorDtoMap, currencyMap, statusInfo
                    );
                    rows.add(row);
                }
                // Dòng Chi tiền: TK tiền nằm bên Có (kể cả TH chuyển tiền nội bộ giữa 2 TK tiền: 112 ↔ 111)
                if (isCrCash) {
                    CashBookDTO row = createRow(
                            header, cr, dr, drAccId, amount, false, accountCodeMap, accountMap, houseBankMap,
                            cashflowTypeMap, customerDtoMap, vendorDtoMap, currencyMap, statusInfo
                    );
                    rows.add(row);
                }
            }
            return rows;
        }

        // Trường hợp 2: N Nợ - 1 Có
        if (credits.size() == 1 && !debits.isEmpty()) {
            ReportDetailWrapper cr = credits.get(0);
            Long crAccId = cr.getAccountId();
            boolean isCrCash = isTargetCashAccount(crAccId, targetCashAccountIds);

            for (ReportDetailWrapper dr : debits) {
                Long drAccId = dr.getAccountId();
                boolean isDrCash = isTargetCashAccount(drAccId, targetCashAccountIds);
                BigDecimal amount = resolveLineAmount(header, dr, req);

                // Dòng Thu tiền: TK tiền nằm bên Nợ
                if (isDrCash) {
                    CashBookDTO row = createRow(
                            header, dr, cr, crAccId, amount, true, accountCodeMap, accountMap, houseBankMap,
                            cashflowTypeMap, customerDtoMap, vendorDtoMap, currencyMap, statusInfo
                    );
                    rows.add(row);
                }
                // Dòng Chi tiền: TK tiền nằm bên Có (kể cả TH chuyển tiền nội bộ)
                if (isCrCash) {
                    CashBookDTO row = createRow(
                            header, cr, dr, drAccId, amount, false, accountCodeMap, accountMap, houseBankMap,
                            cashflowTypeMap, customerDtoMap, vendorDtoMap, currencyMap, statusInfo
                    );
                    rows.add(row);
                }
            }
            return rows;
        }

        // Trường hợp 3: Nhiều Nợ - Nhiều Có hoặc chứng từ Nháp 1 vế -> lấy chính xác từng dòng TK tiền để không nhân đôi tổng Thu/Chi
        appendManyToManyRows(rows, header, debits, credits, true, targetCashAccountIds, accountCodeMap, accountMap, houseBankMap, cashflowTypeMap, customerDtoMap, vendorDtoMap, currencyMap, statusInfo, req);
        appendManyToManyRows(rows, header, credits, debits, false, targetCashAccountIds, accountCodeMap, accountMap, houseBankMap, cashflowTypeMap, customerDtoMap, vendorDtoMap, currencyMap, statusInfo, req);

        return rows;
    }

    private void appendManyToManyRows(
            List<CashBookDTO> rows,
            ReportHeaderWrapper header,
            List<ReportDetailWrapper> cashSide,
            List<ReportDetailWrapper> oppositeSide,
            boolean isReceipt,
            Set<Long> targetCashAccountIds,
            Map<Long, String> accountCodeMap,
            Map<Long, ErpAccountDTO> accountMap,
            Map<Long, String> houseBankMap,
            Map<Long, CashflowTypeDTO> cashflowTypeMap,
            Map<Long, CustomerDTO> customerDtoMap,
            Map<Long, VendorDTO> vendorDtoMap,
            Map<Long, String> currencyMap,
            DocumentStatusInfo statusInfo,
            CashBankReportFilterReq req
    ) {
        List<ReportDetailWrapper> nonCashOpposite = oppositeSide.stream()
                .filter(l -> !isTargetCashAccount(l.getAccountId(), targetCashAccountIds))
                .toList();
        List<ReportDetailWrapper> contraPool = nonCashOpposite.isEmpty() ? oppositeSide : nonCashOpposite;
        ReportDetailWrapper firstContra = contraPool.isEmpty() ? null : contraPool.get(0);
        Long contraAccId = firstContra != null ? firstContra.getAccountId() : null;
        String contraCodes = contraPool.stream()
                .map(ReportDetailWrapper::getAccountId)
                .filter(Objects::nonNull)
                .map(id -> accountCodeMap.getOrDefault(id, ""))
                .filter(StringUtils::hasText)
                .distinct()
                .collect(Collectors.joining(", "));

        for (ReportDetailWrapper cashLine : cashSide) {
            if (!isTargetCashAccount(cashLine.getAccountId(), targetCashAccountIds)) {
                continue;
            }
            CashBookDTO row = createRow(
                    header, cashLine, firstContra, contraAccId, resolveLineAmount(header, cashLine, req), isReceipt,
                    accountCodeMap, accountMap, houseBankMap, cashflowTypeMap, customerDtoMap, vendorDtoMap, currencyMap, statusInfo
            );
            if (StringUtils.hasText(contraCodes)) {
                row.setContraAccount(contraCodes);
            }
            rows.add(row);
        }
    }

    private CashBookDTO createRow(
            ReportHeaderWrapper header,
            ReportDetailWrapper cashLine,
            ReportDetailWrapper contraLine,
            Long contraAccountId,
            BigDecimal amount,
            boolean isReceipt,
            Map<Long, String> accountCodeMap,
            Map<Long, ErpAccountDTO> accountMap,
            Map<Long, String> houseBankMap,
            Map<Long, CashflowTypeDTO> cashflowTypeMap,
            Map<Long, CustomerDTO> customerDtoMap,
            Map<Long, VendorDTO> vendorDtoMap,
            Map<Long, String> currencyMap,
            DocumentStatusInfo statusInfo
    ) {
        CashBookDTO row = new CashBookDTO();
        row.setPostingDate(header.getPostingDate() != null ? header.getPostingDate() : header.getDocDate());
        row.setDocDate(header.getDocDate());

        if (isReceipt) {
            row.setReceiptNumber(header.getDocumentNumber());
            row.setReceiptId(header.getId());
            row.setReceiptDoctype(header.getTransDocType());
            row.setTransactionDrAmount(amount);
            row.setTransactionCrAmount(BigDecimal.ZERO);
        } else {
            row.setPaymentNumber(header.getDocumentNumber());
            row.setPaymentId(header.getId());
            row.setPaymentDoctype(header.getTransDocType());
            row.setTransactionDrAmount(BigDecimal.ZERO);
            row.setTransactionCrAmount(amount);
        }

        if ("GL".equalsIgnoreCase(header.getSourceModule())) {
            row.setGlTransHeaderId(header.getReferenceTransactionId() != null ? header.getReferenceTransactionId() : header.getId());
        }

        String lineDesc = StringUtils.hasText(cashLine.getDescription())
                ? cashLine.getDescription()
                : (contraLine != null && StringUtils.hasText(contraLine.getDescription())
                        ? contraLine.getDescription()
                        : header.getDescription());
        row.setDescription(lineDesc);

        Long cashAccId = cashLine.getAccountId();
        row.setAccountId(cashAccId);
        row.setAccountCode(accountCodeMap.getOrDefault(cashAccId, ""));
        row.setContraAccount(accountCodeMap.getOrDefault(contraAccountId, ""));
        row.setContraAccountId(contraAccountId);

        ErpAccountDTO cashAcc = accountMap != null ? accountMap.get(cashAccId) : null;
        if (cashAcc != null) {
            int lvl = resolveAccountLevel(cashAcc);
            row.setAccountLevel(lvl);
            row.setLevel(lvl);
        }

        Long hbId = header.getHouseBankId() != null ? header.getHouseBankId() : (cashAcc != null ? cashAcc.getHouseBankId() : null);
        row.setHouseBankId(hbId);
        row.setHouseBankName(hbId != null ? houseBankMap.getOrDefault(hbId, null) : null);

        Long cfId = cashLine.getCashflowTypeId() != null ? cashLine.getCashflowTypeId() : header.getCashflowTypeId();
        row.setCashflowTypeId(cfId);
        if (cfId != null && cashflowTypeMap.containsKey(cfId)) {
            CashflowTypeDTO cf = cashflowTypeMap.get(cfId);
            row.setCashflowTypeCode(cf.getCashflowTypeCode());
            row.setCashflowTypeName(cf.getCashflowTypeName());
        }

        row.setDocumentStatus(statusInfo.code());
        row.setDocumentStatusName(statusInfo.nameVi());
        row.setTransStage(header.getTransactionStage());
        row.setCancelStatus(header.getCancelStatus());
        row.setExchangeRate(header.getExchangeRate());
        if (header.getCurrencyId() != null) {
            row.setCurrencyId(header.getCurrencyId());
            row.setCurrencyCode(currencyMap.getOrDefault(header.getCurrencyId(), null));
        }

        row.setTreasuryType(header.getTreasuryType());
        row.setTransactionTypeId(header.getTransactionTypeId());
        row.setSobId(header.getSobId());

        Long custId = header.getCustomerId() != null ? header.getCustomerId()
                : (cashLine.getCustomerId() != null ? cashLine.getCustomerId()
                : (contraLine != null ? contraLine.getCustomerId() : null));

        Long vendId = header.getVendorId() != null ? header.getVendorId()
                : (cashLine.getVendorId() != null ? cashLine.getVendorId()
                : (contraLine != null ? contraLine.getVendorId() : null));

        if (custId != null) {
            row.setCustomerId(custId);
            CustomerDTO c = customerDtoMap != null ? customerDtoMap.get(custId) : null;
            if (c != null) {
                row.setObjectCode(c.getAccountCode());
                row.setObjectName(StringUtils.hasText(c.getAccountName()) ? c.getAccountName() : c.getAccountCode());
            } else {
                row.setObjectName("Customer #" + custId);
            }
        } else if (vendId != null) {
            row.setVendorId(vendId);
            VendorDTO v = vendorDtoMap != null ? vendorDtoMap.get(vendId) : null;
            if (v != null) {
                row.setObjectCode(v.getVendorCode());
                row.setObjectName(StringUtils.hasText(v.getVendorName()) ? v.getVendorName() : v.getVendorCode());
            } else {
                row.setObjectName("Vendor #" + vendId);
            }
        }

        return row;
    }

    private static boolean isTargetCashAccount(Long accId, Set<Long> targetCashAccountIds) {
        return accId != null && targetCashAccountIds != null && targetCashAccountIds.contains(accId);
    }

    private Set<Long> resolveTargetCashAccounts(List<ErpAccountDTO> allAccounts, CashBankReportFilterReq req) {
        Map<Long, ErpAccountDTO> accountMap = allAccounts.stream()
                .filter(a -> a != null && a.getId() != null)
                .collect(Collectors.toMap(ErpAccountDTO::getId, a -> a, (a, b) -> a));

        Set<Long> explicitAccountIds = new HashSet<>();
        if (!CollectionUtils.isEmpty(req.getAccountIds())) {
            explicitAccountIds.addAll(req.getAccountIds());
        }
        if (req.getAccountId() != null) {
            explicitAccountIds.add(req.getAccountId());
        }

        Set<Long> expandedExplicitIds = new HashSet<>(explicitAccountIds);
        if (!explicitAccountIds.isEmpty()) {
            for (ErpAccountDTO a : allAccounts) {
                if (a == null || a.getId() == null) continue;
                if (isDescendantOf(a, explicitAccountIds, accountMap)) {
                    expandedExplicitIds.add(a.getId());
                }
            }
        }

        String accType = req.getAccountType() != null ? req.getAccountType().trim().toUpperCase() : ACCOUNT_TYPE_ALL;

        Set<Long> result = new HashSet<>();
        for (ErpAccountDTO a : allAccounts) {
            if (a == null || a.getId() == null) continue;
            String code = a.getAccountCode();
            boolean is111 = code != null && code.startsWith("111");
            boolean is112 = code != null && code.startsWith("112");
            boolean isMoneyType = Integer.valueOf(4).equals(a.getAccountType()) || is111 || is112;

            if (!isMoneyType) {
                continue;
            }

            if (ACCOUNT_TYPE_CASH.equalsIgnoreCase(accType)) {
                if (!is111) continue;
            } else if (ACCOUNT_TYPE_BANK.equalsIgnoreCase(accType)) {
                if (!is112) continue;
            }

            if (req.getLevel() != null && !matchAccountLevel(a, req.getLevel(), accountMap)) {
                continue;
            }

            if (!expandedExplicitIds.isEmpty() && !expandedExplicitIds.contains(a.getId())) {
                continue;
            }

            result.add(a.getId());
        }

        return result;
    }

    private boolean matchAccountLevel(ErpAccountDTO a, Integer targetLevel, Map<Long, ErpAccountDTO> accountMap) {
        if (targetLevel == null || targetLevel <= 0) return true;
        if (a == null) return false;
        int selfLevel = resolveAccountLevel(a);
        return selfLevel <= targetLevel;
    }

    private boolean isDescendantOf(ErpAccountDTO a, Set<Long> parentIds, Map<Long, ErpAccountDTO> accountMap) {
        Long parentId = a.getParentId();
        Set<Long> visited = new HashSet<>();
        while (parentId != null && visited.add(parentId)) {
            if (parentIds.contains(parentId)) return true;
            ErpAccountDTO parent = accountMap.get(parentId);
            if (parent == null) break;
            parentId = parent.getParentId();
        }
        String code = a.getAccountCode();
        if (code != null) {
            for (Long pid : parentIds) {
                ErpAccountDTO p = accountMap.get(pid);
                if (p != null && p.getAccountCode() != null && code.startsWith(p.getAccountCode()) && !code.equals(p.getAccountCode())) {
                    return true;
                }
            }
        }
        return false;
    }

    public static int resolveAccountLevel(ErpAccountDTO a) {
        if (a != null && a.getLevel() != null && a.getLevel() > 0) {
            return a.getLevel();
        }
        if (a != null && a.getAccountCode() != null) {
            String code = a.getAccountCode().trim();
            if (code.length() <= 3) return 1;
            if (code.length() == 4) return 2;
            if (code.length() == 5) return 3;
            return 4;
        }
        return 1;
    }

    private static boolean matchesId(Long id, List<Long> allowed) {
        return CollectionUtils.isEmpty(allowed) || (id != null && allowed.contains(id));
    }

    private List<CashBookDTO> buildFinalReportWithRunningBalance(
            List<CashBookDTO> transactionRows,
            BigDecimal openingBalance,
            CashBankReportFilterReq req,
            Map<Long, String> currencyMap,
            Long effectiveSobId,
            Map<Long, String> accountCodeMap,
            Map<Long, String> houseBankMap
    ) {
        List<CashBookDTO> result = new ArrayList<>();

        BigDecimal currentBalance = openingBalance != null ? openingBalance : BigDecimal.ZERO;

        Long sobId = effectiveSobId;
        Long accountId = req != null ? req.getAccountId() : null;
        String accountCode = (accountId != null && accountCodeMap != null) ? accountCodeMap.get(accountId) : null;
        Long houseBankId = req != null ? req.getHouseBankId() : null;
        String houseBankName = (houseBankId != null && houseBankMap != null) ? houseBankMap.get(houseBankId) : null;
        Long currencyId = req != null ? req.getCurrencyId() : null;
        String currencyCode = (currencyId != null && currencyMap != null) ? currencyMap.get(currencyId) : null;

        // Dòng số dư đầu kỳ
        CashBookDTO openingRow = new CashBookDTO();
        openingRow.setDescription("Số dư đầu kỳ");
        openingRow.setIsSummary(true);
        openingRow.setClosingBalance(currentBalance);
        openingRow.setTransactionDrAmount(BigDecimal.ZERO);
        openingRow.setTransactionCrAmount(BigDecimal.ZERO);
        openingRow.setSobId(sobId);
        openingRow.setAccountId(accountId);
        openingRow.setAccountCode(accountCode);
        openingRow.setHouseBankId(houseBankId);
        openingRow.setHouseBankName(houseBankName);
        openingRow.setCurrencyId(currencyId);
        openingRow.setCurrencyCode(currencyCode);
        result.add(openingRow);

        BigDecimal totalDr = BigDecimal.ZERO;
        BigDecimal totalCr = BigDecimal.ZERO;

        for (CashBookDTO row : transactionRows) {
            BigDecimal dr = row.getTransactionDrAmount() != null ? row.getTransactionDrAmount() : BigDecimal.ZERO;
            BigDecimal cr = row.getTransactionCrAmount() != null ? row.getTransactionCrAmount() : BigDecimal.ZERO;

            currentBalance = currentBalance.add(dr).subtract(cr);
            row.setClosingBalance(currentBalance);

            totalDr = totalDr.add(dr);
            totalCr = totalCr.add(cr);

            result.add(row);
        }

        // Dòng tổng cộng phát sinh
        CashBookDTO summaryRow = new CashBookDTO();
        summaryRow.setDescription("Cộng");
        summaryRow.setIsSummary(true);
        summaryRow.setTransactionDrAmount(totalDr);
        summaryRow.setTransactionCrAmount(totalCr);
        summaryRow.setClosingBalance(currentBalance);
        summaryRow.setSobId(sobId);
        summaryRow.setAccountId(accountId);
        summaryRow.setAccountCode(accountCode);
        summaryRow.setHouseBankId(houseBankId);
        summaryRow.setHouseBankName(houseBankName);
        summaryRow.setCurrencyId(currencyId);
        summaryRow.setCurrencyCode(currencyCode);
        result.add(summaryRow);

        return result;
    }

    public static Instant parseDateTime(String dateStr, boolean isStartOfDay) {
        if (!StringUtils.hasText(dateStr)) {
            return null;
        }
        String trimmed = dateStr.trim();
        try {
            Instant instant = Instant.parse(trimmed);
            if (!isStartOfDay && (trimmed.endsWith("T00:00:00Z") || trimmed.endsWith("T00:00Z") || trimmed.contains("T00:00:00"))) {
                return instant.atZone(VN_ZONE).toLocalDate().atTime(LocalTime.MAX).atZone(VN_ZONE).toInstant();
            }
            return instant;
        } catch (Exception ignored) {}

        String[] dateTimePatterns = {
                "yyyy-MM-dd'T'HH:mm:ss.SSS",
                "yyyy-MM-dd'T'HH:mm:ss",
                "yyyy-MM-dd'T'HH:mm",
                "yyyy-MM-dd HH:mm:ss",
                "yyyy/MM/dd HH:mm:ss",
                "dd/MM/yyyy HH:mm:ss",
                "dd-MM-yyyy HH:mm:ss"
        };
        for (String pattern : dateTimePatterns) {
            try {
                LocalDateTime ldt = LocalDateTime.parse(trimmed, DateTimeFormatter.ofPattern(pattern));
                if (!isStartOfDay && ldt.toLocalTime().equals(LocalTime.MIDNIGHT)) {
                    ldt = ldt.toLocalDate().atTime(LocalTime.MAX);
                }
                return ldt.atZone(VN_ZONE).toInstant();
            } catch (Exception ignored) {}
        }

        String[] datePatterns = {
                "yyyy-MM-dd",
                "yyyy/MM/dd",
                "dd/MM/yyyy",
                "dd-MM-yyyy"
        };
        for (String pattern : datePatterns) {
            try {
                LocalDate ld = LocalDate.parse(trimmed, DateTimeFormatter.ofPattern(pattern));
                LocalDateTime ldt = isStartOfDay ? ld.atStartOfDay() : ld.atTime(LocalTime.MAX);
                return ldt.atZone(VN_ZONE).toInstant();
            } catch (Exception ignored) {}
        }

        return null;
    }

    public List<ErpAccountDTO> getAccountsFilter(Long cid, String uid, Long sobId, String accountType, Long cashflowTypeId, Integer level) {
        List<ErpAccountDTO> allAccounts = Collections.emptyList();
        try {
            if (sobId != null) {
                allAccounts = erpMdModuleService.listAccountBySobId(cid, uid, sobId);
            }
            if (CollectionUtils.isEmpty(allAccounts)) {
                allAccounts = erpMdModuleService.getAllAccountByCid(cid, uid);
            }
        } catch (Exception ex) {
            log.warn("Could not retrieve accounts for cid={}, sobId={}: {}", cid, sobId, ex.getMessage());
        }

        if (allAccounts == null) {
            allAccounts = Collections.emptyList();
        }

        Set<Long> allowedByCashflow = null;
        if (cashflowTypeId != null) {
            try {
                List<TreasuryHeader> headers = treasuryHeaderRepo.findByCompanyIdAndCashflowTypeIdAndStatus(cid, cashflowTypeId, 1);
                if (!CollectionUtils.isEmpty(headers)) {
                    List<Long> headerIds = headers.stream().map(TreasuryHeader::getId).filter(Objects::nonNull).toList();
                    List<TreasuryDetails> details = treasuryDetailsRepo.findByTreasuryHeaderIdIn(headerIds);
                    if (!CollectionUtils.isEmpty(details)) {
                        allowedByCashflow = details.stream().map(TreasuryDetails::getAccountId).filter(Objects::nonNull).collect(Collectors.toSet());
                    } else {
                        allowedByCashflow = Collections.emptySet();
                    }
                } else {
                    allowedByCashflow = Collections.emptySet();
                }
            } catch (Exception ex) {
                log.warn("Filter accounts by cashflowTypeId error: {}", ex.getMessage());
                allowedByCashflow = Collections.emptySet();
            }
        }

        final Set<Long> finalAllowedByCashflow = allowedByCashflow;
        final String finalAccountType = accountType != null ? accountType.trim().toUpperCase() : ACCOUNT_TYPE_ALL;

        return allAccounts.stream()
                .filter(a -> a != null && a.getId() != null)
                .filter(a -> {
                    String code = a.getAccountCode();
                    boolean is111 = code != null && code.startsWith("111");
                    boolean is112 = code != null && code.startsWith("112");
                    boolean isMoney = Integer.valueOf(4).equals(a.getAccountType()) || is111 || is112;
                    if (!isMoney) return false;

                    if (ACCOUNT_TYPE_CASH.equalsIgnoreCase(finalAccountType)) {
                        if (!is111) return false;
                    } else if (ACCOUNT_TYPE_BANK.equalsIgnoreCase(finalAccountType)) {
                        if (!is112) return false;
                    }

                    if (level != null && resolveAccountLevel(a) != level) {
                        return false;
                    }

                    if (finalAllowedByCashflow != null && !finalAllowedByCashflow.contains(a.getId())) {
                        return false;
                    }

                    return true;
                })
                .sorted(Comparator.comparing(ErpAccountDTO::getAccountCode, Comparator.nullsLast(Comparator.naturalOrder())))
                .collect(Collectors.toList());
    }

    public List<ErpAccountDTO> getAccountsFilter(Long cid, String uid, Long sobId, String accountType, Long cashflowTypeId) {
        return getAccountsFilter(cid, uid, sobId, accountType, cashflowTypeId, null);
    }

    public List<HouseBankDTO> getHouseBanksFilter(Long cid, String uid, Long sobId, List<Long> accountIds) {
        try {
            List<HouseBankDTO> list = erpMdModuleService.getHouseBankDTOs(cid, uid);
            if (list == null || list.isEmpty()) {
                return Collections.emptyList();
            }
            if (CollectionUtils.isEmpty(accountIds)) {
                return list;
            }
            List<ErpAccountDTO> accounts = Collections.emptyList();
            if (sobId != null) {
                accounts = erpMdModuleService.listAccountBySobId(cid, uid, sobId);
            }
            if (CollectionUtils.isEmpty(accounts)) {
                accounts = erpMdModuleService.getAllAccountByCid(cid, uid);
            }
            if (CollectionUtils.isEmpty(accounts)) {
                return list;
            }
            Set<Long> targetAccIds = new HashSet<>(accountIds);
            Set<Long> allowedHouseBankIds = accounts.stream()
                    .filter(a -> a != null && targetAccIds.contains(a.getId()) && a.getHouseBankId() != null)
                    .map(ErpAccountDTO::getHouseBankId)
                    .collect(Collectors.toSet());
            return list.stream()
                    .filter(hb -> hb != null && allowedHouseBankIds.contains(hb.getId()))
                    .collect(Collectors.toList());
        } catch (Exception ex) {
            log.warn("Could not retrieve house banks for cid={}: {}", cid, ex.getMessage());
            return Collections.emptyList();
        }
    }

    public List<CashflowTypeDTO> getCashflowTypesFilter(Long cid, String uid) {
        try {
            List<CashflowTypeDTO> list = erpMdModuleService.getAllCashflowTypes(cid, uid);
            return list != null ? list : Collections.emptyList();
        } catch (Exception ex) {
            log.warn("Could not retrieve cashflow types for cid={}: {}", cid, ex.getMessage());
            return Collections.emptyList();
        }
    }

    private Map<Long, String> getHouseBankMap(Long cid, String uid) {
        Map<Long, String> map = new HashMap<>();
        try {
            List<HouseBankDTO> list = erpMdModuleService.getHouseBankDTOs(cid, uid);
            if (!CollectionUtils.isEmpty(list)) {
                for (HouseBankDTO hb : list) {
                    if (hb != null && hb.getId() != null) {
                        String name = StringUtils.hasText(hb.getBankName()) ? hb.getBankName() : hb.getCode();
                        map.put(hb.getId(), name);
                    }
                }
            }
        } catch (Exception ex) {
            log.debug("Get house bank map error: {}", ex.getMessage());
        }
        return map;
    }

    private Map<Long, CashflowTypeDTO> getCashflowTypeMap(Long cid, String uid) {
        Map<Long, CashflowTypeDTO> map = new HashMap<>();
        try {
            List<CashflowTypeDTO> list = erpMdModuleService.getAllCashflowTypes(cid, uid);
            if (!CollectionUtils.isEmpty(list)) {
                for (CashflowTypeDTO cf : list) {
                    if (cf != null && cf.getId() != null) {
                        map.put(cf.getId(), cf);
                    }
                }
            }
        } catch (Exception ex) {
            log.debug("Get cashflow type map error: {}", ex.getMessage());
        }
        return map;
    }

    private Map<Long, CustomerDTO> getCustomerDtoMap(Long cid, String uid) {
        Map<Long, CustomerDTO> map = new HashMap<>();
        try {
            List<CustomerDTO> list = erpMdModuleService.getAllCustomerByCid(cid, uid);
            if (!CollectionUtils.isEmpty(list)) {
                for (CustomerDTO c : list) {
                    if (c != null && c.getId() != null) {
                        map.put(c.getId(), c);
                    }
                }
            }
        } catch (Exception ex) {
            log.debug("Get customer DTO map error: {}", ex.getMessage());
        }
        return map;
    }

    private Map<Long, VendorDTO> getVendorDtoMap(Long cid, String uid) {
        Map<Long, VendorDTO> map = new HashMap<>();
        try {
            List<VendorDTO> list = erpMdModuleService.getAllVendorByCid(cid, uid);
            if (!CollectionUtils.isEmpty(list)) {
                for (VendorDTO v : list) {
                    if (v != null && v.getId() != null) {
                        map.put(v.getId(), v);
                    }
                }
            }
        } catch (Exception ex) {
            log.debug("Get vendor DTO map error: {}", ex.getMessage());
        }
        return map;
    }

    private Map<Long, String> getCurrencyMap(Long cid, String uid) {
        Map<Long, String> map = new HashMap<>();
        try {
            List<UnitDTO> list = erpMdModuleService.getAllUnitCurrencyByCid(cid, uid);
            if (!CollectionUtils.isEmpty(list)) {
                for (UnitDTO c : list) {
                    if (c != null && c.getId() != null && StringUtils.hasText(c.getCode())) {
                        map.put(c.getId(), c.getCode());
                    }
                }
            }
        } catch (Exception ex) {
            log.debug("Get currency map error: {}", ex.getMessage());
        }
        return map;
    }

    public ResponseEntity<byte[]> exportReportExcel(Long cid, String uid, MultipartFile file, CashBankReportFilterReq req) {
        if (req == null) {
            req = new CashBankReportFilterReq();
        }
        req.normalize();

        List<CashBookDTO> reportData = generateReport(cid, uid, req);

        String companyName = "";
        String companyAddress = "";
        try {
            Map<String, Object> comp = erpMdModuleService.getCompanyById(cid, uid);
            if (comp != null) {
                if (comp.get("companyName") != null) companyName = comp.get("companyName").toString();
                if (comp.get("address") != null) companyAddress = comp.get("address").toString();
            }
        } catch (Exception ignored) {}

        String title = "BÁO CÁO GIAO DỊCH TIỀN VÀ NGÂN HÀNG";
        if (ACCOUNT_TYPE_CASH.equalsIgnoreCase(req.getAccountType())) {
            title = "SỔ QUỸ TIỀN MẶT";
        } else if (ACCOUNT_TYPE_BANK.equalsIgnoreCase(req.getAccountType())) {
            title = "SỔ TIỀN GỬI NGÂN HÀNG";
        }

        // Kỳ báo cáo hiển thị dd/MM/yyyy — lấy ngày theo đúng cách generateReport đọc filter
        // (ưu tiên fromDateInstant/toDateInstant, không có thì parse chuỗi fromDate/toDate)
        String fromDateText = formatDate(req.getFromDateInstant() != null ? req.getFromDateInstant() : parseDateTime(req.getFromDate(), true));
        String toDateText = formatDate(req.getToDateInstant() != null ? req.getToDateInstant() : parseDateTime(req.getToDate(), false));
        // Chuỗi ngày không parse được -> giữ nguyên chuỗi gốc như trước, không làm mất kỳ báo cáo
        if (!StringUtils.hasText(fromDateText) && StringUtils.hasText(req.getFromDate())) fromDateText = req.getFromDate();
        if (!StringUtils.hasText(toDateText) && StringUtils.hasText(req.getToDate())) toDateText = req.getToDate();
        StringBuilder dateRange = new StringBuilder();
        if (StringUtils.hasText(fromDateText) && StringUtils.hasText(toDateText)) {
            dateRange.append("Từ ngày ").append(fromDateText).append(" đến ngày ").append(toDateText);
        } else if (StringUtils.hasText(fromDateText)) {
            dateRange.append("Từ ngày ").append(fromDateText);
        } else if (StringUtils.hasText(toDateText)) {
            dateRange.append("Đến ngày ").append(toDateText);
        }

        Workbook workbook = null;
        if (file != null && !file.isEmpty()) {
            String originalFilename = file.getOriginalFilename();
            if (originalFilename != null && (originalFilename.toLowerCase().endsWith(".xlsx") || originalFilename.toLowerCase().endsWith(".xlsm"))) {
                try {
                    workbook = new XSSFWorkbook(file.getInputStream());
                } catch (Exception ex) {
                    log.warn("Uploaded template file is corrupted, falling back to new workbook: {}", ex.getMessage());
                    workbook = new XSSFWorkbook();
                }
            } else {
                log.warn("Uploaded template file has invalid extension: {}, falling back to new workbook", originalFilename);
                workbook = new XSSFWorkbook();
            }
        } else {
            workbook = new XSSFWorkbook();
        }

        try (Workbook wb = workbook;
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {

            Sheet sheet;
            if (wb.getNumberOfSheets() > 0) {
                sheet = wb.getSheetAt(0);
            } else {
                sheet = wb.createSheet("Bao_cao");
            }
            sheet.setDisplayGridlines(false);

            // Font & Styles
            DataFormat dataFormat = wb.createDataFormat();
            short currencyFormat = dataFormat.getFormat("#,##0");

            Font fontNormal = wb.createFont();
            fontNormal.setFontName("Times New Roman");
            fontNormal.setFontHeightInPoints((short) 11);

            Font fontBold = wb.createFont();
            fontBold.setFontName("Times New Roman");
            fontBold.setFontHeightInPoints((short) 11);
            fontBold.setBold(true);

            // ===== Style header báo cáo — giống ExcelUtils.createReportHeaderAspose (form chung các báo cáo) =====
            Font fontHeaderBold = wb.createFont();
            fontHeaderBold.setFontName("Times New Roman");
            fontHeaderBold.setFontHeightInPoints((short) 12);
            fontHeaderBold.setBold(true);

            Font fontHeaderTitle = wb.createFont();
            fontHeaderTitle.setFontName("Times New Roman");
            fontHeaderTitle.setFontHeightInPoints((short) 14);
            fontHeaderTitle.setBold(true);

            Font fontHeaderItalic = wb.createFont();
            fontHeaderItalic.setFontName("Times New Roman");
            fontHeaderItalic.setFontHeightInPoints((short) 12);
            fontHeaderItalic.setItalic(true);

            CellStyle titleStyle = wb.createCellStyle();
            titleStyle.setFont(fontHeaderTitle);
            titleStyle.setAlignment(HorizontalAlignment.CENTER);
            titleStyle.setVerticalAlignment(VerticalAlignment.CENTER);

            CellStyle subTitleStyle = wb.createCellStyle();
            subTitleStyle.setFont(fontHeaderItalic);
            subTitleStyle.setAlignment(HorizontalAlignment.CENTER);
            subTitleStyle.setVerticalAlignment(VerticalAlignment.CENTER);

            CellStyle companyStyle = wb.createCellStyle();
            companyStyle.setFont(fontHeaderBold);
            companyStyle.setAlignment(HorizontalAlignment.LEFT);

            // ===== Style chân ký — giống ExcelUtils.createReportFooter =====
            Font fontFooterItalic = wb.createFont();
            fontFooterItalic.setFontName("Times New Roman");
            fontFooterItalic.setFontHeightInPoints((short) 11);
            fontFooterItalic.setItalic(true);

            CellStyle footerNormal = wb.createCellStyle();
            footerNormal.setFont(fontNormal);
            footerNormal.setAlignment(HorizontalAlignment.CENTER);
            footerNormal.setVerticalAlignment(VerticalAlignment.CENTER);

            CellStyle footerBold = wb.createCellStyle();
            footerBold.setFont(fontBold);
            footerBold.setAlignment(HorizontalAlignment.CENTER);
            footerBold.setVerticalAlignment(VerticalAlignment.CENTER);

            CellStyle footerItalicRight = wb.createCellStyle();
            footerItalicRight.setFont(fontFooterItalic);
            footerItalicRight.setAlignment(HorizontalAlignment.RIGHT);
            footerItalicRight.setVerticalAlignment(VerticalAlignment.CENTER);

            CellStyle tableHeader = wb.createCellStyle();
            tableHeader.setFont(fontBold);
            tableHeader.setAlignment(HorizontalAlignment.CENTER);
            tableHeader.setVerticalAlignment(VerticalAlignment.CENTER);
            tableHeader.setWrapText(true);
            tableHeader.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
            tableHeader.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            setBorder(tableHeader);

            CellStyle dataLeft = wb.createCellStyle();
            dataLeft.setFont(fontNormal);
            dataLeft.setAlignment(HorizontalAlignment.LEFT);
            dataLeft.setVerticalAlignment(VerticalAlignment.CENTER);
            setBorder(dataLeft);

            CellStyle dataCenter = wb.createCellStyle();
            dataCenter.setFont(fontNormal);
            dataCenter.setAlignment(HorizontalAlignment.CENTER);
            dataCenter.setVerticalAlignment(VerticalAlignment.CENTER);
            setBorder(dataCenter);

            CellStyle dataRight = wb.createCellStyle();
            dataRight.setFont(fontNormal);
            dataRight.setAlignment(HorizontalAlignment.RIGHT);
            dataRight.setVerticalAlignment(VerticalAlignment.CENTER);
            dataRight.setDataFormat(currencyFormat);
            setBorder(dataRight);

            CellStyle summaryStyle = wb.createCellStyle();
            summaryStyle.setFont(fontBold);
            summaryStyle.setAlignment(HorizontalAlignment.RIGHT);
            summaryStyle.setVerticalAlignment(VerticalAlignment.CENTER);
            summaryStyle.setDataFormat(currencyFormat);
            setBorder(summaryStyle);

            CellStyle summaryLeftStyle = wb.createCellStyle();
            summaryLeftStyle.setFont(fontBold);
            summaryLeftStyle.setAlignment(HorizontalAlignment.LEFT);
            summaryLeftStyle.setVerticalAlignment(VerticalAlignment.CENTER);
            setBorder(summaryLeftStyle);

            CellStyle summaryCenterStyle = wb.createCellStyle();
            summaryCenterStyle.setFont(fontBold);
            summaryCenterStyle.setAlignment(HorizontalAlignment.CENTER);
            summaryCenterStyle.setVerticalAlignment(VerticalAlignment.CENTER);
            setBorder(summaryCenterStyle);

            // ===== HEADER BÁO CÁO (form chung: Đơn vị báo cáo / Địa chỉ / Tiêu đề / Kỳ báo cáo) =====
            int rowIdx = 0;
            Row rComp = sheet.createRow(rowIdx++);
            createCell(rComp, 0, "Đơn vị báo cáo: " + companyName.toUpperCase(), companyStyle);

            Row rAddr = sheet.createRow(rowIdx++);
            createCell(rAddr, 0, "Địa chỉ: " + companyAddress, companyStyle);

            rowIdx++; // blank

            Row rTitle = sheet.createRow(rowIdx++);
            rTitle.setHeightInPoints(25);
            createCell(rTitle, 0, title, titleStyle);
            sheet.addMergedRegion(new CellRangeAddress(rowIdx - 1, rowIdx - 1, 0, 16));

            Row rDate = sheet.createRow(rowIdx++);
            rDate.setHeightInPoints(18);
            createCell(rDate, 0, dateRange.length() > 0 ? dateRange.toString() : "", subTitleStyle);
            sheet.addMergedRegion(new CellRangeAddress(rowIdx - 1, rowIdx - 1, 0, 16));

            rowIdx++; // blank trước bảng

            // Headers (Row 6, 7)
            int headerStartRow = rowIdx;
            Row header1 = sheet.createRow(rowIdx++);
            Row header2 = sheet.createRow(rowIdx++);

            // Define 17 columns
            // 0: STT
            createCell(header1, 0, "STT", tableHeader);
            createCell(header2, 0, "", tableHeader);
            sheet.addMergedRegion(new CellRangeAddress(headerStartRow, headerStartRow + 1, 0, 0));

            // 1: Ngày hạch toán
            createCell(header1, 1, "Ngày hạch toán", tableHeader);
            createCell(header2, 1, "", tableHeader);
            sheet.addMergedRegion(new CellRangeAddress(headerStartRow, headerStartRow + 1, 1, 1));

            // 2: Ngày chứng từ
            createCell(header1, 2, "Ngày chứng từ", tableHeader);
            createCell(header2, 2, "", tableHeader);
            sheet.addMergedRegion(new CellRangeAddress(headerStartRow, headerStartRow + 1, 2, 2));

            // 3-4: Chứng từ (Thu, Chi)
            createCell(header1, 3, "Số chứng từ", tableHeader);
            createCell(header1, 4, "", tableHeader);
            sheet.addMergedRegion(new CellRangeAddress(headerStartRow, headerStartRow, 3, 4));
            createCell(header2, 3, "Thu", tableHeader);
            createCell(header2, 4, "Chi", tableHeader);

            // 5: Tài khoản
            createCell(header1, 5, "Tài khoản", tableHeader);
            createCell(header2, 5, "", tableHeader);
            sheet.addMergedRegion(new CellRangeAddress(headerStartRow, headerStartRow + 1, 5, 5));

            // 6: Diễn giải
            createCell(header1, 6, "Diễn giải", tableHeader);
            createCell(header2, 6, "", tableHeader);
            sheet.addMergedRegion(new CellRangeAddress(headerStartRow, headerStartRow + 1, 6, 6));

            // 7: Tài khoản đối ứng
            createCell(header1, 7, "TK đối ứng", tableHeader);
            createCell(header2, 7, "", tableHeader);
            sheet.addMergedRegion(new CellRangeAddress(headerStartRow, headerStartRow + 1, 7, 7));

            // 8-10: Số tiền (Thu, Chi, Tồn)
            createCell(header1, 8, "Số tiền", tableHeader);
            createCell(header1, 9, "", tableHeader);
            createCell(header1, 10, "", tableHeader);
            sheet.addMergedRegion(new CellRangeAddress(headerStartRow, headerStartRow, 8, 10));
            createCell(header2, 8, "Thu", tableHeader);
            createCell(header2, 9, "Chi", tableHeader);
            createCell(header2, 10, "Tồn", tableHeader);

            // 11: Mã đối tượng
            createCell(header1, 11, "Mã đối tượng", tableHeader);
            createCell(header2, 11, "", tableHeader);
            sheet.addMergedRegion(new CellRangeAddress(headerStartRow, headerStartRow + 1, 11, 11));

            // 12: Tên đối tượng
            createCell(header1, 12, "Tên đối tượng", tableHeader);
            createCell(header2, 12, "", tableHeader);
            sheet.addMergedRegion(new CellRangeAddress(headerStartRow, headerStartRow + 1, 12, 12));

            // 13: Quỹ / Ngân hàng
            createCell(header1, 13, "Quỹ / Ngân hàng", tableHeader);
            createCell(header2, 13, "", tableHeader);
            sheet.addMergedRegion(new CellRangeAddress(headerStartRow, headerStartRow + 1, 13, 13));

            // 14: Loại dòng tiền
            createCell(header1, 14, "Loại dòng tiền", tableHeader);
            createCell(header2, 14, "", tableHeader);
            sheet.addMergedRegion(new CellRangeAddress(headerStartRow, headerStartRow + 1, 14, 14));

            // 15: Loại tiền
            createCell(header1, 15, "Loại tiền", tableHeader);
            createCell(header2, 15, "", tableHeader);
            sheet.addMergedRegion(new CellRangeAddress(headerStartRow, headerStartRow + 1, 15, 15));

            // 16: Trạng thái
            createCell(header1, 16, "Trạng thái", tableHeader);
            createCell(header2, 16, "", tableHeader);
            sheet.addMergedRegion(new CellRangeAddress(headerStartRow, headerStartRow + 1, 16, 16));

            // Data Rows
            int stt = 1;
            for (CashBookDTO row : reportData) {
                Row rowExcel = sheet.createRow(rowIdx++);
                boolean isSummary = Boolean.TRUE.equals(row.getIsSummary());

                if (isSummary) {
                    createCell(rowExcel, 0, "", summaryStyle);
                    createCell(rowExcel, 1, "", summaryStyle);
                    createCell(rowExcel, 2, "", summaryStyle);
                    createCell(rowExcel, 3, "", summaryStyle);
                    createCell(rowExcel, 4, "", summaryStyle);
                    createCell(rowExcel, 5, row.getAccountCode(), summaryCenterStyle);
                    createCell(rowExcel, 6, row.getDescription(), summaryLeftStyle);
                    createCell(rowExcel, 7, "", summaryStyle);
                    createNumberCell(rowExcel, 8, row.getTransactionDrAmount(), summaryStyle);
                    createNumberCell(rowExcel, 9, row.getTransactionCrAmount(), summaryStyle);
                    createNumberCell(rowExcel, 10, row.getClosingBalance(), summaryStyle);
                    for (int c = 11; c <= 16; c++) {
                        createCell(rowExcel, c, "", summaryStyle);
                    }
                } else {
                    createCell(rowExcel, 0, String.valueOf(stt++), dataCenter);
                    createCell(rowExcel, 1, formatDate(row.getPostingDate()), dataCenter);
                    createCell(rowExcel, 2, formatDate(row.getDocDate()), dataCenter);
                    createCell(rowExcel, 3, row.getReceiptNumber(), dataCenter);
                    createCell(rowExcel, 4, row.getPaymentNumber(), dataCenter);
                    createCell(rowExcel, 5, row.getAccountCode(), dataCenter);
                    createCell(rowExcel, 6, row.getDescription(), dataLeft);
                    createCell(rowExcel, 7, row.getContraAccount(), dataCenter);
                    createNumberCell(rowExcel, 8, row.getTransactionDrAmount(), dataRight);
                    createNumberCell(rowExcel, 9, row.getTransactionCrAmount(), dataRight);
                    createNumberCell(rowExcel, 10, row.getClosingBalance(), dataRight);
                    createCell(rowExcel, 11, row.getObjectCode(), dataLeft);
                    createCell(rowExcel, 12, row.getObjectName(), dataLeft);
                    createCell(rowExcel, 13, row.getHouseBankName(), dataLeft);
                    createCell(rowExcel, 14, row.getCashflowTypeName(), dataLeft);
                    createCell(rowExcel, 15, row.getCurrencyCode(), dataCenter);
                    createCell(rowExcel, 16, row.getDocumentStatusName(), dataCenter);
                }
            }

            // ===== CHÂN KÝ (form chung — giống ExcelUtils.createReportFooter): chia 3 khối theo bề rộng bảng =====
            int lastCol = 16;
            int sectionWidth = (lastCol + 1) / 3;
            int colStartMiddle = sectionWidth;
            int colStartRight = sectionWidth * 2;

            int signDateRowIdx = rowIdx + 2;
            Row rSignDate = sheet.createRow(signDateRowIdx);
            createMergedFooterCell(sheet, rSignDate, colStartRight, lastCol, "Ngày lập báo cáo: Ngày ... tháng ... năm ...", footerItalicRight);

            Row rSign = sheet.createRow(signDateRowIdx + 1);
            createMergedFooterCell(sheet, rSign, 0, colStartMiddle - 1, "Người lập biểu", footerBold);
            createMergedFooterCell(sheet, rSign, colStartMiddle, colStartRight - 1, "Kế toán trưởng", footerBold);
            createMergedFooterCell(sheet, rSign, colStartRight, lastCol, "Tổng giám đốc", footerBold);

            Row rNote = sheet.createRow(signDateRowIdx + 2);
            createMergedFooterCell(sheet, rNote, 0, colStartMiddle - 1, "(Ký, họ tên)", footerNormal);
            createMergedFooterCell(sheet, rNote, colStartMiddle, colStartRight - 1, "(Ký, họ tên)", footerNormal);
            createMergedFooterCell(sheet, rNote, colStartRight, lastCol, "(Ký, họ tên, đóng dấu)", footerNormal);

            sheet.createRow(signDateRowIdx + 3).setHeightInPoints(35);

            // Set column widths
            int[] colWidths = {
                    1800, 3200, 3200, 3800, 3800,
                    3200, 7500, 3000, 4500, 4500, 4500,
                    3500, 5500, 5000, 5000, 2500, 3000
            };
            for (int i = 0; i < colWidths.length && i < 17; i++) {
                sheet.setColumnWidth(i, colWidths[i]);
            }

            wb.write(out);

            String filename = "Bao_cao_giao_dich_tien_va_ngan_hang.xlsx";
            if (ACCOUNT_TYPE_CASH.equalsIgnoreCase(req.getAccountType())) {
                filename = "So_quy_tien_mat.xlsx";
            } else if (ACCOUNT_TYPE_BANK.equalsIgnoreCase(req.getAccountType())) {
                filename = "So_tien_gui_ngan_hang.xlsx";
            }

            HttpHeaders httpHeaders = new HttpHeaders();
            httpHeaders.setContentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));
            httpHeaders.setContentDisposition(ContentDisposition.attachment().filename(filename).build());

            return new ResponseEntity<>(out.toByteArray(), httpHeaders, HttpStatus.OK);
        } catch (Exception ex) {
            log.error("Export Cash & Bank Report Excel error: {}", ex.getMessage(), ex);
            throw new RuntimeException("Lỗi xuất file Excel: " + ex.getMessage(), ex);
        }
    }

    public ResponseEntity<byte[]> exportReportExcel(Long cid, String uid, CashBankReportFilterReq req) {
        return exportReportExcel(cid, uid, null, req);
    }

    private static void setBorder(CellStyle style) {
        style.setBorderTop(BorderStyle.THIN);
        style.setBorderBottom(BorderStyle.THIN);
        style.setBorderLeft(BorderStyle.THIN);
        style.setBorderRight(BorderStyle.THIN);
    }

    private static void createCell(Row row, int col, String val, CellStyle style) {
        Cell c = row.createCell(col);
        if (val != null) {
            c.setCellValue(sanitizeFormula(val));
        } else {
            c.setCellValue("");
        }
        c.setCellStyle(style);
    }

    // Ghi giá trị vào ô đầu khối rồi merge [fromCol, toCol] để chữ căn giữa/phải đúng khối của nó
    private static void createMergedFooterCell(Sheet sheet, Row row, int fromCol, int toCol, String val, CellStyle style) {
        createCell(row, fromCol, val, style);
        if (toCol > fromCol) {
            sheet.addMergedRegion(new CellRangeAddress(row.getRowNum(), row.getRowNum(), fromCol, toCol));
        }
    }

    private static String sanitizeFormula(String val) {
        if (val == null || val.isEmpty()) return val;
        char first = val.charAt(0);
        if (first == '=' || first == '+' || first == '-' || first == '@') {
            return "'" + val;
        }
        return val;
    }

    private static void createNumberCell(Row row, int col, BigDecimal val, CellStyle style) {
        Cell c = row.createCell(col);
        if (val != null) {
            c.setCellValue(val.doubleValue());
        }
        c.setCellStyle(style);
    }

    private static String formatDate(Instant instant) {
        if (instant == null) return "";
        try {
            return DateTimeFormatter.ofPattern("dd/MM/yyyy").withZone(VN_ZONE).format(instant);
        } catch (Exception e) {
            return "";
        }
    }
}
