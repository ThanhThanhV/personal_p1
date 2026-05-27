package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.dto.reportDetailAccount.DetailAccountDTO;
import com.xdp.erp.accounting.dto.trialBalance.OffSettingItemReportAp;
import com.xdp.erp.accounting.dto.trialBalance.OffSettingItemReportAr;
import com.xdp.erp.accounting.model.OffsettingAccountItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.*; 
import java.time.*;
import java.util.*;

public interface OffsettingItemRepo extends JpaRepository<OffsettingAccountItem, Long> {

    List<OffsettingAccountItem> findByCompanyIdAndOffsetHeaderIdAndReferenceDebitIdInAndStatus(Long cid, Long offsetHeaderId, List<Long> refIds, Integer status);

    List<OffsettingAccountItem> findByCompanyIdAndOffsetHeaderIdAndReferenceCreditIdInAndStatus(Long cid, Long offsetHeaderId, List<Long> refIds, Integer status);

    @Query(value = "select oai from OffsettingAccountItem oai " +
            "inner join OffsettingAccountHeader oah on oai.offsetHeaderId = oah.id " +
            "where oah.offsetStatus = 1 and oai.companyId = :cid and oah.transHeaderId = :transHeaderId")
    List<OffsettingAccountItem> findByOffsettingAccountId(
            @Param("cid") Long cid,
            @Param("transHeaderId") Long transHeaderId
    );

    @Query(value = "select new com.xdp.erp.accounting.dto.reportDetailAccount.DetailAccountDTO(th.id," +
            "th.postingDate, th.docDate, th.documentTypeId, th.printFormatNumber, th.description, oai.localAmount," +
            "oai.creditAcct, oai.debitAcct, th.postingType, oai.referenceCreditId, oai.referenceDebitId, th.funcId) " +
            "from OffsettingAccountItem oai inner join OffsettingAccountHeader oah " +
            "on oai.offsetHeaderId = oah.id inner join GlTransHeader th on oah.transHeaderId = th.id " +
            "where th.companyId = :cid and oah.offsetStatus = 1 " +
            "and th.transactionStage = 3 " +
            "and (coalesce(:fromDate, null) is null or th.postingDate >= :fromDate) " +
            "and (coalesce(:toDate, null) is null or cast(th.postingDate as date) <= :toDate) " +
            "and (oai.creditAcct = :accountId or oai.debitAcct = :accountId)" +
            "and (-1L = :accountIdOffset or oai.creditAcct = :accountIdOffset or oai.debitAcct = :accountIdOffset)"
    )
    List<DetailAccountDTO> findForReportDetailAccount(
            @Param("cid") Long cid,
            @Param("fromDate") Instant fromDate,
            @Param("toDate") Instant toDate,
            @Param("accountId") Long accountId,
            @Param("accountIdOffset") Long accountIdOffset
    );

    @Query(value = "SELECT NEW com.xdp.erp.accounting.dto.reportDetailAccount.DetailAccountDTO(" +
            "       th.id, th.postingDate, th.docDate, th.documentTypeId, th.printFormatNumber, th.description, " +
            "       oai.localAmount, oai.creditAcct, oai.debitAcct, th.postingType, oai.referenceCreditId, " +
            "       oai.referenceDebitId, th.funcId) " +
            "   FROM OffsettingAccountItem oai " +
            "   INNER JOIN OffsettingAccountHeader oah " +
            "       ON oai.offsetHeaderId = oah.id " +
            "   INNER JOIN GlTransHeader th " +
            "       ON oah.transHeaderId = th.id " +
            "   WHERE th.companyId = :cid AND oah.offsetStatus = 1 " +
            "       AND th.transactionStage = 3 " +
            "       AND (coalesce(:fromDate, null) IS NULL OR th.postingDate >= :fromDate) " +
            "       AND (coalesce(:toDate, null) IS NULL OR CAST(th.postingDate AS date) <= :toDate) " +
            "       and (oai.creditAcct IN (:accountIds) OR oai.debitAcct IN (:accountIds)) ")
    Optional<List<DetailAccountDTO>> findForReportDetailAccount(
            @Param("cid") Long cid,
            @Param("fromDate") Instant fromDate,
            @Param("toDate") Instant toDate,
            @Param("accountIds") Set<Long> accountIds
    );

