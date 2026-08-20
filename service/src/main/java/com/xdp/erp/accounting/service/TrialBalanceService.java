package com.xdp.erp.accounting.service;

import com.aspose.cells.PageOrientationType;
import com.aspose.cells.SaveFormat;
import com.xdp.erp.accounting.dto.ProfitLossReportDTO;
import com.xdp.erp.accounting.dto.reportDetailAccount.DetailAccountDTO;
import com.xdp.erp.accounting.dto.trialBalance.AccountTrialBalanceDTO;
import com.xdp.erp.accounting.dto.trialBalance.TrialBalanceDTO;
import com.xdp.erp.accounting.model.*;
import com.xdp.erp.accounting.process.ExcelAccountingProcessor;
import com.xdp.erp.accounting.process.ExcelHeader;
import com.xdp.erp.accounting.process.ExcelRow;
import com.xdp.erp.accounting.process.ExcelSheet;
import com.xdp.erp.accounting.repo.*;
import com.xdp.erp.accounting.request.ProfitLossRequest;
import com.xdp.erp.accounting.request.ToolAllocationReportRequest;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.erp.accounting.utils.ConstantsAccounting;
import com.xdp.erp.accounting.utils.DateTimeUtils;
import com.xdp.erp.accounting.utils.ENumberUtils;
import com.xdp.erp.accounting.utils.GlSignedAmountResolver;
import com.xdp.md.sdk.dto.erp.*;
import com.xdp.lib.exceptions.BusinessException;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections.CollectionUtils;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.Instant;
import java.util.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
@Slf4j
public class TrialBalanceService {

    private final AccountHistoryRepo accountHistoryRepo;

    private final OffsettingAccountHistoryRepo offsettingAccountHistoryRepo;

    private final ErpMdModuleService erpMdModuleService;

    private final OffsettingItemRepo offsettingDetailRepo;

    private final ArTransDetailsRepo arTransDetailsRepo;

    private final ApTransDetailsRepo apTransDetailsRepo;

    private final GlTransDetailsRepo glTransDetailsRepo;

    private final ArTransHeaderRepo arTransHeaderRepo;

    private final ApTransHeaderRepo apTransHeaderRepo;

    private final GlTransHeaderRepo glTransHeaderRepo;

    private final AccountBalanceService accountBalanceService;

    private final AssetAccountingService assetAccountingService;

    public TrialBalanceService(AccountHistoryRepo accountHistoryRepo, OffsettingAccountHistoryRepo offsettingAccountHistoryRepo, ErpMdModuleService erpMdModuleService, OffsettingItemRepo offsettingDetailRepo, ArTransDetailsRepo arTransDetailsRepo, ApTransDetailsRepo apTransDetailsRepo, GlTransDetailsRepo glTransDetailsRepo, ArTransHeaderRepo arTransHeaderRepo, ApTransHeaderRepo apTransHeaderRepo, GlTransHeaderRepo glTransHeaderRepo, AccountBalanceService accountBalanceService, AssetAccountingService assetAccountingService) {
        this.accountHistoryRepo = accountHistoryRepo;
        this.offsettingAccountHistoryRepo = offsettingAccountHistoryRepo;
        this.erpMdModuleService = erpMdModuleService;
        this.offsettingDetailRepo = offsettingDetailRepo;
        this.arTransDetailsRepo = arTransDetailsRepo;
        this.apTransDetailsRepo = apTransDetailsRepo;
        this.glTransDetailsRepo = glTransDetailsRepo;
        this.arTransHeaderRepo = arTransHeaderRepo;
        this.apTransHeaderRepo = apTransHeaderRepo;
        this.glTransHeaderRepo = glTransHeaderRepo;
        this.accountBalanceService = accountBalanceService;
        this.assetAccountingService = assetAccountingService;
    }

    public List<Map<String, Object>> reconcileToolAllocationWithLedger(Long cid, String uid, ToolAllocationReportRequest request) {

        Instant fromDate = DateTimeUtils.convertStringToDate(request.getFromDate(), "yyyy/MM/dd");
        Instant toDate = DateTimeUtils.convertStringToDate(request.getToDate(), "yyyy/MM/dd");

        // 1. Lấy tài khoản 242
        List<ErpAccountDTO> listAccount = new ArrayList<>();
        if (request.getAssetType() == 2) {
            listAccount = erpMdModuleService
                    .listAccountBySobId(cid, uid, request.getSobId())
                    .stream()
                    .filter(o -> o.getAccountCode() != null && o.getAccountCode().startsWith("242"))
                    .toList();
        } else {
            listAccount = erpMdModuleService
                    .listAccountBySobId(cid, uid, request.getSobId())
                    .stream()
                    .filter(o -> o.getAccountCode() != null && o.getAccountCode().startsWith("211"))
                    .toList();
        }

        if (ObjectUtils.isEmpty(listAccount)) {
            return new ArrayList<>();
        }

        Map<Long, String> mapAccountIdToCode = listAccount.stream()
                .collect(Collectors.toMap(ErpAccountDTO::getId, ErpAccountDTO::getAccountCode));

        // 2. Lấy dữ liệu bảng phân bổ
        List<Map<String, Object>> allocationData = assetAccountingService.toolAllocationReport(cid, uid, request);

        // GROUP allocation theo account
        Map<String, Map<String, BigDecimal>> mapAllocation = new HashMap<>();

        for (Map<String, Object> row : allocationData) {

            if (row.get("code") == null) continue; // bỏ dòng total

            Long accountId = row.get("valueAccount") != null
                    ? Long.valueOf(row.get("valueAccount").toString())
                    : null;

            if (accountId == null) continue;

            String accountCode = mapAccountIdToCode.get(accountId);
            if (accountCode == null || (!accountCode.startsWith("242") && request.getAssetType() == 2) || (!accountCode.startsWith("211") && request.getAssetType() == 1)) continue;
            BigDecimal begin = (BigDecimal) row.getOrDefault("beginingValue", BigDecimal.ZERO);
            BigDecimal inMonths = (BigDecimal) row.getOrDefault("totalValueInMonths", BigDecimal.ZERO);
            BigDecimal residual = (BigDecimal) row.getOrDefault("residualValue", BigDecimal.ZERO);

            Map<String, BigDecimal> acc = mapAllocation.computeIfAbsent(accountCode, k -> {
                Map<String, BigDecimal> m = new HashMap<>();
                m.put("begin", BigDecimal.ZERO);
                m.put("credit", BigDecimal.ZERO);
                m.put("end", BigDecimal.ZERO);
                return m;
            });

            acc.put("begin", acc.get("begin").add(begin));
            acc.put("credit", acc.get("credit").add(inMonths));
            acc.put("end", acc.get("end").add(residual));
        }

        // 3. Lấy sổ sách từ getDataAccountBalance
        List<AccountTrialBalanceDTO> glData = reportTrialBalanceByDate(
                cid,
                uid,
                fromDate,
                toDate,
                request.getSobId(),
                listAccount.stream().map(ErpAccountDTO::getId).toList()
        );

        Map<String, AccountTrialBalanceDTO> mapGL = glData.stream()
                .collect(Collectors.toMap(
                        AccountTrialBalanceDTO::getAccountCode,
                        Function.identity(),
                        (a, b) -> a
                ));
        // 4. Build report
        List<Map<String, Object>> rows = new ArrayList<>();

        for (ErpAccountDTO acc : listAccount) {

            String accountCode = acc.getAccountCode();
            String accountName = acc.getAccountName();

            Map<String, BigDecimal> allocation =
                    mapAllocation.getOrDefault(accountCode, new HashMap<>());

            BigDecimal allocBegin = allocation.getOrDefault("begin", BigDecimal.ZERO);
            BigDecimal allocCredit = allocation.getOrDefault("credit", BigDecimal.ZERO);
            BigDecimal allocEnd = allocation.getOrDefault("end", BigDecimal.ZERO);

            AccountTrialBalanceDTO gl = mapGL.get(accountCode);

            BigDecimal glBegin = BigDecimal.ZERO;
            BigDecimal glDebit = BigDecimal.ZERO;
            BigDecimal glCredit = BigDecimal.ZERO;
            BigDecimal glEnd = BigDecimal.ZERO;

            if (gl != null) {
                glBegin = gl.getPtdDebitAmount().subtract(gl.getPtdCreditAmount());
                glDebit = gl.getDebitAmount();
                glCredit = gl.getCreditAmount();
                glEnd = gl.getEndDebitAmount().subtract(gl.getEndCreditAmount());
            }

            Map<String, Object> row = new LinkedHashMap<>();

            row.put("accountCode", accountCode);
            row.put("accountName", accountName);

            // ===== ĐẦU KỲ =====
            row.put("allocationBegin", allocBegin);
            row.put("glBegin", glBegin);
            row.put("diffBegin", allocBegin.subtract(glBegin));

            // ===== PHÁT SINH NỢ =====
            row.put("allocationDebit", BigDecimal.ZERO);
            row.put("glDebit", glDebit);
            row.put("diffDebit", BigDecimal.ZERO.subtract(glDebit));

            // ===== PHÁT SINH CÓ =====
            row.put("allocationCredit", allocCredit);
            row.put("glCredit", glCredit);
            row.put("diffCredit", allocCredit.subtract(glCredit));

            // ===== CUỐI KỲ =====
            row.put("allocationEnd", allocEnd);
            row.put("glEnd", glEnd);
            row.put("diffEnd", allocEnd.subtract(glEnd));

            rows.add(row);
        }
        // 5. TOTAL
        Map<String, Object> total = new LinkedHashMap<>();
        total.put("accountCode", "Tổng");

        BigDecimal totalAllocBegin = BigDecimal.ZERO;
        BigDecimal totalAllocCredit = BigDecimal.ZERO;
        BigDecimal totalAllocEnd = BigDecimal.ZERO;

        BigDecimal totalGlBegin = BigDecimal.ZERO;
        BigDecimal totalGlDebit = BigDecimal.ZERO;
        BigDecimal totalGlCredit = BigDecimal.ZERO;
        BigDecimal totalGlEnd = BigDecimal.ZERO;

        for (Map<String, Object> r : rows) {
            totalAllocBegin = totalAllocBegin.add((BigDecimal) r.get("allocationBegin"));
            totalAllocCredit = totalAllocCredit.add((BigDecimal) r.get("allocationCredit"));
            totalAllocEnd = totalAllocEnd.add((BigDecimal) r.get("allocationEnd"));

            totalGlBegin = totalGlBegin.add((BigDecimal) r.get("glBegin"));
            totalGlDebit = totalGlDebit.add((BigDecimal) r.get("glDebit"));
            totalGlCredit = totalGlCredit.add((BigDecimal) r.get("glCredit"));
            totalGlEnd = totalGlEnd.add((BigDecimal) r.get("glEnd"));
        }

        total.put("allocationBegin", totalAllocBegin);
        total.put("glBegin", totalGlBegin);
        total.put("diffBegin", totalAllocBegin.subtract(totalGlBegin));

        total.put("allocationDebit", BigDecimal.ZERO);
        total.put("glDebit", totalGlDebit);
        total.put("diffDebit", BigDecimal.ZERO.subtract(totalGlDebit));

        total.put("allocationCredit", totalAllocCredit);
        total.put("glCredit", totalGlCredit);
        total.put("diffCredit", totalAllocCredit.subtract(totalGlCredit));

        total.put("allocationEnd", totalAllocEnd);
        total.put("glEnd", totalGlEnd);
        total.put("diffEnd", totalAllocEnd.subtract(totalGlEnd));

        rows.add(total);
        return rows;
    }

