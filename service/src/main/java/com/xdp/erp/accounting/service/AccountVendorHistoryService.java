package com.xdp.erp.accounting.service;

import com.aspose.cells.PageOrientationType;
import com.aspose.cells.SaveFormat;
import com.esotericsoftware.kryo.util.ObjectMap;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.erp.accounting.dto.APTrialBalanceReportDTO;
import com.xdp.erp.accounting.dto.AccountVendorHistoryDTO;
import com.xdp.erp.accounting.dto.ApUpdateAccountHistoryDTO;
import com.xdp.erp.accounting.dto.trialBalance.OffSettingItemReportAp;
import com.xdp.erp.accounting.model.AccountVendorHistory;
import com.xdp.erp.accounting.model.ApTransDetails;
import com.xdp.erp.accounting.model.GlTransDetails;
import com.xdp.erp.accounting.process.ExcelAccountingProcessor;
import com.xdp.erp.accounting.process.ExcelHeader;
import com.xdp.erp.accounting.process.ExcelRow;
import com.xdp.erp.accounting.process.ExcelSheet;
import com.xdp.erp.accounting.repo.*;
import com.xdp.erp.accounting.request.ReportRequest;
import com.xdp.erp.accounting.request.TrialBalanceReportRequest;
import com.xdp.erp.accounting.utils.CommonUtils;
import com.xdp.erp.accounting.utils.ConstantsAccounting;
import com.xdp.erp.accounting.utils.DateTimeUtils;
import com.xdp.erp.accounting.utils.excel_helper.ExcelHeaderChildDTO;
import com.xdp.erp.accounting.utils.excel_helper.ExcelHeaderConverter;
import com.xdp.erp.accounting.utils.excel_helper.ExcelHeaderDTO;
import com.xdp.erp.md.share.dto.AccountDTO;
import com.xdp.erp.md.share.dto.PeriodDTO;
import com.xdp.erp.md.share.dto.VendorDTO;
import com.xdp.erp.md.share.utils.Constants;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;
import com.xdp.lib.utils.MapUtils;
import com.xdp.lib.utils.StringUtil;
import lombok.extern.log4j.Log4j2;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.math.BigDecimal;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional
@Log4j2
public class AccountVendorHistoryService {

    static Logger LOGGER = LoggerFactory.getLogger(AccountVendorHistoryService.class);

    private final AccountVendorHistoryRepo repo;

    private final ErpMdModuleService erpMdModuleService;

    private final ApTransHeaderRepo apTransHeaderRepo;

    private final ApTransDetailsRepo apTransDetailsRepo;

    private final OffsettingItemRepo offsettingItemRepo;

    private final GlTransDetailsRepo glTransDetailsRepo;

    public AccountVendorHistoryService(AccountVendorHistoryRepo repo, ErpMdModuleService erpMdModuleService, ApTransHeaderRepo apTransHeaderRepo, ApTransDetailsRepo apTransDetailsRepo, OffsettingItemRepo offsettingItemRepo, GlTransDetailsRepo glTransDetailsRepo) {
        this.repo = repo;
        this.erpMdModuleService = erpMdModuleService;
        this.apTransHeaderRepo = apTransHeaderRepo;
        this.apTransDetailsRepo = apTransDetailsRepo;
        this.offsettingItemRepo = offsettingItemRepo;
        this.glTransDetailsRepo = glTransDetailsRepo;
    }

    /**
     * common validate
     **/
    public void valid(AccountVendorHistoryDTO request) {

        if (request.getPeriodId() == null || request.getPeriodId() == 0L) {
            throw new BusinessException("invalid-period-id");
        }
        if (request.getAccountId() == null || request.getAccountId() == 0L) {
            throw new BusinessException("invalid-account-id");
        }
    }

    /**
     * create Account
     * cid : id of company update
     * uid: id of user update
     * request: payload update
     **/

    public AccountVendorHistoryDTO create(Long cid, String uid, AccountVendorHistoryDTO request) {
        valid(request);

        AccountVendorHistory exists = repo.findByCompanyIdAndAccountIdAndPeriodIdAndVendorIdAndStatus(cid, request.getAccountId(), request.getPeriodId(), request.getVendorId(), Constants.ENTITY_ACTIVE).orElse(new AccountVendorHistory());

        if (exists.isNew()) {

            AccountVendorHistory obj = AccountVendorHistory.of(cid, uid, request);

            AccountVendorHistory lastAccountVendorHistory = new AccountVendorHistory();

            var listBeforePeriod = erpMdModuleService.getBeforePeriod(cid, uid, request.getPeriodId());

            //sort Date desc in array
            listBeforePeriod.sort(Comparator.comparing(PeriodDTO::getStartDate).reversed());

            var periodDTO = erpMdModuleService.getPeriod(cid, uid, request.getPeriodId());

            for (var beforePeriod : listBeforePeriod) {
//                if (beforePeriod.getFiscalYearId().equals(periodDTO.getFiscalYearId()) && beforePeriod.getId().compareTo(periodDTO.getId()) != 0) {
                if (beforePeriod.getId().compareTo(periodDTO.getId()) != 0) {
                    var lineAccountVendorHistory = repo.findByCompanyIdAndAccountIdAndPeriodIdAndVendorIdAndStatus(cid, request.getAccountId(), beforePeriod.getId(), request.getVendorId(), Constants.ENTITY_ACTIVE).orElse(new AccountVendorHistory());
                    if (!lineAccountVendorHistory.isNew()) {
                        lastAccountVendorHistory = lineAccountVendorHistory;
                        break;
                    }
                }
            }

//            var maxBeforeAccountVendorHistory = erpMdModuleService.getMaxBeforePeriod(cid, uid, request.getPeriodId());
//
//            if (maxBeforeAccountVendorHistory != null) {
//
//                var lastAccountVendorHistory = repo.findByCompanyIdAndAccountIdAndPeriodIdAndStatus(cid, request.getAccountId(), maxBeforeAccountVendorHistory.getId(), Constants.ENTITY_ACTIVE).orElse(new AccountVendorHistory());

            if (lastAccountVendorHistory.isNew()) {
                obj.setOpenCreditBalance(BigDecimal.ZERO);
                obj.setOpenDebitBalance(BigDecimal.ZERO);
                obj.setCreditAmount(request.getCreditAmount());
                obj.setDebitAmount(request.getDebitAmount());
                obj.setEndBalance(request.getCreditAmount().add(request.getDebitAmount()));
            } else {
                if (lastAccountVendorHistory.getEndBalance().compareTo(BigDecimal.ZERO) == 1) {
                    obj.setOpenDebitBalance(lastAccountVendorHistory.getEndBalance());
                    obj.setOpenCreditBalance(BigDecimal.ZERO);
                } else if (lastAccountVendorHistory.getEndBalance().compareTo(BigDecimal.ZERO) == -1) {
                    obj.setOpenCreditBalance(lastAccountVendorHistory.getEndBalance());
                    obj.setOpenDebitBalance(BigDecimal.ZERO);
                } else {
                    obj.setOpenCreditBalance(BigDecimal.ZERO);
                    obj.setOpenDebitBalance(BigDecimal.ZERO);
                }
                obj.setCreditAmount(request.getCreditAmount());
                obj.setDebitAmount(request.getDebitAmount());
                obj.setEndBalance(request.getCreditAmount().add(request.getDebitAmount().add(obj.getOpenCreditBalance()).add(obj.getOpenDebitBalance())));
            }
//            }
//        else {
//                obj.setOpenCreditBalance(BigDecimal.ZERO);
//                obj.setOpenDebitBalance(BigDecimal.ZERO);
//                obj.setCreditAmount(request.getCreditAmount());
//                obj.setDebitAmount(request.getDebitAmount());
//                obj.setEndBalance(request.getCreditAmount().add(request.getDebitAmount()));
//            }

            obj.setCompanyId(cid);
            obj.setCreateBy(uid);
            obj.setUpdateBy(uid);
            obj.setStatus(Constants.ENTITY_ACTIVE);
            obj = repo.save(obj);

            var afterDatePeriods = erpMdModuleService.getAfterPeriod(cid, uid, request.getPeriodId());
            for (PeriodDTO period : afterDatePeriods) {
                var accountVendorHistoryUpdate = repo.findByCompanyIdAndAccountIdAndPeriodIdAndVendorIdAndStatus(cid, request.getAccountId(), period.getId(), request.getVendorId(), Constants.ENTITY_ACTIVE).orElse(new AccountVendorHistory());

                if (!accountVendorHistoryUpdate.isNew()) {
                    if (request.getDebitAmount() != BigDecimal.ZERO) {
                        accountVendorHistoryUpdate.setOpenDebitBalance(accountVendorHistoryUpdate.getOpenDebitBalance().add(request.getDebitAmount()));
                    } else if (request.getCreditAmount() != BigDecimal.ZERO) {
                        accountVendorHistoryUpdate.setOpenCreditBalance(accountVendorHistoryUpdate.getOpenCreditBalance().add(request.getCreditAmount()));
                    }
                    accountVendorHistoryUpdate.setEndBalance(accountVendorHistoryUpdate.getEndBalance().add(request.getCreditAmount()).add(request.getDebitAmount()));
                    repo.save(accountVendorHistoryUpdate);
                }
            }

            return obj.toDTO();

        } else {
            exists.setOpenCreditBalance(exists.getOpenCreditBalance());
            exists.setOpenDebitBalance(exists.getOpenDebitBalance());
            exists.setCreditAmount(exists.getCreditAmount().add(request.getCreditAmount()));
            exists.setDebitAmount(exists.getDebitAmount().add(request.getDebitAmount()));
            exists.setEndBalance(exists.getEndBalance().add(request.getCreditAmount()).add(request.getDebitAmount()));
            repo.save(exists);

            var afterDatePeriods = erpMdModuleService.getAfterPeriod(cid, uid, request.getPeriodId());
            for (PeriodDTO period : afterDatePeriods) {
                var accountVendorHistoryUpdate = repo.findByCompanyIdAndAccountIdAndPeriodIdAndVendorIdAndStatus(cid, request.getAccountId(), period.getId(), request.getVendorId(), Constants.ENTITY_ACTIVE).orElse(new AccountVendorHistory());

                if (!accountVendorHistoryUpdate.isNew()) {
                    if (request.getDebitAmount() != BigDecimal.ZERO) {
                        accountVendorHistoryUpdate.setOpenDebitBalance(accountVendorHistoryUpdate.getOpenDebitBalance().add(request.getDebitAmount()));
                    } else if (request.getCreditAmount() != BigDecimal.ZERO) {
                        accountVendorHistoryUpdate.setOpenCreditBalance(accountVendorHistoryUpdate.getOpenCreditBalance().add(request.getCreditAmount()));
                    }
                    accountVendorHistoryUpdate.setEndBalance(accountVendorHistoryUpdate.getEndBalance().add(request.getCreditAmount()).add(request.getDebitAmount()));
                    repo.save(accountVendorHistoryUpdate);
                }
            }

            return exists.toDTO();
        }
    }