    @Query(value = "select oai from OffsettingAccountItem oai inner join OffsettingAccountHeader oah on oai.offsetHeaderId = oah.id " +
            "inner join GlTransHeader th on oah.transHeaderId = th.id " +
            "where th.companyId = :cid " +
            "and th.postingType <> 2 " +
            "and th.cancelStatus = 0 " +
            "and oah.offsetStatus = 1 " +
            "and th.postingDate >= :startDate and cast(th.postingDate as date) <= :endDate " +
            "and NOT EXISTS(select th2.id from GlTransHeader th2 " +
            "where th2.companyId = :cid and th2.status = 1 and th2.editFromId = th.id and th2.postingType = 2)")
    List<OffsettingAccountItem> findOffsettingAccountInRange(
            @Param("cid") Long cid,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate);


    @Query(value = "select new com.xdp.erp.accounting.dto.trialBalance.OffSettingItemReportAp(" +
            "oi.id," +
            "oi.offsetHeaderId," +
            "oi.debitAcct," +
            "oi.creditAcct," +
            "oi.localAmount," +
            "oi.transactionAmount," +
            "oi.postingType," +
            "oi.referenceDebitId," +
            "oi.referenceCreditId," +
            "ap.documentNumber," +
            "ad.accountId," +
            "ad.vendorId," +
            "ap.description," +
            "ap.postingDate," +
            "ap.docDate," +
            "i.invoiceNumber) " +
            "from ApTransHeader ap " +
            "inner join ApTransDetails ad on ap.id = ad.apTransHeaderId " +
            "inner join GlTransHeader gl on gl.documentNumber = ap.documentNumber and gl.postingDate = ap.postingDate " +
            "inner join OffsettingAccountHeader oh on oh.transHeaderId = gl.id " +
            "inner join OffsettingAccountItem oi on oh.id = oi.offsetHeaderId " +
            "left join Invoice i on i.transHeaderId = ap.id " +
            "where ap.status = 1 and oh.offsetStatus = 1 and (ap.vendorId in :vendorIds or 0 in :vendorIds) and " +
            "ap.companyId = :cid and " +
            "(ad.vendorId in :vendorIds or 0 in :vendorIds) and " +
            "ap.transStage = 3 and " +
            "ap.cancelStatus = 0 and " +
            "(cast(:fromDate as timestamp) is null or ap.postingDate >= :fromDate) and " +
            "(cast(:toDate as timestamp) is null or ap.postingDate < :toDate) and " +
            "(ad.accountId in :accountIds or 0 in :accountIds) " +
            "group by oi.id, oi.offsetHeaderId, oi.debitAcct, oi.creditAcct, oi.localAmount, oi.transactionAmount, oi.postingType, oi.referenceDebitId, oi.referenceCreditId, ap.documentNumber, ad.accountId, ad.vendorId  ,ap.description, ap.postingDate, ap.docDate,i.invoiceNumber " +
            "order by ap.postingDate, ap.documentNumber ")
    List<OffSettingItemReportAp> getListReport(
            @Param("cid") Long cid,
            @Param("vendorIds") Set<Long> vendorIds,
            @Param("accountIds") Set<Long> accountIds,
            @Param("fromDate") Instant fromDate,
            @Param("toDate") Instant toDate
    );