    public List<AccountTrialBalanceDTO> reportTrialBalanceByDate(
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

        // 1. Account
        List<ErpAccountDTO> listAccount = erpMdModuleService
                .listAccountBySobId(cid, uid, sobId)
                .stream()
                .filter(a -> accountIds.contains(a.getId()))
                .toList();

        if (CollectionUtils.isEmpty(listAccount)) {
            return Collections.emptyList();
        }

        // 2. Period
        PeriodDTO fromPeriodDTO = erpMdModuleService.getPeriodByDate(cid, uid, fromDate);
        PeriodDTO toPeriodDTO = erpMdModuleService.getPeriodByDate(cid, uid, toDate);

        if (fromPeriodDTO == null || toPeriodDTO == null) {
            throw new BusinessException("Not-found-period");
        }

        // 3. Period trước
        List<PeriodDTO> listBeforeFromPeriod =
                erpMdModuleService.getBeforePeriod(cid, uid, fromPeriodDTO.getId());

        Map<Long, PeriodDTO> periodMap = erpMdModuleService.getAllPeriodDTO(cid, uid)
                .stream()
                .collect(Collectors.toMap(PeriodDTO::getId, Function.identity()));

        // 4. Opening
        List<OffsettingAccountHistory> currentHistory =
                offsettingAccountHistoryRepo.findByCompanyIdAndAccountIdInAndPeriodIdInAndStatus(
                        cid,
                        accountIds,
                        List.of(fromPeriodDTO.getId()),
                        Constants.ENTITY_ACTIVE
                );

        Map<Long, OffsettingAccountHistory> currentMap =
                currentHistory.stream()
                        .collect(Collectors.toMap(OffsettingAccountHistory::getAccountId, Function.identity(), (a, b) -> a));

        List<OffsettingAccountHistory> beforeHistory =
                offsettingAccountHistoryRepo.findByCompanyIdAndAccountIdInAndPeriodIdInAndStatus(
                        cid,
                        accountIds,
                        listBeforeFromPeriod.stream().map(PeriodDTO::getId).toList(),
                        Constants.ENTITY_ACTIVE
                );

        Map<Long, List<OffsettingAccountHistory>> beforeMap =
                beforeHistory.stream()
                        .collect(Collectors.groupingBy(OffsettingAccountHistory::getAccountId));

        // 5. Detail
        List<DetailAccountDTO> details =
                offsettingDetailRepo.findForReportDetailInAccount(
                        cid,
                        fromDate,
                        toDate,
                        accountIds
                );

        // filter GL header
        Set<Long> validHeaderIds = glTransHeaderRepo
                .findByIdInAndCancelStatusInAndStatus(
                        details.stream().map(DetailAccountDTO::getTransHeaderId).toList(),
                        List.of(Constants.CANCEL_STATUS_NORMAL, Constants.CANCEL_STATUS_ADJUSTED),
                        Constants.STATUS_ACTIVE
                )
                .stream().map(GlTransHeader::getId).collect(Collectors.toSet());

        details = details.stream()
                .filter(d -> validHeaderIds.contains(d.getTransHeaderId()))
                .toList();

        // ===== RESULT =====
        List<AccountTrialBalanceDTO> result = new ArrayList<>();

        for (ErpAccountDTO acc : listAccount) {

            BigDecimal ptdDebit = BigDecimal.ZERO;
            BigDecimal ptdCredit = BigDecimal.ZERO;
            BigDecimal debit = BigDecimal.ZERO;
            BigDecimal credit = BigDecimal.ZERO;
            BigDecimal endDebit = BigDecimal.ZERO;
            BigDecimal endCredit = BigDecimal.ZERO;

            // ===== Opening =====
            BigDecimal opening = BigDecimal.ZERO;

            // openingDebitBalance/openingCreditBalance và closingDebitBalance/closingCreditBalance của
            // offsetting_account_history đều lưu không âm (2 cột tách biệt) — khác ptdDebitBalance/
            // ptdCreditBalance bên AccountHistory (cột Có mang dấu âm) — nên quy về số dư ròng có dấu
            // (dương = dư Nợ, âm = dư Có) bằng debit - credit thay vì cộng trực tiếp.
            OffsettingAccountHistory ah = currentMap.get(acc.getId());

            if (ah != null) {
                opening = nullSafe(ah.getOpeningDebitBalance()).subtract(nullSafe(ah.getOpeningCreditBalance()));
            } else if (beforeMap.containsKey(acc.getId())) {

                List<OffsettingAccountHistory> histories = beforeMap.get(acc.getId());

                histories.sort(Comparator.comparing(
                        h -> periodMap.get(h.getPeriodId()).getStartDate()
                ));

                OffsettingAccountHistory last = histories.get(histories.size() - 1);
                opening = nullSafe(last.getClosingDebitBalance()).subtract(nullSafe(last.getClosingCreditBalance()));
            }

            if (opening.compareTo(BigDecimal.ZERO) >= 0) {
                ptdDebit = opening;
            } else {
                ptdCredit = opening;
            }

            // ===== Transaction =====
            for (DetailAccountDTO d : details) {

                if (!d.getDebitAccountId().equals(acc.getId()) &&
                        !d.getCreditAccountId().equals(acc.getId())) {
                    continue;
                }

                BigDecimal amount = d.getLocalAmount() != null
                        ? d.getLocalAmount().abs()
                        : BigDecimal.ZERO;

                if (d.getDebitAccountId().equals(acc.getId())) {
                    debit = debit.add(amount);
                }

                if (d.getCreditAccountId().equals(acc.getId())) {
                    credit = credit.add(amount);
                }
            }

            // ===== Ending =====
            BigDecimal end = ptdDebit.add(ptdCredit).add(debit).subtract(credit);

            if (end.compareTo(BigDecimal.ZERO) >= 0) {
                endDebit = end;
            } else {
                endCredit = end;
            }

            AccountTrialBalanceDTO dto = new AccountTrialBalanceDTO();
            dto.setAccountId(acc.getId());
            dto.setAccountCode(acc.getAccountCode());
            dto.setAccountName(acc.getAccountName());
            dto.setPtdDebitAmount(ptdDebit);
            dto.setPtdCreditAmount(ptdCredit);
            dto.setDebitAmount(debit);
            dto.setCreditAmount(credit);
            dto.setEndDebitAmount(endDebit);
            dto.setEndCreditAmount(endCredit);

            result.add(dto);
        }

        return result;
    }