    /**
     * delete Account
     * cid : id of company update
     * uid: id of user update
     * id: id of record
     **/

    public AccountVendorHistoryDTO markDelete(Long cid, String uid, Long id) {
        AccountVendorHistory obj = repo.findByCompanyIdAndId(cid, id).orElseThrow(() -> new EntityNotFoundException(AccountVendorHistory.class, id));
        obj.setStatus(Constants.ENTITY_ACTIVE);
        obj.setUpdateBy(uid);
        obj = repo.save(obj);

        return obj.toDTO();
    }

    public List<APTrialBalanceReportDTO> listTrialBalance(Long cid, String uid, String vendorIds, String accountIds, Date fromDate, Date toDate) {

        List<APTrialBalanceReportDTO> result = new ArrayList<APTrialBalanceReportDTO>();

        var listVendorIds = new ArrayList<Long>();
        var listVendorIdsTemp = new HashSet<Long>();
        var listAccountIds = new ArrayList<Long>();
        var listPeriodIds = new ArrayList<Long>();
        var listBetweenPeriodIds = new ArrayList<Long>();

        for (String vendor : vendorIds.split(",")) {
            listVendorIds.add(Long.parseLong(vendor));
        }

        for (String account : accountIds.split(",")) {
            listAccountIds.add(Long.parseLong(account));
        }

        var fromPeriodDTO = erpMdModuleService.getPeriodByDate(cid, uid, fromDate);

        var listBeforeFromPeriod = erpMdModuleService.getBeforePeriodByDate(cid, uid, fromDate);

        //sort Date desc in array
        listBeforeFromPeriod.sort(Comparator.comparing(PeriodDTO::getStartDate).reversed());

        var betweenPeriodDTO = erpMdModuleService.getBetweenPeriod(cid, uid, fromDate, toDate);

        var toPeriodDTO = erpMdModuleService.getPeriodByDate(cid, uid, toDate);

        var listBeforeToPeriod = erpMdModuleService.getBeforePeriodByDate(cid, uid, toDate);

        //sort Date desc in array
        listBeforeToPeriod.sort(Comparator.comparing(PeriodDTO::getStartDate).reversed());

//        for (var periodBefore : listBeforeFromPeriod) {
//            listPeriodIds.add(periodBefore.getId());
//        }
//
//        for (var period : betweenPeriodDTO) {
//            listPeriodIds.add(period.getId());
//        }

        for (var periodBeforeTo : listBeforeToPeriod) {
            listPeriodIds.add(periodBeforeTo.getId());
        }

        if (fromPeriodDTO.getId() != null) {
            listBetweenPeriodIds.add(fromPeriodDTO.getId());
        }
        for (var periodBetween : betweenPeriodDTO) {
            listBetweenPeriodIds.add(periodBetween.getId());
        }
        if (toPeriodDTO.getId() != null) {
            listBetweenPeriodIds.add(toPeriodDTO.getId());
        }

        var listAccVenHistory = repo.listTrialBalance(cid, listBetweenPeriodIds, listAccountIds, listVendorIds);

        var listAccVenHistoryBefore = repo.listTrialBalance(cid, listPeriodIds, listAccountIds, listVendorIds);

        var listVendor = erpMdModuleService.listVendor(cid, uid);

        if (listAccVenHistoryBefore.size() > 0) {
            for (var accVenHistoryTemp : listAccVenHistoryBefore) {
                listVendorIdsTemp.add(accVenHistoryTemp.getVendorId());
            }
        } else if (listVendorIds.size() > 0 && listVendorIds.get(0) != 0) {
            for (var vendorId : listVendorIds) {
                listVendorIdsTemp.add(vendorId);
            }
        } else {
            for (var vendor : listVendor) {
                listVendorIdsTemp.add(vendor.getId());
            }
        }

        for (var accountLine : listAccountIds) {
            var level = 0;
            var sumDebitAmount = BigDecimal.ZERO;
            var sumCreditAmount = BigDecimal.ZERO;
            var sumOpenDebitAmount = BigDecimal.ZERO;
            var sumOpenCreditAmount = BigDecimal.ZERO;
            var sumCloseDebitAmount = BigDecimal.ZERO;
            var sumCloseCreditAmount = BigDecimal.ZERO;
            for (var vendorLine : listVendorIdsTemp) {
                AccountVendorHistory lastFromAccountVendorHistory = new AccountVendorHistory();
                AccountVendorHistory lastToAccountVendorHistory = new AccountVendorHistory();
                for (var beforeFromPeriod : listBeforeFromPeriod) {
                    if (fromPeriodDTO.getId() == null || fromPeriodDTO.getId().compareTo(beforeFromPeriod.getId()) != 0) {
                        var lineFromAccountVendorHistory = repo.findByCompanyIdAndAccountIdAndPeriodIdAndVendorIdAndStatus(cid, accountLine, beforeFromPeriod.getId(), vendorLine, Constants.ENTITY_ACTIVE).orElse(new AccountVendorHistory());
                        if (!lineFromAccountVendorHistory.isNew()) {
                            lastFromAccountVendorHistory = lineFromAccountVendorHistory;
                            break;
                        }
                    }
                }
                for (var beforeToPeriod : listBeforeToPeriod) {
//                    if (toPeriodDTO.getId().compareTo(beforeToPeriod.getId()) != 0) {
                    var lineToAccountVendorHistory = repo.findByCompanyIdAndAccountIdAndPeriodIdAndVendorIdAndStatus(cid, accountLine, beforeToPeriod.getId(), vendorLine, Constants.ENTITY_ACTIVE).orElse(new AccountVendorHistory());
                    if (!lineToAccountVendorHistory.isNew()) {
                        lastToAccountVendorHistory = lineToAccountVendorHistory;
                        break;
                    }
//                    }
                }
                APTrialBalanceReportDTO resultLine = new APTrialBalanceReportDTO();
                var debitAmount = BigDecimal.ZERO;
                var creditAmount = BigDecimal.ZERO;

                if (!lastFromAccountVendorHistory.isNew()) {
                    if (lastFromAccountVendorHistory.getEndBalance().compareTo(BigDecimal.ZERO) == 1) {
                        resultLine.setOpenDebitAmount(lastFromAccountVendorHistory.getEndBalance());
                        sumOpenDebitAmount = sumOpenDebitAmount.add(lastFromAccountVendorHistory.getEndBalance());
                    } else if (lastFromAccountVendorHistory.getEndBalance().compareTo(BigDecimal.ZERO) == -1) {
                        resultLine.setOpenCreditAmount(lastFromAccountVendorHistory.getEndBalance());
                        sumOpenCreditAmount = sumOpenCreditAmount.add(lastFromAccountVendorHistory.getEndBalance());
                    }
                }
                if (!lastToAccountVendorHistory.isNew()) {
                    if (lastToAccountVendorHistory.getEndBalance().compareTo(BigDecimal.ZERO) == 1) {
                        resultLine.setCloseDebitAmount(lastToAccountVendorHistory.getEndBalance());
                        sumCloseDebitAmount = sumCloseDebitAmount.add(lastToAccountVendorHistory.getEndBalance());
                    } else if (lastToAccountVendorHistory.getEndBalance().compareTo(BigDecimal.ZERO) == -1) {
                        resultLine.setCloseCreditAmount(lastToAccountVendorHistory.getEndBalance());
                        sumCloseCreditAmount = sumCloseCreditAmount.add(lastToAccountVendorHistory.getEndBalance());
                    }
                }

                for (var accVenHistory : listAccVenHistory) {
                    if (vendorLine != null && vendorLine.equals(accVenHistory.getVendorId()) && accountLine != null && accountLine.equals(accVenHistory.getAccountId())) {
                        debitAmount = debitAmount.add(accVenHistory.getDebitAmount());
                        creditAmount = creditAmount.add(accVenHistory.getCreditAmount());
                        sumDebitAmount = sumDebitAmount.add(accVenHistory.getDebitAmount());
                        sumCreditAmount = sumCreditAmount.add(accVenHistory.getCreditAmount());
                    }
                }
                if (debitAmount.compareTo(BigDecimal.ZERO) != 0 || creditAmount.compareTo(BigDecimal.ZERO) != 0
                        || resultLine.getOpenDebitAmount().compareTo(BigDecimal.ZERO) != 0 || resultLine.getOpenCreditAmount().compareTo(BigDecimal.ZERO) != 0
                        || resultLine.getCloseDebitAmount().compareTo(BigDecimal.ZERO) != 0 || resultLine.getCloseCreditAmount().compareTo(BigDecimal.ZERO) != 0
                ) {
                    level++;
                    resultLine.setLevel(level);
                    resultLine.setAccountId(accountLine);
                    resultLine.setVendorId(vendorLine);
                    resultLine.setDebitAmount(debitAmount);
                    resultLine.setCreditAmount(creditAmount);
                    result.add(resultLine);
                }
            }
            if (sumDebitAmount.compareTo(BigDecimal.ZERO) != 0 || sumCreditAmount.compareTo(BigDecimal.ZERO) != 0
                    || sumOpenDebitAmount.compareTo(BigDecimal.ZERO) != 0 || sumOpenCreditAmount.compareTo(BigDecimal.ZERO) != 0
                    || sumCloseDebitAmount.compareTo(BigDecimal.ZERO) != 0 || sumCloseCreditAmount.compareTo(BigDecimal.ZERO) != 0
            ) {
                APTrialBalanceReportDTO resultLine = new APTrialBalanceReportDTO();
                resultLine.setLevel(0);
                resultLine.setAccountId(accountLine);
                resultLine.setVendorId(0L);
                resultLine.setDebitAmount(sumDebitAmount);
                resultLine.setCreditAmount(sumCreditAmount);
                resultLine.setOpenDebitAmount(sumOpenDebitAmount);
                resultLine.setOpenCreditAmount(sumOpenCreditAmount);
                resultLine.setCloseDebitAmount(sumCloseDebitAmount);
                resultLine.setCloseCreditAmount(sumCloseCreditAmount);
                result.add(resultLine);
            }
        }

        return result;
    }