    @Query(value = "select new com.xdp.erp.accounting.dto.trialBalance.OffSettingItemReportAr(" +
            "oi.id," +
            "oi.offsetHeaderId," +
            "oi.debitAcct," +
            "oi.creditAcct," +
            "oi.localAmount," +
            "oi.transactionAmount," +
            "oi.postingType," +
            "oi.referenceDebitId," +
            "oi.referenceCreditId," +
            "ar.documentNumber," +
            "ad.accountId," +
            "ad.customerId," +
            "ar.description," +
            "ar.postingDate," +
            "ar.docDate," +
            "i.invoiceNumber) " +
            "from ArTransHeader ar " +
            "inner join ArTransDetails ad on ar.id = ad.arTransHeaderId " +
            "inner join GlTransHeader gl on gl.documentNumber = ar.documentNumber and gl.postingDate = ar.postingDate " +
            "inner join OffsettingAccountHeader oh on oh.transHeaderId = gl.id " +
            "inner join OffsettingAccountItem oi on oh.id = oi.offsetHeaderId " +
            "left join Invoice i on i.transHeaderId = ar.id " +
            "where " +
            "ar.status = 1 and oh.offsetStatus = 1 and (ar.customerId in :customerIds or 0 in :customerIds) and " +
            "ar.companyId = :cid and " +
            "(ad.customerId in :customerIds or 0 in :customerIds) and " +
            "(ar.fiscalYearId in :fiscalYearIds or 0 in :fiscalYearIds) and " +
            "ar.transStage = 3 and " +
            "ar.cancelStatus = 0 and " +
            "(cast(:fromDate as timestamp) is null or ar.postingDate >= :fromDate) and" +
            "(cast(:toDate as timestamp) is null or ar.postingDate < :toDate) and " +
            "(ad.accountId in :accountIds or 0 in :accountIds) " +
            "group by oi.id, oi.offsetHeaderId, oi.debitAcct, oi.creditAcct, oi.localAmount, oi.transactionAmount, oi.postingType, oi.referenceDebitId, oi.referenceCreditId, ar.documentNumber, ad.accountId, ad.customerId  ,ar.description, ar.postingDate, ar.docDate,i.invoiceNumber " +
            "order by ar.postingDate, ar.documentNumber ")
    List<OffSettingItemReportAr> getListReportAr(
            @Param("cid") Long cid,
            @Param("customerIds") HashSet<Long> customerIds,
            @Param("accountIds") HashSet<Long> accountIds,
            @Param("fiscalYearIds") List<Long> fiscalYearIds,
            @Param("fromDate") Instant fromDate,
            @Param("toDate") Instant toDate
    );

    @Query(value = "select new com.xdp.erp.accounting.dto.reportDetailAccount.DetailAccountDTO(th.id," +
            "th.postingDate, th.docDate, th.documentTypeId, th.printFormatNumber, th.description, oai.localAmount," +
            "oai.creditAcct, oai.debitAcct, th.postingType, oai.referenceCreditId, oai.referenceDebitId, th.funcId) " +
            "from OffsettingAccountItem oai inner join OffsettingAccountHeader oah " +
            "on (oai.offsetHeaderId = oah.id and oah.offsetStatus = 1) inner join GlTransHeader th on oah.transHeaderId = th.id " +
            "where th.companyId = :cid and oah.offsetStatus = 1 " +
            "and th.transactionStage = 3 " +
            "and (coalesce(:fromDate, null) is null or th.postingDate >= :fromDate) " +
            "and (coalesce(:toDate, null) is null or cast(th.postingDate as date) <= :toDate) " +
            "and (oai.creditAcct in :accountId or oai.debitAcct in :accountId) order by th.postingDate asc, th.docDate asc"
    )
    List<DetailAccountDTO> findForReportDetailInAccount(
            @Param("cid") Long cid,
            @Param("fromDate") Instant fromDate,
            @Param("toDate") Instant toDate,
            @Param("accountId") List<Long> accountId
    );

    @Query(value = "select new com.xdp.erp.accounting.dto.reportDetailAccount.DetailAccountDTO(th.id," +
            "th.postingDate, th.docDate, th.documentTypeId, th.documentNumber, th.description, oai.localAmount, th.exchangeRate, " +
            "oai.creditAcct, oai.debitAcct, th.postingType, oai.referenceCreditId, oai.referenceDebitId, th.funcId) " +
            "from OffsettingAccountItem oai inner join OffsettingAccountHeader oah " +
            "on oai.offsetHeaderId = oah.id inner join GlTransHeader th on oah.transHeaderId = th.id " +
            "where th.companyId = :cid and oah.offsetStatus = 1 " +
            "and th.transactionStage = 3 " +
            "and th.cancelStatus = 0 " +
            "and (th.currencyId = :currencyId or -1 = :currencyId) " +
            "and (coalesce(:fromDate, null) is null or th.postingDate >= :fromDate) " +
            "and (coalesce(:toDate, null) is null or cast(th.postingDate as date) <= :toDate) " +
            "and (oai.creditAcct in :accountId or oai.debitAcct in :accountId) order by th.postingDate asc, th.docDate asc"
    )
    List<DetailAccountDTO> findForReportDetailInAccountV2(
            @Param("cid") Long cid,
            @Param("fromDate") Instant fromDate,
            @Param("toDate") Instant toDate,
            @Param("accountId") List<Long> accountId,
            @Param("currencyId") Long currencyId
    );

