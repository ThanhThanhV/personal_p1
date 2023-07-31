package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.dto.AllocationPrepaymentPeriodDTO;
import com.xdp.erp.accounting.model.PrePayment;
import org.apache.ibatis.annotations.Param;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface PrePaymentRepo extends JpaRepository<PrePayment, Long> {
    @Query(value = "SELECT p FROM PrePayment p " +
            "WHERE (p.companyId = :cid) and p.status = 1 " +
            "AND (:searchKey = '#' " +
            "   OR LOWER(p.prepaymentCode) LIKE LOWER(CONCAT('%', :searchKey, '%')) " +
            "   OR LOWER(p.prepaymentName) LIKE LOWER(CONCAT('%', :searchKey, '%'))) " +
            "AND (COALESCE(:toDate, null) IS NULL OR p.endDate <= :toDate) order by p.prepaymentCode asc")
    Page<PrePayment> searchPrepayment(@Param("cid") Long cid,
                                      @Param("searchKey") String searchKey,
                                      @Param("toDate") Date toDate,
                                      Pageable pageable);

    @Query("select p from PrePayment p where p.companyId = :cid and p.status = 1 and p.id in :prePaymentIds")
    List<PrePayment> findByIds(Long cid, Set<Long> prePaymentIds);

    @Query(value = "select case when count(p) > 0 then true else false end " +
            "from PrePayment p where p.status = 1 and p.companyId = :cid and p.prepaymentCode = :prepaymentCode")
    boolean existsByCode(Long cid, String prepaymentCode);

    @Query("select p from PrePayment p where p.companyId = :cid and p.id = :prepaymentId and p.status = 1")
    Optional<PrePayment> findByIdAndStatus(Long cid, Long prepaymentId);


    @Query(value = "select p " +
            "from PrePayment p inner join PrePaymentReference pr on p.id = pr.prepaymentId " +
            "where p.companyId = :cid and p.status = 1 and pr.status = 1 and pr.referenceId = :referenceId")
    PrePayment getByReferenceId(Long cid, Long referenceId);
}
