package com.xdp.erp.accounting.service.export;

import com.xdp.cache.service.XdpCache;
import com.xdp.cache.service.XdpCacheManager;
import com.xdp.erp.accounting.dto.reportDetailAccount.DetailAccountDTO;
import com.xdp.erp.accounting.dto.reportDetailAccount.ReportDetailAccountDTO;
import com.xdp.erp.accounting.model.*;
import com.xdp.erp.accounting.repo.*;
import com.xdp.erp.accounting.request.export.ReportRequest;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.erp.accounting.utils.CommonUtils;
import com.xdp.erp.md.share.dto.AccountDTO;
import com.xdp.erp.md.share.dto.PeriodDTO;
import com.xdp.erp.md.share.utils.Constants;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.MapperUtils;
import com.xdp.lib.utils.StaticContextAccessor;
import jakarta.annotation.PostConstruct;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.apache.commons.lang3.ObjectUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
@Transactional
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ReportDetailAccountServiceV2 {
    static Logger LOGGER = LoggerFactory.getLogger(ReportDetailAccountServiceV2.class);

    final AccountHistoryRepo accountHistoryRepo;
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
    XdpCache<String, List<AccountDTO>> listAccountCache;
    XdpCache<String, List<AccountHistory>> listAccountHistoryCache;
    XdpCache<String, List<AccountHistory>> listAccountHistoryPeriodBeforeCache;
    XdpCache<String, List<DetailAccountDTO>> listDetailAccountCache;
    XdpCache<String, List<ArTransHeader>> listARTransHeaderCache;
    XdpCache<String, List<ApTransHeader>> listAPTransHeaderCache;
    XdpCache<String, List<ArTransDetails>> listARTransDetailsCache;
    XdpCache<String, List<ApTransDetails>> listAPTransDetailsCache;
    XdpCache<String, List<GlTransDetails>> listGLTransDetailsCache;

    @PostConstruct
    public void init() {
        listPeriodBeforeByCache = new XdpCache<>(1000L, expireAfter);
        listPeriodCache = new XdpCache<>(1000L, expireAfter);
        listAccountCache = new XdpCache<>(1000L, expireAfter);
        listAccountHistoryCache = new XdpCache<>(1000L, expireAfter);
        listAccountHistoryPeriodBeforeCache = new XdpCache<>(1000L, expireAfter);
        listDetailAccountCache = new XdpCache<>(1000L, expireAfter);
        listARTransHeaderCache = new XdpCache<>(1000L, expireAfter);
        listAPTransHeaderCache = new XdpCache<>(1000L, expireAfter);
        listARTransDetailsCache = new XdpCache<>(1000L, expireAfter);
        listAPTransDetailsCache = new XdpCache<>(1000L, expireAfter);
        listGLTransDetailsCache = new XdpCache<>(1000L, expireAfter);
    }

    public List<ReportDetailAccountDTO> reportDetailAccounts(Long cid, String uid, ReportRequest request) {
        List<ReportDetailAccountDTO> reportDetailAccountDTOs = new ArrayList<>();

        if (ObjectUtils.isEmpty(request)) {
            throw new BusinessException("");
        }

        Long sumValueAccountIds = request.getAccountIds().stream().mapToLong(Long::longValue).sum();

        // Lay thong tin Tu ky
        PeriodDTO fromPeriodDTO = erpMdModuleService.getPeriodByDate(cid, uid, request.getFromDate());
        if (ObjectUtils.isEmpty(fromPeriodDTO)) {
            throw new BusinessException("period-not-found");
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
        List<AccountDTO> accountDTOs = getAccountByCache(cid, sumValueAccountIds, request);
        Map<Long, AccountDTO> accountDTOByMap = CommonUtils.collectToMap(
                accountDTOs,
                AccountDTO::getId,
                Function.identity(),
                Comparator.comparing(AccountDTO::getCreateDate).reversed()
        );

        // Lay thong tin Danh sach Lich su tai khoan
        List<AccountHistory> accountHistories = getAccountHistoryByCache(
                cid, fromPeriodDTO.getId(), sumValueAccountIds, request
        );
        Map<Long, AccountHistory> accountHistoryByMap = CommonUtils.collectToMap(
                accountHistories,
                AccountHistory::getAccountId,
                Function.identity(),
                Comparator.comparing(AccountHistory::getCreateDate).reversed()
        );

        // Lay thong tin Danh sach Lich su tai khoan cua Ky truoc
        List<AccountHistory> accHisPeriodsBefore = getAccountHistoryBeforeByCache(
                cid, sumValueAccountIds, periodBeforeIds, request
        );
        Map<Long, List<AccountHistory>> accHisPeriodsBeforeByMap = CommonUtils.groupingBy(
                accHisPeriodsBefore,
                AccountHistory::getAccountId
        );

        // Lay thong tin Danh sach Chi tiet Tai khoan
        List<DetailAccountDTO> detailAccountDTOs = getDetailAccountByCache(cid, sumValueAccountIds, request);
        Map<Long, List<DetailAccountDTO>> detailAccountDTOByMap = CommonUtils.groupingBy(
                detailAccountDTOs,
                item -> {
                    Set<Long> accountIds = request.getAccountIds();
                    return Stream.of(item.getCreditAccountId(), item.getDebitAccountId())
                            .filter(accountIds::contains)
                            .findFirst()
                            .orElse(0L);
                }
        );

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

            AccountHistory accountHistory = accountHistoryByMap.getOrDefault(accountId, null);
            List<AccountHistory> accountHistoriesPeriodsBefore = accHisPeriodsBeforeByMap.getOrDefault(accountId, new ArrayList<>());

            if (ObjectUtils.isNotEmpty(accountHistory)) {
                BigDecimal sumAmount = accountHistory.getPtdCreditBalance().add(accountHistory.getPtdDebitBalance());
                reportDetailAccountDTO.setPtdOpenAmount(sumAmount);
            } else if (ObjectUtils.isNotEmpty(accountHistoriesPeriodsBefore)) {
                Comparator<AccountHistory> comParseAccount = (f1, f2) -> {
                    PeriodDTO periodDTO1 = periodDTOByMap.get(f1.getPeriodId());
                    PeriodDTO periodDTO2 = periodDTOByMap.get(f2.getPeriodId());
                    return periodDTO1.getStartDate().compareTo(periodDTO2.getStartDate());
                };

                accountHistoriesPeriodsBefore.sort(comParseAccount);

                accountHistory = accountHistoriesPeriodsBefore.stream().reduce((first, second) -> second).orElse(null);

                BigDecimal sumAmount = ObjectUtils.isNotEmpty(accountHistory) ? accountHistory.getEndBalance() : BigDecimal.ZERO;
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
            List<DetailAccountDTO> detailAccountDTOS = detailAccountDTOByMap.getOrDefault(accountId, new ArrayList<>());

            for (DetailAccountDTO detailAccountDTO : detailAccountDTOS) {
                if (ObjectUtils.isNotEmpty(detailAccountDTO.getFuncId())) {
                    if (arTransHeaderByMap.containsKey(detailAccountDTO.getFuncId())) {
                        if (!arTransHeaderByMap.get(detailAccountDTO.getFuncId()).getCancelStatus().equals(Constants.CANCEL_STATUS_NORMAL)) {
                            continue;
                        }
                    } else if (apTransHeaderByMap.containsKey(detailAccountDTO.getFuncId())) {
                        if (!apTransHeaderByMap.get(detailAccountDTO.getFuncId()).getCancelStatus().equals(Constants.CANCEL_STATUS_NORMAL)) {
                            continue;
                        }
                    }
                }

                AccountDTO accountDTO = accountDTOByMap.getOrDefault(accountId, null);
                if (ObjectUtils.isNotEmpty(accountDTO)
                        && ObjectUtils.isNotEmpty(accountDTO.getReconAccountType())
                        && Objects.equals(accountDTO.getReconAccountType(), Constants.RECON_ACCOUNT_TYPE.customer.v())) {
                    if (!Objects.equals(detailAccountDTO.getCreditAccountId(), detailAccountDTO.getDebitAccountId())) {
                    } else {
                        if (arTransDetailByMap.containsKey(detailAccountDTO.getReferenceCreditId())
                                && arTransDetailByMap.containsKey(detailAccountDTO.getReferenceDebitId())) {
                            ArTransDetails arTransDetailCredit = arTransDetailByMap
                                    .getOrDefault(detailAccountDTO.getReferenceCreditId(), new ArTransDetails());

                            ArTransDetails arTransDetailDebit = arTransDetailByMap
                                    .getOrDefault(detailAccountDTO.getReferenceDebitId(), new ArTransDetails());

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
                    if (!Objects.equals(detailAccountDTO.getCreditAccountId(), detailAccountDTO.getDebitAccountId())) {
                    } else {
                        if (apTransDetailByMap.containsKey(detailAccountDTO.getReferenceCreditId())
                                && apTransDetailByMap.containsKey(detailAccountDTO.getReferenceDebitId())) {
                            ApTransDetails apTransDetailCredit = apTransDetailByMap
                                    .getOrDefault(detailAccountDTO.getReferenceCreditId(), new ApTransDetails());

                            ApTransDetails apTransDetailDebit = apTransDetailByMap
                                    .getOrDefault(detailAccountDTO.getReferenceDebitId(), new ApTransDetails());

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

                BigDecimal localAmount = detailAccountDTO.getLocalAmount();

                if (Objects.equals(detailAccountDTO.getCreditAccountId(), accountId)) {
                    detailAccountDTO.setOffsetAccountId(detailAccountDTO.getDebitAccountId());

                    if (glTransDetailsMap.containsKey(detailAccountDTO.getReferenceCreditId())) {
                        detailAccountDTO.setDescription(glTransDetailsMap.get(detailAccountDTO.getReferenceCreditId()).getDescription());
                    }

                    localAmount = localAmount.negate();
                    localAmount = negateValue(localAmount, detailAccountDTO.getPostingType());

                    detailAccountDTO.setCreditAmount(localAmount);
                    detailAccountDTO.setDebitAmount(BigDecimal.ZERO);

                    totalCreditAmount = totalCreditAmount.add(detailAccountDTO.getCreditAmount());

                    // Bỏ trị truyet doi
                    BigDecimal outStandingBalance = sumDebitTopLine.subtract(sumCreditTopLine.multiply(new BigDecimal(-1))).add(detailAccountDTO.getDebitAmount()).subtract(detailAccountDTO.getCreditAmount().multiply(new BigDecimal(-1)));

                    if (outStandingBalance.compareTo(BigDecimal.ZERO) < 0) {
                        sumDebitTopLine = BigDecimal.ZERO;
                        sumCreditTopLine = outStandingBalance;
                    } else {
                        sumDebitTopLine = outStandingBalance;
                        sumCreditTopLine = BigDecimal.ZERO;
                    }

                    detailAccountDTO.setOutstandingBalance(outStandingBalance);

                    detailAccountResponse.add(detailAccountDTO);
                }

                BigDecimal localAmountDebit = detailAccountDTO.getLocalAmount();

                if (Objects.equals(detailAccountDTO.getDebitAccountId(), accountId)) {
                    DetailAccountDTO detailAccountDebit = new DetailAccountDTO();
                    MapperUtils.copy(detailAccountDTO, detailAccountDebit);

                    detailAccountDebit.setOffsetAccountId(detailAccountDebit.getCreditAccountId());

                    if (glTransDetailsMap.containsKey(detailAccountDebit.getReferenceDebitId())) {
                        detailAccountDebit.setDescription(glTransDetailsMap.get(detailAccountDebit.getReferenceDebitId()).getDescription());
                    }

                    localAmountDebit = negateValue(localAmountDebit, detailAccountDebit.getPostingType());

                    detailAccountDebit.setDebitAmount(localAmountDebit);
                    detailAccountDebit.setCreditAmount(BigDecimal.ZERO);

                    totalDebitAmount = totalDebitAmount.add(detailAccountDebit.getDebitAmount());

                    BigDecimal outStandingBalance = sumDebitTopLine.subtract(sumCreditTopLine.multiply(new BigDecimal(-1))).add(detailAccountDebit.getDebitAmount()).subtract(detailAccountDebit.getCreditAmount().multiply(new BigDecimal(-1)));

                    if (outStandingBalance.compareTo(BigDecimal.ZERO) < 0) {
                        sumDebitTopLine = BigDecimal.ZERO;
                        sumCreditTopLine = outStandingBalance;
                    } else {
                        sumDebitTopLine = outStandingBalance;
                        sumCreditTopLine = BigDecimal.ZERO;
                    }

                    detailAccountDebit.setOutstandingBalance(outStandingBalance);

                    detailAccountResponse.add(detailAccountDebit);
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

    private List<AccountDTO> getAccountByCache(Long cid, Long sumValueAccountIds, ReportRequest request) {
        List<AccountDTO> accountDTOs = new ArrayList<>();
        try {
            String keyCache = "ERP#" + cid + "#Account#" + sumValueAccountIds;
            if (Boolean.TRUE.equals(request.getIsCache())) {
                accountDTOs = this.listAccountCache.get(keyCache);
            }
            if (ObjectUtils.isEmpty(accountDTOs)) {
                accountDTOs = erpMdModuleService.getAllAccountByCid(cid);
                accountDTOs = CommonUtils.filterBy(
                        accountDTOs,
                        item -> ObjectUtils.isNotEmpty(request.getAccountIds())
                                && request.getAccountIds().contains(item.getId())
                );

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

    private List<AccountHistory> getAccountHistoryByCache(Long cid, Long periodId, Long sumValueAccountIds,
                                                          ReportRequest request) {
        List<AccountHistory> accountHistories = new ArrayList<>();
        try {
            String keyCache = "ERP#" + cid + "#AccountHistory#" + periodId + "#" + sumValueAccountIds;
            if (Boolean.TRUE.equals(request.getIsCache())) {
                accountHistories = this.listAccountHistoryCache.get(keyCache);
            }
            if (ObjectUtils.isEmpty(accountHistories)) {
                accountHistories = accountHistoryRepo
                        .getDataByIdsAndPeriodId(cid, request.getAccountIds(), periodId)
                        .orElse(Collections.emptyList());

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

    private List<AccountHistory> getAccountHistoryBeforeByCache(Long cid, Long sumValueAccountIds,
                                                                Set<Long> periodBeforeIds, ReportRequest request) {
        List<AccountHistory> accountHistories = new ArrayList<>();
        try {
            long sumPeriodBeforeIds = periodBeforeIds.stream().mapToLong(Long::longValue).sum();
            String keyCache = "ERP#" + cid + "#AccountHistory#" + sumValueAccountIds + "#" + sumPeriodBeforeIds;
            if (Boolean.TRUE.equals(request.getIsCache())) {
                accountHistories = this.listAccountHistoryPeriodBeforeCache.get(keyCache);
            }
            if (ObjectUtils.isEmpty(accountHistories)) {
                accountHistories = accountHistoryRepo.findByCompanyIdAndAccountIdInAndPeriodIdInAndStatus(
                        cid, request.getAccountIds(), periodBeforeIds, Constants.ENTITY_ACTIVE
                ).orElse(Collections.emptyList());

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
                        .findAllByCompanyIdAndStatusAndReferenceItemIdIn(cid, Constants.STATUS_ACTIVE, new HashSet<>(referenceIds));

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
            cacheManager.putCache(keyCache, description, cache);
        } catch (Exception e) {
            LOGGER.info(e.getMessage());
        }
    }

}