    public Object listTrialBalanceV3(Long cid, String uid, TrialBalanceReportRequest request) {
        List<APTrialBalanceReportDTO> result = new ArrayList<>();

        Date fromDate = DateTimeUtils.truncMonth(request.getFromDate());
        Date toDate = DateTimeUtils.getLastDayOfMonth(request.getToDate());

        var listVendorIdsTemp = new HashSet<Long>();

        List<Long> vendorIds = request.getVendorIds();
        List<Long> accountIds = request.getAccountIds();
        List<Long> listPeriodIds = new ArrayList<>();

        PeriodDTO fromPeriodDTO = erpMdModuleService.getPeriodByDate(cid, uid, fromDate);
        List<PeriodDTO> listBeforeToPeriod = erpMdModuleService.getBeforePeriodByDate(cid, uid, toDate);
        List<PeriodDTO> listBeforeFromPeriod = erpMdModuleService.getBeforePeriodByDate(cid, uid, fromDate);
        List<PeriodDTO> listAllPeriod = erpMdModuleService.getAllPeriodDTO(cid, uid);
        Map<Long, PeriodDTO> listBeforeFromPeriodMap = listAllPeriod.stream().collect(Collectors.toMap(PeriodDTO::getId, Function.identity()));
        for (PeriodDTO periodBeforeTo : listBeforeToPeriod) {
            listPeriodIds.add(periodBeforeTo.getId());
        }
        var listAccVenHistoryBefore = repo.listTrialBalance(cid, listPeriodIds, accountIds, request.getVendorIds());
        List<VendorDTO> listVendor = erpMdModuleService.listVendor(cid, uid);
        if (!listAccVenHistoryBefore.isEmpty()) {
            listVendorIdsTemp.addAll(listAccVenHistoryBefore.stream().map(AccountVendorHistory::getVendorId).collect(Collectors.toSet()));
        } else {
            listVendorIdsTemp.addAll(listVendor.stream().map(VendorDTO::getId).collect(Collectors.toSet()));
        }
        Map<Long, List<OffSettingItemReportAp>> mapReportGroupAccountId = offsettingItemRepo.getListReport(cid, listVendorIdsTemp, new HashSet<>(accountIds), fromDate, toDate).stream().collect(Collectors.groupingBy(OffSettingItemReportAp::getAccountId));
        Map<String, AccountVendorHistory> lineFromAccountVendorMap = repo.findByCompanyIdAndAccountIdInAndPeriodIdAndVendorIdInAndStatus(
                        cid,
                        accountIds,
                        fromPeriodDTO.getId(),
                        vendorIds, Constants.ENTITY_ACTIVE)
                .stream()
                .collect(
                        Collectors.toMap(item -> ConstantsAccounting.genKeyAccount(item.getAccountId(), item.getVendorId()),
                                Function.identity())
                );
        // lấy các kỳ khác
        Map<String, List<AccountVendorHistory>> lineFromAccountVendorOthersMap = repo.findByCompanyIdAndAccountIdInAndPeriodIdInAndVendorIdInAndStatus(
                        cid,
                        accountIds,
                        listBeforeFromPeriod.stream().map(PeriodDTO::getId).collect(Collectors.toList()),
                        vendorIds, Constants.ENTITY_ACTIVE)
                .stream()
                .collect(
                        Collectors.groupingBy(item -> ConstantsAccounting.genKeyAccount(item.getAccountId(), item.getVendorId()))
                );
        for (Long accountLine : accountIds) {
            List<OffSettingItemReportAp> offSettingItemReportAps = mapReportGroupAccountId.get(accountLine);
            var level = 0;
            var sumDebitAmount = BigDecimal.ZERO;
            var sumCreditAmount = BigDecimal.ZERO;
            var sumOpenDebitAmount = BigDecimal.ZERO;
            var sumOpenCreditAmount = BigDecimal.ZERO;
            var sumCloseDebitAmount = BigDecimal.ZERO;
            var sumCloseCreditAmount = BigDecimal.ZERO;
            for (var vendorLine : listVendorIdsTemp) {
                var debitAmount = BigDecimal.ZERO;
                var creditAmount = BigDecimal.ZERO;
                var openDebitAmount = BigDecimal.ZERO;
                var openCreditAmount = BigDecimal.ZERO;
                APTrialBalanceReportDTO resultLine = new APTrialBalanceReportDTO();
                var key = ConstantsAccounting.genKeyAccount(accountLine, vendorLine);
                var sumAmount = BigDecimal.ZERO;
                AccountVendorHistory lineFromAccountVendorHistory = lineFromAccountVendorMap.get(key);
                if (lineFromAccountVendorHistory != null) {

                    if (lineFromAccountVendorHistory != null && !lineFromAccountVendorHistory.isNew()) {
                        sumAmount = lineFromAccountVendorHistory.getOpenDebitBalance().add(lineFromAccountVendorHistory.getOpenCreditBalance());
                    }
                } else {
                    List<AccountVendorHistory> accountHistories = lineFromAccountVendorOthersMap.get(key);
                    if (accountHistories != null && !accountHistories.isEmpty()) {
                        Comparator<AccountVendorHistory> comParseAccount = (f1, f2) -> {
                            PeriodDTO periodDTO1 = listBeforeFromPeriodMap.get(f1.getPeriodId());
                            PeriodDTO periodDTO2 = listBeforeFromPeriodMap.get(f2.getPeriodId());
                            return periodDTO1.getStartDate().compareTo(periodDTO2.getStartDate());
                        };
                        accountHistories.sort(comParseAccount);
                        lineFromAccountVendorHistory = accountHistories.stream().reduce((first, second) -> second).get();
                        if (!lineFromAccountVendorHistory.isNew()) {
                            sumAmount = lineFromAccountVendorHistory.getEndBalance();
                        }
                    }
                }
                if (sumAmount.compareTo(BigDecimal.ZERO) < 0) {
                    openCreditAmount = sumAmount;
                    sumOpenCreditAmount = sumOpenCreditAmount.add(sumAmount);
                } else {
                    openDebitAmount = sumAmount;
                    sumOpenDebitAmount = sumOpenDebitAmount.add(sumAmount);
                }
                if (offSettingItemReportAps != null) {
                    if (debitAmount.compareTo(BigDecimal.ZERO) != 0 || creditAmount.compareTo(BigDecimal.ZERO) != 0
                            || openDebitAmount.compareTo(BigDecimal.ZERO) != 0 || openCreditAmount.compareTo(BigDecimal.ZERO) != 0
                    ) {
                        level++;
                        resultLine.setDebitAmount(debitAmount);
                        resultLine.setAccountId(accountLine);
                        resultLine.setCreditAmount(creditAmount);
                        resultLine.setOpenDebitAmount(openDebitAmount);
                        resultLine.setOpenCreditAmount(openCreditAmount);
                        resultLine.setVendorId(vendorLine);
                        resultLine.setLevel(level);
                        BigDecimal debitAmountLastMonth = openCreditAmount.add(openDebitAmount).subtract(creditAmount).add(debitAmount);
                        if (debitAmountLastMonth.compareTo(BigDecimal.ZERO) > 0) {
                            resultLine.setCloseDebitAmount(debitAmountLastMonth);
                            sumCloseDebitAmount = sumCloseDebitAmount.add(debitAmountLastMonth);
                        } else {
                            resultLine.setCloseCreditAmount(debitAmountLastMonth);
                            sumCloseCreditAmount = sumCloseCreditAmount.add(debitAmountLastMonth);
                        }
                        sumCreditAmount = sumCreditAmount.add(creditAmount);
                        sumDebitAmount = sumDebitAmount.add(debitAmount);

                        result.add(resultLine);
                    }
                } else {
                    if (debitAmount.compareTo(BigDecimal.ZERO) != 0
                            || creditAmount.compareTo(BigDecimal.ZERO) != 0
                            || openDebitAmount.compareTo(BigDecimal.ZERO) != 0 || openCreditAmount.compareTo(BigDecimal.ZERO) != 0
                    ) {
                        level++;
                        resultLine.setDebitAmount(debitAmount);
                        resultLine.setAccountId(accountLine);
                        resultLine.setCreditAmount(creditAmount);
                        resultLine.setOpenDebitAmount(openDebitAmount);
                        resultLine.setOpenCreditAmount(openCreditAmount);
                        resultLine.setVendorId(vendorLine);
                        resultLine.setLevel(level);

                        sumCreditAmount = sumCreditAmount.add(creditAmount);
                        sumDebitAmount = sumDebitAmount.add(debitAmount);

                        BigDecimal debitAmountLastMonth = openCreditAmount.add(openDebitAmount).subtract(creditAmount).add(debitAmount);
                        if (debitAmountLastMonth.compareTo(BigDecimal.ZERO) > 0) {
                            resultLine.setCloseDebitAmount(debitAmountLastMonth);
                            sumCloseDebitAmount = sumCloseDebitAmount.add(debitAmountLastMonth);
                        } else {
                            resultLine.setCloseCreditAmount(debitAmountLastMonth);
                            sumCloseCreditAmount = sumCloseCreditAmount.add(debitAmountLastMonth);
                        }
                        result.add(resultLine);
                    }
                }
            }
            if (sumDebitAmount.compareTo(BigDecimal.ZERO) != 0 || sumCreditAmount.compareTo(BigDecimal.ZERO) != 0
                    || sumOpenDebitAmount.compareTo(BigDecimal.ZERO) != 0 || sumOpenCreditAmount.compareTo(BigDecimal.ZERO) != 0
                    || sumCloseDebitAmount.compareTo(BigDecimal.ZERO) != 0 || sumCloseCreditAmount.compareTo(BigDecimal.ZERO) != 0
            ) {
                APTrialBalanceReportDTO resultLine = new APTrialBalanceReportDTO();
                resultLine.setLevel(0);
                resultLine.setAccountId(accountLine);
                resultLine.setVendorId(0L);
                resultLine.setDebitAmount(sumDebitAmount);
                resultLine.setCreditAmount(sumCreditAmount);
                resultLine.setOpenDebitAmount(sumOpenDebitAmount);
                resultLine.setOpenCreditAmount(sumOpenCreditAmount);
                resultLine.setCloseDebitAmount(sumCloseDebitAmount);
                resultLine.setCloseCreditAmount(sumCloseCreditAmount);
                result.add(resultLine);
            }
        }
        return result;
    }

