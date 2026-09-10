package com.xdp.erp.accounting.service;

import com.aspose.cells.PageOrientationType;
import com.aspose.cells.SaveFormat;
import com.xdp.erp.accounting.dto.AccountBalanceDTO;
import com.xdp.erp.accounting.dto.CashBookDTO;
import com.xdp.erp.accounting.dto.OffsettingAccountBalanceSummaryDTO;
import com.xdp.erp.accounting.dto.reportDetailAccount.DetailAccountDTO;
import com.xdp.erp.accounting.dto.trialBalance.TrialBalanceDTO;
import com.xdp.erp.accounting.model.*;
import com.xdp.erp.accounting.repo.*;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.md.sdk.dto.crm.AccountDTO;
import com.xdp.md.sdk.dto.erp.*;
import com.xdp.fm.sdk.utils.StringUtils;
import com.xdp.lib.exceptions.BusinessException;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections.CollectionUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.SimpleDateFormat;
import java.time.Instant;
import java.util.*; 
import java.time.*;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;


import com.xdp.erp.accounting.model.*;
import com.xdp.erp.accounting.process.ExcelAccountingProcessor;
import com.xdp.erp.accounting.process.ExcelHeader;
import com.xdp.erp.accounting.process.ExcelRow;
import com.xdp.erp.accounting.process.ExcelSheet;
import com.xdp.erp.accounting.repo.*;
import com.xdp.erp.accounting.utils.ConstantsAccounting;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.*; 
import java.time.*;
import java.util.*;

import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;


import java.io.*;
import java.util.*; 
import java.time.*;
import java.util.*;

import org.apache.poi.ss.usermodel.*;


import java.io.*;
import java.util.*; 
import java.time.*;
import java.util.*;

import static com.xdp.erp.accounting.utils.ConstantsAccounting.*;
import static com.xdp.erp.accounting.utils.ErrorUtil.errorMessage;


@Service
@Transactional
@Slf4j
public class AccountBalanceService {

    private final AccountBalanceRepo repo;

    private final ErpMdModuleService erpMdModuleService;

    private final AccountHistoryRepo accountHistoryRepo;

    private final OffsettingAccountHistoryRepo offsettingAccountHistoryRepo;

    private final OffsettingHistoryQueryService offsettingHistoryQueryService;

    private final OffsettingItemRepo offsettingItemRepo;

    private final ArTransDetailsRepo arTransDetailsRepo;

    private final ApTransDetailsRepo apTransDetailsRepo;

    private final GlTransDetailsRepo glTransDetailsRepo;

    private final ArTransHeaderRepo arTransHeaderRepo;

    private final ApTransHeaderRepo apTransHeaderRepo;
    private final GlTransHeaderRepo glTransHeaderRepo;

    public AccountBalanceService(AccountBalanceRepo repo, ErpMdModuleService erpMdModuleService, AccountHistoryRepo accountHistoryRepo, OffsettingHistoryQueryService offsettingHistoryQueryService, OffsettingItemRepo offsettingItemRepo, ArTransDetailsRepo arTransDetailsRepo, ApTransDetailsRepo apTransDetailsRepo, GlTransDetailsRepo glTransDetailsRepo, ArTransHeaderRepo arTransHeaderRepo, ApTransHeaderRepo apTransHeaderRepo, GlTransHeaderRepo glTransHeaderRepo, OffsettingAccountHistoryRepo offsettingAccountHistoryRepo) {
        this.repo = repo;

        this.erpMdModuleService = erpMdModuleService;
        this.accountHistoryRepo = accountHistoryRepo;
        this.offsettingAccountHistoryRepo = offsettingAccountHistoryRepo;
        this.offsettingHistoryQueryService = offsettingHistoryQueryService;
        this.offsettingItemRepo = offsettingItemRepo;
        this.arTransDetailsRepo = arTransDetailsRepo;
        this.apTransDetailsRepo = apTransDetailsRepo;
        this.glTransDetailsRepo = glTransDetailsRepo;
        this.arTransHeaderRepo = arTransHeaderRepo;
        this.apTransHeaderRepo = apTransHeaderRepo;
        this.glTransHeaderRepo = glTransHeaderRepo;
    }

