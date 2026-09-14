package com.xdp.erp.accounting.service.export;

import com.xdp.cache.service.XdpCache;
import com.xdp.cache.service.XdpCacheManager;
import com.xdp.erp.accounting.dto.reportDetailAccount.DetailAccountDTO;
import com.xdp.erp.accounting.dto.reportDetailAccount.ReportDetailAccountDTO;
import com.xdp.erp.accounting.model.*;
import com.xdp.erp.accounting.process.ExcelHeader;
import com.xdp.erp.accounting.process.ExcelRow;
import com.xdp.erp.accounting.repo.*;
import com.xdp.erp.accounting.request.export.GLReportRequest;
import com.xdp.erp.accounting.request.export.ReportRequest;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.erp.accounting.utils.CommonUtils;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.erp.accounting.utils.ConstantsAccounting;
import com.xdp.erp.accounting.utils.DateTimeUtils;
import com.xdp.erp.accounting.utils.excel_helper.ExcelUtils;
import com.xdp.erp.accounting.utils.excel_helper.dto.OutputStreamDTO;
import com.xdp.md.sdk.dto.erp.*;

import com.xdp.md.sdk.dto.UnitDTO;import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.MapperUtils;
import com.xdp.lib.utils.StaticContextAccessor;
import jakarta.annotation.PostConstruct;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.*; 
import java.time.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static com.xdp.erp.accounting.utils.excel_helper.ExcelUtils.getDateString;

