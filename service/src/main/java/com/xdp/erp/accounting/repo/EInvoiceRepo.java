package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.ApTransHeader;
import com.xdp.erp.accounting.model.EInvoice;
import com.xdp.erp.accounting.model.Invoice;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EInvoiceRepo extends BaseRepo<EInvoice, Long> {
    EInvoice findByCompanyIdAndId(long cid, Long id);
    EInvoice findByCompanyIdAndRefId(long cid, Long id);

    List<EInvoice> findByCompanyIdAndRefIdIn(Long cid, List<Long> ids);

    List<EInvoice> findByCompanyIdAndIdIn(Long cid, List<Long> ids);
    List<EInvoice> findByCompanyIdAndInvoiceGuidIn(Long cid, List<String> invoiceGuids);
    EInvoice findByCompanyIdAndInvoiceGuid(Long cid, String invoiceGuid);
    List<EInvoice> findByCompanyIdAndPartnerInvoiceIDIn(Long cid, List<Long> partnerInvoiceIds);

    EInvoice findByCompanyIdAndPartnerInvoiceID(Long cid, Long partnerInvoiceId);

    @Query(
            value = "select e from EInvoice e " +
                    "where e.companyId = :companyId and e.status = 1 " +
                    "and (e.srcApp = :srcApp or (COALESCE(:srcApp, '#') = '#') ) " +
                    "and (e.customerId in :customerIds or (COALESCE(:customerIds, '1') = '1') ) " +
                    "and (e.refId in :refIds or (COALESCE(:refIds, '1') = '1') ) " +
                    "and (e.invoiceStatus in :invoiceStatus or (COALESCE(:invoiceStatus, '#') = '#') ) " +
                    "and ((COALESCE(:fromDate, '#') = '#') or (to_timestamp(e.invoiceDate, 'YYYY-MM-DD') >= :fromDate)) " +
                    "and ((COALESCE(:toDate, '#') = '#') or (to_timestamp(e.invoiceDate, 'YYYY-MM-DD') <= :toDate)) " +
                    "and (lower(concat(coalesce(e.documentNo, ''), ' ', coalesce(e.printNo, ''), ' ')) " +
                    "like lower(concat('%', :search, '%')) " +
                    "or COALESCE(:search, '#') = '#') " +
                    "order by e.invoiceDate desc, e.id desc "
    )
    Page<EInvoice> search(
            @Param("companyId") Long cid,
            @Param("srcApp") String srcApp,
            @Param("customerIds") List<Long> customerIds,
            @Param("refIds") List<Long> refIds,
            @Param("invoiceStatus") List<Integer> invoiceStatus,
            @Param("fromDate") Date fromDate,
            @Param("toDate") Date toDate,
            @Param("search") String search,
            Pageable pageable
    );

    @Query(
            value = "select e from EInvoice e " +
                    "where e.companyId = :companyId and e.status = 1 " +
                    "and (e.srcApp = :srcApp or (COALESCE(:srcApp, '#') = '#') ) " +
                    "and (e.customerId in :customerIds or (COALESCE(:customerIds, '1') = '1') ) " +
                    "and (e.refId in :refIds or (COALESCE(:refIds, '1') = '1') ) " +
                    "and (e.invoiceStatus in :invoiceStatus or (COALESCE(:invoiceStatus, '1') = '1') ) " +
                    "and ((COALESCE(:fromDate, '#') = '#') or (to_timestamp(e.invoiceDate, 'YYYY-MM-DD') >= :fromDate)) " +
                    "and ((COALESCE(:toDate, '#') = '#') or (to_timestamp(e.invoiceDate, 'YYYY-MM-DD') <= :toDate)) " +
                    "and (lower(concat(coalesce(e.documentNo, ''), ' ', coalesce(e.printNo, ''), ' ')) " +
                    "like lower(concat('%', :search, '%')) " +
                    "or COALESCE(:search, '#') = '#') " +
                    "order by e.invoiceDate desc, e.id desc "
    )
    List<EInvoice> listWithFilter(
            @Param("companyId") Long cid,
            @Param("srcApp") String srcApp,
            @Param("customerIds") List<Long> customerIds,
            @Param("refIds") List<Long> refIds,
            @Param("invoiceStatus") List<Integer> invoiceStatus,
            @Param("fromDate") Date fromDate,
            @Param("toDate") Date toDate,
            @Param("search") String search
    );

}