package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.repo.FinancialStatementQueryRepo;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.erp.accounting.utils.DateTimeUtils;
import com.xdp.md.sdk.dto.erp.PeriodDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

/** Reads only snapshots produced by the offsetting history job. Never queries GL transactions. */
@Service
@RequiredArgsConstructor
public class FinancialStatementHistoryBalanceService {
    private final FinancialStatementQueryRepo queryRepo;
    private final ErpMdModuleService mdService;

    public record Amounts(BigDecimal opening, BigDecimal debit, BigDecimal credit, BigDecimal closing) {
        public static Amounts zero() {
            return new Amounts(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
        }
    }

    public Map<Long, Amounts> getBalances(Long cid, String uid, List<Long> configuredIds,
                                        PeriodDTO fromPeriod, PeriodDTO toPeriod) {
        List<Long> accountIds = configuredIds.stream().filter(Objects::nonNull).distinct().toList();
        if (accountIds.isEmpty()) return Collections.emptyMap();

        Map<Long, Instant> dates = mdService.getBetweenPeriod(cid, uid, fromPeriod.getStartDate(),
                        DateTimeUtils.getEndOfDate(toPeriod.getEndDate())).stream()
                .filter(p -> p.getId() != null && p.getStartDate() != null
                        && !p.getStartDate().isBefore(fromPeriod.getStartDate())
                        && !p.getStartDate().isAfter(toPeriod.getStartDate()))
                .collect(Collectors.toMap(PeriodDTO::getId, PeriodDTO::getStartDate, (a, b) -> a));
        dates.put(fromPeriod.getId(), fromPeriod.getStartDate());
        dates.put(toPeriod.getId(), toPeriod.getStartDate());

        List<FinancialStatementQueryRepo.HistoryBalance> rows = queryRepo.findHistoryBalances(
                cid, Constants.ENTITY_ACTIVE, accountIds, new ArrayList<>(dates.keySet()));
        Map<Long, FinancialStatementQueryRepo.HistoryBalance> opening = new HashMap<>();
        Map<Long, FinancialStatementQueryRepo.HistoryBalance> closing = new HashMap<>();
        Map<Long, BigDecimal> debits = new HashMap<>();
        Map<Long, BigDecimal> credits = new HashMap<>();
        for (FinancialStatementQueryRepo.HistoryBalance row : rows) {
            if (!dates.containsKey(row.getPeriodId())) continue;
            Long accountId = row.getAccountId();
            if (fromPeriod.getId().equals(row.getPeriodId())) opening.putIfAbsent(accountId, row);
            FinancialStatementQueryRepo.HistoryBalance last = closing.get(accountId);
            if (last == null || !dates.get(row.getPeriodId()).isBefore(dates.get(last.getPeriodId()))) {
                closing.put(accountId, row);
            }
            debits.merge(accountId, amount(row.getPeriodDebitAmount()), BigDecimal::add);
            credits.merge(accountId, amount(row.getPeriodCreditAmount()), BigDecimal::add);
        }

        List<Long> missingOpeningIds = accountIds.stream().filter(id -> !opening.containsKey(id)).toList();
        Map<Long, FinancialStatementQueryRepo.HistoryBalance> past = new HashMap<>();
        if (!missingOpeningIds.isEmpty()) {
            Map<Long, Instant> pastDates = mdService.getBeforePeriod(cid, uid, fromPeriod.getId()).stream()
                    .filter(p -> p.getId() != null && p.getStartDate() != null
                            && p.getStartDate().isBefore(fromPeriod.getStartDate()))
                    .collect(Collectors.toMap(PeriodDTO::getId, PeriodDTO::getStartDate, (a, b) -> a));
            if (!pastDates.isEmpty()) {
                for (FinancialStatementQueryRepo.HistoryBalance row : queryRepo.findHistoryBalances(
                        cid, Constants.ENTITY_ACTIVE, missingOpeningIds, new ArrayList<>(pastDates.keySet()))) {
                    if (!pastDates.containsKey(row.getPeriodId())) continue;
                    FinancialStatementQueryRepo.HistoryBalance previous = past.get(row.getAccountId());
                    if (previous == null || pastDates.get(row.getPeriodId())
                            .isAfter(pastDates.get(previous.getPeriodId()))) {
                        past.put(row.getAccountId(), row);
                    }
                }
            }
        }

        Map<Long, Amounts> result = new HashMap<>();
        for (Long accountId : accountIds) {
            FinancialStatementQueryRepo.HistoryBalance first = opening.get(accountId);
            FinancialStatementQueryRepo.HistoryBalance prior = past.get(accountId);
            FinancialStatementQueryRepo.HistoryBalance last = closing.get(accountId);
            BigDecimal carried = prior == null ? BigDecimal.ZERO : closingNet(prior);
            BigDecimal start = first == null ? carried
                    : amount(first.getOpeningDebitBalance()).subtract(amount(first.getOpeningCreditBalance()));
            result.put(accountId, new Amounts(start,
                    debits.getOrDefault(accountId, BigDecimal.ZERO),
                    credits.getOrDefault(accountId, BigDecimal.ZERO),
                    last == null ? carried : closingNet(last)));
        }
        return result;
    }

    private BigDecimal closingNet(FinancialStatementQueryRepo.HistoryBalance row) {
        return amount(row.getClosingDebitBalance()).subtract(amount(row.getClosingCreditBalance()));
    }

    private BigDecimal amount(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }
}
