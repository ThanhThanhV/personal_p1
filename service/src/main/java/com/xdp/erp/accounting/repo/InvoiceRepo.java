package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.Invoice;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface InvoiceRepo extends BaseRepo<Invoice, Long> {

    Optional<Invoice> findByCompanyIdAndId(long cid, Long id);
    Optional<Invoice> findByCompanyIdAndTransHeaderId(long cid, Long id);
    Optional<Invoice> findByCompanyIdAndTransHeaderIdAndStatus(long cid, Long id, Integer status);

    List<Invoice> findByCompanyIdAndTransHeaderIdInAndStatus(Long cid, List<Long> arTransHeaderId, Integer status);

    @Query(value = " select v " +
            " from Invoice v " +
            " where v.companyId = :companyId " +
            " and (v.status = :status or -1 = :status) ")
    List<Invoice> findByCompanyIdAndStatus(
            @Param("companyId") Long cid
            ,@Param("status") Integer status);
}