    public List<APTrialBalanceReportDTO> listTrialBalanceV2(Long cid, String uid, String vendorIds, String accountIds, Date fromDate, Date toDate) {
        List<APTrialBalanceReportDTO> result = new ArrayList<>();

        Date toDateFilter = toDate;

        var listVendorIds = new ArrayList<Long>();
        var listVendorIdsTemp = new HashSet<Long>();
        var listAccountIds = new ArrayList<Long>();
        var listPeriodIds = new ArrayList<Long>();
        var listBetweenPeriodIds = new ArrayList<Long>();
        var listBetweenFiscalYearIds = new ArrayList<Long>();

        if (toDateFilter != null) {
            Calendar c = Calendar.getInstance();
            c.setTime(toDateFilter);
            c.add(Calendar.DATE, 1);
            toDateFilter = c.getTime();
        }

        for (String vendor : vendorIds.split(",")) {
            listVendorIds.add(Long.parseLong(vendor));
        }

        for (String account : accountIds.split(",")) {
            listAccountIds.add(Long.parseLong(account));
        }

        var fromPeriodDTO = erpMdModuleService.getPeriodByDate(cid, uid, fromDate);

        var listBeforeFromPeriod = erpMdModuleService.getBeforePeriodByDate(cid, uid, fromDate);

        //sort Date desc in array
        listBeforeFromPeriod.sort(Comparator.comparing(PeriodDTO::getStartDate).reversed());

        var betweenPeriodDTO = erpMdModuleService.getBetweenPeriod(cid, uid, fromDate, toDate);

        var toPeriodDTO = erpMdModuleService.getPeriodByDate(cid, uid, toDate);

        var listBeforeToPeriod = erpMdModuleService.getBeforePeriodByDate(cid, uid, toDate);

        //sort Date desc in array
        listBeforeToPeriod.sort(Comparator.comparing(PeriodDTO::getStartDate).reversed());

        var listAllPeriod = erpMdModuleService.getAllPeriodDTO(cid, uid);
        Map<Long, PeriodDTO> listBeforeFromPeriodMap = listAllPeriod.stream().collect(Collectors.toMap(PeriodDTO::getId, Function.identity()));

        for (var periodBeforeTo : listBeforeToPeriod) {
            listPeriodIds.add(periodBeforeTo.getId());
        }

        if (fromPeriodDTO.getId() != null) {
            listBetweenPeriodIds.add(fromPeriodDTO.getId());
            listBetweenFiscalYearIds.add(fromPeriodDTO.getFiscalYearId());
        }
        for (var periodBetween : betweenPeriodDTO) {
            listBetweenPeriodIds.add(periodBetween.getId());
            listBetweenFiscalYearIds.add(periodBetween.getFiscalYearId());
        }
        if (toPeriodDTO.getId() != null) {
            listBetweenPeriodIds.add(toPeriodDTO.getId());
            listBetweenFiscalYearIds.add(toPeriodDTO.getFiscalYearId());
        }

        var listAccVenHistoryBefore = repo.listTrialBalance(cid, listPeriodIds, listAccountIds, listVendorIds);

        var listVendor = erpMdModuleService.listVendor(cid, uid);

        if (listAccVenHistoryBefore.size() > 0) {
            for (var accVenHistoryTemp : listAccVenHistoryBefore) {
                listVendorIdsTemp.add(accVenHistoryTemp.getVendorId());
            }
        } else if (listVendorIds.size() > 0 && listVendorIds.get(0) != 0) {
            for (var vendorId : listVendorIds) {
                listVendorIdsTemp.add(vendorId);
            }
        } else {
            for (var vendor : listVendor) {
                listVendorIdsTemp.add(vendor.getId());
            }
        }

        var listReport = offsettingItemRepo.getListReport(cid, listVendorIdsTemp, new HashSet<>(listAccountIds), fromDate, toDateFilter);

        Set<Long> referenceItemIds = new HashSet<>();

        for (OffSettingItemReportAp offSettingItemReportAp : listReport) {
            referenceItemIds.add(offSettingItemReportAp.getReferenceCreditId());
            referenceItemIds.add(offSettingItemReportAp.getReferenceDebitId());
        }

        List<ApTransDetails> apTransDetails = apTransDetailsRepo.findAllByCompanyIdAndIdInAndStatus(cid, new ArrayList<>(referenceItemIds), Constants.ENTITY_ACTIVE);
        Map<Long, ApTransDetails> apTransDetailsMap = apTransDetails.stream().collect(Collectors.toMap(ApTransDetails::getId, Function.identity()));

        List<GlTransDetails> glTransDetailsList = glTransDetailsRepo.findAllByCompanyIdAndStatusAndReferenceItemIdIn(cid, Constants.ENTITY_ACTIVE, referenceItemIds);

        Map<Long, GlTransDetails> glTransDetailsMap = glTransDetailsList.stream().collect(Collectors.toMap(GlTransDetails::getReferenceItemId, Function.identity()));

        Map<Long, List<OffSettingItemReportAp>> listReportGroupAccountId = listReport.stream().collect(Collectors.groupingBy(OffSettingItemReportAp::getAccountId));


        Map<String, AccountVendorHistory> lineFromAccountVendorMap = repo.findByCompanyIdAndAccountIdInAndPeriodIdAndVendorIdInAndStatus(
                        cid,
                        listAccountIds.stream().collect(Collectors.toList()),
                        fromPeriodDTO.getId(),
                        listVendorIds.stream().collect(Collectors.toList()), Constants.ENTITY_ACTIVE)
                .stream()
                .collect(
                        Collectors.toMap(item -> ConstantsAccounting.genKeyAccount(item.getAccountId(), item.getVendorId()),
                                Function.identity())
                );

        // lấy các kỳ khác
        Map<String, List<AccountVendorHistory>> lineFromAccountVendorOthersMap = repo.findByCompanyIdAndAccountIdInAndPeriodIdInAndVendorIdInAndStatus(
                        cid,
                        listAccountIds,
                        listBeforeFromPeriod.stream().map(PeriodDTO::getId).collect(Collectors.toList()),
                        listVendorIds.stream().collect(Collectors.toList()), Constants.ENTITY_ACTIVE)
                .stream()
                .collect(
                        Collectors.groupingBy(item -> ConstantsAccounting.genKeyAccount(item.getAccountId(), item.getVendorId()))
                );

        for (var accountLine : listAccountIds) {
            List<OffSettingItemReportAp> offSettingItemReportAps = listReportGroupAccountId.get(accountLine);
            var level = 0;
            var sumDebitAmount = BigDecimal.ZERO;
            var sumCreditAmount = BigDecimal.ZERO;
            var sumOpenDebitAmount = BigDecimal.ZERO;
            var sumOpenCreditAmount = BigDecimal.ZERO;
            var sumCloseDebitAmount = BigDecimal.ZERO;
            var sumCloseCreditAmount = BigDecimal.ZERO;
            for (var vendorLine : listVendorIdsTemp) {
                var debitAmount = BigDecimal.ZERO;
                var creditAmount = BigDecimal.ZERO;
                var openDebitAmount = BigDecimal.ZERO;
                var openCreditAmount = BigDecimal.ZERO;
                var closeDebitAmount = BigDecimal.ZERO;
                var closeCreditAmount = BigDecimal.ZERO;

                APTrialBalanceReportDTO resultLine = new APTrialBalanceReportDTO();

                var key = ConstantsAccounting.genKeyAccount(accountLine, vendorLine);
                var lineFromAccountVendorHistory = new AccountVendorHistory();

                var sumAmount = BigDecimal.ZERO;

                if (!lineFromAccountVendorMap.containsKey(key)) {
                    if (lineFromAccountVendorOthersMap.containsKey(key)) {
                        List<AccountVendorHistory> accountHistories = lineFromAccountVendorOthersMap.get(key);

                        if (accountHistories != null && !accountHistories.isEmpty()) {
                            Comparator<AccountVendorHistory> comParseAccount = (f1, f2) -> {
                                PeriodDTO periodDTO1 = listBeforeFromPeriodMap.get(f1.getPeriodId());
                                PeriodDTO periodDTO2 = listBeforeFromPeriodMap.get(f2.getPeriodId());
                                return periodDTO1.getStartDate().compareTo(periodDTO2.getStartDate());
                            };

                            accountHistories.sort(comParseAccount);

                            lineFromAccountVendorHistory = accountHistories.stream().reduce((first, second) -> second).get();

                            if (lineFromAccountVendorHistory != null && !lineFromAccountVendorHistory.isNew()) {
                                sumAmount = lineFromAccountVendorHistory.getEndBalance();
                            }
                        }
                    }
                } else {
                    lineFromAccountVendorHistory = lineFromAccountVendorMap.get(key);
                    if (lineFromAccountVendorHistory != null && !lineFromAccountVendorHistory.isNew()) {
                        sumAmount = lineFromAccountVendorHistory.getOpenDebitBalance().add(lineFromAccountVendorHistory.getOpenCreditBalance());
                    }
                }

                if (sumAmount.compareTo(BigDecimal.ZERO) < 0) {
                    openCreditAmount = sumAmount;
                    sumOpenCreditAmount = sumOpenCreditAmount.add(sumAmount);
                } else {
                    openDebitAmount = sumAmount;
                    sumOpenDebitAmount = sumOpenDebitAmount.add(sumAmount);
                }

//                BigDecimal closeAmount = openCreditAmount.abs().subtract(openDebitAmount);

                if (offSettingItemReportAps != null) {
//                    boolean checkExistVendor = false;
                    for (OffSettingItemReportAp offSettingItemReportAp : offSettingItemReportAps) {
                        if (offSettingItemReportAp.getVendorId().equals(vendorLine)) {

                            Long idTransApDebit = glTransDetailsMap.containsKey(offSettingItemReportAp.getReferenceDebitId()) ? glTransDetailsMap.get(offSettingItemReportAp.getReferenceDebitId()).getReferenceItemId() : null;
                            Long vendorDebit = idTransApDebit != null && apTransDetailsMap.containsKey(idTransApDebit) ? apTransDetailsMap.get(idTransApDebit).getVendorId() : null;

                            Long idTransApCredit = glTransDetailsMap.containsKey(offSettingItemReportAp.getReferenceCreditId()) ? glTransDetailsMap.get(offSettingItemReportAp.getReferenceCreditId()).getReferenceItemId() : null;
                            Long vendorCredit = idTransApCredit != null && apTransDetailsMap.containsKey(idTransApCredit) ? apTransDetailsMap.get(idTransApCredit).getVendorId() : null;

                            if (isReportTrialBalance(offSettingItemReportAp, accountLine, vendorDebit, vendorCredit)) {
//                                checkExistVendor = true;
                                Long debitAcct = offSettingItemReportAp.getDebitAcct();
                                Long creditAcct = offSettingItemReportAp.getCreditAcct();
                                BigDecimal localAmount = offSettingItemReportAp.getLocalAmount();

                                if (!debitAcct.equals(creditAcct)) {
                                    if (creditAcct.equals(accountLine)) {
                                        creditAmount = creditAmount.add(localAmount);
                                    } else if (debitAcct.equals(accountLine)) {
                                        debitAmount = debitAmount.add(localAmount);
                                    }
                                } else {
                                    if (vendorCredit != null && offSettingItemReportAp.getCreditAcct().equals(accountLine) && vendorCredit.equals(offSettingItemReportAp.getVendorId())) {

                                        creditAmount = creditAmount.add(offSettingItemReportAp.getLocalAmount());
                                    } else if (vendorDebit != null && offSettingItemReportAp.getDebitAcct().equals(accountLine) && vendorDebit.equals(offSettingItemReportAp.getVendorId())) {
                                        debitAmount = debitAmount.add(offSettingItemReportAp.getLocalAmount());
                                    }
                                }

//                                BigDecimal totalClose = closeAmount.add(creditAmount).subtract(debitAmount);

//                                if (totalClose.compareTo(BigDecimal.ZERO) < 0) {
//                                    closeDebitAmount = totalClose.abs();
//                                } else {
//                                    closeCreditAmount = totalClose;
//                                }

                            }
                        }
                    }

//                    if(!checkExistVendor) {
//                        if (closeAmount.compareTo(BigDecimal.ZERO) < 0) {
//                            closeDebitAmount = closeAmount.abs();
//                        } else {
//                            closeCreditAmount = closeAmount;
//                        }
//                    }

                    if (debitAmount.compareTo(BigDecimal.ZERO) != 0 || creditAmount.compareTo(BigDecimal.ZERO) != 0
                            || openDebitAmount.compareTo(BigDecimal.ZERO) != 0 || openCreditAmount.compareTo(BigDecimal.ZERO) != 0
                    ) {
                        level++;
                        resultLine.setDebitAmount(debitAmount);
                        resultLine.setAccountId(accountLine);
                        resultLine.setCreditAmount(creditAmount);
                        resultLine.setOpenDebitAmount(openDebitAmount);
                        resultLine.setOpenCreditAmount(openCreditAmount);
                        resultLine.setVendorId(vendorLine);
                        resultLine.setLevel(level);
//                        resultLine.setCloseCreditAmount(closeCreditAmount);
//                        resultLine.setCloseDebitAmount(closeDebitAmount);

                        BigDecimal debitAmountLastMonth = openCreditAmount.add(openDebitAmount).subtract(creditAmount).add(debitAmount);
                        if (debitAmountLastMonth.compareTo(BigDecimal.ZERO) > 0) {
                            resultLine.setCloseDebitAmount(debitAmountLastMonth);
                            sumCloseDebitAmount = sumCloseDebitAmount.add(debitAmountLastMonth);
                        } else {
                            resultLine.setCloseCreditAmount(debitAmountLastMonth);
                            sumCloseCreditAmount = sumCloseCreditAmount.add(debitAmountLastMonth);
                        }

                        sumCreditAmount = sumCreditAmount.add(creditAmount);
                        sumDebitAmount = sumDebitAmount.add(debitAmount);

                        result.add(resultLine);
                    }
                } else {
//                    BigDecimal totalClose = openCreditAmount.abs().subtract(openDebitAmount).add(creditAmount).subtract(debitAmount);
//
//                    if (totalClose.compareTo(BigDecimal.ZERO) < 0) {
//                        closeDebitAmount = totalClose.abs();
//                    } else {
//                        closeCreditAmount = totalClose;
//                    }

                    if (debitAmount.compareTo(BigDecimal.ZERO) != 0
                            || creditAmount.compareTo(BigDecimal.ZERO) != 0
                            || openDebitAmount.compareTo(BigDecimal.ZERO) != 0 || openCreditAmount.compareTo(BigDecimal.ZERO) != 0
                    ) {
                        level++;
                        resultLine.setDebitAmount(debitAmount);
                        resultLine.setAccountId(accountLine);
                        resultLine.setCreditAmount(creditAmount);
                        resultLine.setOpenDebitAmount(openDebitAmount);
                        resultLine.setOpenCreditAmount(openCreditAmount);
//                        resultLine.setCloseCreditAmount(closeCreditAmount);
//                        resultLine.setCloseDebitAmount(closeDebitAmount);
                        resultLine.setVendorId(vendorLine);
                        resultLine.setLevel(level);

                        sumCreditAmount = sumCreditAmount.add(creditAmount);
                        sumDebitAmount = sumDebitAmount.add(debitAmount);

                        BigDecimal debitAmountLastMonth = openCreditAmount.add(openDebitAmount).subtract(creditAmount).add(debitAmount);
                        if (debitAmountLastMonth.compareTo(BigDecimal.ZERO) > 0) {
                            resultLine.setCloseDebitAmount(debitAmountLastMonth);
                            sumCloseDebitAmount = sumCloseDebitAmount.add(debitAmountLastMonth);
                        } else {
                            resultLine.setCloseCreditAmount(debitAmountLastMonth);
                            sumCloseCreditAmount = sumCloseCreditAmount.add(debitAmountLastMonth);
                        }

                        result.add(resultLine);
                    }
                }

            }
            if (sumDebitAmount.compareTo(BigDecimal.ZERO) != 0 || sumCreditAmount.compareTo(BigDecimal.ZERO) != 0
                    || sumOpenDebitAmount.compareTo(BigDecimal.ZERO) != 0 || sumOpenCreditAmount.compareTo(BigDecimal.ZERO) != 0
                    || sumCloseDebitAmount.compareTo(BigDecimal.ZERO) != 0 || sumCloseCreditAmount.compareTo(BigDecimal.ZERO) != 0
            ) {
                APTrialBalanceReportDTO resultLine = new APTrialBalanceReportDTO();
                resultLine.setLevel(0);
                resultLine.setAccountId(accountLine);
                resultLine.setVendorId(0L);
                resultLine.setDebitAmount(sumDebitAmount);
                resultLine.setCreditAmount(sumCreditAmount);
                resultLine.setOpenDebitAmount(sumOpenDebitAmount);
                resultLine.setOpenCreditAmount(sumOpenCreditAmount);
                resultLine.setCloseDebitAmount(sumCloseDebitAmount);
                resultLine.setCloseCreditAmount(sumCloseCreditAmount);
                result.add(resultLine);
            }
        }

        return result;
    }

