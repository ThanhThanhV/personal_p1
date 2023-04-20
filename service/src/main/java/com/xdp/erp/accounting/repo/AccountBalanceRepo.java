package com.xdp.erp.accounting.repo;
import com.xdp.erp.accounting.model.AccountHistory;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface AccountBalanceRepo extends BaseRepo<AccountHistory, Long> {
    @Query(value = "select th.id" +
            " from GlTransHeader th" +
            " where th.companyId = :companyId " +
            " and th.status = 1" +
            " and th.transactionStage = 3" +
            " and ((COALESCE(:fromDate, '#') = '#') or (th.postingDate >= :fromDate))" +
            " and ((COALESCE(:toDate, '#') = '#') or (th.postingDate < :toDate))"
    )
    List<Long> listHeaderId(@Param("companyId") Long cid,
                            @Param("fromDate") Date fromDate,
                            @Param("toDate") Date toDate);

    @Query(value = " select case when (ah.ptdDebitBalance = 0 and ah.ptdCreditBalance = 0) then 0 " +
            " when (ah.debitAmount > 0) then ah.ptdDebitBalance " +
            " ELSE ah.ptdCreditBalance END as OpeningBalance" +
            ", case when (ah.ptdDebitBalance = 0 and ah.ptdCreditBalance = 0) then 0 " +
            " when (ah.debitAmount > 0) then 1 " +
            " ELSE 2 END as obType" +
            " from AccountHistory ah " +
            " where ah.companyId = :companyId " +
            " and ah.periodId = :fiscalPeriodId"+
            " and ah.accountId in :listAccountId")
    List<Map<String, Object>> beginningBalance(@Param("companyId") Long cid,
                                               @Param("fiscalPeriodId") Long fiscalPeriodId,
                                               @Param("listAccountId") List<Long> listAccountId);

    @Query(value =
            "select gtd.accountId as accountId, " +
                    " SUM(CASE WHEN gtd.recordType = 1 THEN gtd.localAmount ELSE 0 END) as transactionDrAmount" +
                    " ,SUM(CASE WHEN gtd.recordType = 2 THEN gtd.localAmount ELSE 0 END) as transactionCrAmount" +
                    " from GlTransDetails gtd" +
                    " where gtd.status = 1" +
                    " and gtd.glTransHeaderId in :headerIds " +
                    " and gtd.companyId = :companyId" +
                    " and gtd.accountId in :listAccountId" +
                    " group by gtd.accountId"
    )
    List<Map<String, Object>> transactionAmount(
            @Param("companyId") Long cid,
            @Param("headerIds") List<Long> headerIds,
            @Param("listAccountId") List<Long> listAccountId
    );

}

