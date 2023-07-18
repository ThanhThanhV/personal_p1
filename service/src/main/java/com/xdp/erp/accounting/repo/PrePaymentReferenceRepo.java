package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.PrePayment;
import com.xdp.erp.accounting.model.PrePaymentReference;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

public interface PrePaymentReferenceRepo extends JpaRepository<PrePaymentReference, Long> {

    @Query(value = "select ppr from PrePaymentReference ppr where ppr.status = 1 and ppr.id = :id and ppr.companyId = :cid")
    Optional<PrePaymentReference> findByCidAndId(Long cid, Long id);

    @Query(value = "select ppr from PrePaymentReference ppr " +
            "where ppr.status = 1 and ppr.prepaymentId = :prepaymentId and ppr.companyId = :cid")
    Optional<PrePaymentReference> findByCidAndPrepaymentId(Long cid, Long prepaymentId);

    @Transactional
    @Modifying
    @Query(value = "update PrePaymentReference ppr set ppr.status = :status where ppr.id = :id")
    void deleteByPrepaymentId(Long id, int status);
}