    public TrialBalanceDTO reportTrialBalance(Long cid, String uid, Long fiscalYearId, Long fromPeriod, Long toPeriod, Long sobId, Long reportId, String search, Integer level, String accountIdsStr) {
        List<ErpAccountDTO> listAccount = erpMdModuleService.listAccountBySobId(cid, uid, sobId);
        if (ObjectUtils.isEmpty(listAccount)) {
            return new TrialBalanceDTO();
        }
        if(search != null && !search.isEmpty()) {
            listAccount = listAccount.stream()
                    .filter(acc -> acc.getAccountCode().toLowerCase().contains(search.toLowerCase())
                            || acc.getAccountName().toLowerCase().contains(search.toLowerCase()))
                    .toList();
        }
        List<Long> accountIds = listAccount.stream().map(ErpAccountDTO::getId).collect(Collectors.toList());
        var listAccountIds = new ArrayList<Long>();
        if (accountIdsStr != null && !accountIdsStr.isEmpty()) {
            var arrAccountIds = accountIdsStr.split(",");
            for (var accountId : arrAccountIds) {
                listAccountIds.add(Long.parseLong(accountId));
            }
        }
        if (!listAccountIds.isEmpty()) {
            accountIds = listAccountIds;
        }

//        List<AccountLevelDTO> listAccountLevel = new ArrayList<>();
        Set<Long> parentIds = new HashSet<>();
        if (level != null) {
//            var _listAccountLevel = erpMdModuleService.listAccountLevelByAccountIds(cid, uid, accountIds);
//            listAccountLevel = _listAccountLevel;
            parentIds = listAccount.stream()
                    .map(ErpAccountDTO::getParentId)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toSet());

            var _parentIds = parentIds;
            List<ErpAccountDTO> leafNodes = listAccount.stream()
                    .filter(a -> !_parentIds.contains(a.getId()))
                    .toList();
//            var _listAccountLevelChild = _listAccountLevel.stream().filter(o -> o.getLevel() == level + 1).collect(Collectors.toList());
//            listAccount = listAccount.stream().filter(o -> leafNodes.stream().filter(x -> x.getAccountId().equals(o.getId())).collect(Collectors.toList()).size() > 0).collect(Collectors.toList());
        }
        List<ExtendPeriodDTO> periodDTOS = new ArrayList<>();
        if (Objects.nonNull(fiscalYearId)) {
            periodDTOS = erpMdModuleService.getPeriodByFiscalYearId(cid, uid, fiscalYearId);
        }
        ExtendPeriodDTO fromPeriodDTO = periodDTOS.stream().filter(p -> p.getId().equals(fromPeriod)).findFirst().orElse(null);

        ExtendPeriodDTO toPeriodDTO = periodDTOS.stream().filter(p -> p.getId().equals(toPeriod)).findFirst().orElse(null);
        if (Objects.isNull(fromPeriodDTO) || Objects.isNull(toPeriodDTO)) {
            throw new BusinessException("Not-found-period-in-fiscal-year");
        }

        List<PeriodDTO> listBeforeFromPeriod = erpMdModuleService.getBeforePeriod(cid, uid, fromPeriodDTO.getId());
        //sort Date desc in array
        listBeforeFromPeriod.sort(Comparator.comparing(PeriodDTO::getStartDate).reversed());
        var listAllPeriod = erpMdModuleService.getAllPeriodDTO(cid, uid);
        Map<Long, PeriodDTO> listBeforeFromPeriodMap = listAllPeriod.stream().collect(Collectors.toMap(PeriodDTO::getId, Function.identity()));

        TrialBalanceDTO trialBalanceDTO = new TrialBalanceDTO();

        List<OffsettingAccountHistory> accountListHistory = offsettingAccountHistoryRepo.findByCompanyIdAndAccountIdInAndPeriodIdInAndStatus(cid, accountIds, List.of(fromPeriodDTO.getId()), Constants.ENTITY_ACTIVE);
        Map<Long, OffsettingAccountHistory> accountHistoryMap = accountListHistory.stream().collect(Collectors.toMap(OffsettingAccountHistory::getAccountId, Function.identity(), (a, b) -> a));

        var listAccountHistoryPeriodsBefore = offsettingAccountHistoryRepo.findByCompanyIdAndAccountIdInAndPeriodIdInAndStatus(cid, accountIds, listBeforeFromPeriod.stream().map(PeriodDTO::getId).collect(Collectors.toList()), Constants.ENTITY_ACTIVE);
        Map<Long, List<OffsettingAccountHistory>> listAccountHistoryPeriodsBeforeMap = listAccountHistoryPeriodsBefore.stream().collect(Collectors.groupingBy(OffsettingAccountHistory::getAccountId));

        List<AccountTrialBalanceDTO> accountTrialBalanceDTOS = new ArrayList<>();

        List<DetailAccountDTO> detailAccountDTOS = offsettingDetailRepo.findForReportDetailInAccount(cid, fromPeriodDTO.getStartDate(), DateTimeUtils.getEndOfDate(toPeriodDTO.getEndDate()), accountIds);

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

        // Dùng chung GlSignedAmountResolver (mirror GLGeneralLedger/ReportDetailAccountService) để tra
        // DẤU THẬT của GlTransDetails nguồn — OffsettingAccountItem.localAmount luôn dương nên postingType
        // đơn thuần không phản ánh được case "hạch toán âm" (dấu ngược quy ước).
        List<GlTransDetails> glTransDetailsList = glTransDetailsRepo.findByCompanyIdAndGlTransHeaderIdInAndStatus(cid, glTransHeaderIds, Constants.STATUS_ACTIVE);
        Map<Long, Map<Integer, GlTransDetails>> mapRefItemIdAndRecordType =
                GlSignedAmountResolver.buildRefItemIdRecordTypeMap(glTransDetailsList);
        Map<Long, GlTransDetails> mapGlDetailsById =
                GlSignedAmountResolver.buildGlDetailsByIdMap(glTransDetailsList);

        BigDecimal totalPtdDebitAmount = BigDecimal.ZERO;
        BigDecimal totalPtdCreditAmount = BigDecimal.ZERO;

        BigDecimal totalDebitAmount = BigDecimal.ZERO;
        BigDecimal totalCreditAmount = BigDecimal.ZERO;