    private Boolean isReportTrialBalance(OffSettingItemReportAp offSettingItemReportAp, Long accountLine, Long vendorDebit, Long vendorCredit) {
        Long debitAcc = offSettingItemReportAp.getDebitAcct();
        Long creditAcct = offSettingItemReportAp.getCreditAcct();

        if ((!debitAcc.equals(creditAcct) && (debitAcc.equals(accountLine) || creditAcct.equals(accountLine))))
            return true;

        if (vendorDebit != null && vendorCredit != null && debitAcc.equals(accountLine) && creditAcct.equals(accountLine)) {
            return !vendorDebit.equals(vendorCredit);
        } else if (vendorDebit == null && vendorCredit == null) {
            return false;
        }
        return false;
    }

    public ApUpdateAccountHistoryDTO reUpdateAccountVendorHistory(String periodIds, String vendorIds, String accountIds) {

        ApUpdateAccountHistoryDTO result = new ApUpdateAccountHistoryDTO();

        var listAccountVendor = erpMdModuleService.listByReconAccountTypeWithoutCid(Constants.RECON_ACCOUNT_TYPE.vendor.v());

        var listPeriodIds = new ArrayList<Long>();
        var listVendorIds = new ArrayList<Long>();
        var listAccountIds = new ArrayList<Long>();
        if (periodIds != null && !periodIds.isEmpty()) {
            var arrPeriodIds = periodIds.split(",");
            for (var periodId : arrPeriodIds) {
                listPeriodIds.add(Long.parseLong(periodId));
            }
        }
        if (vendorIds != null && !vendorIds.isEmpty()) {
            var arrVendorIds = vendorIds.split(",");
            for (var vendorId : arrVendorIds) {
                listVendorIds.add(Long.parseLong(vendorId));
            }
        }
        if (accountIds != null && !accountIds.isEmpty()) {
            var arrAccountIds = accountIds.split(",");
            for (var accountId : arrAccountIds) {
                listAccountIds.add(Long.parseLong(accountId));
            }
        }

        if (listAccountIds.get(0) == 0) {
            listAccountIds.clear();
            listAccountIds.addAll(listAccountVendor.stream().map(AccountDTO::getId).collect(Collectors.toList()));
        } else {
            //remove listAccountIds not in list account vendor
            listAccountIds.removeIf(accountId -> listAccountVendor.stream().noneMatch(account -> account.getId().equals(accountId)));
        }

        var listApItems = apTransHeaderRepo.listByApUpdateHistory(listVendorIds, listPeriodIds, listAccountIds);
        listApItems.sort(Comparator.comparing(ApUpdateAccountHistoryDTO::getVendorItemId)
                .thenComparing(ApUpdateAccountHistoryDTO::getAccountId)
                .thenComparing(ApUpdateAccountHistoryDTO::getPeriodId).reversed());

        //remove duplicate accountId, vendorId, periodId in listApItems
        var listApItemsDistinct = listApItems.stream().collect(
                Collectors.collectingAndThen(
                        Collectors.toCollection(() -> new TreeSet<>(Comparator.comparing(ApUpdateAccountHistoryDTO::getAccountId)
                                .thenComparing(ApUpdateAccountHistoryDTO::getVendorHeaderId)
                                .thenComparing(ApUpdateAccountHistoryDTO::getPeriodId)
                                .thenComparing(ApUpdateAccountHistoryDTO::getCompanyId))), ArrayList::new)
        );
        listApItemsDistinct.sort(Comparator.comparing(ApUpdateAccountHistoryDTO::getPostingDate));

        //sum local amount by vendor, account, period in listApItems
        List<ApUpdateAccountHistoryDTO> listApItemsGroup = new ArrayList<>();
        for (ApUpdateAccountHistoryDTO apItemDistinct : listApItemsDistinct) {
            ApUpdateAccountHistoryDTO listApItemsGroupLine = new ApUpdateAccountHistoryDTO();
            var sumLocalDebitAmount = BigDecimal.ZERO;
            var sumLocalCreditAmount = BigDecimal.ZERO;
            //Loop listApItems with condition
            for (ApUpdateAccountHistoryDTO apItem : listApItems) {
                if (apItem.getVendorItemId().equals(apItemDistinct.getVendorItemId())
                        && apItem.getAccountId().equals(apItemDistinct.getAccountId())
                        && apItem.getPeriodId().equals(apItemDistinct.getPeriodId())
                        && apItem.getCompanyId().equals(apItemDistinct.getCompanyId())) {
                    if (apItem.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                        sumLocalDebitAmount = sumLocalDebitAmount.add(apItem.getLocalAmount());
                    } else {
                        sumLocalCreditAmount = sumLocalCreditAmount.add(apItem.getLocalAmount());
                    }
                }
            }
            listApItemsGroupLine.setCompanyId(apItemDistinct.getCompanyId());
            listApItemsGroupLine.setCreateBy(apItemDistinct.getCreateBy());
            listApItemsGroupLine.setVendorItemId(apItemDistinct.getVendorItemId());
            listApItemsGroupLine.setAccountId(apItemDistinct.getAccountId());
            listApItemsGroupLine.setPeriodId(apItemDistinct.getPeriodId());
            listApItemsGroupLine.setDebitAmount(sumLocalDebitAmount);
            listApItemsGroupLine.setCreditAmount(sumLocalCreditAmount);
            listApItemsGroup.add(listApItemsGroupLine);
        }

        for (ApUpdateAccountHistoryDTO apItem : listApItemsGroup) {

            AccountVendorHistory exists = repo.findByCompanyIdAndAccountIdAndPeriodIdAndVendorIdAndStatus(
                    apItem.getCompanyId(),
                    apItem.getAccountId(),
                    apItem.getPeriodId(),
                    apItem.getVendorItemId(),
                    Constants.ENTITY_ACTIVE).orElse(new AccountVendorHistory());

            if (exists.isNew()) {

                AccountVendorHistory obj = new AccountVendorHistory();

                obj.setCompanyId(apItem.getCompanyId());
                obj.setCreateBy(apItem.getCreateBy());
                obj.setUpdateBy(apItem.getCreateBy());
                obj.setAccountId(apItem.getAccountId());
                obj.setVendorId(apItem.getVendorItemId());
                obj.setPeriodId(apItem.getPeriodId());

                AccountVendorHistory lastAccountVendorHistory = new AccountVendorHistory();

                var listBeforePeriod = erpMdModuleService.getBeforePeriod(apItem.getCompanyId(), apItem.getCreateBy(), apItem.getPeriodId());
                //sort Date desc in array
                listBeforePeriod.sort(Comparator.comparing(PeriodDTO::getStartDate));

                var periodDTO = erpMdModuleService.getPeriod(apItem.getCompanyId(), apItem.getCreateBy(), apItem.getPeriodId());

                for (var beforePeriod : listBeforePeriod) {
                    if (beforePeriod.getId().compareTo(periodDTO.getId()) != 0) {
                        var lineAccountVendorHistory = repo.findByCompanyIdAndAccountIdAndPeriodIdAndVendorIdAndStatus(
                                apItem.getCompanyId(),
                                apItem.getAccountId(),
                                beforePeriod.getId(),
                                apItem.getVendorItemId(),
                                Constants.ENTITY_ACTIVE).orElse(new AccountVendorHistory());
                        if (!lineAccountVendorHistory.isNew()) {
                            lastAccountVendorHistory = lineAccountVendorHistory;
                            break;
                        }
                    }
                }

                if (lastAccountVendorHistory.isNew()) {
                    obj.setOpenCreditBalance(BigDecimal.ZERO);
                    obj.setOpenDebitBalance(BigDecimal.ZERO);
                    obj.setCreditAmount(apItem.getCreditAmount());
                    obj.setDebitAmount(apItem.getDebitAmount());
                    obj.setEndBalance(apItem.getDebitAmount().add(apItem.getCreditAmount()));
                } else {
                    if (lastAccountVendorHistory.getEndBalance().compareTo(BigDecimal.ZERO) == 1) {
                        obj.setOpenDebitBalance(lastAccountVendorHistory.getEndBalance());
                        obj.setOpenCreditBalance(BigDecimal.ZERO);
                    } else if (lastAccountVendorHistory.getEndBalance().compareTo(BigDecimal.ZERO) == -1) {
                        obj.setOpenCreditBalance(lastAccountVendorHistory.getEndBalance());
                        obj.setOpenDebitBalance(BigDecimal.ZERO);
                    } else {
                        obj.setOpenCreditBalance(BigDecimal.ZERO);
                        obj.setOpenDebitBalance(BigDecimal.ZERO);
                    }
                    obj.setCreditAmount(apItem.getCreditAmount());
                    obj.setDebitAmount(apItem.getDebitAmount());
                    obj.setEndBalance(apItem.getDebitAmount().add(apItem.getCreditAmount()).add(obj.getOpenCreditBalance()).add(obj.getOpenDebitBalance()));
                }

                obj.setCompanyId(apItem.getCompanyId());
                obj.setCreateBy(apItem.getCreateBy());
                obj.setUpdateBy(apItem.getCreateBy());
                obj.setStatus(Constants.ENTITY_ACTIVE);
                obj = repo.save(obj);

                var afterDatePeriods = erpMdModuleService.getAfterPeriod(apItem.getCompanyId(), apItem.getCreateBy(), apItem.getPeriodId());
                //sort Date asc in array
                afterDatePeriods.sort(Comparator.comparing(PeriodDTO::getStartDate));
                for (PeriodDTO period : afterDatePeriods) {
                    var accountVendorHistoryUpdate = repo.findByCompanyIdAndAccountIdAndPeriodIdAndVendorIdAndStatus(
                            apItem.getCompanyId(),
                            apItem.getAccountId(),
                            period.getId(),
                            apItem.getVendorItemId(),
                            Constants.ENTITY_ACTIVE).orElse(new AccountVendorHistory());

                    if (!accountVendorHistoryUpdate.isNew()) {
                        if (obj.getEndBalance().compareTo(BigDecimal.ZERO) == 1) {
                            accountVendorHistoryUpdate.setOpenDebitBalance(accountVendorHistoryUpdate.getOpenDebitBalance().add(obj.getDebitAmount()));
                        } else if (obj.getEndBalance().compareTo(BigDecimal.ZERO) == -1) {
                            accountVendorHistoryUpdate.setOpenCreditBalance(accountVendorHistoryUpdate.getOpenCreditBalance().add(obj.getCreditAmount()));
                        }
                        accountVendorHistoryUpdate.setEndBalance(accountVendorHistoryUpdate.getEndBalance().add(obj.getCreditAmount()).add(obj.getDebitAmount()));
                        accountVendorHistoryUpdate = repo.save(accountVendorHistoryUpdate);
                    }
                }
            } else {

                AccountVendorHistory lastAccountVendorHistory = new AccountVendorHistory();

                var listBeforePeriod = erpMdModuleService.getBeforePeriod(apItem.getCompanyId(), apItem.getCreateBy(), apItem.getPeriodId());
                //sort Date desc in array
                listBeforePeriod.sort(Comparator.comparing(PeriodDTO::getStartDate).reversed());

                var periodDTO = erpMdModuleService.getPeriod(apItem.getCompanyId(), apItem.getCreateBy(), apItem.getPeriodId());

                for (var beforePeriod : listBeforePeriod) {
                    if (beforePeriod.getId().compareTo(periodDTO.getId()) != 0) {
                        var lineAccountVendorHistory = repo.findByCompanyIdAndAccountIdAndPeriodIdAndVendorIdAndStatus(
                                apItem.getCompanyId(),
                                apItem.getAccountId(),
                                beforePeriod.getId(),
                                apItem.getVendorItemId(),
                                Constants.ENTITY_ACTIVE).orElse(new AccountVendorHistory());
                        if (!lineAccountVendorHistory.isNew()) {
                            lastAccountVendorHistory = lineAccountVendorHistory;
                            break;
                        }
                    }
                }

                if (lastAccountVendorHistory.isNew()) {
                    exists.setOpenCreditBalance(BigDecimal.ZERO);
                    exists.setOpenDebitBalance(BigDecimal.ZERO);
                    exists.setCreditAmount(apItem.getCreditAmount());
                    exists.setDebitAmount(apItem.getDebitAmount());
                    exists.setEndBalance(apItem.getDebitAmount().add(apItem.getCreditAmount()));
                } else {
                    if (lastAccountVendorHistory.getEndBalance().compareTo(BigDecimal.ZERO) == 1) {
                        exists.setOpenDebitBalance(lastAccountVendorHistory.getEndBalance());
                        exists.setOpenCreditBalance(BigDecimal.ZERO);
                    } else if (lastAccountVendorHistory.getEndBalance().compareTo(BigDecimal.ZERO) == -1) {
                        exists.setOpenCreditBalance(lastAccountVendorHistory.getEndBalance());
                        exists.setOpenDebitBalance(BigDecimal.ZERO);
                    } else {
                        exists.setOpenCreditBalance(BigDecimal.ZERO);
                        exists.setOpenDebitBalance(BigDecimal.ZERO);
                    }
                    exists.setCreditAmount(apItem.getCreditAmount());
                    exists.setDebitAmount(apItem.getDebitAmount());
                    exists.setEndBalance(apItem.getDebitAmount().add(apItem.getCreditAmount()).add(exists.getOpenCreditBalance()).add(exists.getOpenDebitBalance()));
                }

                exists.setCompanyId(apItem.getCompanyId());
                exists.setCreateBy(apItem.getCreateBy());
                exists.setUpdateBy(apItem.getCreateBy());
                exists.setStatus(Constants.ENTITY_ACTIVE);
                exists = repo.save(exists);

                var afterDatePeriods = erpMdModuleService.getAfterPeriod(apItem.getCompanyId(), apItem.getCreateBy(), apItem.getPeriodId());
                //sort Date asc in array
                afterDatePeriods.sort(Comparator.comparing(PeriodDTO::getStartDate));
                AccountVendorHistory currentAccountVendorHistory = new AccountVendorHistory();
                currentAccountVendorHistory = exists;
                for (PeriodDTO period : afterDatePeriods) {
                    var accountVendorHistoryUpdate = repo.findByCompanyIdAndAccountIdAndPeriodIdAndVendorIdAndStatus(
                            apItem.getCompanyId(),
                            apItem.getAccountId(),
                            period.getId(),
                            apItem.getVendorItemId(),
                            Constants.ENTITY_ACTIVE).orElse(new AccountVendorHistory());

                    if (!accountVendorHistoryUpdate.isNew()) {
                        if (currentAccountVendorHistory.getEndBalance().compareTo(BigDecimal.ZERO) == 1) {
                            accountVendorHistoryUpdate.setOpenDebitBalance(currentAccountVendorHistory.getEndBalance());
                        } else if (currentAccountVendorHistory.getEndBalance().compareTo(BigDecimal.ZERO) == -1) {
                            accountVendorHistoryUpdate.setOpenCreditBalance(currentAccountVendorHistory.getEndBalance());
                        }
                        accountVendorHistoryUpdate.setEndBalance(accountVendorHistoryUpdate.getOpenCreditBalance().add(accountVendorHistoryUpdate.getOpenDebitBalance()).add(accountVendorHistoryUpdate.getCreditAmount()).add(accountVendorHistoryUpdate.getDebitAmount()));
                        accountVendorHistoryUpdate = repo.save(accountVendorHistoryUpdate);
                        currentAccountVendorHistory = accountVendorHistoryUpdate;
                    }
                }
            }
        }
        return result;
    }

