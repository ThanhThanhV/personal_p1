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
            "AND (COALESCE(:toDate, null) IS NULL OR p.endDate <= :toDate)")
    List<PrePayment> searchPrepayment(@Param("cid") Long cid,
                                      @Param("searchKey") String searchKey,
                                      @Param("toDate") Date toDate);

    @Query("select new com.xdp.erp.accounting.dto.AllocationPrepaymentPeriodDTO(p.id, p.prepaymentCode, p.prepaymentName," +
            "p.prepaymentType, p.prepaymentMethod, p.startDate, p.endDate, p.exchangeRateId, p.prepaymentSum, " +
            "p.allowStatus, p.numPeriodAllo, p.prepaymentAcct) " +
            "from PrePayment p " +
            "WHERE p.companyId = :cid and " +
            "(DATE_PART('YEAR', CAST(p.startDate AS date)) < DATE_PART('YEAR', CAST(:date AS date)) " +
            "or (DATE_PART('YEAR', CAST(p.startDate AS date)) = DATE_PART('YEAR', CAST(:date AS date)) " +
            "and DATE_PART('MONTH', CAST(p.startDate AS date)) <= DATE_PART('MONTH', CAST(:date AS date)))) " +
            "and (DATE_PART('YEAR', CAST(p.endDate AS date)) > DATE_PART('YEAR', CAST(:date AS date)) " +
            "or (DATE_PART('YEAR', CAST(p.endDate AS date)) = DATE_PART('YEAR', CAST(:date AS date)) " +
            "and DATE_PART('MONTH', CAST(p.endDate AS date)) >= DATE_PART('MONTH', CAST(:date AS date))))")
    List<AllocationPrepaymentPeriodDTO> findByDateBetweenStartAndEndDate(Long cid, Date date);

    @Query("select p from PrePayment p where p.id in :prePaymentIds")
    List<PrePayment> findByIds(Set<Long> prePaymentIds);
}