        BigDecimal totalEndDebitAmount = BigDecimal.ZERO;
        BigDecimal totalEndCreditAmount = BigDecimal.ZERO;
        for (ErpAccountDTO accountDTO : listAccount) {
            if (accountDTO.getId() == 3381009901L) {
                log.info("debug");
            }
            List<DetailAccountDTO> detailAccountDTOList = detailAccountDTOS
                    .stream()
                    .filter(d -> d.getDebitAccountId().equals(accountDTO.getId()) || d.getCreditAccountId().equals(accountDTO.getId()))
                    .collect(Collectors.toList());

            AccountTrialBalanceDTO accountTrial = new AccountTrialBalanceDTO();
            accountTrial.setAccountId(accountDTO.getId());
            accountTrial.setAccountName(accountDTO.getAccountName());
            accountTrial.setAccountCode(accountDTO.getAccountCode());
//            if (mapParentId.get(accountDTO.getId()) != null) {
//                accountTrial.setParentId(mapParentId.get(accountDTO.getId()));
//            } else {
//                accountTrial.setParentId(null);
//            }
            BigDecimal ptdDebitAmount = BigDecimal.ZERO;
            BigDecimal ptdCreditAmount = BigDecimal.ZERO;

            BigDecimal debitAmount = BigDecimal.ZERO;
            BigDecimal creditAmount = BigDecimal.ZERO;

            BigDecimal endDebitAmount = BigDecimal.ZERO;
            BigDecimal endCreditAmount = BigDecimal.ZERO;

            //ky dau
//            List<PeriodDTO> beforePeriod = new ArrayList<>(listBeforeFromPeriod);
//            beforePeriod.remove(0);
//            AccountHistory accountHistoryFromPeriod = accountHistory.stream()
//                    .filter(ah -> ah.getAccountId().equals(ErpAccountDTO.getId())
//                            && ah.getPeriodId().equals(fromPeriodDTO.getId()))
//                    .findFirst().orElse(null);
//            if(accountHistoryFromPeriod == null) {
//                accountHistoryFromPeriod = getAccountHistoryInBeforePeriod(ErpAccountDTO.getId(), cid, beforePeriod);
//            }
//            if(accountHistoryFromPeriod != null){
//                if(accountHistoryFromPeriod.getPeriodId().equals(fromPeriodDTO.getId())) {
//                    ptdDebitAmount = ptdDebitAmount.add(accountHistoryFromPeriod.getPtdDebitBalance());
//                    ptdCreditAmount = ptdCreditAmount.add(accountHistoryFromPeriod.getPtdCreditBalance());
//                } else {
//                    if (accountHistoryFromPeriod.getEndBalance().compareTo(BigDecimal.ZERO) >= 0 ) {
//                        ptdDebitAmount = ptdDebitAmount.add(accountHistoryFromPeriod.getEndBalance());
//                    } else {
//                        ptdCreditAmount = ptdCreditAmount.add(accountHistoryFromPeriod.getEndBalance());
//                    }
//                }
//            }

            OffsettingAccountHistory accountHistory = accountHistoryMap.get(accountDTO.getId());

            // openingDebitBalance/openingCreditBalance và closingDebitBalance/closingCreditBalance của
            // offsetting_account_history đều lưu không âm (2 cột tách biệt) — khác ptdDebitBalance/
            // ptdCreditBalance bên AccountHistory (cột Có mang dấu âm) — nên quy về số dư ròng có dấu
            // (dương = dư Nợ, âm = dư Có) bằng debit - credit thay vì cộng trực tiếp.
            var sumAmount = BigDecimal.ZERO;
            if (accountHistory != null) {
                sumAmount = sumAmount.add(nullSafe(accountHistory.getOpeningDebitBalance()).subtract(nullSafe(accountHistory.getOpeningCreditBalance())));
            } else if (listAccountHistoryPeriodsBeforeMap.containsKey(accountDTO.getId())) {
                List<OffsettingAccountHistory> accountHistories = listAccountHistoryPeriodsBeforeMap.get(accountDTO.getId());

                if (accountHistories != null && !accountHistories.isEmpty()) {
                    Comparator<OffsettingAccountHistory> comParseAccount = (f1, f2) -> {
                        PeriodDTO periodDTO1 = listBeforeFromPeriodMap.get(f1.getPeriodId());
                        PeriodDTO periodDTO2 = listBeforeFromPeriodMap.get(f2.getPeriodId());
                        return periodDTO1.getStartDate().compareTo(periodDTO2.getStartDate());
                    };

                    accountHistories.sort(comParseAccount);

                    accountHistory = accountHistories.stream().reduce((first, second) -> second).get();
                    sumAmount = nullSafe(accountHistory.getClosingDebitBalance()).subtract(nullSafe(accountHistory.getClosingCreditBalance()));
                }
            }

            if (sumAmount.compareTo(BigDecimal.ZERO) >= 0) {
                ptdDebitAmount = ptdDebitAmount.add(sumAmount);
            } else {
                ptdCreditAmount = ptdCreditAmount.add(sumAmount);
            }
            for (DetailAccountDTO detailAccountDTO : detailAccountDTOList) {
                if (detailAccountDTO.getTransHeaderId() == 587928770737152L) {
                    log.info("debug");
                }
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

                if (accountDTO.getReconAccountType() == null || (accountDTO.getReconAccountType() != null && accountDTO.getReconAccountType().equals(Constants.RECON_ACCOUNT_TYPE.asset.v()))) {
                    if (detailAccountDTO.getDebitAccountId().equals(accountDTO.getId())) {
                        debitAmount = getAmount(debitAmount, detailAccountDTO, mapRefItemIdAndRecordType, mapGlDetailsById);
                    }
                    if (detailAccountDTO.getCreditAccountId().equals(accountDTO.getId())) {
                        creditAmount = getAmount(creditAmount, detailAccountDTO, mapRefItemIdAndRecordType, mapGlDetailsById);
                    }
                } else if (accountDTO.getReconAccountType() != null && accountDTO.getReconAccountType().equals(Constants.RECON_ACCOUNT_TYPE.customer.v())) {
                    if (detailAccountDTO.getDebitAccountId().equals(accountDTO.getId()) && !detailAccountDTO.getCreditAccountId().equals(accountDTO.getId())) {
                        debitAmount = getAmount(debitAmount, detailAccountDTO, mapRefItemIdAndRecordType, mapGlDetailsById);
                    } else if (detailAccountDTO.getCreditAccountId().equals(accountDTO.getId()) && !detailAccountDTO.getDebitAccountId().equals(accountDTO.getId())) {
                        creditAmount = getAmount(creditAmount, detailAccountDTO, mapRefItemIdAndRecordType, mapGlDetailsById);
                    } else {
                        if (arTransDetailsMap.containsKey(detailAccountDTO.getReferenceCreditId()) && arTransDetailsMap.containsKey(detailAccountDTO.getReferenceDebitId())) {
                            ArTransDetails arTransDetailCredit = arTransDetailsMap.get(detailAccountDTO.getReferenceCreditId());

                            ArTransDetails arTransDetailDebit = arTransDetailsMap.get(detailAccountDTO.getReferenceDebitId());

                            if (arTransDetailCredit.getCustomerId() != null &&
                                    arTransDetailDebit.getCustomerId() != null &&
                                    !arTransDetailCredit.getCustomerId().equals(arTransDetailDebit.getCustomerId())) {
                                boolean isNegative = detailAccountDTO.getPostingType() != null
                                        && detailAccountDTO.getPostingType().equals(Constants.TRANSACTION_POSTING_TYPE.negative.v());
                                if (isReversedPosting(mapRefItemIdAndRecordType, mapGlDetailsById, detailAccountDTO, isNegative)) {
                                    creditAmount = creditAmount.subtract(detailAccountDTO.getLocalAmount().abs());
                                    debitAmount = debitAmount.subtract(detailAccountDTO.getLocalAmount().abs());
                                } else {
                                    creditAmount = creditAmount.add(detailAccountDTO.getLocalAmount().abs());
                                    debitAmount = debitAmount.add(detailAccountDTO.getLocalAmount().abs());
                                }
                            }
                        }
                    }
                } else if (accountDTO.getReconAccountType() != null && accountDTO.getReconAccountType().equals(Constants.RECON_ACCOUNT_TYPE.vendor.v())) {
                    if (detailAccountDTO.getDebitAccountId().equals(accountDTO.getId()) && !detailAccountDTO.getCreditAccountId().equals(accountDTO.getId())) {
                        debitAmount = getAmount(debitAmount, detailAccountDTO, mapRefItemIdAndRecordType, mapGlDetailsById);
                    } else if (detailAccountDTO.getCreditAccountId().equals(accountDTO.getId()) && !detailAccountDTO.getDebitAccountId().equals(accountDTO.getId())) {
                        creditAmount = getAmount(creditAmount, detailAccountDTO, mapRefItemIdAndRecordType, mapGlDetailsById);
                    } else {
                        if (apTransDetailsMap.containsKey(detailAccountDTO.getReferenceCreditId()) && apTransDetailsMap.containsKey(detailAccountDTO.getReferenceDebitId())) {
                            ApTransDetails apTransDetailCredit = apTransDetailsMap.get(detailAccountDTO.getReferenceCreditId());
                            ApTransDetails apTransDetailDebit = apTransDetailsMap.get(detailAccountDTO.getReferenceDebitId());

                            if (apTransDetailCredit.getVendorId() != null &&
                                    apTransDetailDebit.getVendorId() != null &&
                                    !apTransDetailCredit.getVendorId().equals(apTransDetailDebit.getVendorId())) {
                                boolean isNegative = detailAccountDTO.getPostingType() != null
                                        && detailAccountDTO.getPostingType().equals(Constants.TRANSACTION_POSTING_TYPE.negative.v());
                                if (isReversedPosting(mapRefItemIdAndRecordType, mapGlDetailsById, detailAccountDTO, isNegative)) {
                                    creditAmount = creditAmount.subtract(detailAccountDTO.getLocalAmount().abs());
                                    debitAmount = debitAmount.subtract(detailAccountDTO.getLocalAmount().abs());
                                } else {
                                    creditAmount = creditAmount.add(detailAccountDTO.getLocalAmount().abs());
                                    debitAmount = debitAmount.add(detailAccountDTO.getLocalAmount().abs());
                                }
                            }
                        }
                    }
                }
            }
            BigDecimal endBalance = BigDecimal.ZERO;

            if (creditAmount.compareTo(BigDecimal.ZERO) > 0) {
                endBalance = ptdDebitAmount.add(ptdCreditAmount).add(debitAmount).subtract(creditAmount);
            } else {
                endBalance = ptdDebitAmount.add(ptdCreditAmount).add(debitAmount).add(creditAmount);
            }

            if (endBalance.compareTo(BigDecimal.ZERO) > 0) {
                endDebitAmount = endBalance;
            } else {
                endCreditAmount = endBalance;
            }
            accountTrial.setPtdDebitAmount(ptdDebitAmount);
            accountTrial.setPtdCreditAmount(ptdCreditAmount);
            accountTrial.setDebitAmount(debitAmount);
            accountTrial.setCreditAmount(creditAmount);
            accountTrial.setEndDebitAmount(endDebitAmount);
            accountTrial.setEndCreditAmount(endCreditAmount);
            accountTrialBalanceDTOS.add(accountTrial);
            totalPtdDebitAmount = totalPtdDebitAmount.add(ptdDebitAmount);
            totalPtdCreditAmount = totalPtdCreditAmount.add(ptdCreditAmount);
            totalCreditAmount = totalCreditAmount.add(creditAmount);
            totalDebitAmount = totalDebitAmount.add(debitAmount);
            totalEndDebitAmount = totalEndDebitAmount.add(endDebitAmount);
            totalEndCreditAmount = totalEndCreditAmount.add(endCreditAmount);
        }


//        for(AccountTrialBalanceDTO accountTrialDTO : accountTrialBalanceDTOS) {
//            totalPtdDebitAmount = totalPtdDebitAmount.add(accountTrialDTO.getPtdDebitAmount());
//            totalPtdCreditAmount = totalPtdCreditAmount.add(accountTrialDTO.getPtdCreditAmount());
//            totalCreditAmount = totalCreditAmount.add(accountTrialDTO.getCreditAmount());
//            totalDebitAmount = totalDebitAmount.add(accountTrialDTO.getDebitAmount());
//            totalEndDebitAmount = totalEndDebitAmount.add(accountTrialDTO.getEndDebitAmount());
//            totalEndCreditAmount = totalEndCreditAmount.add(accountTrialDTO.getEndCreditAmount());
//        }
        //calculateParentValues(accountTrialBalanceDTOS);
        if (level != null) {

            Map<Long, AccountTrialBalanceDTO> amountMap = new HashMap<>();

            int maxLevel = listAccount.stream()
                    .filter(Objects::nonNull)
                    .map(ErpAccountDTO::getLevel)
                    .filter(Objects::nonNull)
                    .mapToInt(Integer::intValue)
                    .max()
                    .orElse(0);

            // =========================
            // BƯỚC 1: Khởi tạo dữ liệu ban đầu cho TẤT CẢ account
            // Nếu account đã có dữ liệu -> giữ nguyên
            // Nếu chưa có -> gán ZERO
            // =========================
            for (ErpAccountDTO acc : listAccount) {

                AccountTrialBalanceDTO accountTrial = new AccountTrialBalanceDTO();
                accountTrial.setAccountId(acc.getId());
                accountTrial.setParentId(acc.getParentId());
                accountTrial.setLevel(acc.getLevel());
                accountTrial.setAccountName(acc.getAccountName());
                accountTrial.setAccountCode(acc.getAccountCode());

                var vals = accountTrialBalanceDTOS.stream()
                        .filter(o -> o.getAccountId().equals(acc.getId()))
                        .findFirst()
                        .orElse(null);

                accountTrial.setPtdDebitAmount(vals != null ? vals.getPtdDebitAmount() : BigDecimal.ZERO);
                accountTrial.setPtdCreditAmount(vals != null ? vals.getPtdCreditAmount() : BigDecimal.ZERO);
                accountTrial.setDebitAmount(vals != null ? vals.getDebitAmount() : BigDecimal.ZERO);
                accountTrial.setCreditAmount(vals != null ? vals.getCreditAmount() : BigDecimal.ZERO);
                accountTrial.setEndDebitAmount(vals != null ? vals.getEndDebitAmount() : BigDecimal.ZERO);
                accountTrial.setEndCreditAmount(vals != null ? vals.getEndCreditAmount() : BigDecimal.ZERO);

                amountMap.put(acc.getId(), accountTrial);
            }

            // =========================
            // BƯỚC 2: Cộng dồn từ node con lên node cha (bottom-up)
            // =========================
            for (int i = maxLevel; i > 1; i--) {
                int checkLevel = i;

                var accLevels = listAccount.stream()
                        .filter(o -> o != null && o.getLevel() != null && o.getLevel() == checkLevel)
                        .toList();

                for (ErpAccountDTO acc : accLevels) {

                    AccountTrialBalanceDTO child = amountMap.get(acc.getId());
                    AccountTrialBalanceDTO parent = amountMap.get(acc.getParentId());

                    if (parent == null || child == null) {
                        continue;
                    }

                    parent.setDebitAmount(parent.getDebitAmount().add(child.getDebitAmount()));
                    parent.setCreditAmount(parent.getCreditAmount().add(child.getCreditAmount()));

                    BigDecimal endBalanceParent = parent.getEndDebitAmount().add(child.getEndDebitAmount())
                            .add(parent.getEndCreditAmount().add(child.getEndCreditAmount()));

                    if (endBalanceParent.compareTo(BigDecimal.ZERO) > 0) {
                        parent.setEndDebitAmount(endBalanceParent);
                        parent.setEndCreditAmount(BigDecimal.ZERO);
                    } else {
                        parent.setEndDebitAmount(BigDecimal.ZERO);
                        parent.setEndCreditAmount(endBalanceParent);
                    }

                    BigDecimal ptdBalanceParent = parent.getPtdDebitAmount().add(child.getPtdDebitAmount())
                            .add(parent.getPtdCreditAmount().add(child.getPtdCreditAmount()));

                    if (ptdBalanceParent.compareTo(BigDecimal.ZERO) > 0) {
                        parent.setPtdDebitAmount(ptdBalanceParent);
                        parent.setPtdCreditAmount(BigDecimal.ZERO);
                    } else {
                        parent.setPtdDebitAmount(BigDecimal.ZERO);
                        parent.setPtdCreditAmount(ptdBalanceParent);
                    }
                }
            }

            // =========================
            // BƯỚC 3: Lọc theo level yêu cầu
            // =========================
            accountTrialBalanceDTOS = amountMap.values().stream()
                    .filter(o -> o.getLevel() == null || o.getLevel() <= level)
                    .collect(Collectors.toList());
        }


