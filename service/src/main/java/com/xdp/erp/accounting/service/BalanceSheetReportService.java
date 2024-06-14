package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.balanceSheet.BalanceSheetDTO;
import com.xdp.erp.accounting.model.AccountHistory;
import com.xdp.erp.accounting.repo.AccountHistoryRepo;
import com.xdp.erp.accounting.utils.ConstantsAccounting;
import com.xdp.erp.md.share.dto.*;
import com.xdp.erp.md.share.utils.Constants;
import com.xdp.lib.exceptions.BusinessException;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.text.Collator;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class BalanceSheetReportService {

    private final AccountHistoryRepo accountHistoryRepo;
    private final ErpMdModuleService erpMdModuleService;

    private final Collator collator;


    private static final String LANGUAGE = "vi";

    public BalanceSheetReportService(AccountHistoryRepo accountHistoryRepo, ErpMdModuleService erpMdModuleService) {
        this.accountHistoryRepo = accountHistoryRepo;
        this.erpMdModuleService = erpMdModuleService;
        collator = Collator.getInstance(new Locale(LANGUAGE));
        collator.setStrength(Collator.TERTIARY);
    }

    public Map<String, Object> reportBalanceSheet(Long cid, String uid, Long fiscalYearId, Long fromPeriod, Long toPeriod, Long reportId) {
        //Get all account with cid
        List<AccountDTO> accountDTOS = erpMdModuleService.getAllAccountByCid(cid);
        if (ObjectUtils.isEmpty(accountDTOS)) {
            return new HashMap<>();
        }
        //Get all report criteria by reportId and cid
        List<ReportCriteriaDTO> reportCriteriaDTOS = erpMdModuleService.getReportCriteriaByReportId(uid, cid, reportId);
        reportCriteriaDTOS.sort(Comparator.comparing(ReportCriteriaDTO::getCriteriaCode, collator));
        List<Long> reportCriteriaIds = reportCriteriaDTOS.stream().map(ReportCriteriaDTO::getId).collect(Collectors.toList());

        if (ObjectUtils.isEmpty(reportCriteriaIds)) {
            return new HashMap<>();
        }
        //Get all account criteria by report criteria ids
        List<AccountCriteriaDTO> accountCriteriaDTOS = erpMdModuleService.getAccountCriteriaByCriteriaReportIds(cid, reportCriteriaIds);

        //Find period in fiscal year
        List<ExtendPeriodDTO> periodDTOS = new ArrayList<>();
        if (Objects.nonNull(fiscalYearId)) {
            periodDTOS = erpMdModuleService.getPeriodByFiscalYearId(cid, uid, fiscalYearId);
        }
        ExtendPeriodDTO fromPeriodDTO = periodDTOS.stream().filter(p -> p.getId().equals(fromPeriod)).findFirst().orElse(null);
        ExtendPeriodDTO toPeriodDTO = periodDTOS.stream().filter(p -> p.getId().equals(toPeriod)).findFirst().orElse(null);
        if (Objects.isNull(fromPeriodDTO) || Objects.isNull(toPeriodDTO)) {
            throw new BusinessException("Not-found-period-in-fiscal-year");
        }

        List<PeriodDTO> listBeforeToPeriod = erpMdModuleService.getBeforePeriod(cid, uid, toPeriodDTO.getId());
        //sort Date desc in array
        listBeforeToPeriod.sort(Comparator.comparing(PeriodDTO::getStartDate).reversed());

        List<PeriodDTO> listBeforeFromPeriod = listBeforeToPeriod.stream()
                .filter(p -> p.getStartDate().compareTo(fromPeriodDTO.getStartDate()) <= 0)
                .sorted(Comparator.comparing(PeriodDTO::getStartDate).reversed()).collect(Collectors.toList());

        //Calculate criteria
        List<BalanceSheetDTO> balanceSheetDTOList = new ArrayList<>();
        //Find parent-child criteria
        Map<Long, Long> mapCompare = new LinkedHashMap<>();
        Map<Long, BalanceSheetDTO> mapBalanceSheetDTO = new LinkedHashMap<>();
        for (ReportCriteriaDTO reportCriteriaDTO : reportCriteriaDTOS) {
            if (reportCriteriaDTO.getCompareWith() != null)
                mapCompare.put(reportCriteriaDTO.getId(), reportCriteriaDTO.getCompareWith());
            BalanceSheetDTO balanceSheetDTO = new BalanceSheetDTO();
            if (reportCriteriaDTO.getParentId() == null) {
                balanceSheetDTO.setCriteriaId(reportCriteriaDTO.getId());
                balanceSheetDTO.setCriteriaCode(reportCriteriaDTO.getCriteriaCode());
                balanceSheetDTO.setCriteriaName(reportCriteriaDTO.getCriteriaName());
                balanceSheetDTO.setCriteriaDisclosure(reportCriteriaDTO.getDisclosure());
                balanceSheetDTO.setIsBold(reportCriteriaDTO.getIsBold());
                balanceSheetDTO.setIsItalic(reportCriteriaDTO.getIsItalic());
                balanceSheetDTO.setBsType(reportCriteriaDTO.getBsType());
                balanceSheetDTO.setPnlType(reportCriteriaDTO.getPnlType());
                setChildrenBalanceSheetDTO(balanceSheetDTO, reportCriteriaDTOS);

                if (ObjectUtils.isEmpty(balanceSheetDTO.getChildBalanceSheetDTO())) {
                    List<AccountCriteriaDTO> accountCriteria = accountCriteriaDTOS.stream()
                            .filter(ac -> ac.getCriteriaId().equals(balanceSheetDTO.getCriteriaId()))
                            .collect(Collectors.toList());
                    //calculate open balance
                    BigDecimal openBalance = calculateTotalAmountForCriteria(cid, accountDTOS, fromPeriodDTO.getId(),
                            accountCriteria, Constants.TYPE.openingBalance.v(), listBeforeFromPeriod);
                    balanceSheetDTO.setOpenBalance(openBalance);
                    //calculate end balance
                    BigDecimal endBalance = calculateTotalAmountForCriteria(cid, accountDTOS, toPeriodDTO.getId(),
                            accountCriteria, Constants.TYPE.closingBalance.v(), listBeforeToPeriod);
                    balanceSheetDTO.setEndBalance(endBalance);
                } else {
                    getChildrenBalanceSheet(balanceSheetDTO, accountCriteriaDTOS, cid,
                            accountDTOS, fromPeriodDTO.getId(), toPeriodDTO.getId(), listBeforeFromPeriod, listBeforeToPeriod, mapBalanceSheetDTO);
                    balanceSheetDTO.calculateOpenBalancesRecursive();
                    balanceSheetDTO.calculateEndBalancesRecursive();
                }
                mapBalanceSheetDTO.put(balanceSheetDTO.getCriteriaId(), balanceSheetDTO);
                balanceSheetDTOList.add(balanceSheetDTO);
            }
        }
//        for (BalanceSheetDTO balanceSheetDTO : balanceSheetDTOList) {
//            //no child -> calculate by its account criteria
//            if (ObjectUtils.isEmpty(balanceSheetDTO.getChildBalanceSheetDTO())) {
//                List<AccountCriteriaDTO> accountCriteria = accountCriteriaDTOS.stream()
//                        .filter(ac -> ac.getCriteriaId().equals(balanceSheetDTO.getCriteriaId()))
//                        .collect(Collectors.toList());
//                //calculate open balance
//                BigDecimal openBalance = calculateTotalAmountForCriteria(cid, accountDTOS, fromPeriodDTO.getId(),
//                        accountCriteria, Constants.TYPE.openingBalance.v(), listBeforeFromPeriod);
//
//                balanceSheetDTO.setOpenBalance(openBalance);
//
//                //calculate end balance
//                BigDecimal endBalance = calculateTotalAmountForCriteria(cid, accountDTOS, toPeriodDTO.getId(),
//                        accountCriteria, Constants.TYPE.closingBalance.v(), listBeforeToPeriod);
//                balanceSheetDTO.setEndBalance(endBalance);
//            } else {
//                getChildrenBalanceSheet(balanceSheetDTO, accountCriteriaDTOS, cid,
//                        accountDTOS, fromPeriodDTO.getId(), toPeriodDTO.getId(), listBeforeFromPeriod, listBeforeToPeriod);
//                balanceSheetDTO.calculateOpenBalancesRecursive();
//                balanceSheetDTO.calculateEndBalancesRecursive();
//            }
//        }
        Map<String, Object> result = new HashMap<>();
        result.put("list", balanceSheetDTOList);
        List<String> listWarning = new ArrayList<>();
        mapCompare.forEach((k, v) -> {
            BalanceSheetDTO balanceSheetOne = mapBalanceSheetDTO.get(k);
            BalanceSheetDTO balanceSheetTwo = mapBalanceSheetDTO.get(v);
            if (balanceSheetOne != null && balanceSheetTwo != null) {
                StringBuilder stringMessage = new StringBuilder();
                Boolean check = Boolean.TRUE;
                if(!balanceSheetOne.getOpenBalance().equals(balanceSheetTwo.getOpenBalance())) {
                    check = Boolean.FALSE;
                    stringMessage.append(ConstantsAccounting.getLocalisedText("begin-year-number"));
                }
                if(!balanceSheetOne.getEndBalance().equals(balanceSheetTwo.getEndBalance())) {
                    if(check.equals(Boolean.FALSE)) stringMessage.append(" ").append(ConstantsAccounting.getLocalisedText("and")).append(" ");
                    check = Boolean.FALSE;
                    stringMessage.append(ConstantsAccounting.getLocalisedText("end-year-number"));
                }
                if(check.equals(Boolean.FALSE)){
                    stringMessage.append(" ").append(ConstantsAccounting.getLocalisedText("belong-to-account-not-equal",new Object[]{balanceSheetOne.getCriteriaName(),balanceSheetTwo.getCriteriaName()})).append(" ");
                    listWarning.add(stringMessage.toString());
                }
            }
        });
        result.put("warning", listWarning);
        return result;
    }

    private BigDecimal calculateTotalAmountForCriteria(Long cid, List<AccountDTO> accountDTOS,
                                                       Long currentPeriodId,
                                                       List<AccountCriteriaDTO> accountCriteria, Integer type,
                                                       List<PeriodDTO> listBeforePeriod) {
        BigDecimal totalAmount = BigDecimal.ZERO;
        for (AccountCriteriaDTO accountCriteriaDTO : accountCriteria) {
            //get account code from list all account
            List<Long> accountIds = getAccountIdsInCriteria(accountDTOS, accountCriteriaDTO);
            List<AccountHistory> accountHistories = new ArrayList<>();
            for (Long id : accountIds) {
                AccountHistory accountHistoryFromPeriod = getAccountHistoryInBeforePeriod(id, cid, listBeforePeriod);
                if (accountHistoryFromPeriod != null) {
                    accountHistories.add(accountHistoryFromPeriod);
                }
            }
            BigDecimal totalPerCriteria = sumBalanceAccountHistory(type, accountHistories, currentPeriodId);
            totalAmount = totalAmount.add(totalPerCriteria);
        }
        return totalAmount;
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

    private List<Long> getAccountIdsInCriteria(List<AccountDTO> accountDTOS, AccountCriteriaDTO accountCriteriaDTO) {
        //get account code from list all account
        Long fromAccountCode = accountDTOS.stream()
                .filter(acc -> Objects.nonNull(accountCriteriaDTO.getFromAccountId())
                        && acc.getId().equals(accountCriteriaDTO.getFromAccountId()))
                .findFirst().orElse(new AccountDTO()).getRefAccountCode();

        if (Objects.isNull(fromAccountCode)) {
            throw new BusinessException("Not-found-from-account-code-in-criteria");
        }
        Long toAccountCode = accountDTOS.stream()
                .filter(acc -> Objects.nonNull(accountCriteriaDTO.getToAccountId())
                        && acc.getId().equals(accountCriteriaDTO.getToAccountId()))
                .findFirst().orElse(new AccountDTO()).getRefAccountCode();

        //Get List accountIds in range from - to
        List<Long> accountIds;
        if (!Objects.isNull(toAccountCode)) {
            accountIds = accountDTOS.stream()
                    .filter(acc -> (fromAccountCode <= acc.getRefAccountCode()
                            && acc.getRefAccountCode() <= toAccountCode))
                    .map(AccountDTO::getId)
                    .collect(Collectors.toList());
        } else {
            accountIds = accountDTOS.stream()
                    .filter(acc -> fromAccountCode.equals(acc.getRefAccountCode()))
                    .map(AccountDTO::getId)
                    .collect(Collectors.toList());
        }
        return accountIds;
    }

    private BigDecimal sumBalanceAccountHistory(int type, List<AccountHistory> accountHistories, Long currentPeriodId) {
        BigDecimal totalBalance = BigDecimal.ZERO;
        for (AccountHistory ah : accountHistories) {
            if (type == Constants.TYPE.openingBalance.v()) {
                if (ah.getPeriodId().equals(currentPeriodId)) {
                    totalBalance = totalBalance.add(ah.getPtdDebitBalance());
                    totalBalance = totalBalance.add(ah.getPtdCreditBalance());
                } else {
                    totalBalance = totalBalance.add(ah.getEndBalance());
                }
            } else if (type == Constants.TYPE.closingBalance.v()) {
                totalBalance = totalBalance.add(ah.getEndBalance());
            }
        }
        return totalBalance;
    }

    private void setChildrenBalanceSheetDTO(BalanceSheetDTO balanceSheetDTO, List<ReportCriteriaDTO> reportCriteriaDTOS) {
        List<BalanceSheetDTO> childBalanceSheet = reportCriteriaDTOS.stream()
                .filter(rc -> Objects.nonNull(rc.getParentId()) && rc.getParentId().equals(balanceSheetDTO.getCriteriaId()))
                .map(rc2 -> {
                    BalanceSheetDTO child = new BalanceSheetDTO();
                    child.setCriteriaId(rc2.getId());
                    child.setCriteriaCode(rc2.getCriteriaCode());
                    child.setCriteriaName(rc2.getCriteriaName());
                    child.setCriteriaDisclosure(rc2.getDisclosure());
                    child.setIsBold(rc2.getIsBold());
                    child.setIsItalic(rc2.getIsItalic());
                    child.setBsType(rc2.getBsType());
                    child.setPnlType(rc2.getPnlType());
                    return child;
                }).collect(Collectors.toList());
        balanceSheetDTO.setChildBalanceSheetDTO(childBalanceSheet);
        for (BalanceSheetDTO child : childBalanceSheet) {
            setChildrenBalanceSheetDTO(child, reportCriteriaDTOS);
        }
    }

    private BalanceSheetDTO getChildrenBalanceSheet(BalanceSheetDTO balanceSheetDTO, List<AccountCriteriaDTO> accountCriteriaDTOS,
                                                    Long cid, List<AccountDTO> accountDTOS,
                                                    Long fromPeriodId,
                                                    Long toPeriodId,
                                                    List<PeriodDTO> listBeforeFromPeriod,
                                                    List<PeriodDTO> listBeforeToPeriod, Map<Long, BalanceSheetDTO> mapBalanceSheetDTO) {
        List<BalanceSheetDTO> childBalanceSheet = balanceSheetDTO.getChildBalanceSheetDTO();
        for (BalanceSheetDTO child : childBalanceSheet) {
            List<AccountCriteriaDTO> accountCriteriaEachChild = accountCriteriaDTOS.stream()
                    .filter(ac -> ac.getCriteriaId().equals(child.getCriteriaId()))
                    .collect(Collectors.toList());
            BigDecimal openBalance = calculateTotalAmountForCriteria(cid, accountDTOS, fromPeriodId,
                    accountCriteriaEachChild, Constants.TYPE.openingBalance.v(), listBeforeFromPeriod);
            child.setOpenBalance(openBalance);
            BigDecimal endBalance = calculateTotalAmountForCriteria(cid, accountDTOS, toPeriodId,
                    accountCriteriaEachChild, Constants.TYPE.closingBalance.v(), listBeforeToPeriod);
            child.setEndBalance(endBalance);
            mapBalanceSheetDTO.put(child.getCriteriaId(), child);
            getChildrenBalanceSheet(child, accountCriteriaDTOS, cid, accountDTOS, fromPeriodId,
                    toPeriodId, listBeforeFromPeriod, listBeforeToPeriod, mapBalanceSheetDTO);
        }
        return balanceSheetDTO;
    }




    public Object exportBalanceSheetReport(Long cid, String uid, Long fiscalYearId, Long fromPeriod, Long toPeriod, Long reportId, MultipartFile file, String type) {
        Map<String, Object> result = reportBalanceSheet(cid, uid, fiscalYearId, fromPeriod, toPeriod, reportId);

        List<Map<String, Object>> flattenedList = convert(result);

        flattenedList.stream()
                .flatMap(item -> flattenWithChildren(item).stream());

        if(flattenedList.size()>0){
            flattenedList.forEach(item -> System.out.println(item));
        }
        return null;
    }

    private static List<Map<String, Object>> flattenWithChildren(Map<String, Object> map) {
        List<Map<String, Object>> flattenedList = new ArrayList<>();
        Map<String, Object> newItem = new LinkedHashMap<>();

        newItem.put("criteriaId", map.get("criteriaId"));
        newItem.put("criteriaName", map.get("criteriaName"));
        newItem.put("criteriaCode", map.get("criteriaCode"));
        newItem.put("criteriaDisclosure", map.get("criteriaDisclosure"));
        newItem.put("openBalance", map.get("openBalance"));
        newItem.put("endBalance", map.get("endBalance"));
        newItem.put("bsType", map.get("bsType"));
        newItem.put("pnlType", map.get("pnlType"));
        newItem.put("isBold", map.get("isBold"));
        newItem.put("isItalic", map.get("isItalic"));

        flattenedList.add(newItem);

        List<Map<String, Object>> children = (List<Map<String, Object>>) map.get("children");
        if (children != null && !children.isEmpty()) {
            for (Map<String, Object> child : children) {
                flattenedList.addAll(flattenWithChildren(child));
            }
        }

        return flattenedList;
    }

    private static Map<String, Object> convertBalanceSheetDTOToMap(BalanceSheetDTO dto) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("criteriaId", dto.getCriteriaId());
        map.put("criteriaName", dto.getCriteriaName());
        map.put("criteriaCode", dto.getCriteriaCode());
        map.put("criteriaDisclosure", dto.getCriteriaDisclosure());
        map.put("openBalance", dto.getOpenBalance());
        map.put("endBalance", dto.getEndBalance());
        map.put("bsType", dto.getBsType());
        map.put("pnlType", dto.getPnlType());
        map.put("isBold", dto.getIsBold());
        map.put("isItalic", dto.getIsItalic());

        List<BalanceSheetDTO> childDTOs = dto.getChildBalanceSheetDTO();
        if (childDTOs != null && !childDTOs.isEmpty()) {
            List<Map<String, Object>> childList = new ArrayList<>();
            for (BalanceSheetDTO childDto : childDTOs) {
                childList.add(convertBalanceSheetDTOToMap(childDto));
            }
            map.put("children", childList); // Use "children" key for nested items
        }

        return map;
    }

    public static List<Map<String, Object>> convert(Map<String, Object> inputMap) {
        List<Map<String, Object>> resultList = new ArrayList<>();

        if (inputMap == null || inputMap.isEmpty()) {
            return resultList;
        }

        List<BalanceSheetDTO> list = (List<BalanceSheetDTO>) inputMap.get("list");
        if (list == null || list.isEmpty()) {
            return resultList;
        }

        for (BalanceSheetDTO dto : list) {
            Map<String, Object> newItem = convertBalanceSheetDTOToMap(dto);
            resultList.add(newItem);
        }

        return resultList;
    }


}
