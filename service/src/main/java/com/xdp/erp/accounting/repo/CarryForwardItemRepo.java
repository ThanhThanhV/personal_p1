package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.CarryForward;
import com.xdp.erp.accounting.model.CarryForwardItem;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface CarryForwardItemRepo extends BaseRepo<CarryForwardItem, Long> {

    Long countByCompanyIdAndIdLessThanEqual(long cid, Long id);
    Optional<CarryForwardItem> findByCompanyIdAndIdAndStatus(Long cid, Long id, Integer status);
    List<CarryForwardItem> findByCompanyIdAndCarryForwardIdAndStatus(Long cid, Long id, Integer status);

    List<CarryForwardItem> findByCompanyIdAndAndCarryForwardIdAndSequenceAndStatus(Long cid, Long id, Integer sequence, Integer status);

//    @Query(value = " select c.id as id " +
//            " , c.accountingDate as accountingDate " +
//            " , c.transactionDate as transactionDate " +
//            " , c.carryForwardNumber as carryForwardNumber " +
//            " , c.description as description " +
//            " , c.exchangeRate as exchangeRate " +
//            " , c.exchangeRateId as exchangeRateId " +
//            " , c.createDate as createDate " +
//            " , c.createBy as createBy " +
//            " , c.modifiedDate as modifiedDate " +
//            " , c.updateBy as updateBy " +
//            " , c.carryForwardStage as carryForwardStage " +
//            " , c.sobId as sobId " +
//            " from CarryForward c " +
//            " where c.status = 1 " +
//            " and c.companyId = :companyId" +
//            " and ((COALESCE(:fromDate, '#') = '#') or (c.accountingDate >= :fromDate))" +
//            " and ((COALESCE(:toDate, '#') = '#') or (c.accountingDate < :toDate))" +
//            " and (lower(nspace.public.vietnamese_unaccent(concat(coalesce(c.carryForwardNumber, '')) ))" +
//            " like  lower(nspace.public.vietnamese_unaccent((concat('%',:search,'%')))) " +
//            " or coalesce(:search, '#') = '#') "
//    )
//    Page<Map<String, Object>> search(
//            @Param("companyId" ) Long cid
//            , @Param("search" ) String search
//            , @Param("fromDate" ) Date fromDate
//            , @Param("toDate" ) Date toDate
//            , Pageable pageable
//    );

}