        accountTrialBalanceDTOS.sort(Comparator.comparing(AccountTrialBalanceDTO::getAccountCode));
        trialBalanceDTO.setAccountTrialBalanceDTO(accountTrialBalanceDTOS);
        trialBalanceDTO.setTotalPtdDebitAmount(totalPtdDebitAmount);
        trialBalanceDTO.setTotalPtdCreditAmount(totalPtdCreditAmount);
        trialBalanceDTO.setTotalDebitAmount(totalDebitAmount);
        trialBalanceDTO.setTotalCreditAmount(totalCreditAmount);
        trialBalanceDTO.setTotalEndDebitAmount(totalEndDebitAmount);
        trialBalanceDTO.setTotalEndCreditAmount(totalEndCreditAmount);
        return trialBalanceDTO;
    }

    private static BigDecimal nullSafe(BigDecimal value) {
        return value != null ? value : BigDecimal.ZERO;
    }

    private BigDecimal getAmount(
            BigDecimal amount,
            DetailAccountDTO detailAccountDTO,
            Map<Long, Map<Integer, GlTransDetails>> mapRefItemIdAndRecordType,
            Map<Long, GlTransDetails> mapGlDetailsById
    ) {
        boolean isCommonOrInvert = detailAccountDTO.getPostingType() != null
                && (detailAccountDTO.getPostingType().equals(Constants.TRANSACTION_POSTING_TYPE.common.v())
                    || detailAccountDTO.getPostingType().equals(Constants.TRANSACTION_POSTING_TYPE.invert.v()));
        boolean isNegative = detailAccountDTO.getPostingType() != null
                && detailAccountDTO.getPostingType().equals(Constants.TRANSACTION_POSTING_TYPE.negative.v());
        if (!isCommonOrInvert && !isNegative) {
            // allocation (postingType == 4) hoặc null: giữ nguyên hành vi cũ, không cộng/trừ
            return amount;
        }
        if (isReversedPosting(mapRefItemIdAndRecordType, mapGlDetailsById, detailAccountDTO, isNegative)) {
            amount = amount.subtract(detailAccountDTO.getLocalAmount().abs());
        } else {
            amount = amount.add(detailAccountDTO.getLocalAmount().abs());
        }
        return amount;
    }

    /**
     * Trả về true nếu dòng này bị "hạch toán âm" (dấu ngược quy ước Nợ/Có bình thường) — ưu tiên tra
     * DẤU THẬT qua GlTransDetails nguồn (referenceDebitId/referenceCreditId của detailAccountDTO, xem
     * GlSignedAmountResolver), fallback về postingType (hành vi cũ) nếu không tra được.
     */
    private boolean isReversedPosting(
            Map<Long, Map<Integer, GlTransDetails>> mapRefItemIdAndRecordType,
            Map<Long, GlTransDetails> mapGlDetailsById,
            DetailAccountDTO detailAccountDTO,
            boolean fallbackReversed
    ) {
        return GlSignedAmountResolver.resolvePair(
                mapRefItemIdAndRecordType,
                mapGlDetailsById,
                detailAccountDTO.getReferenceDebitId(),
                detailAccountDTO.getReferenceCreditId(),
                detailAccountDTO.getLocalAmount(),
                fallbackReversed
        ).reversed();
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

    private static void calculateParentValues(List<AccountTrialBalanceDTO> nodes) {
        // Tạo một map để lưu trữ tổng giá trị của các node con cho mỗi node cha
        Map<Long, BigDecimal> childSumDebitAmount = new HashMap<>();
        Map<Long, BigDecimal> childSumCreditAmount = new HashMap<>();
        Map<Long, BigDecimal> childSumEndDebitAmount = new HashMap<>();
        Map<Long, BigDecimal> childSumEndCreditAmount = new HashMap<>();
        Map<Long, BigDecimal> childSumPtdDebitAmount = new HashMap<>();
        Map<Long, BigDecimal> childSumPtdCreditAmount = new HashMap<>();
        // Tạo một map để tra cứu node theo id
        Map<Long, AccountTrialBalanceDTO> nodeLookup = nodes.stream().collect(Collectors.toMap(AccountTrialBalanceDTO::getAccountId, Function.identity()));

        // Duyệt qua từng node để tính tổng giá trị cho các node cha
        for (AccountTrialBalanceDTO node : nodes) {
//            Integer currentId = (Integer) node.get("id");
            Long parentId = node.getParentId();
            while (parentId != null && parentId != 0L) {
                childSumDebitAmount.merge(parentId, node.getDebitAmount(), BigDecimal::add);
                childSumCreditAmount.merge(parentId, node.getCreditAmount(), BigDecimal::add);
                childSumEndDebitAmount.merge(parentId, node.getEndDebitAmount(), BigDecimal::add);
                childSumEndCreditAmount.merge(parentId, node.getEndCreditAmount(), BigDecimal::add);
                childSumPtdDebitAmount.merge(parentId, node.getPtdDebitAmount(), BigDecimal::add);
                childSumPtdCreditAmount.merge(parentId, node.getPtdCreditAmount(), BigDecimal::add);
                parentId = nodeLookup.get(parentId).getParentId();
            }
        }

        // Cập nhật giá trị của các node cha dựa trên tổng giá trị đã tính
        for (AccountTrialBalanceDTO node : nodes) {
            Long nodeId = node.getAccountId();
            if (childSumDebitAmount.containsKey(nodeId)) {
                node.setDebitAmount(node.getDebitAmount().add(childSumDebitAmount.get(nodeId)));
            }
            if (childSumCreditAmount.containsKey(nodeId)) {
                node.setCreditAmount(node.getCreditAmount().add(childSumCreditAmount.get(nodeId)));
            }
            if (childSumEndDebitAmount.containsKey(nodeId)) {
                node.setEndDebitAmount(node.getEndDebitAmount().add(childSumEndDebitAmount.get(nodeId)));
            }
            if (childSumEndCreditAmount.containsKey(nodeId)) {
                node.setEndCreditAmount(node.getEndCreditAmount().add(childSumEndCreditAmount.get(nodeId)));
            }
            if (childSumPtdDebitAmount.containsKey(nodeId)) {
                node.setPtdDebitAmount(node.getPtdDebitAmount().add(childSumPtdDebitAmount.get(nodeId)));
            }
            if (childSumPtdCreditAmount.containsKey(nodeId)) {
                node.setPtdCreditAmount(node.getPtdCreditAmount().add(childSumPtdCreditAmount.get(nodeId)));
            }
        }
    }

    public Object ExportTrialBalance(Long cid, String uid, Long fiscalYearId, Long fromPeriod, Long toPeriod, Long sobId, Long reportId, String search, MultipartFile file,String type, Integer level, String accountIds) throws Exception {
        var result = reportTrialBalance(cid,uid,fiscalYearId,fromPeriod,toPeriod,sobId,reportId, search, level, accountIds);
        Map<String,Object> listDataFieldsTemplate = new HashMap<>();
        List<Map<String, Object>> resultMapList = result.getAccountTrialBalanceDTO().stream()
                .map(dto -> {
                    Map<String, Object> map = new HashMap<>();
                    map.put("accountId", dto.getAccountId().toString());
                    map.put("accountCode", dto.getAccountCode());
                    map.put("accountName", dto.getAccountName());
                    map.put("debitAmount",formatAmount(dto.getDebitAmount().abs()));
                    map.put("creditAmount", formatAmount(dto.getCreditAmount().abs()));
                    map.put("ptdDebitAmount", formatAmount(dto.getPtdDebitAmount().abs()));
                    map.put("ptdCreditAmount", formatAmount(dto.getPtdCreditAmount().abs()));
                    map.put("endDebitAmount", formatAmount(dto.getEndDebitAmount().abs()));
                    map.put("endCreditAmount", formatAmount(dto.getEndCreditAmount().abs()));
                    return map;
                })
                .collect(Collectors.toList());


        Map<String, Object> newMap = new HashMap<>();

        newMap.put("accountId", null);
        newMap.put("accountCode","Tổng cộng");
        newMap.put("accountName",null);
        newMap.put("debitAmount", formatAmount(result.getTotalDebitAmount().abs()));
        newMap.put("creditAmount", formatAmount(result.getTotalCreditAmount().abs()));
        newMap.put("ptdDebitAmount", formatAmount(result.getTotalPtdDebitAmount().abs()));
        newMap.put("ptdCreditAmount",formatAmount(result.getTotalPtdCreditAmount().abs()));
        newMap.put("endDebitAmount", formatAmount(result.getTotalEndDebitAmount().abs()));
        newMap.put("endCreditAmount", formatAmount(result.getTotalEndCreditAmount().abs()));
        resultMapList.add(newMap);


//        listDataFieldsTemplate.put("fromDate",fromDate);
//        listDataFieldsTemplate.put("toDate",toDate);

        return   AccountBalanceExport(cid,uid,file,resultMapList,listDataFieldsTemplate,type);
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

        listHeader.add(new ExcelHeader("accountCode", ConstantsAccounting.getLocalisedText("account-code") ));
        listHeader.add(new ExcelHeader("accountName", ConstantsAccounting.getLocalisedText("account-name")));

        ExcelHeader cellDocument1 = new ExcelHeader("openingBalance", ConstantsAccounting.getLocalisedText("opening-balance"), styleAlignLeft);
        cellDocument1.setChildren(List.of(new ExcelHeader("ptdDebitAmount", ConstantsAccounting.getLocalisedText("debit"), styleAlignLeft),
                new ExcelHeader("ptdCreditAmount", ConstantsAccounting.getLocalisedText("credit"), styleAlignLeft)));
        listHeader.add(cellDocument1);

        ExcelHeader cellDocument2 = new ExcelHeader("inBalance", ConstantsAccounting.getLocalisedText("in-balance"), styleAlignLeft);
        cellDocument2.setChildren(List.of(new ExcelHeader("debitAmount", ConstantsAccounting.getLocalisedText("debit"), styleAlignLeft),
                new ExcelHeader("creditAmount", ConstantsAccounting.getLocalisedText("credit"), styleAlignLeft)));
        listHeader.add(cellDocument2);

        ExcelHeader cellDocument3 = new ExcelHeader("closingBalance", ConstantsAccounting.getLocalisedText("closing-balance"), styleAlignLeft);
        cellDocument3.setChildren(List.of(new ExcelHeader("endDebitAmount", ConstantsAccounting.getLocalisedText("debit"), styleAlignLeft),
                new ExcelHeader("endCreditAmount", ConstantsAccounting.getLocalisedText("credit"), styleAlignLeft)));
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

        if(type.trim().equals("pdf")){
            processor.createTemplateToPdf(inputStream, excelSheets, byteArrayOutputStream);
        }
        else if(type.trim().equals("excel")){
            processor.createTemplate(inputStream, excelSheets, byteArrayOutputStream, SaveFormat.XLSX);
        }
        else {
            throw  new BusinessException("type note found");
        }
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        if(type.trim().equals("pdf")){
            headers.setContentDispositionFormData("attachment", "example.pdf");
        }
        else if(type.trim().equals("excel")){
            headers.setContentDispositionFormData("attachment", "example.xlsx");
        }
        return new ResponseEntity<>(byteArrayOutputStream.toByteArray(), headers, HttpStatus.OK);
    }

    private  String formatAmount(BigDecimal amount) {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols();
        symbols.setGroupingSeparator(',');
        symbols.setDecimalSeparator('.');

        String pattern = "#,##0";
        DecimalFormat decimalFormat = new DecimalFormat(pattern, symbols);

        String result = decimalFormat.format(amount);
        return result;
    }

    public List<ProfitLossReportDTO> generateReport(Long cid, String uid, ProfitLossRequest req) {

        List<ErpAccountDTO> allAccounts = erpMdModuleService.listAccountBySobId(cid, uid, req.getSobId());
        if (allAccounts == null || allAccounts.isEmpty()) {
            return List.of();
        }

        boolean isNoFilter = (req.getAccountIds() == null || req.getAccountIds().isEmpty());

        Map<Long, ErpAccountDTO> allAccountMap = allAccounts.stream()
                .collect(Collectors.toMap(ErpAccountDTO::getId, Function.identity(), (a, b) -> a));

        Map<String, List<Long>> allGroupMap = groupByPrefix(allAccounts);

        // Luôn lấy đủ account đối ứng để tính đúng nghiệp vụ
        List<Long> allIds911 = allGroupMap.getOrDefault("911", List.of());
        List<Long> allIds521 = allGroupMap.getOrDefault("521", List.of());

        Set<String> reportPrefixes = Set.of("511", "632", "641", "642", "635", "811");

        List<ErpAccountDTO> displayAccounts;
        if (isNoFilter) {
            // Không lọc -> lấy toàn bộ account thuộc nhóm báo cáo, kể cả không phát sinh
            displayAccounts = allAccounts.stream()
                    .filter(Objects::nonNull)
                    .filter(a -> a.getAccountCode() != null)
                    .filter(a -> reportPrefixes.stream().anyMatch(p -> a.getAccountCode().startsWith(p)))
                    .toList();
        } else {
            // Có lọc -> chỉ lấy account được chọn để hiển thị
            Set<Long> filterIds = new HashSet<>(req.getAccountIds());
            displayAccounts = allAccounts.stream()
                    .filter(Objects::nonNull)
                    .filter(a -> filterIds.contains(a.getId()))
                    .filter(a -> a.getAccountCode() != null)
                    .filter(a -> reportPrefixes.stream().anyMatch(p -> a.getAccountCode().startsWith(p)))
                    .toList();
        }

        if (displayAccounts.isEmpty()) {
            return List.of();
        }

        Map<String, List<Long>> displayGroupMap = groupByPrefix(displayAccounts);

        List<Long> ids511 = displayGroupMap.getOrDefault("511", List.of());
        List<Long> ids632 = displayGroupMap.getOrDefault("632", List.of());
        List<Long> ids641 = displayGroupMap.getOrDefault("641", List.of());
        List<Long> ids642 = displayGroupMap.getOrDefault("642", List.of());
        List<Long> ids635 = displayGroupMap.getOrDefault("635", List.of());
        List<Long> ids811 = displayGroupMap.getOrDefault("811", List.of());

        // Query chỉ lấy các account cần tính + account đối ứng
        List<Long> allTargetIds = Stream.of(
                ids511, ids632, ids641, ids642, ids635, ids811, allIds911, allIds521
        ).flatMap(Collection::stream).distinct().toList();

        if (allTargetIds.isEmpty()) {
            return buildReport(
                    Map.of(), Map.of(), allAccountMap,
                    ids511, ids632, ids641, ids642, ids635, ids811,
                    isNoFilter
            );
        }

        Map<Long, BigDecimal> cur = processLogic(
                offsettingDetailRepo.getRawDataWithIds(
                        cid,
                        req.getCurrentFromDate(),
                        req.getCurrentToDate(),
                        allTargetIds
                ),
                ids511, ids632, ids641, ids642, ids635, ids811, allIds911, allIds521
        );

        Map<Long, BigDecimal> pre = processLogic(
                offsettingDetailRepo.getRawDataWithIds(
                        cid,
                        req.getPreviousFromDate(),
                        req.getPreviousToDate(),
                        allTargetIds
                ),
                ids511, ids632, ids641, ids642, ids635, ids811, allIds911, allIds521
        );

        return buildReport(
                cur, pre, allAccountMap,
                ids511, ids632, ids641, ids642, ids635, ids811,
                isNoFilter
        );
    }

    private List<ProfitLossReportDTO> buildReport(
            Map<Long, BigDecimal> cur,
            Map<Long, BigDecimal> pre,
            Map<Long, ErpAccountDTO> accountMap,
            List<Long> ids511,
            List<Long> ids632,
            List<Long> ids641,
            List<Long> ids642,
            List<Long> ids635,
            List<Long> ids811,
            boolean isNoFilter
    ) {
        List<ProfitLossReportDTO> rs = new ArrayList<>();

        BigDecimal revCur = ENumberUtils.sum(ids511, cur);
        BigDecimal revPre = ENumberUtils.sum(ids511, pre);

        BigDecimal v632Cur = ENumberUtils.sum(ids632, cur);
        BigDecimal v632Pre = ENumberUtils.sum(ids632, pre);

        BigDecimal v641Cur = ENumberUtils.sum(ids641, cur);
        BigDecimal v641Pre = ENumberUtils.sum(ids641, pre);

        BigDecimal v642Cur = ENumberUtils.sum(ids642, cur);
        BigDecimal v642Pre = ENumberUtils.sum(ids642, pre);

        BigDecimal v635Cur = ENumberUtils.sum(ids635, cur);
        BigDecimal v635Pre = ENumberUtils.sum(ids635, pre);

        BigDecimal v811Cur = ENumberUtils.sum(ids811, cur);
        BigDecimal v811Pre = ENumberUtils.sum(ids811, pre);

        BigDecimal totalCostCur = v632Cur
                .add(v641Cur)
                .add(v642Cur)
                .add(v635Cur)
                .add(v811Cur);

        BigDecimal totalCostPre = v632Pre
                .add(v641Pre)
                .add(v642Pre)
                .add(v635Pre)
                .add(v811Pre);

        rs.add(row("1", "Tổng doanh thu", null, revCur, revPre, revCur, revPre, true, 0));
        addDetail(rs, "1", ids511, cur, pre, accountMap, revCur, revPre, isNoFilter);

        rs.add(row("2", "Tổng chi phí", null, totalCostCur, totalCostPre, revCur, revPre, true, 0));

        addGroupWithIndex(rs, "3", "Giá vốn", ids632, cur, pre, accountMap, revCur, revPre, isNoFilter);
        addGroupWithIndex(rs, "4", "Chi phí bán hàng", ids641, cur, pre, accountMap, revCur, revPre, isNoFilter);
        addGroupWithIndex(rs, "5", "Chi phí quản lý", ids642, cur, pre, accountMap, revCur, revPre, isNoFilter);
        addGroupWithIndex(rs, "6", "Chi phí tài chính", ids635, cur, pre, accountMap, revCur, revPre, isNoFilter);
        addGroupWithIndex(rs, "7", "Chi phí khác", ids811, cur, pre, accountMap, revCur, revPre, isNoFilter);

        return rs;
    }

    private Map<Long, BigDecimal> processLogic(
            List<Object[]> rows,
            List<Long> ids511,
            List<Long> ids632,
            List<Long> ids641,
            List<Long> ids642,
            List<Long> ids635,
            List<Long> ids811,
            List<Long> ids911,
            List<Long> ids521
    ) {
        Set<Long> s511 = new HashSet<>(ids511);
        Set<Long> s632 = new HashSet<>(ids632);
        Set<Long> s641 = new HashSet<>(ids641);
        Set<Long> s642 = new HashSet<>(ids642);
        Set<Long> s635 = new HashSet<>(ids635);
        Set<Long> s811 = new HashSet<>(ids811);
        Set<Long> s911 = new HashSet<>(ids911);
        Set<Long> s521 = new HashSet<>(ids521);

        Map<Long, BigDecimal> rs = new HashMap<>();
        if (rows == null || rows.isEmpty()) {
            return rs;
        }

        for (Object[] r : rows) {
            if (r == null || r.length < 3 || r[0] == null || r[1] == null || r[2] == null) {
                continue;
            }

            Long dr = ((Number) r[0]).longValue();
            Long cr = ((Number) r[1]).longValue();
            BigDecimal amt = (BigDecimal) r[2];

            // Doanh thu: Nợ 511 / Có 911 hoặc Có 521
            if (s511.contains(dr) && (s911.contains(cr) || s521.contains(cr))) {
                rs.merge(dr, amt, BigDecimal::add);
                continue;
            }

            // Chi phí: Nợ 911 / Có 632,641,642,635,811
            if (s911.contains(dr) &&
                    (s632.contains(cr) || s641.contains(cr) || s642.contains(cr) || s635.contains(cr) || s811.contains(cr))) {
                rs.merge(cr, amt, BigDecimal::add);
            }
        }

        return rs;
    }

    private Map<String, List<Long>> groupByPrefix(List<ErpAccountDTO> accounts) {
        List<String> prefixes = List.of("511", "632", "641", "642", "635", "811", "911", "521");

        return prefixes.stream().collect(Collectors.toMap(
                Function.identity(),
                p -> accounts.stream()
                        .filter(Objects::nonNull)
                        .filter(a -> a.getAccountCode() != null && a.getAccountCode().startsWith(p))
                        .map(ErpAccountDTO::getId)
                        .distinct()
                        .toList()
        ));
    }

    private void addGroupWithIndex(
            List<ProfitLossReportDTO> rs,
            String index,
            String label,
            List<Long> ids,
            Map<Long, BigDecimal> cur,
            Map<Long, BigDecimal> pre,
            Map<Long, ErpAccountDTO> accountMap,
            BigDecimal totalCur,
            BigDecimal totalPre,
            boolean isNoFilter
    ) {
        if (ids == null || ids.isEmpty()) {
            return;
        }

        BigDecimal curVal = ENumberUtils.sum(ids, cur);
        BigDecimal preVal = ENumberUtils.sum(ids, pre);

        rs.add(row(index, label, null, curVal, preVal, totalCur, totalPre, true, 0));
        addDetail(rs, index, ids, cur, pre, accountMap, totalCur, totalPre, isNoFilter);
    }

    private void addDetail(
            List<ProfitLossReportDTO> rs,
            String parent,
            List<Long> ids,
            Map<Long, BigDecimal> cur,
            Map<Long, BigDecimal> pre,
            Map<Long, ErpAccountDTO> accountMap,
            BigDecimal totalCur,
            BigDecimal totalPre,
            boolean isNoFilter
    ) {
        if (ids == null || ids.isEmpty()) {
            return;
        }

        AtomicInteger c = new AtomicInteger(1);

        ids.stream()
                .filter(accountMap::containsKey)
                .sorted(Comparator.comparing(id -> {
                    ErpAccountDTO a = accountMap.get(id);
                    return a != null && a.getAccountCode() != null ? a.getAccountCode() : "";
                }))
                .forEach(id -> {
                    BigDecimal vCur = cur.getOrDefault(id, BigDecimal.ZERO);
                    BigDecimal vPre = pre.getOrDefault(id, BigDecimal.ZERO);

                    // Có lọc accountIds -> ẩn dòng 0/0
                    // Không lọc accountIds -> hiện hết kể cả 0/0
                    if (!isNoFilter
                            && BigDecimal.ZERO.compareTo(vCur) == 0
                            && BigDecimal.ZERO.compareTo(vPre) == 0) {
                        return;
                    }

                    ErpAccountDTO a = accountMap.get(id);
                    String code = a != null ? a.getAccountCode() : "";
                    String name = a != null ? a.getAccountName() : "";

                    rs.add(row(
                            parent + "." + c.getAndIncrement(),
                            code + " - " + name,
                            code,
                            vCur,
                            vPre,
                            totalCur,
                            totalPre,
                            false,
                            1
                    ));
                });
    }

    private ProfitLossReportDTO row(
            String index,
            String label,
            String code,
            BigDecimal cur,
            BigDecimal pre,
            BigDecimal totalCur,
            BigDecimal totalPre,
            boolean header,
            int level
    ) {
        BigDecimal valCur = cur != null ? cur : BigDecimal.ZERO;
        BigDecimal valPre = pre != null ? pre : BigDecimal.ZERO;
        BigDecimal baseCur = totalCur != null ? totalCur : BigDecimal.ZERO;
        BigDecimal basePre = totalPre != null ? totalPre : BigDecimal.ZERO;

        ProfitLossReportDTO d = new ProfitLossReportDTO();
        d.setIndex(index);
        d.setLabel(label);
        d.setAccountCode(code);

        d.setValCur(valCur);
        d.setValPre(valPre);

        d.setPercentCur(ENumberUtils.percent(valCur, baseCur));
        d.setPercentPre(ENumberUtils.percent(valPre, basePre));

        BigDecimal diff = valCur.subtract(valPre);
        d.setDiffAmount(diff);
        d.setDiffRate(ENumberUtils.diffRate(diff, valPre));

        d.setIsHeader(header);
        d.setLevel(level);
        return d;
    }
}
