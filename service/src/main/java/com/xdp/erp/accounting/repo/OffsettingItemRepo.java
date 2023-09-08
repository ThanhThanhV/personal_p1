package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.dto.reportDetailAccount.DetailAccountDTO;
import com.xdp.erp.accounting.model.OffsettingAccountItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Date;
import java.util.List;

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
            "th.postingDate, th.docDate, th.documentTypeId, th.documentNumber, th.description, oai.localAmount," +
            "oai.creditAcct, oai.debitAcct, th.postingType) " +
            "from OffsettingAccountItem oai inner join OffsettingAccountHeader oah " +
            "on oai.offsetHeaderId = oah.id inner join GlTransHeader th on oah.transHeaderId = th.id " +
            "where th.companyId = :cid and oah.offsetStatus = 1 " +
            "and (coalesce(:fromDate, null) is null or th.postingDate >= :fromDate) " +
            "and (coalesce(:toDate, null) is null or cast(th.postingDate as date) <= :toDate) " +
            "and (oai.creditAcct = :accountId or oai.debitAcct = :accountId) order by th.postingDate asc, th.documentNumber asc"
    )
    List<DetailAccountDTO> findForReportDetailAccount(
            @Param("cid") Long cid,
            @Param("fromDate") Date fromDate,
            @Param("toDate") Date toDate,
            @Param("accountId") Long accountId
    );

    @Query(value = "select oai from OffsettingAccountItem oai inner join OffsettingAccountHeader oah on oai.offsetHeaderId = oah.id " +
            "inner join GlTransHeader th on oah.transHeaderId = th.id " +
            "where th.companyId = :cid " +
            "and th.postingType <> 2 " +
            "and oah.offsetStatus = 1 " +
            "and th.postingDate >= :startDate and cast(th.postingDate as date) <= :endDate " +
            "and NOT EXISTS(select th2.id from GlTransHeader th2 " +
            "where th2.companyId = :cid and th2.status = 1 and th2.editFromId = th.id and th2.postingType = 2)")
    List<OffsettingAccountItem> findOffsettingAccountInRange(
            @Param("cid") Long cid,
            @Param("startDate") Date startDate,
            @Param("endDate") Date endDate);
}