    @Transactional(readOnly = true)
    public List<CashBookDTO> getDataCashBook(
            Long cid,
            String uid,
            Instant fromDate,
            Instant toDate,
            Long sobId,
            String search,
            List<Long> accountIds,
            List<Long> accountIdOffsetS,
            Integer level,
            String voucherType,
            Long currencyId,
            Long reportMoneyType
    ) {

        if (currencyId == null) {
            currencyId = -1L;
        }

        if (accountIdOffsetS == null || accountIdOffsetS.isEmpty()) {
            accountIdOffsetS = Collections.singletonList(-1L);

        }

        List<CashBookDTO> result = new ArrayList<>();

        /* LẤY DANH SÁCH TÀI KHOẢN TIỀN */
        List<ErpAccountDTO> listAccount =
                erpMdModuleService.listAccountBySobId(cid, uid, sobId);

        /* 0. XÁC ĐỊNH ACCOUNT CHA — LẤY TRỰC TIẾP TỪ listAccount, KHÔNG GỌI QUA account-level */
        Set<Long> parentAccountIds = listAccount.stream()
                .filter(Objects::nonNull)
                .map(ErpAccountDTO::getParentId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Map<Long, String> accountCodeMapLocal = listAccount.stream()
                .collect(Collectors.toMap(
                        ErpAccountDTO::getId,
                        ErpAccountDTO::getAccountCode
                ));

        /* === FILTER THEO LOẠI BÁO CÁO === */
        // nonReport chỉ ẩn TK tiền khỏi danh sách HIỂN THỊ (không làm chủ thể báo cáo) — KHÔNG lọc
        // dòng phát sinh (details) theo TK đối ứng bên dưới, để phát sinh Nợ/Có của TK tiền vẫn tính
        // đủ kể cả khi đối ứng với 1 TK nonReport (nếu không, tổng Nợ/Có phát sinh sẽ lệch nhau).
        if (Objects.equals(reportMoneyType, CASH_BOOK_REPORT_TYPE)) {
            // Sổ quỹ tiền mặt → 11: không có houseBank
            listAccount = listAccount.stream()
                    .filter(Objects::nonNull)
                    .filter(acc -> acc.getNonReport() == null || acc.getNonReport() == 0)
                    .filter(acc ->
                            ACCOUNT_TYPE_MONEY.equals(acc.getAccountType())
                                    && acc.getHouseBankId() == null
                    )
                    .toList();

        } else if (Objects.equals(reportMoneyType, BANK_BOOK_REPORT_TYPE)) {
            // Sổ tiền gửi → 112: phải có houseBank
            listAccount = listAccount.stream()
                    .filter(Objects::nonNull)
                    .filter(acc -> acc.getNonReport() == null || acc.getNonReport() == 0)
                    .filter(acc ->
                            ACCOUNT_TYPE_MONEY.equals(acc.getAccountType())
                                    && acc.getHouseBankId() != null
                    )
                    .toList();

        } else {
            throw new BusinessException(errorMessage("invalid-report-money-type", reportMoneyType));
        }

        if (listAccount.isEmpty()) {
            return result;
        }

        if (CollectionUtils.isEmpty(accountIds)) {
            accountIds = listAccount.stream()
                    .map(ErpAccountDTO::getId)
                    .collect(Collectors.toList());
        }

        List<Long> finalAccountIds = accountIds;
        Map<Long, String> accountCodeMap = listAccount.stream()
                .filter(a -> finalAccountIds.contains(a.getId()))
                .collect(Collectors.toMap(
                        ErpAccountDTO::getId,
                        ErpAccountDTO::getAccountCode
                ));

        /*2. TÍNH SỐ DƯ ĐẦU KỲ*/
        Map<Long, BigDecimal> openingBalanceMap = new HashMap<>();

        PeriodDTO periodDTO =
                erpMdModuleService.getPeriodByDate(cid, uid, fromDate);

        // ===== 1. LẤY KỲ HIỆN TẠI =====
        // openingDebitBalance/openingCreditBalance của offsetting_account_history là số dư đầu kỳ đã
        // tách 2 cột không âm (khác ptdDebitBalance/ptdCreditBalance bên AccountHistory, nơi cột Có mang
        // dấu âm) — quy về số dư ròng có dấu (dương = dư Nợ, âm = dư Có) bằng debit - credit.
        List<OffsettingAccountHistory> histories =
                offsettingAccountHistoryRepo.findByCompanyIdAndAccountIdInAndPeriodIdInAndStatus(
                        cid,
                        accountIds,
                        Collections.singletonList(periodDTO.getId()),
                        Constants.ENTITY_ACTIVE
                );

        for (OffsettingAccountHistory h : histories) {

            BigDecimal debitOpening =
                    Optional.ofNullable(h.getOpeningDebitBalance())
                            .orElse(BigDecimal.ZERO);

            BigDecimal creditOpening =
                    Optional.ofNullable(h.getOpeningCreditBalance())
                            .orElse(BigDecimal.ZERO);

            openingBalanceMap.put(
                    h.getAccountId(),
                    debitOpening.subtract(creditOpening)
            );
        }

        // ===== 2. XỬ LÝ CÁC ACCOUNT THIẾU =====
        List<Long> missingAccounts = accountIds.stream()
                .filter(id -> !openingBalanceMap.containsKey(id))
                .toList();

        if (!missingAccounts.isEmpty()) {

            // Lấy danh sách các kỳ trước, sắp DESC — chỉ cần gọi 1 lần cho mọi account thiếu
            List<PeriodDTO> prevPeriods =
                    erpMdModuleService.getBeforePeriodByDate(cid, uid, fromDate);

            for (Long accId : missingAccounts) {

                BigDecimal opening = BigDecimal.ZERO;

                for (PeriodDTO p : prevPeriods) {

                    List<OffsettingAccountHistory> prevHistory =
                            offsettingAccountHistoryRepo.findByCompanyIdAndAccountIdInAndPeriodIdInAndStatus(
                                    cid,
                                    Collections.singletonList(accId),
                                    Collections.singletonList(p.getId()),
                                    Constants.ENTITY_ACTIVE
                            );

                    if (!prevHistory.isEmpty()) {
                        OffsettingAccountHistory h = prevHistory.get(0);
                        BigDecimal closingDebit =
                                Optional.ofNullable(h.getClosingDebitBalance()).orElse(BigDecimal.ZERO);
                        BigDecimal closingCredit =
                                Optional.ofNullable(h.getClosingCreditBalance()).orElse(BigDecimal.ZERO);
                        opening = closingDebit.subtract(closingCredit);
                        break;
                    }
                }

                openingBalanceMap.put(accId, opening);
            }
        }

        /*LẤY PHÁT SINH TRONG KỲ*/
        List<DetailAccountDTO> details =
                offsettingItemRepo.findForReportDetailInAccountV2(
                        cid,
                        fromDate,
                        toDate,
                        accountIds,
                        currencyId
                );

        BigDecimal exchangeRate = BigDecimal.ONE;
        if (details != null && !details.isEmpty() && details.getFirst().getExchangeRate() != null) {
            exchangeRate = details.getFirst().getExchangeRate();
        }

        /* LẤY CHỨNG TỪ GỐC AR/AP (receiptId/paymentId, doctype, vendorId/customerId).
         * KHÔNG dùng GlTransHeader.funcId nữa (không tin cậy, nhiều dòng bị null/không khớp) — thay vào đó
         * join theo TÀI KHOẢN tiền đang báo cáo (accountIds, qua ArTransDetails/ApTransDetails.accountId)
         * và PERIOD trong khoảng fromDate-toDate, rồi match ngược lại từng DetailAccountDTO theo
         * documentNumber (GlTransHeader.documentNumber luôn = ArTransHeader/ApTransHeader.documentNumber
         * gốc — cùng cách match đã dùng ở OffsettingItemRepo#getListReport/getListReportAr). */
        List<PeriodDTO> periodsInRange = erpMdModuleService.getBetweenPeriod(cid, uid, fromDate, toDate);
        List<Long> periodIds = periodsInRange == null ? Collections.emptyList() : periodsInRange.stream()
                .map(PeriodDTO::getId)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());

        Map<String, ArTransHeader> arTransHeaderMap = periodIds.isEmpty()
                ? new HashMap<>()
                : arTransHeaderRepo.findByCompanyIdAndAccountIdInAndPeriodIdIn(cid, Constants.ENTITY_ACTIVE, accountIds, periodIds)
                        .stream().collect(Collectors.toMap(ArTransHeader::getDocumentNumber, Function.identity(), (a, b) -> a));

        Map<String, ApTransHeader> apTransHeaderMap = periodIds.isEmpty()
                ? new HashMap<>()
                : apTransHeaderRepo.findByCompanyIdAndAccountIdInAndPeriodIdIn(cid, Constants.ENTITY_ACTIVE, accountIds, periodIds)
                        .stream().collect(Collectors.toMap(ApTransHeader::getDocumentNumber, Function.identity(), (a, b) -> a));

        /* FALLBACK vendorId/customerId cho các dòng KHÔNG match được AR/AP gốc theo documentNumber ở trên
         * (không có chứng từ AR/AP tương ứng — ví dụ phiếu thu/chi hạch toán trực tiếp trên GL). GlTransHeader
         * đã có sẵn objectId (id khách hàng/nhà cung cấp) và objectCode (LOẠI đối tượng: "VENDOR"/"CUSTOMER",
         * xem ApTransHeaderDTO/ArTransHeaderDTO#toGlTransHeader) nên tra trực tiếp từ đó, không cần qua AR/AP. */
        List<Long> transHeaderIds = details == null ? Collections.emptyList() : details.stream()
                .map(DetailAccountDTO::getTransHeaderId)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());

        Map<Long, GlTransHeader> glTransHeaderMap = transHeaderIds.isEmpty()
                ? Collections.emptyMap()
                : glTransHeaderRepo.findAllByCompanyIdAndStatusAndIdIn(cid, Constants.ENTITY_ACTIVE, transHeaderIds)
                        .stream().collect(Collectors.toMap(GlTransHeader::getId, Function.identity(), (a, b) -> a));

        /*GROUP PHÁT SINH THEO ACCOUNT TIỀN*/
        List<Long> finalAccountIds1 = accountIds;
        Map<Long, List<DetailAccountDTO>> detailByAccount = new HashMap<>();

        for (DetailAccountDTO d : details) {
            boolean sameCash =
                    Objects.equals(d.getDebitAccountId(), d.getCreditAccountId());

            // Case 111 ↔ 111: chỉ add 1 lần
            if (sameCash) {
                if (accountIds.contains(d.getDebitAccountId())) {
                    detailByAccount
                            .computeIfAbsent(d.getDebitAccountId(), k -> new ArrayList<>())
                            .add(d);
                }
                continue;
            }

            // Case bình thường
            if (accountIds.contains(d.getDebitAccountId())) {
                detailByAccount
                        .computeIfAbsent(d.getDebitAccountId(), k -> new ArrayList<>())
                        .add(d);
            }

            if (accountIds.contains(d.getCreditAccountId())) {
                detailByAccount
                        .computeIfAbsent(d.getCreditAccountId(), k -> new ArrayList<>())
                        .add(d);
            }
        }

