package com.xdp.erp.accounting.new_feature.helper;

import com.xdp.erp.accounting.repo.GlTransDetailsRepo;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.md.sdk.dto.erp.ErpAccountDTO;
import com.xdp.md.sdk.dto.erp.SetOfBookDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Reusable resolver for querying and computing actual cash balances from General Ledger
 * (accounts 111, 112, 128 / cash accounts) at a specific point in time.
 * Deduplicates cash balance resolution between CashflowForecastService and CashflowReportService.
 */
@Component
@Slf4j
public class CashflowBalanceResolver {

    private final ErpMdModuleService erpMdModuleService;
    private final GlTransDetailsRepo glTransDetailsRepo;

    @Autowired
    public CashflowBalanceResolver(ErpMdModuleService erpMdModuleService, GlTransDetailsRepo glTransDetailsRepo) {
        this.erpMdModuleService = erpMdModuleService;
        this.glTransDetailsRepo = glTransDetailsRepo;
    }

    /**
     * Resolve actual cash balance from GL (accounts 111, 112, 128) as of the given date.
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
