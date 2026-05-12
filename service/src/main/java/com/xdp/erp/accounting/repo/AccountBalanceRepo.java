package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.AccountHistory;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public interface AccountBalanceRepo extends BaseRepo<AccountHistory, Long> {

    @Query(value =
            "select gtd.accountId as accountId, " +
                    " SUM(CASE WHEN gtd.recordType = 1 THEN gtd.localAmount ELSE 0 END) as transactionDrAmount" +
                    " ,SUM(CASE WHEN gtd.recordType = 2 THEN gtd.localAmount ELSE 0 END) as transactionCrAmount" +
                    " from GlTransDetails gtd" +
                    " where exists (select th.id from GlTransHeader th " +
                    " where th.id = gtd.glTransHeaderId " +
                    " and th.transactionStage = 3 " +
                    " and ((COALESCE(:fromDate, '#') = '#') or (th.postingDate >= :fromDate))" +
                    " and ((COALESCE(:toDate, '#') = '#') or (cast(th.postingDate as date) <= :toDate))" +
                    " and th.companyId = :companyId" +
                    " and th.sobId = :sobId)" +
                    " and gtd.status = 1" +
                    " and gtd.accountId in :listAccountId" +
                    " group by gtd.accountId"
    )
    List<Map<String, Object>> transactionAmount(
            @Param("companyId") Long cid,
            @Param("listAccountId") List<Long> listAccountId,
            @Param("sobId") Long sobId,
            @Param("fromDate") Instant fromDate,
            @Param("toDate") Instant toDate
    );
}

