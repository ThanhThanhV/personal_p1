package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.PrePayment;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.*; 
import java.time.*;
import java.util.*;

public interface PrePaymentRepo extends JpaRepository<PrePayment, Long> {

    List<PrePayment> findByCompanyIdAndStatus(Long cid, Integer status);
    List<PrePayment> findByCompanyIdAndPrepaymentCodeInAndStatus(Long cid, List<String> code, Integer status);

    @Query("SELECT o.prepaymentCode FROM PrePayment o WHERE o.prepaymentCode LIKE :prefix% and o.companyId = :companyId ORDER BY o.prepaymentCode DESC LIMIT 1")
    String findLastCodeByPrefix(@Param("prefix") String prefix,
                                @Param("companyId") Long companyId);
    @Query(value = "SELECT p FROM PrePayment p " +
            "WHERE (p.companyId = :cid) and p.status = 1 " +
            "AND (:searchKey = '#' " +
            "   OR LOWER(p.prepaymentCode) LIKE LOWER(CONCAT('%', :searchKey, '%')) " +
            "   OR LOWER(p.prepaymentName) LIKE LOWER(CONCAT('%', :searchKey, '%'))) " +
            "AND (COALESCE(:toDate, null) IS NULL OR p.endDate <= :toDate) " +
            "AND (-1 in (:status) OR p.allowStatus in (:status)) " +
            "AND (-1 in (:types) OR p.prepaymentType in (:types)) " +
            "   ORDER BY p.createDate DESC ")
    Page<PrePayment> searchPrepayment(@Param("cid") Long cid,
                                      @Param("searchKey") String searchKey,
                                      @Param("toDate") Instant toDate,
                                      @Param("status") List<Integer> status,
                                      @Param("types") List<Integer> types,
                                      Pageable pageable);

    @Query(value = "select case when count(p) > 0 then true else false end " +
            "from PrePayment p where p.status = 1 and p.allowStatus = 1 and p.companyId = :cid and p.prepaymentCode = :prepaymentCode")
    boolean existsByCode(
            @Param("cid") Long cid,
            @Param("prepaymentCode") String prepaymentCode
    );

    @Query("select p from PrePayment p where p.companyId = :cid and p.id = :prepaymentId and p.status = 1")
    Optional<PrePayment> findByIdAndStatus(
            @Param("cid") Long cid,
            @Param("prepaymentId") Long prepaymentId
    );


    @Query("select p from PrePayment p where p.companyId = :cid " +
            "and p.id in (:prepaymentIds) and p.allowStatus = 1 and p.status = 1")
    List<PrePayment> viewAllocation(
            @Param("cid")Long cid,
            @Param("prepaymentIds") Set<Long> prepaymentIds
    );

    @Query(value = "select case when count(p) > 0 then true else false end from PrePayment p " +
            "where p.companyId = :cid and p.coaId = :coaId and p.status = :status")
    Boolean existsByCoaId(
            @Param("cid") Long cid,
            @Param("coaId") Long coaId,
            @Param("status") Integer status);

    @Query("select p from PrePayment p where p.companyId = :cid " +
            "and p.id in (:prepaymentIds) and p.allowStatus = 1 and p.status = 1 " +
            "and p.startDate <= :endDate and p.endDate >= :startDate ")
    List<PrePayment> viewAllocationByStartDateAndCreateDate(
            @Param("cid")Long cid,
            @Param("prepaymentIds") Set<Long> prepaymentIds,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate
    );

    @Query("select p from PrePayment p " +
            "where p.companyId = :cid " +
            "and p.allowStatus = 1 " +
            "and p.status = 1 " +
            "and p.sobId = :sobId " +
            "and p.startDate <= :endDate and p.endDate >= :startDate " +
            "and (p.prepaymentType in :prepaymentTypes or -1 in :prepaymentTypes) " +
            "and (p.prepaymentAcct in :prepaymentAccS or -1 in :prepaymentAccS) " )
    List<PrePayment> getPreByStartDateAndEndDateAndSobId(@Param("cid")Long cid,@Param("startDate")Instant startDate,@Param("endDate")Instant endDate,@Param("sobId")Long sobId,@Param("prepaymentTypes")List<Integer> prepaymentTypes, @Param("prepaymentAccS") List<Long> prepaymentAccS);

    @Query("SELECT p FROM PrePayment p WHERE p.companyId = :cid AND p.id IN :ids order by p.prepaymentCode asc ")
    List<PrePayment> findAllByCompanyIdAndIds(
            @Param("cid") Long cid,
            @Param("ids") List<Long> ids);

    @Query(value = "SELECT pp FROM PrePayment pp " +
            "   WHERE pp.companyId = :cid " +
            "       AND pp.id IN (:ids) " +
            "   ORDER BY pp.createDate DESC ")
    Optional<List<PrePayment>> findAllByCompanyIdAndIds(@Param("cid") Long cid,
                                                        @Param("ids") Set<Long> ids);

}