        /*5. SORT ACCOUNT*/
//        List<Long> sortedAccountIds = detailByAccount.keySet().stream()
//                .sorted(Comparator.comparing(accountCodeMap::get))
//                .toList();
        List<Long> sortedAccountIds = finalAccountIds1;

        /* 6. XỬ LÝ THEO TỪNG ACCOUNT*/
        for (Long accountId : sortedAccountIds) {

            String accountCode = accountCodeMap.get(accountId);

            BigDecimal openingBalance =
                    openingBalanceMap.getOrDefault(accountId, BigDecimal.ZERO);

            BigDecimal runningBalance = openingBalance;
            BigDecimal totalDebit = BigDecimal.ZERO;
            BigDecimal totalCredit = BigDecimal.ZERO;

            boolean isParentAccount = parentAccountIds.contains(accountId);
            // Nếu không có giao dịch chi tiết và không phải parent account thì bỏ qua
            List<DetailAccountDTO> accountDetails =
                    detailByAccount.getOrDefault(accountId, Collections.emptyList());
            if (accountDetails.isEmpty()) {
                continue;
            }
            /* DÒNG SỐ DƯ ĐẦU KỲ */
            CashBookDTO openingRow = new CashBookDTO();
            openingRow.setDescription("Số dư đầu kỳ");
            openingRow.setIsSummary(true);
            openingRow.setAccountCode(accountCode);
            openingRow.setClosingBalance(openingBalance);
            openingRow.setExchangeRate(exchangeRate);
            result.add(openingRow);


            if (isParentAccount && accountDetails.isEmpty()) {
                addTotalRow(result, accountCode, totalDebit, totalCredit, runningBalance, exchangeRate);
                continue;
            }

            accountDetails.sort(Comparator
                    .comparing(DetailAccountDTO::getPostingDate)
                    .thenComparing(DetailAccountDTO::getDocumentNumber));

            for (DetailAccountDTO d : accountDetails) {

                boolean cashOnBothSide =
                        accountId.equals(d.getDebitAccountId()) &&
                                accountId.equals(d.getCreditAccountId());

                BigDecimal amount = d.getLocalAmount() == null
                        ? BigDecimal.ZERO
                        : d.getLocalAmount().abs();

                /* ===== CASE 111 ↔ 111 ===== */
                if (cashOnBothSide) {

                    // THU
                    CashBookDTO r = createBaseRow(accountCode, d);
                    r.setReceiptNumber(d.getDocumentNumber());
                    r.setTransactionDrAmount(amount);
                    r.setTransactionCrAmount(BigDecimal.ZERO);
                    r.setContraAccount(accountCodeMapLocal.getOrDefault(d.getCreditAccountId(), ""));
                    r.setExchangeRate(d.getExchangeRate());
                    applyDocumentInfo(r, d, arTransHeaderMap, apTransHeaderMap, glTransHeaderMap);
                    runningBalance = runningBalance.add(amount);
                    totalDebit = totalDebit.add(amount);
                    r.setClosingBalance(runningBalance);

                    if (passFilter(r, search, voucherType, accountIdOffsetS, d.getCreditAccountId())) {
                        result.add(r);
                    }

                    // CHI
                    CashBookDTO p = createBaseRow(accountCode, d);
                    p.setPaymentNumber(d.getDocumentNumber());
                    p.setTransactionDrAmount(BigDecimal.ZERO);
                    p.setTransactionCrAmount(amount);
                    r.setContraAccount(accountCodeMapLocal.getOrDefault(d.getDebitAccountId(), ""));
                    p.setExchangeRate(d.getExchangeRate());
                    applyDocumentInfo(p, d, arTransHeaderMap, apTransHeaderMap, glTransHeaderMap);

                    runningBalance = runningBalance.subtract(amount);
                    totalCredit = totalCredit.add(amount);
                    p.setClosingBalance(runningBalance);

                    if (passFilter(p, search, voucherType, accountIdOffsetS, d.getDebitAccountId())) {
                        result.add(p);
                    }

                    continue;
                }

                /* ===== CASE BÌNH THƯỜNG ===== */
                boolean isDebitCash = accountId.equals(d.getDebitAccountId());

                CashBookDTO row = createBaseRow(accountCode, d);

                if (isDebitCash) {
                    row.setReceiptNumber(d.getDocumentNumber());
                    row.setTransactionDrAmount(amount);
                    applyDocumentInfo(row, d, arTransHeaderMap, apTransHeaderMap, glTransHeaderMap);

                    runningBalance = runningBalance.add(amount);
                    totalDebit = totalDebit.add(amount);
                } else {
                    row.setPaymentNumber(d.getDocumentNumber());
                    row.setTransactionCrAmount(amount);
                    applyDocumentInfo(row, d, arTransHeaderMap, apTransHeaderMap, glTransHeaderMap);

                    runningBalance = runningBalance.subtract(amount);
                    totalCredit = totalCredit.add(amount);
                }

                row.setClosingBalance(runningBalance);

                Long contraId = isDebitCash
                        ? d.getCreditAccountId()
                        : d.getDebitAccountId();
                row.setExchangeRate(d.getExchangeRate());
                row.setContraAccount(accountCodeMapLocal.getOrDefault(contraId, ""));
                if (passFilter(row, search, voucherType, accountIdOffsetS, contraId)) {
                    result.add(row);
                }
            }

            addTotalRow(result, accountCode, totalDebit, totalCredit, runningBalance, exchangeRate);
        }

