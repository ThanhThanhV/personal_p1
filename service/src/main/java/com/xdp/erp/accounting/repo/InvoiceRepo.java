package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.Invoice;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.*; 
import java.time.*;
import java.util.*;

public interface InvoiceRepo extends BaseRepo<Invoice, Long> {

    Optional<Invoice> findByCompanyIdAndId(long cid, Long id);
    Optional<Invoice> findByCompanyIdAndTransHeaderId(long cid, Long id);
    List<Invoice> findAllByCompanyIdAndTransHeaderIdIn(long cid, Set<Long> ids);
    Optional<Invoice> findByCompanyIdAndTransHeaderIdAndStatus(long cid, Long id, Integer status);

    List<Invoice> findByCompanyIdAndTransHeaderIdInAndStatus(Long cid, List<Long> arTransHeaderId, Integer status);

    @Query(value = " select v " +
            " from Invoice v " +
            " where v.companyId = :companyId " +
            " and (v.status = :status or -1 = :status) ")
    List<Invoice> findByCompanyIdAndStatus(
            @Param("companyId") Long cid
            ,@Param("status") Integer status);

    @Query("select i from Invoice i " +
            " where i.companyId = :companyId " +
            " and (i.taxCategory in :listTaxCategory or 0 in :listTaxCategory) " +
            " and (i.srcApp in :srcApp or 0 in :srcApp) " +
            " and (cast(:fromDate as timestamp) is null or i.postingDate >= :fromDate)" +
            " and (cast(:toDate as timestamp) is null or i.postingDate < :toDate)" +
            " and (cast(:fromDateInvoice as timestamp) is null or i.invoiceDate >= :fromDateInvoice)" +
            " and (cast(:toDateInvoice as timestamp) is null or i.invoiceDate < :toDateInvoice)"
    )
    List<Invoice> listByApListOfDocumentReport(
            @Param("companyId") Long cid
            , @Param("fromDate") Instant fromDate
            , @Param("toDate") Instant toDate
            , @Param("fromDateInvoice") Instant fromDateInvoice
            , @Param("toDateInvoice") Instant toDateInvoice
            , @Param("listTaxCategory") List<Integer> listTaxCategory
            , @Param("srcApp") List<Long> srcApp
    );

    @Query("select i from Invoice i " +
            " where i.companyId = :companyId " +
            " and (i.srcApp in :srcApp or 0 in :srcApp) " +
            " and (cast(:fromDate as timestamp) is null or i.postingDate >= :fromDate)" +
            " and (cast(:toDate as timestamp) is null or i.postingDate < :toDate)" +
            " and (cast(:fromDateInvoice as timestamp) is null or i.invoiceDate >= :fromDateInvoice)" +
            " and (cast(:toDateInvoice as timestamp) is null or i.invoiceDate < :toDateInvoice)"
    )
    List<Invoice> listByArListOfDocumentReport(
            @Param("companyId") Long cid
            , @Param("fromDate") Instant fromDate
            , @Param("toDate") Instant toDate
            , @Param("fromDateInvoice") Instant fromDateInvoice
            , @Param("toDateInvoice") Instant toDateInvoice
            , @Param("srcApp") List<Long> srcApp
    );

    List<Invoice> findByCompanyIdAndStatusAndIdIn(Long cid, Integer status, List<Long> ids);
    Optional<Invoice> findByInvoiceNumber(String invoiceNumber);
}