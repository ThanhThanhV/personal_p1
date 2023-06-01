package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.AccountHistory;
import com.xdp.erp.accounting.model.CarryForward;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Optional;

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
            " , c.exchangeRateId as exchangeRateId " +
            " , c.createDate as createDate " +
            " , c.createBy as createBy " +
            " , c.modifiedDate as modifiedDate " +
            " , c.updateBy as updateBy " +
            " , c.carryForwardStage as carryForwardStage " +
            " , c.sobId as sobId " +
            " , c.salePersonId as salePersonId " +
            " , c.fromPeriodId as fromPeriodId" +
            " , c.toPeriodId as toPeriodId " +
            " , c.fiscalYearId as fiscalYearId" +
            " from CarryForward c " +
            " where c.status = 1 " +
            " and c.companyId = :companyId" +
            " and (c.carryForwardStage in (:carryForwardStages) or 0 in (:carryForwardStages))"+
            " and ((COALESCE(:fromDate, '#') = '#') or (c.postingDate >= :fromDate))" +
            " and ((COALESCE(:toDate, '#') = '#') or (c.postingDate < :toDate))" +
            " and (lower(nspace.public.vietnamese_unaccent(concat(coalesce(c.carryForwardNumber, '')) ))" +
            " like lower(nspace.public.vietnamese_unaccent((concat('%',:search,'%')))) " +
            " or coalesce(:search, '#') = '#') "
    )
    Page<Map<String, Object>> search(
            @Param("companyId" ) Long cid
            , @Param("search" ) String search
            , @Param("carryForwardStages") List<Integer> carryForwardStageToQuerys
            , @Param("fromDate" ) Date fromDate
            , @Param("toDate" ) Date toDate
            , Pageable pageable
    );

    @Query(value = "select c from CarryForward c " +
            "where c.status = 1" +
            "and c.companyId = :companyId"
            + " and c.fiscalYearId = :fiscalYearId"
            //linhlt
//            + " and c.periodId = :periodId"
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
            //linhlt
//            " and c.periodId = :periodId " +
            " and c.carryForwardStage = 3"
    )

    Optional<CarryForward> validCFApproved (
            @Param("companyId") Long companyId,
            @Param("periodId") Long periodId
    );

}