    public ResponseEntity<?> exportDataTrialBalance(Long cid, String uid, MultipartFile file, String jsonData) throws Exception {
        if (ObjectUtils.isEmpty(jsonData) && file == null) {
            throw new BusinessException("not-input");
        }

        ReportRequest reportRequest;
        try {
            ObjectMapper objectMapper = new ObjectMapper();
            reportRequest = objectMapper.readValue(jsonData, ReportRequest.class);
        } catch (Exception e) {
            LOGGER.error(e.getMessage());
            throw new BusinessException("Error Convert Json");
        }

        List<APTrialBalanceReportDTO> reportDTOs = listTrialBalanceV2(
                cid, uid, reportRequest.getVendorIds(), reportRequest.getAccountIds(),
                reportRequest.getFromDate(), reportRequest.getToDate()
        );

        List<AccountDTO> accountDTOs = erpMdModuleService.getAllAccountByCid(cid);

        Map<Long, AccountDTO> accountDTOByMap = CommonUtils.collectToMap(
                accountDTOs,
                AccountDTO::getId,
                Function.identity(),
                Comparator.comparing(AccountDTO::getCreateDate).reversed()
        );

        List<VendorDTO> vendorDTOs = erpMdModuleService.getAllVendorByCid(cid, uid);

        Map<Long, VendorDTO> vendorDTOByMap = CommonUtils.collectToMap(
                vendorDTOs,
                VendorDTO::getId,
                Function.identity(),
                Comparator.comparing(VendorDTO::getCreateDate).reversed()
        );

        List<Map<String, Object>> mappedResult = reportDTOs
                .stream()
                .map(dto -> {
                    AccountDTO accountDTO = accountDTOByMap.getOrDefault(dto.getAccountId(), new AccountDTO());
                    VendorDTO vendorDTO = vendorDTOByMap.getOrDefault(dto.getVendorId(), new VendorDTO());

                    Map<String, Object> map = new LinkedHashMap<>();
                    map.put("level", dto.getLevel());
                    map.put("accountId", dto.getAccountId().toString());
                    map.put("accountCode", accountDTO.getAccountCode());
                    map.put("accountName", accountDTO.getAccountName());
                    map.put("vendorId", dto.getVendorId().toString());
                    map.put("vendorCode", vendorDTO.getVendorCode());
                    map.put("vendorName", vendorDTO.getVendorName());
                    map.put("openDebitAmount", dto.getOpenDebitAmount());
                    map.put("openCreditAmount", dto.getOpenCreditAmount());
                    map.put("debitAmount", dto.getDebitAmount());
                    map.put("creditAmount", dto.getCreditAmount());
                    map.put("closeDebitAmount", dto.getCloseDebitAmount());
                    map.put("closeCreditAmount", dto.getCloseCreditAmount());

                    return map;
                }).collect(Collectors.toList());

        List<Map<String, Object>> listResult = calculateDataTrialBalance(mappedResult);

        Map<String, Object> listDataFieldsTemplate = new HashMap<>();

        return processExportDataTrialBalance(file, listDataFieldsTemplate, listResult, reportRequest.getType());
    }

