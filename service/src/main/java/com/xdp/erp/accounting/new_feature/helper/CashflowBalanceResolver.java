package com.xdp.erp.accounting.new_feature.helper;

import com.xdp.erp.accounting.new_feature.dto.CashBalanceBreakdownDTO;
import com.xdp.erp.accounting.repo.GlTransDetailsRepo;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.md.sdk.dto.erp.ErpAccountDTO;
import com.xdp.md.sdk.dto.erp.SetOfBookDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Reusable resolver for querying and computing actual cash balances from General Ledger
 * decomposed into 3 categories:
 * 1. Tiền mặt (accounts 111*)
 * 2. Tiền gửi ngân hàng (accounts 112*)
 * 3. Kỳ phiếu / TGTK dưới 1 tháng (accounts 128*, 1281*)
 * Deduplicates cash balance resolution between CashflowForecastService and CashflowReportService.
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class CashflowBalanceResolver {

    private final ErpMdModuleService erpMdModuleService;
    private final GlTransDetailsRepo glTransDetailsRepo;

    /**
     * Resolve actual cash balance breakdown (Tiền mặt, Tiền gửi NH, Kỳ phiếu / TGTK) as of the given date.
     */
    public CashBalanceBreakdownDTO resolveActualCashBalanceBreakdown(Long cid, String uid, Instant asOfDate) {
        if (cid == null || asOfDate == null || erpMdModuleService == null || glTransDetailsRepo == null) {
            return new CashBalanceBreakdownDTO();
        }
        try {
            List<SetOfBookDTO> sobs = erpMdModuleService.getSetOfBookDTOs(cid, uid);
            Long sobId = !CollectionUtils.isEmpty(sobs) ? sobs.get(0).getId() : null;
            if (sobId != null) {
                List<ErpAccountDTO> accounts = erpMdModuleService.listAccountBySobId(cid, uid, sobId);
                if (!CollectionUtils.isEmpty(accounts)) {
                    List<Long> cash111Ids = new ArrayList<>();
                    List<Long> bank112Ids = new ArrayList<>();
                    List<Long> deposit128Ids = new ArrayList<>();

                    for (ErpAccountDTO a : accounts) {
                        if (a.getId() == null) continue;
                        String code = a.getAccountCode();
                        if (code != null && code.startsWith("111")) {
                            cash111Ids.add(a.getId());
                        } else if (code != null && code.startsWith("112")) {
                            bank112Ids.add(a.getId());
                        } else if (code != null && code.startsWith("128")) {
                            deposit128Ids.add(a.getId());
                        } else if (Integer.valueOf(1).equals(a.getAccountType())) {
                            bank112Ids.add(a.getId());
                        }
                    }

                    BigDecimal cashBal = !CollectionUtils.isEmpty(cash111Ids)
                            ? glTransDetailsRepo.calculateActualCashBalance(cid, cash111Ids, asOfDate)
                            : BigDecimal.ZERO;
                    BigDecimal bankBal = !CollectionUtils.isEmpty(bank112Ids)
                            ? glTransDetailsRepo.calculateActualCashBalance(cid, bank112Ids, asOfDate)
                            : BigDecimal.ZERO;
                    BigDecimal depositBal = !CollectionUtils.isEmpty(deposit128Ids)
                            ? glTransDetailsRepo.calculateActualCashBalance(cid, deposit128Ids, asOfDate)
                            : BigDecimal.ZERO;

                    return CashBalanceBreakdownDTO.of(
                            cashBal != null ? cashBal : BigDecimal.ZERO,
                            bankBal != null ? bankBal : BigDecimal.ZERO,
                            depositBal != null ? depositBal : BigDecimal.ZERO
                    );
                }
            }
        } catch (Exception ex) {
            log.warn("Could not calculate actual cash balance breakdown from GL for cid={}, date={}: {}", cid, asOfDate, ex.getMessage());
        }
        return new CashBalanceBreakdownDTO();
    }

    /**
     * Resolve actual cash balance total from GL (accounts 111, 112, 128) as of the given date.
     */
    public BigDecimal resolveActualCashBalance(Long cid, String uid, Instant asOfDate) {
        if (cid == null || asOfDate == null || erpMdModuleService == null || glTransDetailsRepo == null) {
            return BigDecimal.ZERO;
        }
        try {
            List<SetOfBookDTO> sobs = erpMdModuleService.getSetOfBookDTOs(cid, uid);
            Long sobId = !CollectionUtils.isEmpty(sobs) ? sobs.get(0).getId() : null;
            if (sobId != null) {
                List<ErpAccountDTO> accounts = erpMdModuleService.listAccountBySobId(cid, uid, sobId);
                if (!CollectionUtils.isEmpty(accounts)) {
                    List<Long> cashAccountIds = accounts.stream()
                            .filter(a -> a.getId() != null && (
                                    Integer.valueOf(1).equals(a.getAccountType()) // ACCOUNT_TYPE_MONEY
                                    || (a.getAccountCode() != null && (
                                            a.getAccountCode().startsWith("111")
                                            || a.getAccountCode().startsWith("112")
                                            || a.getAccountCode().startsWith("128")
                                    ))
                            ))
                            .map(ErpAccountDTO::getId)
                            .collect(Collectors.toList());

                    if (!CollectionUtils.isEmpty(cashAccountIds)) {
                        BigDecimal actualBalance = glTransDetailsRepo.calculateActualCashBalance(cid, cashAccountIds, asOfDate);
                        if (actualBalance != null && actualBalance.compareTo(BigDecimal.ZERO) != 0) {
                            return actualBalance;
                        }
                    }
                }
            }
        } catch (Exception ex) {
            log.warn("Could not calculate actual cash balance from GL for cid={}, date={}: {}", cid, asOfDate, ex.getMessage());
        }
        return BigDecimal.ZERO;
    }
}