        return result;
    }

    private CashBookDTO createBaseRow(String accountCode, DetailAccountDTO d) {
        CashBookDTO row = new CashBookDTO();
        row.setPostingDate(d.getPostingDate());
        row.setDocDate(d.getDocDate());
        row.setDescription(d.getDescription());
        row.setAccountCode(accountCode);
        return row;
    }

    /**
     * Gán receiptId/paymentId, receiptDoctype/paymentDoctype, vendorId/customerId cho dòng sổ quỹ
     * dựa trên chứng từ gốc AR/AP (tra theo documentNumber — xem khối join account+period ở trên).
     * Khớp AR → LUÔN là phiếu thu (receiptNumber/receiptId/receiptDoctype); khớp AP → LUÔN là phiếu
     * chi (paymentNumber/paymentId/paymentDoctype) — quyết định theo LOẠI CHỨNG TỪ GỐC khớp được,
     * KHÔNG theo hướng ghi Nợ/Có của TK tiền (caller set receiptNumber/paymentNumber tạm theo hướng
     * ghi sổ trước khi gọi hàm này; ở đây ghi đè lại cho khớp đúng loại chứng từ gốc nếu tra được,
     * tránh case customerId khớp AR nhưng lại bị điền nhầm vào paymentNumber/paymentId/paymentDoctype
     * — hoặc ngược lại — khi TK tiền ghi sổ ngược hướng thông thường của loại chứng từ đó).
     * Nếu không tra được AR/AP gốc (documentNumber không khớp — ví dụ phiếu thu/chi hạch toán trực
     * tiếp trên GL, không qua AR/AP), fallback lấy vendorId/customerId từ objectId/objectCode có sẵn
     * trên GlTransHeader (objectCode lưu LOẠI đối tượng "VENDOR"/"CUSTOMER", objectId là id khách
     * hàng/nhà cung cấp tương ứng); receiptNumber/paymentNumber giữ nguyên theo hướng ghi sổ (caller
     * đã set), receiptId/paymentId/receiptDoctype/paymentDoctype vẫn để null vì không có chứng từ
     * AR/AP gốc để tham chiếu, thay vào đó trả ra glTransHeaderId (id GlTransHeader gốc) để FE/consumer
     * vẫn có thể tham chiếu lại chứng từ GL.
     */
    private void applyDocumentInfo(CashBookDTO row, DetailAccountDTO d,
                                   Map<String, ArTransHeader> arTransHeaderMap,
                                   Map<String, ApTransHeader> apTransHeaderMap,
                                   Map<Long, GlTransHeader> glTransHeaderMap) {
        String documentNumber = d.getDocumentNumber();

        ArTransHeader ar = documentNumber == null ? null : arTransHeaderMap.get(documentNumber);
        if (ar != null) {
            row.setCustomerId(ar.getCustomerId());
            row.setReceiptNumber(documentNumber);
            row.setReceiptId(ar.getId());
            row.setReceiptDoctype(ar.getArDocType());
            row.setPaymentNumber(null);
            return;
        }

        ApTransHeader ap = documentNumber == null ? null : apTransHeaderMap.get(documentNumber);
        if (ap != null) {
            row.setVendorId(ap.getVendorId());
            row.setPaymentNumber(documentNumber);
            row.setPaymentId(ap.getId());
            row.setPaymentDoctype(ap.getApDocType());
            row.setReceiptNumber(null);
            return;
        }

        applyObjectFallback(row, d, glTransHeaderMap);
    }

    private void applyObjectFallback(CashBookDTO row, DetailAccountDTO d, Map<Long, GlTransHeader> glTransHeaderMap) {
        GlTransHeader glTransHeader = glTransHeaderMap.get(d.getTransHeaderId());
        if (glTransHeader == null) {
            return;
        }

        // Không link được AR/AP -> trả ra glTransHeaderId để vẫn tham chiếu được chứng từ GL gốc
        row.setGlTransHeaderId(glTransHeader.getId());

        Long objectId = glTransHeader.getObjectId();
        if (objectId == null) {
            return;
        }
        String objectType = glTransHeader.getObjectCode();
        if ("VENDOR".equalsIgnoreCase(objectType)) {
            row.setVendorId(objectId);
        } else if ("CUSTOMER".equalsIgnoreCase(objectType)) {
            row.setCustomerId(objectId);
        }
    }

    private boolean passFilter(
            CashBookDTO row,
            String search,
            String voucherType,
            List<Long> accountIdOffsetS,
            Long contraId) {

        if (!accountIdOffsetS.contains(-1L)
                && (contraId == null || !accountIdOffsetS.contains(contraId))) {
            return false;
        }

        if (StringUtils.isNotBlank(search)) {
            String k = search.toLowerCase();
            boolean matched =
                    (row.getDescription() != null && row.getDescription().toLowerCase().contains(k))
                            || (row.getReceiptNumber() != null && row.getReceiptNumber().toLowerCase().contains(k))
                            || (row.getPaymentNumber() != null && row.getPaymentNumber().toLowerCase().contains(k));

            if (!matched) return false;
        }

        if (StringUtils.isNotBlank(voucherType)) {
            if ("RECEIPT".equalsIgnoreCase(voucherType) && row.getReceiptNumber() == null)
                return false;

            if ("PAYMENT".equalsIgnoreCase(voucherType) && row.getPaymentNumber() == null)
                return false;
        }

        return true;
    }

    private void addTotalRow(
            List<CashBookDTO> result,
            String accountCode,
            BigDecimal totalDebit,
            BigDecimal totalCredit,
            BigDecimal runningBalance,
            BigDecimal exchangeRate) {

        CashBookDTO totalRow = new CashBookDTO();
        totalRow.setDescription("Cộng");
        totalRow.setAccountCode(accountCode);
        totalRow.setTransactionDrAmount(totalDebit);
        totalRow.setTransactionCrAmount(totalCredit);
        totalRow.setClosingBalance(runningBalance);
        totalRow.setExchangeRate(exchangeRate);
        totalRow.setIsSummary(true);

        result.add(totalRow);
    }

    public List<AccountBalanceDTO> getDataAccountBalanceByAccounts(
            Long cid,
            String uid,
            Instant fromDate,
            Instant toDate,
            Long sobId,
            List<Long> accountIds
    ) {

        if (CollectionUtils.isEmpty(accountIds)) {
            return Collections.emptyList();
        }

        List<AccountBalanceDTO> result = new ArrayList<>();

        // 1. Lấy account theo IDs
        // nonReport chỉ ẩn TK khỏi danh sách HIỂN THỊ (không add vào result ở bước 5) — KHÔNG lọc khỏi
        // accountIds/details bên dưới, để phát sinh Nợ/Có của các TK khác vẫn tính đủ khi có TK nonReport
        // làm đối ứng (nếu không, TK đối ứng không nonReport sẽ bị thiếu phát sinh, tổng Nợ/Có lệch nhau).
        List<ErpAccountDTO> listAccount = erpMdModuleService
                .listAccountBySobId(cid, uid, sobId)
                .stream()
                .filter(a -> accountIds.contains(a.getId()))
                .filter(a -> a.getNonReport() == null || a.getNonReport() == 0)
                .toList();

        // 2. Lấy period
        PeriodDTO periodDTO = erpMdModuleService.getPeriodByDate(cid, uid, fromDate);

        List<PeriodDTO> listBeforePeriod = erpMdModuleService
                .getBeforePeriod(cid, uid, periodDTO.getId());

        List<Long> beforePeriodIds = listBeforePeriod.stream()
                .map(PeriodDTO::getId)
                .toList();

        // 3. Opening balance
        Map<Long, BigDecimal> mapOpening = new HashMap<>();

        List<AccountHistory> currentPeriod = accountHistoryRepo
                .findByCompanyIdAndAccountIdInAndPeriodIdAndStatus(
                        cid, accountIds, periodDTO.getId(), Constants.ENTITY_ACTIVE
                );

        for (AccountHistory ah : currentPeriod) {
            mapOpening.put(
                    ah.getAccountId(),
                    ah.getPtdCreditBalance().add(ah.getPtdDebitBalance())
            );
        }

        // fallback nếu không có current period
        List<AccountHistory> beforePeriod = accountHistoryRepo
                .findByCompanyIdAndAccountIdInAndPeriodIdInAndStatus(
                        cid, accountIds, beforePeriodIds, Constants.ENTITY_ACTIVE
                );

        Map<Long, List<AccountHistory>> mapBefore = beforePeriod.stream()
                .collect(Collectors.groupingBy(AccountHistory::getAccountId));

        for (Long accId : accountIds) {
            if (!mapOpening.containsKey(accId)) {
                List<AccountHistory> histories = mapBefore.get(accId);
                if (histories != null && !histories.isEmpty()) {
                    histories.sort(Comparator.comparing(AccountHistory::getPeriodId));
                    AccountHistory last = histories.get(histories.size() - 1);
                    mapOpening.put(accId, last.getEndBalance());
                }
            }
        }

        // 4. Transaction trong kỳ
        List<DetailAccountDTO> details = offsettingItemRepo
                .findForReportDetailInAccount(cid, fromDate, toDate, accountIds);

        Map<Long, BigDecimal> mapDr = new HashMap<>();
        Map<Long, BigDecimal> mapCr = new HashMap<>();

        for (DetailAccountDTO d : details) {

            BigDecimal amount = d.getLocalAmount() != null
                    ? d.getLocalAmount().abs()
                    : BigDecimal.ZERO;

            if (accountIds.contains(d.getDebitAccountId())) {
                mapDr.merge(d.getDebitAccountId(), amount, BigDecimal::add);
            }

            if (accountIds.contains(d.getCreditAccountId())) {
                mapCr.merge(d.getCreditAccountId(), amount, BigDecimal::add);
            }
        }

        // 5. Build result
        for (ErpAccountDTO acc : listAccount) {

            Long accId = acc.getId();

            BigDecimal opening = mapOpening.getOrDefault(accId, BigDecimal.ZERO);
            BigDecimal dr = mapDr.getOrDefault(accId, BigDecimal.ZERO);
            BigDecimal cr = mapCr.getOrDefault(accId, BigDecimal.ZERO);

            BigDecimal closing = opening.add(dr).subtract(cr);

            int obType = opening.compareTo(BigDecimal.ZERO) > 0 ? 1 :
                    opening.compareTo(BigDecimal.ZERO) < 0 ? 2 : 0;

            int cbType = closing.compareTo(BigDecimal.ZERO) > 0 ? 1 :
                    closing.compareTo(BigDecimal.ZERO) < 0 ? 2 : 0;

            AccountBalanceDTO dto = new AccountBalanceDTO();
            dto.setAccountId(accId);
            dto.setAccountCode(acc.getAccountCode());
            dto.setAccountName(acc.getAccountName());
            dto.setOpeningBalance(opening);
            dto.setTransactionDrAmount(dr);
            dto.setTransactionCrAmount(cr);
            dto.setClosingBalance(closing);
            dto.setObType(obType);
            dto.setCbType(cbType);

            result.add(dto);
        }

        return result;
    }

    public List<AccountBalanceDTO> getDataAccountBalance(Long cid, String uid, Instant fromDate, Instant toDate, Long sobId, String search, Integer level) {

        var result = new ArrayList<AccountBalanceDTO>();

        // lay danh sach tai khoan theo sob
        var listAccount = erpMdModuleService.listAccountBySobId(cid, uid, sobId);
        var listAccountIds = new ArrayList<Long>();
        for (var account : listAccount) {
            listAccountIds.add(account.getId());
        }
        // id -> accountCode: dung de xac dinh tinh chat tai khoan khi hien thi so du
        Map<Long, String> idToCodeMap = listAccount.stream()
                .filter(a -> a.getId() != null && a.getAccountCode() != null)
                .collect(Collectors.toMap(ErpAccountDTO::getId, ErpAccountDTO::getAccountCode, (a, b) -> a));
        // lay danh sach ky ke toan nam trong khoang [fromDate, toDate], sap theo thu tu thoi gian
        List<Long> periodIds = erpMdModuleService.getBetweenPeriod(cid, uid, fromDate, toDate).stream()
                .sorted(Comparator.comparing(PeriodDTO::getStartDate))
                .map(PeriodDTO::getId)
                .collect(Collectors.toList());

        // so du dau ky / cuoi ky lay tu offsetting_account_history theo danh sach ky [periodIds]
        // hien thi theo tinh chat tai khoan, dong nhat voi TaxObligationReportService
        List<OffsettingAccountBalanceSummaryDTO> balanceSummaries = offsettingHistoryQueryService
                .getBalanceByPeriodRange(cid, uid, listAccountIds, periodIds);

        Map<Long, BigDecimal> openingBalanceMap = balanceSummaries.stream()
                .collect(Collectors.toMap(
                        OffsettingAccountBalanceSummaryDTO::getAccountId,
                        b -> displayBalance(
                                resolveNature(b.getAccountId(), idToCodeMap),
                                b.getOpeningDebitBalance(), b.getOpeningCreditBalance()),
                        (a, b) -> a));

        Map<Long, BigDecimal> closingBalanceMap = balanceSummaries.stream()
                .collect(Collectors.toMap(
                        OffsettingAccountBalanceSummaryDTO::getAccountId,
                        b -> displayBalance(
                                resolveNature(b.getAccountId(), idToCodeMap),
                                b.getClosingDebitBalance(), b.getClosingCreditBalance()),
                        (a, b) -> a));

        List<DetailAccountDTO> detailAccountDTOS = offsettingItemRepo.findForReportDetailInAccount(cid, fromDate, toDate, listAccountIds);

        List<Long> funcIds = detailAccountDTOS.stream().map(DetailAccountDTO::getFuncId).collect(Collectors.toList());

        List<ArTransHeader> arTransHeaders = arTransHeaderRepo.findAllByCompanyIdAndStatusAndIdIn(cid, Constants.ENTITY_ACTIVE, funcIds);
        Map<Long, ArTransHeader> arTransHeaderMap = arTransHeaders.stream().collect(Collectors.toMap(ArTransHeader::getId, Function.identity()));

        List<ApTransHeader> apTransHeaders = apTransHeaderRepo.findAllByCompanyIdAndStatusAndIdIn(cid, Constants.ENTITY_ACTIVE, funcIds);
        Map<Long, ApTransHeader> apTransHeaderMap = apTransHeaders.stream().collect(Collectors.toMap(ApTransHeader::getId, Function.identity()));

        List<Long> referenceIds = new ArrayList<>();

        for (DetailAccountDTO detailAccountDTO : detailAccountDTOS) {
            referenceIds.add(detailAccountDTO.getReferenceCreditId());
            referenceIds.add(detailAccountDTO.getReferenceDebitId());
        }

        List<ArTransDetails> arTransDetails = arTransDetailsRepo.findAllByCompanyIdAndIdInAndStatus(cid, referenceIds, Constants.STATUS_ACTIVE);
        Map<Long, ArTransDetails> arTransDetailsMap = arTransDetails.stream().collect(Collectors.toMap(ArTransDetails::getId, Function.identity()));

        List<ApTransDetails> apTransDetails = apTransDetailsRepo.findAllByCompanyIdAndIdInAndStatus(cid, referenceIds, Constants.STATUS_ACTIVE);
        Map<Long, ApTransDetails> apTransDetailsMap = apTransDetails.stream().collect(Collectors.toMap(ApTransDetails::getId, Function.identity()));

        var glTransHeaderIds = detailAccountDTOS.stream().map(o -> o.getTransHeaderId()).collect(Collectors.toList());
        List<GlTransHeader> glTransHeaders = glTransHeaderRepo.findByIdInAndCancelStatusInAndStatus(glTransHeaderIds, new ArrayList<Integer>(Arrays.asList(Constants.CANCEL_STATUS_NORMAL, Constants.CANCEL_STATUS_ADJUSTED)), Constants.STATUS_ACTIVE);

        detailAccountDTOS = detailAccountDTOS.stream().filter(o -> glTransHeaders.stream().filter(x -> x.getId().equals(o.getTransHeaderId())).collect(Collectors.toList()).size() > 0).collect(Collectors.toList());
        for (var account : listAccount) {
            var accountBalanceDTO = new AccountBalanceDTO();

            List<DetailAccountDTO> detailAccountDTOList = detailAccountDTOS
                    .stream()
                    .filter(d -> d.getDebitAccountId().equals(account.getId()) || d.getCreditAccountId().equals(account.getId()))
                    .collect(Collectors.toList());

            BigDecimal transactionDrAmount = BigDecimal.ZERO;
            BigDecimal transactionCrAmount = BigDecimal.ZERO;
            BigDecimal openingBalance = BigDecimal.ZERO;
            var obType = 0;
            var cbType = 0;

            for (DetailAccountDTO detailAccountDTO : detailAccountDTOList) {

                if (detailAccountDTO.getFuncId() != null) {
                    if (arTransHeaderMap.containsKey(detailAccountDTO.getFuncId())) {
                        if (!arTransHeaderMap.get(detailAccountDTO.getFuncId()).getCancelStatus().equals(Constants.CANCEL_STATUS_NORMAL)) {
                            continue;
                        }
                    } else if (apTransHeaderMap.containsKey(detailAccountDTO.getFuncId())) {
                        if (!apTransHeaderMap.get(detailAccountDTO.getFuncId()).getCancelStatus().equals(Constants.CANCEL_STATUS_NORMAL)) {
                            continue;
                        }
                    }
                }

                if (account.getReconAccountType() == null || (account.getReconAccountType() != null && account.getReconAccountType().equals(Constants.RECON_ACCOUNT_TYPE.asset.v()))) {
                    if (detailAccountDTO.getDebitAccountId().equals(account.getId())) {
                        transactionDrAmount = getAmount(transactionDrAmount, detailAccountDTO);
                    }
                    if (detailAccountDTO.getCreditAccountId().equals(account.getId())) {
                        transactionCrAmount = getAmount(transactionCrAmount, detailAccountDTO);
                    }
                } else if (account.getReconAccountType() != null && account.getReconAccountType().equals(Constants.RECON_ACCOUNT_TYPE.customer.v())) {
                    if (detailAccountDTO.getDebitAccountId().equals(account.getId()) && !detailAccountDTO.getCreditAccountId().equals(account.getId())) {
                        transactionDrAmount = getAmount(transactionDrAmount, detailAccountDTO);
                    } else if (detailAccountDTO.getCreditAccountId().equals(account.getId()) && !detailAccountDTO.getDebitAccountId().equals(account.getId())) {
                        transactionCrAmount = getAmount(transactionCrAmount, detailAccountDTO);
                    } else {
                        if (arTransDetailsMap.containsKey(detailAccountDTO.getReferenceCreditId()) && arTransDetailsMap.containsKey(detailAccountDTO.getReferenceDebitId())) {
                            ArTransDetails arTransDetailCredit = arTransDetailsMap.get(detailAccountDTO.getReferenceCreditId());

                            ArTransDetails arTransDetailDebit = arTransDetailsMap.get(detailAccountDTO.getReferenceDebitId());

                            if (arTransDetailCredit.getCustomerId() != null &&
                                    arTransDetailDebit.getCustomerId() != null &&
                                    !arTransDetailCredit.getCustomerId().equals(arTransDetailDebit.getCustomerId())) {
                                if (detailAccountDTO.getPostingType().equals(Constants.TRANSACTION_POSTING_TYPE.common.v()) || detailAccountDTO.getPostingType().equals(Constants.TRANSACTION_POSTING_TYPE.invert.v())) {
                                    transactionCrAmount = transactionCrAmount.add(detailAccountDTO.getLocalAmount().abs());
                                    transactionDrAmount = transactionDrAmount.add(detailAccountDTO.getLocalAmount().abs());
                                } else if (detailAccountDTO.getPostingType().equals(Constants.TRANSACTION_POSTING_TYPE.negative.v())) {
                                    transactionCrAmount = transactionCrAmount.subtract(detailAccountDTO.getLocalAmount().abs());
                                    transactionDrAmount = transactionDrAmount.subtract(detailAccountDTO.getLocalAmount().abs());
                                }
                            }
                        }
                    }
                } else if (account.getReconAccountType() != null && account.getReconAccountType().equals(Constants.RECON_ACCOUNT_TYPE.vendor.v())) {
                    if (detailAccountDTO.getDebitAccountId().equals(account.getId()) && !detailAccountDTO.getCreditAccountId().equals(account.getId())) {
                        transactionDrAmount = getAmount(transactionDrAmount, detailAccountDTO);
                    } else if (detailAccountDTO.getCreditAccountId().equals(account.getId()) && !detailAccountDTO.getDebitAccountId().equals(account.getId())) {
                        transactionCrAmount = getAmount(transactionCrAmount, detailAccountDTO);
                    } else {
                        if (apTransDetailsMap.containsKey(detailAccountDTO.getReferenceCreditId()) && apTransDetailsMap.containsKey(detailAccountDTO.getReferenceDebitId())) {
                            ApTransDetails apTransDetailCredit = apTransDetailsMap.get(detailAccountDTO.getReferenceCreditId());
                            ApTransDetails apTransDetailDebit = apTransDetailsMap.get(detailAccountDTO.getReferenceDebitId());

                            if (apTransDetailCredit.getVendorId() != null &&
                                    apTransDetailDebit.getVendorId() != null &&
                                    !apTransDetailCredit.getVendorId().equals(apTransDetailDebit.getVendorId())) {
                                if (detailAccountDTO.getPostingType().equals(Constants.TRANSACTION_POSTING_TYPE.common.v()) || detailAccountDTO.getPostingType().equals(Constants.TRANSACTION_POSTING_TYPE.invert.v())) {
                                    transactionCrAmount = transactionCrAmount.add(detailAccountDTO.getLocalAmount().abs());
                                    transactionDrAmount = transactionDrAmount.add(detailAccountDTO.getLocalAmount().abs());
                                } else if (detailAccountDTO.getPostingType().equals(Constants.TRANSACTION_POSTING_TYPE.negative.v())) {
                                    transactionCrAmount = transactionCrAmount.subtract(detailAccountDTO.getLocalAmount().abs());
                                    transactionDrAmount = transactionDrAmount.subtract(detailAccountDTO.getLocalAmount().abs());
                                }
                            }
                        }
                    }
                }
            }

//            for (var transaction : transactionAmount) {
//                if (transaction.get("accountId").equals(account.getId())) {
//                    transactionDrAmount = BigDecimal.valueOf(Double.parseDouble(transaction.get("transactionDrAmount").toString()));
//                    transactionCrAmount = BigDecimal.valueOf(Double.parseDouble(transaction.get("transactionCrAmount").toString()));
//                }
//            }

            char nature = resolveNature(account.getId(), idToCodeMap);

            openingBalance = openingBalanceMap.getOrDefault(account.getId(), BigDecimal.ZERO);
            if (openingBalance.compareTo(BigDecimal.ZERO) > 0) {
                obType = 1;
            } else if (openingBalance.compareTo(BigDecimal.ZERO) < 0) {
                obType = 2;
            }
            //du cuoi ky: lay truc tiep tu offsetting_account_history (theo tinh chat tai khoan)
            BigDecimal closingBalance = closingBalanceMap.getOrDefault(account.getId(), BigDecimal.ZERO);
            //no/co cuoi ky
            if (closingBalance.compareTo(BigDecimal.ZERO) > 0) {
                cbType = 1;
            } else if (closingBalance.compareTo(BigDecimal.ZERO) < 0) {
                cbType = 2;
            }
            accountBalanceDTO.setAccountId(account.getId());
            accountBalanceDTO.setAccountCode(account.getAccountCode());
            accountBalanceDTO.setAccountName(account.getAccountName());
            accountBalanceDTO.setOpeningBalance(openingBalance);
            accountBalanceDTO.setTransactionDrAmount(transactionDrAmount);
            accountBalanceDTO.setTransactionCrAmount(transactionCrAmount);
            accountBalanceDTO.setClosingBalance(closingBalance);
            accountBalanceDTO.setObType(obType);
            accountBalanceDTO.setCbType(cbType);
            result.add(accountBalanceDTO);
        }

        if (search != null && !search.isEmpty()) {
            String searchLower = search.toLowerCase();
            result = (ArrayList<AccountBalanceDTO>) result.stream()
                    .filter(dto -> dto.getAccountCode().toLowerCase().contains(searchLower)
                            || dto.getAccountName().toLowerCase().contains(searchLower))
                    .collect(Collectors.toList());
        }
        if (level != null) {

            // listAccount may be contains account null level?
            Map<Long, AccountBalanceDTO> amountMap = new HashMap<>();
            int maxLevel = listAccount.stream()
                    .filter(Objects::nonNull)
                    .map(ErpAccountDTO::getLevel)
                    .filter(Objects::nonNull)
                    .mapToInt(Integer::intValue)
                    .max()
                    .orElse(0);
            for (ErpAccountDTO acc : listAccount) {

                var vals = result.stream()
                        .filter(o -> o.getAccountId().equals(acc.getId()))
                        .findFirst()
                        .orElse(null);

                BigDecimal transactionDrAmount = vals != null ? vals.getTransactionDrAmount() : BigDecimal.ZERO;
                BigDecimal transactionCrAmount = vals != null ? vals.getTransactionCrAmount() : BigDecimal.ZERO;
                BigDecimal openingBalance = vals != null ? vals.getOpeningBalance() : BigDecimal.ZERO;
                BigDecimal closingBalance = vals != null ? vals.getClosingBalance() : BigDecimal.ZERO;

                int obType = 0;
                if (openingBalance.compareTo(BigDecimal.ZERO) > 0) {
                    obType = 1;
                } else if (openingBalance.compareTo(BigDecimal.ZERO) < 0) {
                    obType = 2;
                }

                int cbType = 0;
                if (closingBalance.compareTo(BigDecimal.ZERO) > 0) {
                    cbType = 1;
                } else if (closingBalance.compareTo(BigDecimal.ZERO) < 0) {
                    cbType = 2;
                }

                AccountBalanceDTO accountBalanceDTO = new AccountBalanceDTO();
                accountBalanceDTO.setAccountId(acc.getId());
                accountBalanceDTO.setParentId(acc.getParentId());
                accountBalanceDTO.setLevel(acc.getLevel());
                accountBalanceDTO.setAccountCode(acc.getAccountCode());
                accountBalanceDTO.setAccountName(acc.getAccountName());
                accountBalanceDTO.setOpeningBalance(openingBalance);
                accountBalanceDTO.setTransactionDrAmount(transactionDrAmount);
                accountBalanceDTO.setTransactionCrAmount(transactionCrAmount);
                accountBalanceDTO.setClosingBalance(closingBalance);
                accountBalanceDTO.setObType(obType);
                accountBalanceDTO.setCbType(cbType);

                amountMap.put(acc.getId(), accountBalanceDTO);
            }

            for (int i = maxLevel; i > 1; i--) {

                int checkLevel = i;

                var accLevels = listAccount.stream()
                        .filter(o -> o != null && o.getLevel() != null && o.getLevel() == checkLevel)
                        .toList();

                for (ErpAccountDTO acc : accLevels) {

                    AccountBalanceDTO child = amountMap.get(acc.getId());
                    AccountBalanceDTO parent = amountMap.get(acc.getParentId());

                    if (parent == null || child == null) {
                        continue;
                    }

                    parent.setOpeningBalance(
                            parent.getOpeningBalance().add(child.getOpeningBalance())
                    );
                    parent.setTransactionDrAmount(
                            parent.getTransactionDrAmount().add(child.getTransactionDrAmount())
                    );
                    parent.setTransactionCrAmount(
                            parent.getTransactionCrAmount().add(child.getTransactionCrAmount())
                    );

                    // Tính lại loại dư đầu kỳ
                    int obType = 0;
                    if (parent.getOpeningBalance().compareTo(BigDecimal.ZERO) > 0) {
                        obType = 1;
                    } else if (parent.getOpeningBalance().compareTo(BigDecimal.ZERO) < 0) {
                        obType = 2;
                    }
                    BigDecimal closingBalance =
                            parent.getClosingBalance().add(child.getClosingBalance());

                    // Tính lại loại dư cuối kỳ
                    int cbType = 0;
                    if (closingBalance.compareTo(BigDecimal.ZERO) > 0) {
                        cbType = 1;
                    } else if (closingBalance.compareTo(BigDecimal.ZERO) < 0) {
                        cbType = 2;
                    }


                    parent.setClosingBalance(closingBalance);
                    parent.setObType(obType);
                    parent.setCbType(cbType);
                }
            }

            return amountMap.values().stream()
                    .filter(o -> o.getLevel() == null || o.getLevel() <= level)
                    .collect(Collectors.toList());
        }


        return result;
    }

    /**
     * Tinh so du hien thi theo tinh chat goc cua tai khoan - dong nhat voi TaxObligationReportService.
     * Nhom No (1,2,6,8): debit - credit  -> duong = du No, am = du Co.
     * Nhom Co (3,4,5,7): credit - debit  -> duong = du Co, am = du No.
     */
    private BigDecimal displayBalance(char nature, BigDecimal debit, BigDecimal credit) {
        BigDecimal d = debit != null ? debit : BigDecimal.ZERO;
        BigDecimal c = credit != null ? credit : BigDecimal.ZERO;
        return switch (nature) {
            case '1', '2', '6', '8' -> d.subtract(c);
            default -> c.subtract(d); // 3,4,5,7 va fallback
        };
    }

    /** Lay ky tu dau cua so hieu tai khoan de xac dinh tinh chat goc. */
    private char resolveNature(Long accountId, Map<Long, String> idToCodeMap) {
        String code = idToCodeMap.get(accountId);
        return (code != null && !code.isEmpty()) ? code.charAt(0) : '3'; // fallback: Co
    }

    /**
     * Quy doi gia tri displayBalance ve obType/cbType (0 = khong co so du, 1 = du No, 2 = du Co).
     * Nhom No (1,2,6,8): displayBalance duong -> du No (1), am -> du Co (2).
     * Nhom Co (3,4,5,7) va fallback: displayBalance duong -> du Co (2), am -> du No (1).
     */
    private int resolveBalanceType(char nature, BigDecimal value) {
        int cmp = value.compareTo(BigDecimal.ZERO);
        if (cmp == 0) {
            return 0;
        }
        boolean debitNature = nature == '1' || nature == '2' || nature == '6' || nature == '8';
        if (debitNature) {
            return cmp > 0 ? 1 : 2;
        }
        return cmp > 0 ? 2 : 1;
    }

    private BigDecimal getAmount(BigDecimal amount, DetailAccountDTO detailAccountDTO) {
        if (detailAccountDTO.getPostingType().equals(Constants.TRANSACTION_POSTING_TYPE.common.v()) || detailAccountDTO.getPostingType().equals(Constants.TRANSACTION_POSTING_TYPE.invert.v())) {
            amount = amount.add(detailAccountDTO.getLocalAmount().abs());
        } else if (detailAccountDTO.getPostingType().equals(Constants.TRANSACTION_POSTING_TYPE.negative.v())) {
            amount = amount.subtract(detailAccountDTO.getLocalAmount().abs());
        }
        return amount;
    }

    private AccountHistory getAccountHistoryInBeforePeriod(Long accountId, Long cid,
                                                           List<PeriodDTO> listBeforePeriod) {
        AccountHistory accountHistory = null;
        for (PeriodDTO periodDTO : listBeforePeriod) {
            accountHistory = accountHistoryRepo.getAccountHistoryByIdAndPeriodId(cid, accountId, periodDTO.getId());
            if (accountHistory != null) {
                break;
            }
        }
        return accountHistory;
    }

    private static final SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy/MM/dd");

    public Object ExportAccountBalance(Long cid, String uid, Instant fromDate, Instant toDate, Long sobId, String search, MultipartFile file, String type, Integer level) throws Exception {
        var result = getDataAccountBalance(cid, uid, fromDate, toDate, sobId, search, level);
        result.sort((a1, a2) -> a1.getAccountCode().compareTo(a2.getAccountCode()));

        Map<String, Object> listDataFieldsTemplate = new HashMap<>();
        List<Map<String, Object>> resultMapList = result.stream()
                .map(dto -> {
                    Map<String, Object> map = new HashMap<>();
                    map.put("accountCode", dto.getAccountCode());
                    map.put("accountName", dto.getAccountName());
                    map.put("transactionDrAmount", formatAmount(dto.getTransactionDrAmount().abs()));
                    map.put("transactionCrAmount", formatAmount(dto.getTransactionCrAmount().abs()));

                    if (dto.getObType() == 0) {
                        map.put("colum1", 0);
                        map.put("colum2", 0);
                    }
                    if (dto.getObType() == 1) {
                        map.put("colum1", formatAmount(dto.getOpeningBalance().abs()));
                        map.put("colum2", 0);
                    }
                    if (dto.getObType() == 2) {
                        map.put("colum2", formatAmount(dto.getOpeningBalance().abs()));
                        map.put("colum1", 0);
                    }
                    if (dto.getCbType() == 0) {
                        map.put("colum5", 0);
                        map.put("colum6", 0);
                    }
                    if (dto.getCbType() == 1) {
                        map.put("colum5", formatAmount(dto.getClosingBalance().abs()));
                        map.put("colum6", 0);
                    }
                    if (dto.getCbType() == 2) {
                        map.put("colum6", formatAmount(dto.getClosingBalance().abs()));
                        map.put("colum5", 0);
                    }

                    return map;
                })
                .collect(Collectors.toList());

        listDataFieldsTemplate.put("fromDate", fromDate);
        listDataFieldsTemplate.put("toDate", toDate);

        return AccountBalanceExport(cid, uid, file, resultMapList, listDataFieldsTemplate, type);

    }


    public ResponseEntity AccountBalanceExport(Long cid, String uid, MultipartFile file, List<Map<String, Object>> resultMapList, Map<String, Object> listDataFieldsTemplate, String type) throws Exception {
        InputStream inputStream = null;
        if (file != null) {
            try {
                inputStream = file.getInputStream();
            } catch (Exception ex) {
                System.out.println(ex);
            }
        }

        if (inputStream != null) {
            Workbook workbook = new XSSFWorkbook(inputStream);
            Sheet sheet = workbook.getSheetAt(0); // Lấy sheet đầu tiên, bạn có thể thay đổi nếu cần
            for (Row row : sheet) {
                for (Cell cell : row) {
                    if (cell.getCellType() == CellType.STRING) {
                        String cellValue = cell.getStringCellValue();
                        for (Map.Entry<String, Object> entry : listDataFieldsTemplate.entrySet()) {
                            String placeholder = "${" + entry.getKey() + "}";
                            if (cellValue.contains(placeholder)) {
                                cellValue = cellValue.replace(placeholder, entry.getValue().toString());
                            }
                        }
                        cell.setCellValue(cellValue);
                    }
                }
            }

            // Ghi workbook đã cập nhật vào một ByteArrayOutputStream
            ByteArrayOutputStream updatedInputStream = new ByteArrayOutputStream();
            workbook.write(updatedInputStream);
            workbook.close();
            inputStream.close();

            // Đổi inputStream thành updatedInputStream
            inputStream = new ByteArrayInputStream(updatedInputStream.toByteArray());
        }

        List<Map<String, Object>> listResult = resultMapList;
        //tao format ListExcelSheet
        ExcelSheet excelSheet = new ExcelSheet();
        //ten trung voi ten sheet trong template hoac de trong
        excelSheet.setName("Sheet1");
        excelSheet.setCode("Sheet1");
        //tao style cho sheet
        Map<String, Object> styleExcelSheet = new HashMap<>();
        Map<String, Object> paperSetup = new HashMap<>();
        paperSetup.put("orientation", PageOrientationType.LANDSCAPE);
        styleExcelSheet.put("paperSetup", paperSetup);
        excelSheet.setStyle(styleExcelSheet);
        // tao cac cot
        // cai nay tu tao kieu gi ra List<ExcelColumn> tuong ung voi cac cot trong file excel
        List<ExcelHeader> listHeader = new LinkedList<>();

        //custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(com.xdp.document.utils.Constants.ALIGN_KEY, com.xdp.document.utils.Constants.ALIGN_LEFT_KEY);
        //custom style align giua
        Map<String, Object> styleAlignCenter = new HashMap<>();
        styleAlignCenter.put(com.xdp.document.utils.Constants.ALIGN_KEY, com.xdp.document.utils.Constants.ALIGN_CENTER_KEY);

        listHeader.add(new ExcelHeader("accountCode", ConstantsAccounting.getLocalisedText("account-code")));
        listHeader.add(new ExcelHeader("accountName", ConstantsAccounting.getLocalisedText("account-name")));

        ExcelHeader cellDocument1 = new ExcelHeader("openingBalance", ConstantsAccounting.getLocalisedText("opening-balance"), styleAlignLeft);
        cellDocument1.setChildren(List.of(new ExcelHeader("colum1", ConstantsAccounting.getLocalisedText("debit"), styleAlignLeft),
                new ExcelHeader("colum2", ConstantsAccounting.getLocalisedText("credit"), styleAlignLeft)));
        listHeader.add(cellDocument1);

        ExcelHeader cellDocument2 = new ExcelHeader("inBalance", ConstantsAccounting.getLocalisedText("in-balance"), styleAlignLeft);
        cellDocument2.setChildren(List.of(new ExcelHeader("transactionDrAmount", ConstantsAccounting.getLocalisedText("debit"), styleAlignLeft),
                new ExcelHeader("transactionCrAmount", ConstantsAccounting.getLocalisedText("credit"), styleAlignLeft)));
        listHeader.add(cellDocument2);

        ExcelHeader cellDocument3 = new ExcelHeader("closingBalance", ConstantsAccounting.getLocalisedText("closing-balance"), styleAlignLeft);
        cellDocument3.setChildren(List.of(new ExcelHeader("colum5", ConstantsAccounting.getLocalisedText("debit"), styleAlignLeft),
                new ExcelHeader("colum6", ConstantsAccounting.getLocalisedText("credit"), styleAlignLeft)));
        listHeader.add(cellDocument3);


        excelSheet.setHeaders(listHeader);
        excelSheet.setBody(listResult.stream().map(r -> {
            ExcelRow row = new ExcelRow();
            row.setData(r);
            return row;
        }).collect(Collectors.toList()));
        List<ExcelSheet> excelSheets = List.of(excelSheet);
        //goi ham xu ly export
        ExcelAccountingProcessor processor = new ExcelAccountingProcessor();
        ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();

        if (type.trim().equals("pdf")) {
            processor.createTemplateToPdf(inputStream, excelSheets, byteArrayOutputStream);
        } else if (type.trim().equals("excel")) {
            processor.createTemplate(inputStream, excelSheets, byteArrayOutputStream, SaveFormat.XLSX);
        } else {
            throw new BusinessException(Constants.ValidationCode.type_not_found);
        }
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        if (type.trim().equals("pdf")) {
            headers.setContentDispositionFormData("attachment", "example.pdf");
        } else if (type.trim().equals("excel")) {
            headers.setContentDispositionFormData("attachment", "example.xlsx");
        }
        return new ResponseEntity<>(byteArrayOutputStream.toByteArray(), headers, HttpStatus.OK);
    }

    private String formatAmount(BigDecimal amount) {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols();
        symbols.setGroupingSeparator(',');
        symbols.setDecimalSeparator('.');

        String pattern = "#,##0";
        DecimalFormat decimalFormat = new DecimalFormat(pattern, symbols);

        String result = decimalFormat.format(amount);
        return result;
    }

}