    private List<Map<String, Object>> calculateDataTrialBalance(List<Map<String, Object>> listResult) {
        // Gom lại và tính tổng theo tài khoản
        Map<String, List<Map<String, Object>>> groupedData = listResult.stream()
                .collect(Collectors.groupingBy(item -> item.get("accountCode") + " - " + item.get("accountName")));

        List<Map<String, Object>> finalData = new ArrayList<>();

        double totalOpenDebitAmount = 0;
        double totalOpenCreditAmount = 0;
        double totalDebitAmount = 0;
        double totalCreditAmount = 0;
        double totalCloseDebitAmount = 0;
        double totalCloseCreditAmount = 0;

        // Duyệt qua từng nhóm tài khoản
        for (Map.Entry<String, List<Map<String, Object>>> entry : groupedData.entrySet()) {
            String account = entry.getKey();
            List<Map<String, Object>> group = entry.getValue();

            // Tạo dòng tài khoản
            Map<String, Object> accountRow = new LinkedHashMap<>();
            accountRow.put("stt", "Tài khoản: " + account);
            accountRow.put("mergeColumn", 3);
            finalData.add(accountRow);

            // Thêm các dòng dữ liệu
            double openDebitAmount = 0;
            double openCreditAmount = 0;
            double debitAmount = 0;
            double creditAmount = 0;
            double closeDebitAmount = 0;
            double closeCreditAmount = 0;

            int rowIndex = 1;
            for (Map<String, Object> item : group) {
                Map<String, Object> rowData = new LinkedHashMap<>(item);
                rowData.put("stt", rowIndex++);

                double currentOpenDebitAmount = MapUtils.getDouble(rowData, "openDebitAmount", 0D);
                openDebitAmount += currentOpenDebitAmount;

                double currentOpenCreditAmount = MapUtils.getDouble(rowData, "openCreditAmount", 0D);
                openCreditAmount += currentOpenCreditAmount;

                double currentDebitAmount = MapUtils.getDouble(rowData, "debitAmount", 0D);
                debitAmount += currentDebitAmount;

                double currentCreditAmount = MapUtils.getDouble(rowData, "creditAmount", 0D);
                creditAmount += currentCreditAmount;

                double currentCloseDebitAmount = MapUtils.getDouble(rowData, "closeDebitAmount", 0D);
                closeDebitAmount += currentCloseDebitAmount;

                double currentCloseCreditAmount = MapUtils.getDouble(rowData, "closeCreditAmount", 0D);
                closeCreditAmount += currentCloseCreditAmount;

                rowData.put("openDebitAmount", CommonUtils.formatAmount(BigDecimal.valueOf(currentOpenDebitAmount)));
                rowData.put("openCreditAmount", CommonUtils.formatAmount(BigDecimal.valueOf(currentOpenCreditAmount)));
                rowData.put("debitAmount", CommonUtils.formatAmount(BigDecimal.valueOf(currentDebitAmount)));
                rowData.put("creditAmount", CommonUtils.formatAmount(BigDecimal.valueOf(currentCreditAmount)));
                rowData.put("closeDebitAmount", CommonUtils.formatAmount(BigDecimal.valueOf(currentCloseDebitAmount)));
                rowData.put("closeCreditAmount", CommonUtils.formatAmount(BigDecimal.valueOf(currentCloseCreditAmount)));

                finalData.add(rowData);
            }

            totalOpenDebitAmount += openDebitAmount;
            totalOpenCreditAmount += openCreditAmount;
            totalDebitAmount += debitAmount;
            totalCreditAmount += creditAmount;
            totalCloseDebitAmount += closeDebitAmount;
            totalCloseCreditAmount += closeCreditAmount;

            // Tính tổng cộng
            Map<String, Object> sumRow = new LinkedHashMap<>();
            sumRow.put("stt", "Tổng cộng ");
            sumRow.put("mergeColumn", 3);
            sumRow.put("openDebitAmount", CommonUtils.formatAmount(BigDecimal.valueOf(openDebitAmount)));
            sumRow.put("openCreditAmount", CommonUtils.formatAmount(BigDecimal.valueOf(openCreditAmount)));
            sumRow.put("debitAmount", CommonUtils.formatAmount(BigDecimal.valueOf(debitAmount)));
            sumRow.put("creditAmount", CommonUtils.formatAmount(BigDecimal.valueOf(creditAmount)));
            sumRow.put("closeDebitAmount", CommonUtils.formatAmount(BigDecimal.valueOf(closeDebitAmount)));
            sumRow.put("closeCreditAmount", CommonUtils.formatAmount(BigDecimal.valueOf(closeCreditAmount)));
            finalData.add(sumRow);
        }

        Map<String, Object> sumRow = new LinkedHashMap<>();
        sumRow.put("stt", "Tổng cộng ");
        sumRow.put("mergeColumn", 3);
        sumRow.put("openDebitAmount", CommonUtils.formatAmount(BigDecimal.valueOf(totalOpenDebitAmount)));
        sumRow.put("openCreditAmount", CommonUtils.formatAmount(BigDecimal.valueOf(totalOpenCreditAmount)));
        sumRow.put("debitAmount", CommonUtils.formatAmount(BigDecimal.valueOf(totalDebitAmount)));
        sumRow.put("creditAmount", CommonUtils.formatAmount(BigDecimal.valueOf(totalCreditAmount)));
        sumRow.put("closeDebitAmount", CommonUtils.formatAmount(BigDecimal.valueOf(totalCloseDebitAmount)));
        sumRow.put("closeCreditAmount", CommonUtils.formatAmount(BigDecimal.valueOf(totalCloseCreditAmount)));
        finalData.add(sumRow);

        return finalData;
    }