@Service
@RequiredArgsConstructor
@Transactional
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ReportDetailAccountServiceV2 {
    static Logger LOGGER = LoggerFactory.getLogger(ReportDetailAccountServiceV2.class);

    final OffsettingAccountHistoryRepo offsettingAccountHistoryRepo;
    final OffsettingItemRepo offsettingDetailRepo;
    final ArTransHeaderRepo arTransHeaderRepo;
    final ApTransHeaderRepo apTransHeaderRepo;
    final ArTransDetailsRepo arTransDetailsRepo;
    final ApTransDetailsRepo apTransDetailsRepo;
    final GlTransDetailsRepo glTransDetailsRepo;

    final ErpMdModuleService erpMdModuleService;

    @Value("${cache.expireAfter}")
    String expireAfter;

    XdpCache<String, List<PeriodDTO>> listPeriodBeforeByCache;
    XdpCache<String, List<PeriodDTO>> listPeriodCache;
    XdpCache<String, List<ErpAccountDTO>> listAccountCache;
    XdpCache<String, List<DocumentTypeDTO>> listDocumentTypeCache;
    XdpCache<String, List<OffsettingAccountHistory>> listAccountHistoryCache;
    XdpCache<String, List<OffsettingAccountHistory>> listAccountHistoryPeriodBeforeCache;
    XdpCache<String, List<DetailAccountDTO>> listDetailAccountCache;
    XdpCache<String, List<ArTransHeader>> listARTransHeaderCache;
    XdpCache<String, List<ApTransHeader>> listAPTransHeaderCache;
    XdpCache<String, List<ArTransDetails>> listARTransDetailsCache;
    XdpCache<String, List<ApTransDetails>> listAPTransDetailsCache;
    XdpCache<String, List<GlTransDetails>> listGLTransDetailsCache;

    @PostConstruct
    public void init() {
        listPeriodBeforeByCache = new XdpCache<>(expireAfter, 1000L);
        listPeriodCache = new XdpCache<>(expireAfter, 1000L);
        listAccountCache = new XdpCache<>(expireAfter, 1000L);
        listDocumentTypeCache = new XdpCache<>(expireAfter, 1000L);
        listAccountHistoryCache = new XdpCache<>(expireAfter, 1000L);
        listAccountHistoryPeriodBeforeCache = new XdpCache<>(expireAfter, 1000L);
        listDetailAccountCache = new XdpCache<>(expireAfter, 1000L);
        listARTransHeaderCache = new XdpCache<>(expireAfter, 1000L);
        listAPTransHeaderCache = new XdpCache<>(expireAfter, 1000L);
        listARTransDetailsCache = new XdpCache<>(expireAfter, 1000L);
        listAPTransDetailsCache = new XdpCache<>(expireAfter, 1000L);
        listGLTransDetailsCache = new XdpCache<>(expireAfter, 1000L);
    }

    /**
     * Báo cáo nhiều số dư tài khoản chi tiết
     */
    public List<ReportDetailAccountDTO> reportDetailAccounts(Long cid, String uid, ReportRequest request) {
        List<ReportDetailAccountDTO> reportDetailAccountDTOs = new ArrayList<>();

        if (ObjectUtils.isEmpty(request)) {
            throw new BusinessException(Constants.ValidationCode.common_input_validate_not_blank_request);
        }

        if (ObjectUtils.isEmpty(request.getAccountIds())) {
            throw new BusinessException(Constants.ValidationCode.common_input_validate_not_blank_account_id);
        }

        if (ObjectUtils.isEmpty(request.getFromDate())
                || ObjectUtils.isEmpty(request.getToDate())) {
            throw new BusinessException(Constants.ValidationCode.common_input_validate_not_blank_from_to_date);
        }

        if (ObjectUtils.isEmpty(request.getIsCache())) {
            request.setIsCache(false);
        }

        Long sumValueAccountIds = request.getAccountIds().stream().mapToLong(Long::longValue).sum();

        // Lay thong tin Tu ky
        PeriodDTO fromPeriodDTO = erpMdModuleService.getPeriodByDate(cid, uid, request.getFromDate());
        if (ObjectUtils.isEmpty(fromPeriodDTO)) {
            throw new BusinessException(Constants.ValidationCode.period_not_found);
        }

        // Lay thong tin Danh sach Ky hach toan truoc
        List<PeriodDTO> periodBeforeDTOs = getPeriodBeforeByCache(cid, uid, fromPeriodDTO.getId(), request);
        Set<Long> periodBeforeIds = CommonUtils.extractSetValues(periodBeforeDTOs, PeriodDTO::getId);

        // Lay thong tin Danh sach Ky hach toan
        List<PeriodDTO> periodDTOs = getPeriodByCache(cid, uid, request);
        Map<Long, PeriodDTO> periodDTOByMap = CommonUtils.collectToMap(
                periodDTOs,
                PeriodDTO::getId,
                Function.identity(),
                Comparator.comparing(PeriodDTO::getCreateDate).reversed()
        );

        // Lay thong tin Danh sach Tai khoan
        List<ErpAccountDTO> accountDTOs = getAccountByCache(cid, sumValueAccountIds, request, uid);
        Map<Long, ErpAccountDTO> accountDTOByMap = CommonUtils.collectToMap(
                accountDTOs,
                ErpAccountDTO::getId,
                Function.identity(),
                Comparator.comparing(ErpAccountDTO::getCreateDate).reversed()
        );

        // Lay thong tin Loai giay to
        List<DocumentTypeDTO> documentTypeDTOs = getDocumentTypeByCache(cid, uid, request);
        Map<Long, DocumentTypeDTO> documentTypeDTOByMap = CommonUtils.collectToMap(
                documentTypeDTOs,
                DocumentTypeDTO::getId,
                Function.identity(),
                Comparator.comparing(DocumentTypeDTO::getCreateDate).reversed()
        );

        // Lay thong tin Danh sach Lich su tai khoan
        List<OffsettingAccountHistory> accountHistories = getAccountHistoryByCache(
                cid, fromPeriodDTO.getId(), sumValueAccountIds, request
        );
        Map<Long, OffsettingAccountHistory> accountHistoryByMap = CommonUtils.collectToMap(
                accountHistories,
                OffsettingAccountHistory::getAccountId,
                Function.identity(),
                Comparator.comparing(OffsettingAccountHistory::getCreateDate).reversed()
        );

        // Lay thong tin Danh sach Lich su tai khoan cua Ky truoc
        List<OffsettingAccountHistory> accHisPeriodsBefore = getAccountHistoryBeforeByCache(
                cid, sumValueAccountIds, periodBeforeIds, request
        );
        Map<Long, List<OffsettingAccountHistory>> accHisPeriodsBeforeByMap = CommonUtils.groupingBy(
                accHisPeriodsBefore,
                OffsettingAccountHistory::getAccountId
        );

        // Lay thong tin Danh sach Chi tiet Tai khoan
        List<DetailAccountDTO> detailAccountDTOs = getDetailAccountByCache(cid, sumValueAccountIds, request);

        List<Long> funcIds = CommonUtils.extractListValues(detailAccountDTOs, DetailAccountDTO::getFuncId);
        Long sumFuncIds = funcIds.stream().mapToLong(Long::longValue).sum();

        List<Long> referenceIds = detailAccountDTOs.stream()
                .flatMap(dto -> Stream.of(dto.getReferenceCreditId(), dto.getReferenceDebitId()))
                .toList();
        Long sumReferenceIds = referenceIds.stream().mapToLong(Long::longValue).sum();

        // Lay thong tin Danh sach AR boi funcIds
        List<ArTransHeader> arTransHeaders = getARTransHeaderByCache(cid, sumFuncIds, funcIds, request);
        Map<Long, ArTransHeader> arTransHeaderByMap = CommonUtils.collectToMap(
                arTransHeaders,
                ArTransHeader::getId,
                Function.identity(),
                Comparator.comparing(ArTransHeader::getCreateDate).reversed()
        );

        // Lay thong tin Danh sach AP boi funcIds
        List<ApTransHeader> apTransHeaders = getAPTransHeaderByCache(cid, sumFuncIds, funcIds, request);
        Map<Long, ApTransHeader> apTransHeaderByMap = CommonUtils.collectToMap(
                apTransHeaders,
                ApTransHeader::getId,
                Function.identity(),
                Comparator.comparing(ApTransHeader::getCreateDate).reversed()
        );

        // Lay thong tin Danh sach AR boi referenceIds
        List<ArTransDetails> arTransDetails = getARTransDetailsByCache(cid, sumReferenceIds, referenceIds, request);
        Map<Long, ArTransDetails> arTransDetailByMap = CommonUtils.collectToMap(
                arTransDetails,
                ArTransDetails::getId,
                Function.identity(),
                Comparator.comparing(ArTransDetails::getCreateDate).reversed()
        );

        // Lay thong tin Danh sach AP boi referenceIds
        List<ApTransDetails> apTransDetails = getAPTransDetailsByCache(cid, sumReferenceIds, referenceIds, request);
        Map<Long, ApTransDetails> apTransDetailByMap = CommonUtils.collectToMap(
                apTransDetails,
                ApTransDetails::getId,
                Function.identity(),
                Comparator.comparing(ApTransDetails::getCreateDate).reversed()
        );

        // Lay thong tin Danh sach GL boi referenceIds
        List<GlTransDetails> glTransDetails = getGLTransDetailsByCache(cid, sumReferenceIds, referenceIds, request);
        Map<Long, GlTransDetails> glTransDetailsMap = CommonUtils.collectToMap(
                glTransDetails,
                GlTransDetails::getId,
                Function.identity(),
                Comparator.comparing(GlTransDetails::getCreateDate).reversed()
        );

        for (Long accountId : request.getAccountIds()) {
            ReportDetailAccountDTO reportDetailAccountDTO = new ReportDetailAccountDTO();

            ErpAccountDTO accountDTO = accountDTOByMap.getOrDefault(accountId, new ErpAccountDTO());
            reportDetailAccountDTO.setAccountId(accountDTO.getId());
            reportDetailAccountDTO.setAccountCode(accountDTO.getAccountCode());
            reportDetailAccountDTO.setAccountName(accountDTO.getAccountName());

            OffsettingAccountHistory accountHistory = accountHistoryByMap.getOrDefault(accountId, null);
            List<OffsettingAccountHistory> accountHistoriesPeriodsBefore = accHisPeriodsBeforeByMap.getOrDefault(accountId, new ArrayList<>());

            // openingDebitBalance/openingCreditBalance và closingDebitBalance/closingCreditBalance của
            // offsetting_account_history đều lưu không âm (2 cột tách biệt) — khác ptdDebitBalance/
            // ptdCreditBalance bên AccountHistory (cột Có mang dấu âm) — nên quy về số dư ròng có dấu
            // (dương = dư Nợ, âm = dư Có) bằng debit - credit thay vì cộng trực tiếp.
            if (ObjectUtils.isNotEmpty(accountHistory)) {
                BigDecimal sumAmount = nullSafe(accountHistory.getOpeningDebitBalance()).subtract(nullSafe(accountHistory.getOpeningCreditBalance()));
                reportDetailAccountDTO.setPtdOpenAmount(sumAmount);
            } else if (ObjectUtils.isNotEmpty(accountHistoriesPeriodsBefore)) {
                Comparator<OffsettingAccountHistory> comParseAccount = (f1, f2) -> {
                    PeriodDTO periodDTO1 = periodDTOByMap.get(f1.getPeriodId());
                    PeriodDTO periodDTO2 = periodDTOByMap.get(f2.getPeriodId());
                    return periodDTO1.getStartDate().compareTo(periodDTO2.getStartDate());
                };

                accountHistoriesPeriodsBefore.sort(comParseAccount);

                accountHistory = accountHistoriesPeriodsBefore.stream().reduce((first, second) -> second).orElse(null);

                BigDecimal sumAmount = ObjectUtils.isNotEmpty(accountHistory)
                        ? nullSafe(accountHistory.getClosingDebitBalance()).subtract(nullSafe(accountHistory.getClosingCreditBalance()))
                        : BigDecimal.ZERO;
                reportDetailAccountDTO.setPtdOpenAmount(sumAmount);
            }

            BigDecimal balance = reportDetailAccountDTO.getPtdOpenAmount();
            BigDecimal totalDebitAmount = BigDecimal.ZERO;
            BigDecimal totalCreditAmount = BigDecimal.ZERO;
            BigDecimal sumCreditTopLine = BigDecimal.ZERO;
            BigDecimal sumDebitTopLine = BigDecimal.ZERO;

            if (reportDetailAccountDTO.getPtdOpenAmount().compareTo(BigDecimal.ZERO) < 0) {
                sumCreditTopLine = reportDetailAccountDTO.getPtdOpenAmount();
            } else if (reportDetailAccountDTO.getPtdOpenAmount().compareTo(BigDecimal.ZERO) > 0) {
                sumDebitTopLine = reportDetailAccountDTO.getPtdOpenAmount();
            }

            List<DetailAccountDTO> detailAccountResponse = new ArrayList<>();

            List<DetailAccountDTO> detailCreditAccountDTOs = CommonUtils.filterBy(
                    detailAccountDTOs,
                    item -> Objects.equals(item.getCreditAccountId(), accountId)
            );

            List<DetailAccountDTO> detailDebitAccountDTOs = CommonUtils.filterBy(
                    detailAccountDTOs,
                    item -> Objects.equals(item.getDebitAccountId(), accountId)
            );

            Set<DetailAccountDTO> detailAccountDTOS = new HashSet<>();
            detailAccountDTOS.addAll(detailCreditAccountDTOs);
            detailAccountDTOS.addAll(detailDebitAccountDTOs);

            // Sap xep postingDate va ocDate su dung Comparator neu == null ---> Se bi sep vao cuoi cung
            detailAccountDTOS = detailAccountDTOS
                    .stream()
                    .sorted(Comparator
                            .comparing(DetailAccountDTO::getPostingDate, Comparator.nullsFirst(Comparator.naturalOrder()))
                            .thenComparing(DetailAccountDTO::getDocDate, Comparator.nullsLast(Comparator.naturalOrder()))
                            .thenComparing(DetailAccountDTO::getDocumentNumber, Comparator.nullsLast(Comparator.naturalOrder())) // Thêm so sánh documentType
                    )
                    .collect(Collectors.toCollection(LinkedHashSet::new));

            for (DetailAccountDTO dto : detailAccountDTOS) {
                if (ObjectUtils.isNotEmpty(dto.getFuncId())) {
                    if (arTransHeaderByMap.containsKey(dto.getFuncId())) {
                        if (!arTransHeaderByMap.get(dto.getFuncId()).getCancelStatus().equals(Constants.CANCEL_STATUS_NORMAL)) {
                            continue;
                        }
                    } else if (apTransHeaderByMap.containsKey(dto.getFuncId())) {
                        if (!apTransHeaderByMap.get(dto.getFuncId()).getCancelStatus().equals(Constants.CANCEL_STATUS_NORMAL)) {
                            continue;
                        }
                    }
                }

                DocumentTypeDTO documentTypeDTO = documentTypeDTOByMap.getOrDefault(dto.getDocTypeId(), new DocumentTypeDTO());
                dto.setDocTypeCode(documentTypeDTO.getTypeCode());
                dto.setDocTypeName(documentTypeDTO.getTypeName());

                if (ObjectUtils.isNotEmpty(accountDTO)
                        && ObjectUtils.isNotEmpty(accountDTO.getReconAccountType())
                        && Objects.equals(accountDTO.getReconAccountType(), Constants.RECON_ACCOUNT_TYPE.customer.v())) {
                    if (!Objects.equals(dto.getCreditAccountId(), dto.getDebitAccountId())) {
                        LOGGER.info("---> reportDetailAccounts() ---> CreditAccountId: {}, DebitAccountId: {}",
                                dto.getCreditAccountId(), dto.getDebitAccountId());
                    } else {
                        if (arTransDetailByMap.containsKey(dto.getReferenceCreditId())
                                && arTransDetailByMap.containsKey(dto.getReferenceDebitId())) {
                            ArTransDetails arTransDetailCredit = arTransDetailByMap
                                    .getOrDefault(dto.getReferenceCreditId(), new ArTransDetails());

                            ArTransDetails arTransDetailDebit = arTransDetailByMap
                                    .getOrDefault(dto.getReferenceDebitId(), new ArTransDetails());

                            if (ObjectUtils.isNotEmpty(arTransDetailCredit.getCustomerId())
                                    && ObjectUtils.isNotEmpty(arTransDetailDebit.getCustomerId())
                                    && Objects.equals(arTransDetailCredit.getCustomerId(), arTransDetailDebit.getCustomerId())) {
                                continue;
                            }
                        } else {
                            continue;
                        }
                    }

                } else if (ObjectUtils.isNotEmpty(accountDTO)
                        && ObjectUtils.isNotEmpty(accountDTO.getReconAccountType())
                        && Objects.equals(accountDTO.getReconAccountType(), Constants.RECON_ACCOUNT_TYPE.vendor.v())) {
                    if (!Objects.equals(dto.getCreditAccountId(), dto.getDebitAccountId())) {
                        LOGGER.info("---> reportDetailAccounts() ---> CreditAccountId: {}, DebitAccountId: {}",
                                dto.getCreditAccountId(), dto.getDebitAccountId());
                    } else {
                        if (apTransDetailByMap.containsKey(dto.getReferenceCreditId())
                                && apTransDetailByMap.containsKey(dto.getReferenceDebitId())) {
                            ApTransDetails apTransDetailCredit = apTransDetailByMap
                                    .getOrDefault(dto.getReferenceCreditId(), new ApTransDetails());

                            ApTransDetails apTransDetailDebit = apTransDetailByMap
                                    .getOrDefault(dto.getReferenceDebitId(), new ApTransDetails());

                            if (ObjectUtils.isNotEmpty(apTransDetailCredit.getVendorId())
                                    && ObjectUtils.isNotEmpty(apTransDetailDebit.getVendorId())
                                    && Objects.equals(apTransDetailCredit.getVendorId(), apTransDetailDebit.getVendorId())) {
                                continue;
                            }
                        } else {
                            continue;
                        }
                    }
                }

                BigDecimal localAmount = dto.getLocalAmount();

                if (Objects.equals(dto.getCreditAccountId(), accountId)) {
                    dto.setOffsetAccountId(dto.getDebitAccountId());

                    ErpAccountDTO offsetAccountDTO = accountDTOByMap.getOrDefault(dto.getDebitAccountId(), new ErpAccountDTO());
                    dto.setOffsetAccountCode(offsetAccountDTO.getAccountCode());
                    dto.setOffsetAccountName(offsetAccountDTO.getAccountName());

                    if (glTransDetailsMap.containsKey(dto.getReferenceCreditId())) {
                        dto.setDescription(glTransDetailsMap.get(dto.getReferenceCreditId()).getDescription());
                    }

                    localAmount = localAmount.negate();
                    localAmount = negateValue(localAmount, dto.getPostingType());

                    dto.setCreditAmount(localAmount);
                    dto.setDebitAmount(BigDecimal.ZERO);

                    totalCreditAmount = totalCreditAmount.add(dto.getCreditAmount());

                    // Bỏ trị truyet doi
                    BigDecimal outStandingBalance = sumDebitTopLine
                            .subtract(sumCreditTopLine.multiply(new BigDecimal(-1)))
                            .add(dto.getDebitAmount())
                            .subtract(dto.getCreditAmount().multiply(new BigDecimal(-1)));

                    if (outStandingBalance.compareTo(BigDecimal.ZERO) < 0) {
                        sumDebitTopLine = BigDecimal.ZERO;
                        sumCreditTopLine = outStandingBalance;
                    } else {
                        sumDebitTopLine = outStandingBalance;
                        sumCreditTopLine = BigDecimal.ZERO;
                    }

                    dto.setOutstandingBalance(outStandingBalance);

                    detailAccountResponse.add(dto);
                }

                BigDecimal localAmountDebit = dto.getLocalAmount();

                if (Objects.equals(dto.getDebitAccountId(), accountId)) {
                    DetailAccountDTO debitDetailAccountDTO = new DetailAccountDTO();
                    MapperUtils.copy(dto, debitDetailAccountDTO);

                    debitDetailAccountDTO.setOffsetAccountId(debitDetailAccountDTO.getCreditAccountId());

                    ErpAccountDTO offsetAccountDTO = accountDTOByMap.getOrDefault(debitDetailAccountDTO.getCreditAccountId(), new ErpAccountDTO());
                    debitDetailAccountDTO.setOffsetAccountCode(offsetAccountDTO.getAccountCode());
                    debitDetailAccountDTO.setOffsetAccountName(offsetAccountDTO.getAccountName());

                    if (glTransDetailsMap.containsKey(debitDetailAccountDTO.getReferenceDebitId())) {
                        debitDetailAccountDTO.setDescription(glTransDetailsMap.get(debitDetailAccountDTO.getReferenceDebitId()).getDescription());
                    }

                    localAmountDebit = negateValue(localAmountDebit, debitDetailAccountDTO.getPostingType());

                    debitDetailAccountDTO.setDebitAmount(localAmountDebit);
                    debitDetailAccountDTO.setCreditAmount(BigDecimal.ZERO);

                    totalDebitAmount = totalDebitAmount.add(debitDetailAccountDTO.getDebitAmount());

                    BigDecimal outStandingBalance = sumDebitTopLine
                            .subtract(sumCreditTopLine.multiply(new BigDecimal(-1)))
                            .add(debitDetailAccountDTO.getDebitAmount())
                            .subtract(debitDetailAccountDTO.getCreditAmount().multiply(new BigDecimal(-1)));

                    if (outStandingBalance.compareTo(BigDecimal.ZERO) < 0) {
                        sumDebitTopLine = BigDecimal.ZERO;
                        sumCreditTopLine = outStandingBalance;
                    } else {
                        sumDebitTopLine = outStandingBalance;
                        sumCreditTopLine = BigDecimal.ZERO;
                    }

                    debitDetailAccountDTO.setOutstandingBalance(outStandingBalance);

                    detailAccountResponse.add(debitDetailAccountDTO);
                }
            }
            balance = balance.subtract(totalCreditAmount.multiply(new BigDecimal(-1))).add(totalDebitAmount);

            reportDetailAccountDTO.setTotalCreditAmount(totalCreditAmount);
            reportDetailAccountDTO.setTotalDebitAmount(totalDebitAmount);
            reportDetailAccountDTO.setDetailAccountDTOs(detailAccountResponse);
            reportDetailAccountDTO.setPtdEndAmount(balance);
            reportDetailAccountDTOs.add(reportDetailAccountDTO);
        }

        return reportDetailAccountDTOs;
    }

    /**
     * In & Kết xuất ---> Báo cáo nhiều số dư tài khoản chi tiết ---> In ra nhiều file theo nhiều accountIds
     */
    public ResponseEntity<?> exportDataReportDetailAccounts(Long cid, String uid, MultipartFile file, String jsonData) {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException(Constants.ValidationCode.not_input);
        }

        GLReportRequest reportRequest = convertJsonToDTO(jsonData);

        List<ReportDetailAccountDTO> reportDTOs = reportDetailAccounts(cid, uid, reportRequest);

        if (ObjectUtils.isEmpty(reportDTOs)) {
            throw new BusinessException(Constants.ValidationCode.common_export_not_found_data);
        }

        // Custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(com.xdp.document.utils.Constants.ALIGN_KEY, com.xdp.document.utils.Constants.ALIGN_LEFT_KEY);

        Map<String, Object> styleFontLeft = Map.of(
                com.xdp.document.utils.Constants.ALIGN_KEY, com.xdp.document.utils.Constants.ALIGN_LEFT_KEY,
                com.xdp.document.utils.Constants.FONT_STYLE_KEY, List.of("B") // B, U, I
        );
        Map<String, Object> styleFontRight = Map.of(
                com.xdp.document.utils.Constants.ALIGN_KEY, com.xdp.document.utils.Constants.ALIGN_RIGHT_KEY,
                com.xdp.document.utils.Constants.FONT_STYLE_KEY, List.of("B") // B, U, I
        );

        String fileName = "Bao cao So chi tiet Tai khoan";
        String fileNamePart = "Báo cáo Sổ chi tiết Tài khoản";
        List<OutputStreamDTO> outputStreamDTOs = new ArrayList<>();

        reportDTOs.forEach(reportDTO -> {
            AtomicReference<Double> lengthDebitAmount = new AtomicReference<>(com.xdp.document.utils.Constants.DEFAULT_COLUMN_WIDTH);
            AtomicReference<Double> lengthCreditAmount = new AtomicReference<>(com.xdp.document.utils.Constants.DEFAULT_COLUMN_WIDTH);
            AtomicReference<Double> lengthOutstandingBalance = new AtomicReference<>(com.xdp.document.utils.Constants.DEFAULT_COLUMN_WIDTH);
            AtomicReference<Double> lengthRedundantBalance = new AtomicReference<>(com.xdp.document.utils.Constants.DEFAULT_COLUMN_WIDTH);

            String fileNamePartDetail = fileNamePart + "_(" + reportDTO.getAccountCode() + ")";

            List<ExcelRow> excelRows = new ArrayList<>();

            // Thêm dòng Số dư đầu kỳ
            GLAccountBalanceService.addBalanceRow(
                    excelRows,
                    lengthOutstandingBalance,
                    lengthRedundantBalance,
                    "Số dư đầu kỳ",
                    reportDTO.getPtdOpenAmount(),
                    "outstandingBalance",
                    "redundantBalance",
                    styleFontLeft,
                    styleFontRight
            );

            // Thêm dòng Cộng số phát sinh
            GLAccountBalanceService.addBalanceRow(
                    excelRows,
                    lengthDebitAmount,
                    lengthCreditAmount,
                    "Cộng số phát sinh",
                    reportDTO.getTotalDebitAmount(),
                    reportDTO.getTotalCreditAmount(),
                    "debitAmount",
                    "creditAmount",
                    styleFontLeft,
                    styleFontRight
            );

            // Thêm dòng Số dư cuối kỳ
            GLAccountBalanceService.addBalanceRow(
                    excelRows,
                    lengthOutstandingBalance,
                    lengthRedundantBalance,
                    "Số dư cuối kỳ",
                    reportDTO.getPtdEndAmount(),
                    "outstandingBalance",
                    "redundantBalance",
                    styleFontLeft,
                    styleFontRight
            );

            AtomicInteger rowIndex = new AtomicInteger(1);

            List<DetailAccountDTO> reportDetailDTOs = reportDTO.getDetailAccountDTOs();
            List<ExcelRow> childExcelRows = reportDetailDTOs
                    .stream()
                    .map(dto -> {
                        Map<String, Object> rowData = new LinkedHashMap<>();
                        rowData.put("stt", rowIndex.getAndIncrement());
                        rowData.put("docDate", getDateString(dto.getDocDate()));
                        rowData.put("postingDate", getDateString(dto.getPostingDate()));
                        rowData.put("docTypeName", dto.getDocTypeName());
                        rowData.put("documentNumber", dto.getDocumentNumber());
                        rowData.put("description", dto.getDescription());
                        rowData.put("offsetAccountCode", dto.getOffsetAccountCode());

                        if (ObjectUtils.isNotEmpty(dto.getPostingType())) {
                            BigDecimal creditAmount;
                            BigDecimal debitAmount = switch (dto.getPostingType()) {
                                case 1, 2 -> {
                                    creditAmount = ObjectUtils.isNotEmpty(dto.getCreditAmount())
                                            ? dto.getCreditAmount().abs()
                                            : BigDecimal.ZERO;
                                    yield ObjectUtils.isNotEmpty(dto.getDebitAmount())
                                            ? dto.getDebitAmount()
                                            : BigDecimal.ZERO;
                                }
                                case 3 -> {
                                    creditAmount = ObjectUtils.isNotEmpty(dto.getCreditAmount())
                                            ? dto.getCreditAmount().negate()
                                            : BigDecimal.ZERO;
                                    yield ObjectUtils.isNotEmpty(dto.getDebitAmount())
                                            ? dto.getDebitAmount()
                                            : BigDecimal.ZERO;
                                }
                                default -> {
                                    creditAmount = BigDecimal.ZERO;
                                    yield BigDecimal.ZERO;
                                }
                            };

                            String valueCreditAmount = creditAmount.doubleValue() != 0 ? CommonUtils.formatAmount(creditAmount) : StringUtils.EMPTY;
                            String valueDebitAmount = debitAmount.doubleValue() != 0 ? CommonUtils.formatAmount(debitAmount) : StringUtils.EMPTY;

                            rowData.put("debitAmount", ObjectUtils.isNotEmpty(debitAmount) && !ExcelUtils.shouldDisplayBlank(debitAmount) ? debitAmount.abs() : null);
                            rowData.put("creditAmount", ObjectUtils.isNotEmpty(creditAmount) && !ExcelUtils.shouldDisplayBlank(creditAmount) ? creditAmount.abs() : null);

                            lengthDebitAmount.updateAndGet(v -> Math.max(v, valueDebitAmount.length()));
                            lengthCreditAmount.updateAndGet(v -> Math.max(v, valueCreditAmount.length()));
                        } else {
                            rowData.put("debitAmount", null);
                            rowData.put("creditAmount", null);
                        }

                        BigDecimal amountBalance = ObjectUtils.isNotEmpty(dto.getOutstandingBalance())
                                ? dto.getOutstandingBalance()
                                : BigDecimal.ZERO;
                        String valueBalance;

                        if (amountBalance.doubleValue() > 0) {
                            valueBalance = CommonUtils.formatAmount(amountBalance);
                            rowData.put("outstandingBalance", ObjectUtils.isNotEmpty(amountBalance) && !ExcelUtils.shouldDisplayBlank(amountBalance) ? amountBalance.abs() : null);
                            lengthOutstandingBalance.updateAndGet(v -> Math.max(v, valueBalance.length()));
                        } else if (amountBalance.doubleValue() < 0) {
                            valueBalance = CommonUtils.formatAmount(amountBalance.abs());
                            rowData.put("redundantBalance", ObjectUtils.isNotEmpty(amountBalance) && !ExcelUtils.shouldDisplayBlank(amountBalance) ? amountBalance.abs() : null);
                            lengthRedundantBalance.updateAndGet(v -> Math.max(v, valueBalance.length()));
                        } else {
                            rowData.put("outstandingBalance", null);
                            rowData.put("redundantBalance", null);
                        }

                        ExcelRow childExcelRow = new ExcelRow();
                        childExcelRow.setStyle(styleAlignLeft);
                        childExcelRow.setData(rowData);

                        return childExcelRow;
                    })
                    .toList();

            excelRows.addAll(1, childExcelRows);

            Map<String, Object> styleWidthRow = new LinkedHashMap<>();
            styleWidthRow.put("description", 40D);
            styleWidthRow.put("debitAmount", lengthDebitAmount.get());
            styleWidthRow.put("creditAmount", lengthCreditAmount.get());
            styleWidthRow.put("outstandingBalance", lengthOutstandingBalance.get());
            styleWidthRow.put("redundantBalance", lengthRedundantBalance.get());

            List<ExcelHeader> excelHeaders = GLAccountBalanceService
                    .renderExcelHeaderReportAccountBalanceDetail(styleWidthRow);

            Map<String, Object> listDataFieldsTemplate = new HashMap<>();

            String companyName = "", companyAddress = "", currencyName = "";

            Map<String, Object> companyCodeDTO = erpMdModuleService.getCompanyById(cid, uid);

            if (companyCodeDTO != null) {
//            CurrencyDTO currencyDTO = erpMdModuleService.findCurrencyDTOById(cid, uid, (Long) companyCodeDTO.get("localCurrencyId"));
                UnitDTO unitDTO = erpMdModuleService.getUnitById(cid, uid, (Long) companyCodeDTO.get("localCurrencyId"));                companyName = (companyCodeDTO.get("companyName") == null) ? "" : (String) companyCodeDTO.get("companyName");
                companyAddress = (companyCodeDTO.get("address") == null) ? "" : (String) companyCodeDTO.get("address");
                currencyName = unitDTO.getName();

            }

            String account = reportDTO.getAccountName() == null ? "" : reportDTO.getAccountName();

            listDataFieldsTemplate.put("companyName", companyName);
            listDataFieldsTemplate.put("companyAddress", companyAddress);
            listDataFieldsTemplate.put("localCurrency", currencyName);
            listDataFieldsTemplate.put("account", account);
            listDataFieldsTemplate.put("reportName", ConstantsAccounting.getLocalisedText("acc-balance-detail-rp").toUpperCase());
            listDataFieldsTemplate.put("createDate", DateTimeUtils.getDateTimeNow());
            listDataFieldsTemplate.put("fromDate", getDateString(reportRequest.getFromDate()));
            listDataFieldsTemplate.put("toDate", getDateString(reportRequest.getToDate()));

            try {
                OutputStreamDTO outputStreamDTO = ExcelUtils.processOutputStreamDTO(
                        file, listDataFieldsTemplate, excelHeaders, excelRows,
                        reportRequest.getExportType(), fileNamePartDetail, -1
                );
                outputStreamDTOs.add(outputStreamDTO);
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });

        return ExcelUtils.processCreateFileZip(outputStreamDTOs, fileName);
    }

    private GLReportRequest convertJsonToDTO(String jsonData) {
        GLReportRequest reportRequest = ExcelUtils.convertJsonToDTO(jsonData, GLReportRequest.class);

        if (ObjectUtils.isEmpty(reportRequest.getExportType()) || reportRequest.getExportType().equals(StringUtils.EMPTY)) {
            throw new BusinessException(Constants.ValidationCode.common_export_not_found_file);
        }

        return reportRequest;
    }

    private BigDecimal negateValue(BigDecimal value, int postingType) {
        if (postingType == Constants.TRANSACTION_POSTING_TYPE.negative.v()) {
            return value.negate();
        }
        return value;
    }

    private List<PeriodDTO> getPeriodBeforeByCache(Long cid, String uid, Long periodId, ReportRequest request) {
        List<PeriodDTO> periodBeforeDTOs = new ArrayList<>();
        try {
            String keyCache = "ERP#" + cid + "#PeriodBefore#" + periodId;
            if (Boolean.TRUE.equals(request.getIsCache())) {
                periodBeforeDTOs = this.listPeriodBeforeByCache.get(keyCache);
            }
            if (ObjectUtils.isEmpty(periodBeforeDTOs)) {
                periodBeforeDTOs = erpMdModuleService.getBeforePeriod(cid, uid, periodId);

                if (Boolean.TRUE.equals(request.getIsCache())) {
                    String description = "Get Before Period DTOs. Cache key: " + keyCache;
                    putCache(keyCache, description, this.listPeriodBeforeByCache, periodBeforeDTOs);
                }
            }
        } catch (Exception e) {
            LOGGER.info(e.getMessage());
        }
        return periodBeforeDTOs;
    }

    private List<PeriodDTO> getPeriodByCache(Long cid, String uid, ReportRequest request) {
        List<PeriodDTO> periodDTOs = new ArrayList<>();
        try {
            String keyCache = "ERP#" + cid + "#Period#";
            if (Boolean.TRUE.equals(request.getIsCache())) {
                periodDTOs = this.listPeriodCache.get(keyCache);
            }
            if (ObjectUtils.isEmpty(periodDTOs)) {
                periodDTOs = erpMdModuleService.getAllPeriodDTO(cid, uid);

                if (Boolean.TRUE.equals(request.getIsCache())) {
                    String description = "Get Period DTOs. Cache key: " + keyCache;
                    putCache(keyCache, description, this.listPeriodCache, periodDTOs);
                }
            }
        } catch (Exception e) {
            LOGGER.info(e.getMessage());
        }
        return periodDTOs;
    }

    private List<ErpAccountDTO> getAccountByCache(Long cid, Long sumValueAccountIds, ReportRequest request, String  uid) {
        List<ErpAccountDTO> accountDTOs = new ArrayList<>();
        try {
            // String keyCache = "ERP#" + cid + "#Account#" + sumValueAccountIds;
            String keyCache = "ERP#" + cid + "#Account#";
            if (Boolean.TRUE.equals(request.getIsCache())) {
                accountDTOs = this.listAccountCache.get(keyCache);
            }
            if (ObjectUtils.isEmpty(accountDTOs)) {
                accountDTOs = erpMdModuleService.getAllAccountByCid(cid, uid);
                /*accountDTOs = CommonUtils.filterBy(
                        accountDTOs,
                        item -> ObjectUtils.isNotEmpty(request.getAccountIds())
                                && request.getAccountIds().contains(item.getId())
                );*/

                if (Boolean.TRUE.equals(request.getIsCache())) {
                    String description = "Get Account DTOs. Cache key: " + keyCache;
                    putCache(keyCache, description, this.listAccountCache, accountDTOs);
                }
            }
        } catch (Exception e) {
            LOGGER.info(e.getMessage());
        }
        return accountDTOs;
    }

    private List<DocumentTypeDTO> getDocumentTypeByCache(Long cid, String uid, ReportRequest request) {
        List<DocumentTypeDTO> documentTypeDTOs = new ArrayList<>();
        try {
            String keyCache = "ERP#" + cid + "#DocumentType#";
            if (Boolean.TRUE.equals(request.getIsCache())) {
                documentTypeDTOs = this.listDocumentTypeCache.get(keyCache);
            }
            if (ObjectUtils.isEmpty(documentTypeDTOs)) {
                documentTypeDTOs = erpMdModuleService.getAllDocumentType(cid, uid);

                if (Boolean.TRUE.equals(request.getIsCache())) {
                    String description = "Get Document Type DTOs. Cache key: " + keyCache;
                    putCache(keyCache, description, this.listDocumentTypeCache, documentTypeDTOs);
                }
            }
        } catch (Exception e) {
            LOGGER.info(e.getMessage());
        }
        return documentTypeDTOs;
    }

    private List<OffsettingAccountHistory> getAccountHistoryByCache(Long cid, Long periodId, Long sumValueAccountIds,
                                                          ReportRequest request) {
        List<OffsettingAccountHistory> accountHistories = new ArrayList<>();
        try {
            String keyCache = "ERP#" + cid + "#OffsettingAccountHistory#" + periodId + "#" + sumValueAccountIds;
            if (Boolean.TRUE.equals(request.getIsCache())) {
                accountHistories = this.listAccountHistoryCache.get(keyCache);
            }
            if (ObjectUtils.isEmpty(accountHistories)) {
                accountHistories = offsettingAccountHistoryRepo.findByCompanyIdAndAccountIdInAndPeriodIdInAndStatus(
                        cid, new ArrayList<>(request.getAccountIds()), List.of(periodId), Constants.ENTITY_ACTIVE
                );

                if (Boolean.TRUE.equals(request.getIsCache())) {
                    String description = "Get Account Histories. Cache key: " + keyCache;
                    putCache(keyCache, description, this.listAccountHistoryCache, accountHistories);
                }
            }
        } catch (Exception e) {
            LOGGER.info(e.getMessage());
        }
        return accountHistories;
    }

    private List<OffsettingAccountHistory> getAccountHistoryBeforeByCache(Long cid, Long sumValueAccountIds,
                                                                Set<Long> periodBeforeIds, ReportRequest request) {
        List<OffsettingAccountHistory> accountHistories = new ArrayList<>();
        try {
            long sumPeriodBeforeIds = periodBeforeIds.stream().mapToLong(Long::longValue).sum();
            String keyCache = "ERP#" + cid + "#OffsettingAccountHistory#" + sumValueAccountIds + "#" + sumPeriodBeforeIds;
            if (Boolean.TRUE.equals(request.getIsCache())) {
                accountHistories = this.listAccountHistoryPeriodBeforeCache.get(keyCache);
            }
            if (ObjectUtils.isEmpty(accountHistories)) {
                accountHistories = offsettingAccountHistoryRepo.findByCompanyIdAndAccountIdInAndPeriodIdInAndStatus(
                        cid, new ArrayList<>(request.getAccountIds()), new ArrayList<>(periodBeforeIds), Constants.ENTITY_ACTIVE
                );

                if (Boolean.TRUE.equals(request.getIsCache())) {
                    String description = "Get Account Histories of Periods Before. Cache key: " + keyCache;
                    putCache(keyCache, description, this.listAccountHistoryPeriodBeforeCache, accountHistories);
                }
            }
        } catch (Exception e) {
            LOGGER.info(e.getMessage());
        }
        return accountHistories;
    }

    private static BigDecimal nullSafe(BigDecimal value) {
        return value != null ? value : BigDecimal.ZERO;
    }

    private List<DetailAccountDTO> getDetailAccountByCache(Long cid, Long sumValueAccountIds, ReportRequest request) {
        List<DetailAccountDTO> detailAccountDTOs = new ArrayList<>();
        try {
            String keyCache = "ERP#" + cid + "#DetailAccount#" + sumValueAccountIds;
            if (Boolean.TRUE.equals(request.getIsCache())) {
                detailAccountDTOs = this.listDetailAccountCache.get(keyCache);
            }
            if (ObjectUtils.isEmpty(detailAccountDTOs)) {
                detailAccountDTOs = offsettingDetailRepo.findForReportDetailAccount(
                        cid, request.getFromDate(), request.getToDate(), request.getAccountIds()
                ).orElse(Collections.emptyList());

                if (Boolean.TRUE.equals(request.getIsCache())) {
                    String description = "Get Detail Account DTOs. Cache key: " + keyCache;
                    putCache(keyCache, description, this.listDetailAccountCache, detailAccountDTOs);
                }
            }
        } catch (Exception e) {
            LOGGER.info(e.getMessage());
        }
        return detailAccountDTOs;
    }

    private List<ArTransHeader> getARTransHeaderByCache(Long cid, Long sumFuncIds,
                                                        List<Long> funcIds, ReportRequest request) {
        List<ArTransHeader> arTransHeaders = new ArrayList<>();
        try {
            String keyCache = "ERP#" + cid + "#ARTransHeader#" + sumFuncIds;
            if (Boolean.TRUE.equals(request.getIsCache())) {
                arTransHeaders = this.listARTransHeaderCache.get(keyCache);
            }
            if (ObjectUtils.isEmpty(arTransHeaders)) {
                arTransHeaders = arTransHeaderRepo
                        .findAllByCompanyIdAndStatusAndIdIn(cid, Constants.ENTITY_ACTIVE, funcIds);

                if (Boolean.TRUE.equals(request.getIsCache())) {
                    String description = "Get AR Trans Header. Cache key: " + keyCache;
                    putCache(keyCache, description, this.listARTransHeaderCache, arTransHeaders);
                }
            }
        } catch (Exception e) {
            LOGGER.info(e.getMessage());
        }
        return arTransHeaders;
    }

    private List<ApTransHeader> getAPTransHeaderByCache(Long cid, Long sumFuncIds,
                                                        List<Long> funcIds, ReportRequest request) {
        List<ApTransHeader> apTransHeaders = new ArrayList<>();
        try {
            String keyCache = "ERP#" + cid + "#APTransHeader#" + sumFuncIds;
            if (Boolean.TRUE.equals(request.getIsCache())) {
                apTransHeaders = this.listAPTransHeaderCache.get(keyCache);
            }
            if (ObjectUtils.isEmpty(apTransHeaders)) {
                apTransHeaders = apTransHeaderRepo
                        .findAllByCompanyIdAndStatusAndIdIn(cid, Constants.ENTITY_ACTIVE, funcIds);

                if (Boolean.TRUE.equals(request.getIsCache())) {
                    String description = "Get AP Trans Header. Cache key: " + keyCache;
                    putCache(keyCache, description, this.listAPTransHeaderCache, apTransHeaders);
                }
            }
        } catch (Exception e) {
            LOGGER.info(e.getMessage());
        }
        return apTransHeaders;
    }

    private List<ArTransDetails> getARTransDetailsByCache(Long cid, Long sumReferenceIds,
                                                          List<Long> referenceIds, ReportRequest request) {
        List<ArTransDetails> arTransDetails = new ArrayList<>();
        try {
            String keyCache = "ERP#" + cid + "#ARTransDetails#" + sumReferenceIds;
            if (Boolean.TRUE.equals(request.getIsCache())) {
                arTransDetails = this.listARTransDetailsCache.get(keyCache);
            }
            if (ObjectUtils.isEmpty(arTransDetails)) {
                arTransDetails = arTransDetailsRepo
                        .findAllByCompanyIdAndIdInAndStatus(cid, referenceIds, Constants.STATUS_ACTIVE);

                if (Boolean.TRUE.equals(request.getIsCache())) {
                    String description = "Get AR Trans Details. Cache key: " + keyCache;
                    putCache(keyCache, description, this.listARTransDetailsCache, arTransDetails);
                }
            }
        } catch (Exception e) {
            LOGGER.info(e.getMessage());
        }
        return arTransDetails;
    }

    private List<ApTransDetails> getAPTransDetailsByCache(Long cid, Long sumReferenceIds,
                                                          List<Long> referenceIds, ReportRequest request) {
        List<ApTransDetails> apTransDetails = new ArrayList<>();
        try {
            String keyCache = "ERP#" + cid + "#ARTransDetails#" + sumReferenceIds;
            if (Boolean.TRUE.equals(request.getIsCache())) {
                apTransDetails = this.listAPTransDetailsCache.get(keyCache);
            }
            if (ObjectUtils.isEmpty(apTransDetails)) {
                apTransDetails = apTransDetailsRepo
                        .findAllByCompanyIdAndIdInAndStatus(cid, referenceIds, Constants.STATUS_ACTIVE);

                if (Boolean.TRUE.equals(request.getIsCache())) {
                    String description = "Get AP Trans Details. Cache key: " + keyCache;
                    putCache(keyCache, description, this.listAPTransDetailsCache, apTransDetails);
                }
            }
        } catch (Exception e) {
            LOGGER.info(e.getMessage());
        }
        return apTransDetails;
    }

    private List<GlTransDetails> getGLTransDetailsByCache(Long cid, Long sumReferenceIds,
                                                          List<Long> referenceIds, ReportRequest request) {
        List<GlTransDetails> glTransDetails = new ArrayList<>();
        try {
            String keyCache = "ERP#" + cid + "#ARTransDetails#" + sumReferenceIds;
            if (Boolean.TRUE.equals(request.getIsCache())) {
                glTransDetails = this.listGLTransDetailsCache.get(keyCache);
            }
            if (ObjectUtils.isEmpty(glTransDetails)) {
                glTransDetails = glTransDetailsRepo
                        .findAllByCompanyIdAndStatusAndReferenceItemIdInOrIdIn(cid, Constants.STATUS_ACTIVE, new HashSet<>(referenceIds), new HashSet<>(referenceIds));

                if (Boolean.TRUE.equals(request.getIsCache())) {
                    String description = "Get GL Trans Details. Cache key: " + keyCache;
                    putCache(keyCache, description, this.listGLTransDetailsCache, glTransDetails);
                }
            }
        } catch (Exception e) {
            LOGGER.info(e.getMessage());
        }
        return glTransDetails;
    }

    private <T> void putCache(String keyCache, String description, XdpCache<String, T> cache, T data) {
        try {
            cache.put(keyCache, data);
            XdpCacheManager cacheManager = StaticContextAccessor.getBean(XdpCacheManager.class);
            cacheManager.putCache(keyCache, cache);
        } catch (Exception e) {
            LOGGER.info(e.getMessage());
        }
    }

}
