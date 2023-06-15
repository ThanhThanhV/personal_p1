package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.dto.AllocationPrepaymentPeriodDTO;
import com.xdp.erp.accounting.model.PrePayment;
import org.apache.ibatis.annotations.Param;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Date;
import java.util.List;
import java.util.Set;

public interface PrePaymentRepo extends JpaRepository<PrePayment, Long> {
    @Query(value = "SELECT p FROM PrePayment p " +
            "WHERE (p.companyId = :cid) " +
            "AND (:searchKey = '#' " +
            "   OR LOWER(p.prepaymentCode) LIKE LOWER(CONCAT('%', :searchKey, '%')) " +
            "   OR LOWER(p.prepaymentName) LIKE LOWER(CONCAT('%', :searchKey, '%'))) " +
            "AND (COALESCE(:toDate, null) IS NULL OR p.endDate <= :toDate) order by p.prepaymentCode asc")
    List<PrePayment> searchPrepayment(@Param("cid") Long cid,
                                      @Param("searchKey") String searchKey,
                                      @Param("toDate") Date toDate);

    @Query("select p from PrePayment p where p.id in :prePaymentIds")
    List<PrePayment> findByIds(Set<Long> prePaymentIds);

    @Query(value = "select case when count(p) > 0 then true else false end " +
            "from PrePayment p where p.prepaymentCode = :prepaymentCode")
    boolean existsByCode(String prepaymentCode);
}