    @Query(value = "select new com.xdp.erp.accounting.dto.reportDetailAccount.DetailAccountDTO(th.id," +
            "th.postingDate, th.docDate, th.documentTypeId, th.printFormatNumber, th.description, oai.localAmount," +
            "oai.creditAcct, oai.debitAcct, th.postingType, oai.referenceCreditId, oai.referenceDebitId, th.funcId, " +
            "case " +
            " when aptd.vendorId = aptd2.vendorId then true " +
            " when aptd.vendorId != aptd2.vendorId then false " +
            " else false " +
            "end," +
            "case " +
            "   when artd.customerId = artd2.customerId then true " +
            "   when artd.customerId != artd2.customerId then false " +
            "   else false " +
            "end,oai.id)" +
            "from OffsettingAccountItem oai " +
            "inner join OffsettingAccountHeader oah on oai.offsetHeaderId = oah.id " +
            "inner join GlTransHeader th on oah.transHeaderId = th.id " +
            "left join ApTransDetails aptd on aptd.id = oai.referenceCreditId " +
            "left join ApTransDetails aptd2 on aptd2.id = oai.referenceDebitId " +
            "left join ArTransDetails artd on artd.id = oai.referenceCreditId " +
            "left join ArTransDetails artd2 on artd2.id = oai.referenceDebitId " +
            "where th.companyId = :cid and oah.offsetStatus = 1 " +
            "and th.transactionStage = 3 " +
            "and th.id in :listTransHeaderId ")
    List<DetailAccountDTO> getListForGLGeneralLedger(@Param("cid") Long cid, @Param("listTransHeaderId") List<Long> listTransHeaderId);

    @Query("SELECT oai FROM OffsettingAccountItem oai " +
            "LEFT JOIN OffsettingAccountHeader oah on oai.offsetHeaderId=oah.id " +
            "WHERE oah.transHeaderId = :id AND oai.companyId = :cid AND oai.status=:status ")
    List<OffsettingAccountItem> findAllByTransHeaderIdAndCompanyIdAndStatus(@Param("id") Long id, @Param("cid") Long cid,@Param("status") int entityActive);

    @Query("SELECT oai " +
            "   FROM OffsettingAccountItem oai " +
            "   JOIN OffsettingAccountHeader oah ON oai.offsetHeaderId = oah.id " +
            "   JOIN GlTransHeader gth ON gth.id = oah.transHeaderId " +
            "   WHERE oai.companyId = :cid AND oah.companyId = :cid AND gth.companyId = :cid " +
            "       AND gth.funcId = :funcId " +
            "       AND oai.status = :status ")
    Optional<List<OffsettingAccountItem>> findDataForPrintAPAR(@Param("cid") Long cid,
                                                               @Param("funcId") Long funcId,
                                                               @Param("status") int status);

    @Query("""
    SELECT
        oai.debitAcct,
        oai.creditAcct,
        SUM(oai.localAmount)
    FROM OffsettingAccountItem oai
    INNER JOIN OffsettingAccountHeader oah ON oai.offsetHeaderId = oah.id
    INNER JOIN GlTransHeader th ON oah.transHeaderId = th.id
    WHERE th.companyId = :cid
      AND th.transactionStage = 3
      AND th.cancelStatus = 0
      AND oah.offsetStatus = 1
      AND th.postingDate BETWEEN :fromDate AND :toDate
      AND (
            oai.debitAcct IN :accountIds
            OR oai.creditAcct IN :accountIds
          )
    GROUP BY oai.debitAcct, oai.creditAcct
""")
    List<Object[]> getRawDataWithIds(
            @Param("cid") Long cid,
            @Param("fromDate") Instant fromDate,
            @Param("toDate") Instant toDate,
            @Param("accountIds") List<Long> accountIds
    );
}
