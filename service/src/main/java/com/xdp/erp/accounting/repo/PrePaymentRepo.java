package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.PrePayment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Date;
import java.util.List;

public interface PrePaymentRepo extends JpaRepository<PrePayment, Long> {
    @Query(value = "select p from PrePayment p where (p.companyId = :cid) " +
            " and (:searchKey = '#' " +
            "or lower(p.prepaymentCode) like lower(concat('%',:searchKey,'%')) " +
            "or lower(p.prepaymentName) like lower(concat('%',:searchKey,'%'))) " +
            " and (:toDate is null or p.startDate <= :toDate)")
    List<PrePayment> searchPrepayment(Long cid, String searchKey, Date toDate);
}
