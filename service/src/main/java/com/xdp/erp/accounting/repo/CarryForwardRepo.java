package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.CarryForward;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.*; 
import java.time.*;
import java.util.*;

public interface CarryForwardRepo extends BaseRepo<CarryForward, Long> {

    Long countByCompanyIdAndStatusAndIdLessThanEqual(Long cid, Integer status, Long id);
    Optional<CarryForward> findByCompanyIdAndIdAndStatus(Long cid, Long id, Integer status);
    List<CarryForward> findByCompanyIdAndStatus(Long cid, Integer status);

    @Query(value = " select c.id as id " +
            " , c.postingDate as postingDate " +
            " , c.documentTypeId as documentTypeId" +
            " , c.transactionTypeId as transactionTypeId" +
            " , c.docDate as docDate " +
            " , c.carryForwardNumber as carryForwardNumber " +
            " , c.description as description " +
            " , c.exchangeRate as exchangeRate " +
            " , c.currencyId as currencyId " +
            " , c.createDate as createDate " +
            " , c.createBy as createBy " +
            " , c.modifiedDate as modifiedDate " +
            " , c.updateBy as updateBy " +
            " , c.carryForwardStage as carryForwardStage " +
            " , c.sobId as sobId " +
            " , c.salePersonId as salePersonId " +
            " , c.periodId as periodId" +
            " , c.fiscalYearId as fiscalYearId" +
            " from CarryForward c " +
            " where c.status = 1 " +
            " and c.companyId = :companyId" +
            " and (c.carryForwardStage in (:carryForwardStages) or 0 in (:carryForwardStages))"+
            " and (cast(:fromDate as timestamp) is null or c.postingDate >= :fromDate)" +
            " and (cast(:toDate as timestamp) is null or c.postingDate < :toDate)" +
            " and (lower(concat('%',coalesce(c.carryForwardNumber, ''),'%')) " +
            " like lower(concat('%',:search,'%')) or (coalesce(:search, '#') = '#')) "
    )
    Page<Map<String, Object>> search(
            @Param("companyId" ) Long cid
            , @Param("search" ) String search
            , @Param("carryForwardStages") List<Integer> carryForwardStageToQuerys
            , @Param("fromDate" ) Instant fromDate
            , @Param("toDate" ) Instant toDate
            , Pageable pageable
    );

    @Query(value = "select c from CarryForward c " +
            "where c.status = 1" +
            "and c.companyId = :companyId"
            + " and c.fiscalYearId = :fiscalYearId"
            + " and c.periodId = :periodId"
            + " and c.sobId = :sobId"
            + " and c.carryForwardStage in (1, 2)"
    )

    List<CarryForward> validCFCreate(
            @Param("companyId") Long companyId,
            @Param("fiscalYearId") Long fiscalYearId,
            @Param("periodId") Long periodId,
            @Param("sobId") Long sobId
    );

    @Query(value = "select c from CarryForward c" +
            " where c.status = 1 " +
            " and c.companyId = :companyId " +
            " and c.periodId = :periodId " +
            " and c.sobId = :sobId " +
            " and c.carryForwardStage = 3"
    )

    List<CarryForward> validCFApproved (
            @Param("companyId") Long companyId,
            @Param("periodId") Long periodId,
            @Param("sobId") Long sobId
    );

    @Query(value = "select case when count(c) > 0 then true else false end from CarryForward c " +
            "where c.companyId = :cid and c.sobId = :sobId and c.status = :status")
    Boolean existsByCoaId(
            @Param("cid") Long cid,
            @Param("sobId") Long sobId,
            @Param("status") Integer status);

    @Query(value = " select c.id as id " +
            " , c.postingDate as postingDate " +
            " , c.documentTypeId as documentTypeId" +
            " , c.transactionTypeId as transactionTypeId" +
            " , c.docDate as docDate " +
            " , c.carryForwardNumber as carryForwardNumber " +
            " , c.description as description " +
            " , c.exchangeRate as exchangeRate " +
            " , c.currencyId as currencyId " +
            " , c.createDate as createDate " +
            " , c.createBy as createBy " +
            " , c.modifiedDate as modifiedDate " +
            " , c.updateBy as updateBy " +
            " , c.carryForwardStage as carryForwardStage " +
            " , c.sobId as sobId " +
            " , c.salePersonId as salePersonId " +
            " , c.periodId as periodId" +
            " , c.fiscalYearId as fiscalYearId" +
            " from CarryForward c " +
            " where c.status = 1 " +
            " and c.companyId = :companyId and  c.id in :ids order by  c.carryForwardNumber desc ")

    List<Map<String, Object>> findAllByIdsAndCompanyId(
            @Param("companyId" ) Long cid
            , @Param("ids" ) List<Long> ids

    );
//    @Query(value = "SELECT * FROM erp_md_service.set_of_book sob WHERE sob.company_id = :cid", nativeQuery = true)
//    List<Map<String, Object>> findAllSobByCid(@Param("cid") Long cid);

    @Query(value = "SELECT cf FROM CarryForward cf " +
            "   WHERE cf.companyId = :cid " +
            "       AND cf.id IN (:ids) " +
            "   ORDER BY cf.createDate DESC ")
    Optional<List<CarryForward>> findAllByCompanyIdAndIds(@Param("cid") Long cid,
                                                          @Param("ids") Set<Long> ids);

}

