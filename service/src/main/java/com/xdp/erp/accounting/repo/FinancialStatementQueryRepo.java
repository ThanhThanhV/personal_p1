package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.GlTransHeader;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** Small read-only projections used only by configured financial statements. */
public interface FinancialStatementQueryRepo extends Repository<GlTransHeader, Long> {
    interface Posting {
        Long getTransHeaderId();
        BigDecimal getLocalAmount();
        Long getCreditAccountId();
        Long getDebitAccountId();
        Integer getPostingType();
        Long getReferenceCreditId();
        Long getReferenceDebitId();
        Long getFuncId();
        Integer getHeaderStatus();
        Integer getCancelStatus();
    }

    // No display metadata or ordering: these rows are used only for account arithmetic.
    // Header flags are included so closing and movement formulas retain their distinct filters.
    @Query("select th.id as transHeaderId, oai.localAmount as localAmount, " +
            "oai.creditAcct as creditAccountId, oai.debitAcct as debitAccountId, " +
            "th.postingType as postingType, oai.referenceCreditId as referenceCreditId, " +
            "oai.referenceDebitId as referenceDebitId, th.funcId as funcId, " +
            "th.status as headerStatus, th.cancelStatus as cancelStatus " +
            "from OffsettingAccountItem oai join OffsettingAccountHeader oah " +
            "on oai.offsetHeaderId = oah.id and oah.offsetStatus = 1 " +
            "join GlTransHeader th on oah.transHeaderId = th.id " +
            "where th.companyId = :cid and th.transactionStage = 3 " +
            "and th.postingDate >= :fromDate and th.postingDate < :toDate " +
            "and (oai.creditAcct in :accountIds or oai.debitAcct in :accountIds)")
    List<Posting> findPostings(@Param("cid") Long cid, @Param("fromDate") Instant fromDate,
                              @Param("toDate") Instant toDate, @Param("accountIds") List<Long> accountIds);

    interface HistoryBalance {
        Long getAccountId();
        Long getPeriodId();
        BigDecimal getOpeningDebitBalance();
        BigDecimal getOpeningCreditBalance();
        BigDecimal getPeriodDebitAmount();
        BigDecimal getPeriodCreditAmount();
        BigDecimal getClosingDebitBalance();
        BigDecimal getClosingCreditBalance();
    }

    @Query("select h.accountId as accountId, h.periodId as periodId, " +
            "h.openingDebitBalance as openingDebitBalance, h.openingCreditBalance as openingCreditBalance, " +
            "h.periodDebitAmount as periodDebitAmount, h.periodCreditAmount as periodCreditAmount, " +
            "h.closingDebitBalance as closingDebitBalance, h.closingCreditBalance as closingCreditBalance " +
            "from OffsettingAccountHistory h where h.companyId = :cid and h.status = :status " +
            "and h.accountId in :accountIds and h.periodId in :periodIds")
    List<HistoryBalance> findHistoryBalances(@Param("cid") Long cid, @Param("status") Integer status,
                                           @Param("accountIds") List<Long> accountIds,
                                           @Param("periodIds") List<Long> periodIds);

    interface HeaderState {
        Long getId();
        Integer getCancelStatus();
        Integer getStatus();
    }

    interface SourceDetail {
        Long getId();
        Long getReferenceItemId();
        Integer getRecordType();
        BigDecimal getLocalAmount();
    }

    @Query("select h.id as id, h.cancelStatus as cancelStatus, h.status as status " +
            "from GlTransHeader h where h.id in :ids")
    List<HeaderState> findHeaderStates(@Param("ids") List<Long> ids);

    @Query("select h.id as id, h.cancelStatus as cancelStatus, h.status as status " +
            "from ArTransHeader h where h.companyId = :cid and h.status = :status and h.id in :ids")
    List<HeaderState> findArStates(@Param("cid") Long cid, @Param("status") Integer status,
                                 @Param("ids") List<Long> ids);

    @Query("select h.id as id, h.cancelStatus as cancelStatus, h.status as status " +
            "from ApTransHeader h where h.companyId = :cid and h.status = :status and h.id in :ids")
    List<HeaderState> findApStates(@Param("cid") Long cid, @Param("status") Integer status,
                                 @Param("ids") List<Long> ids);

    @Query("select d.id as id, d.referenceItemId as referenceItemId, d.recordType as recordType, " +
            "d.localAmount as localAmount from GlTransDetails d " +
            "where d.companyId = :cid and d.status = :status and d.glTransHeaderId in :headerIds " +
            "and (d.id in :referenceIds or d.referenceItemId in :referenceIds)")
    List<SourceDetail> findSourceDetails(@Param("cid") Long cid, @Param("status") Integer status,
                                       @Param("headerIds") List<Long> headerIds,
                                       @Param("referenceIds") List<Long> referenceIds);
}