    private ResponseEntity<?> processExportDataTrialBalance(MultipartFile file,
                                                            Map<String, Object> listDataFieldsTemplate,
                                                            List<Map<String, Object>> result,
                                                            String type) throws Exception {
        InputStream inputStream = null;
        if (file != null) {
            try {
                inputStream = file.getInputStream();
            } catch (Exception e) {
                LOGGER.error(e.getMessage());
            }
        }

        if (inputStream != null) {
            Workbook workbook = new XSSFWorkbook(inputStream);
            Sheet sheet = workbook.getSheetAt(0);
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

        List<Map<String, Object>> listResult = new ArrayList<>(result);

        // Tao format List ExcelSheet
        ExcelSheet excelSheet = new ExcelSheet();

        // Ten trung voi ten Sheet trong template hoac de trong
        excelSheet.setName("Sheet1");
        excelSheet.setCode("Sheet1");

        // Tao Style cho Sheet, cau hinh In
        Map<String, Object> styleExcelSheet = new HashMap<>();
        Map<String, Object> paperSetup = new HashMap<>();
        paperSetup.put("orientation", PageOrientationType.LANDSCAPE);
        styleExcelSheet.put("paperSetup", paperSetup);
        excelSheet.setStyle(styleExcelSheet);

        // Custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(com.xdp.document.utils.Constants.ALIGN_KEY, com.xdp.document.utils.Constants.ALIGN_LEFT_KEY);

        // Tao cac cot
        // Cai nay tu tao kieu gi ra List<ExcelColumn> tuong ung voi cac cot trong file excel
        List<ExcelHeader> listHeader = renderExcelHeader();
        excelSheet.setHeaders(listHeader);
        excelSheet.setBody(
                listResult.stream().map(item -> {
                    ExcelRow row = new ExcelRow();
                    row.setStyle(Map.of("stt", Map.of(
                            "mergeColumn", MapUtils.getInteger(item, "mergeColumn", 1),
                            "align", styleAlignLeft
                            // "fontStyle", List.of("B") // B, U, I
                    )));
                    row.setData(item);
                    return row;
                }).collect(Collectors.toList())
        );
        List<ExcelSheet> excelSheets = List.of(excelSheet);

        // Goi ham xu ly export
        ExcelAccountingProcessor processor = new ExcelAccountingProcessor();
        ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);

        switch (type) {
            case "pdf":
                processor.createTemplateToPdf(inputStream, excelSheets, byteArrayOutputStream);
                headers.setContentDispositionFormData("attachment", "example.pdf");
                break;
            case "excel":
                processor.createTemplate(inputStream, excelSheets, byteArrayOutputStream, SaveFormat.XLSX);
                headers.setContentDispositionFormData("attachment", "example.xlsx");
                break;
            default:
                throw new BusinessException("Type note found");
        }

        return new ResponseEntity<>(byteArrayOutputStream.toByteArray(), headers, HttpStatus.OK);
    }

    private List<ExcelHeader> renderExcelHeader() {
        Map<String, ExcelHeaderDTO> renderHeaderExcel = new LinkedHashMap<>();

        // Custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(com.xdp.document.utils.Constants.ALIGN_KEY, com.xdp.document.utils.Constants.ALIGN_LEFT_KEY);

        renderHeaderExcel.put("stt", new ExcelHeaderDTO("index", null, styleAlignLeft));
        renderHeaderExcel.put("accountCode", new ExcelHeaderDTO("account-code", null, styleAlignLeft));
        renderHeaderExcel.put("vendorName", new ExcelHeaderDTO("vendor-name", null, styleAlignLeft));

        renderHeaderExcel.put("openingBalance", new ExcelHeaderDTO("opening-balance",
                List.of(
                        new ExcelHeaderChildDTO("openDebitAmount", "debit", styleAlignLeft),
                        new ExcelHeaderChildDTO("openCreditAmount", "credit", styleAlignLeft)
                ),
                styleAlignLeft
        ));

        renderHeaderExcel.put("inBalance", new ExcelHeaderDTO("in-balance",
                List.of(
                        new ExcelHeaderChildDTO("debitAmount", "debit", styleAlignLeft),
                        new ExcelHeaderChildDTO("creditAmount", "credit", styleAlignLeft)
                ),
                styleAlignLeft
        ));

        renderHeaderExcel.put("closingBalance", new ExcelHeaderDTO("closing-balance",
                List.of(
                        new ExcelHeaderChildDTO("closeDebitAmount", "debit", styleAlignLeft),
                        new ExcelHeaderChildDTO("closeCreditAmount", "credit", styleAlignLeft)
                ),
                styleAlignLeft
        ));

        return ExcelHeaderConverter.convertToHeaders(renderHeaderExcel);
    }

}
