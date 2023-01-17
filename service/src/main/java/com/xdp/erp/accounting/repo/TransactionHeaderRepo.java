package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.TransactionHeader;
import com.xdp.erp.md.share.utils.Constants;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Map;
import java.util.Optional;

public interface TransactionHeaderRepo extends BaseRepo<TransactionHeader, Long> {

    Optional<TransactionHeader> findByCompanyIdAndId(long cid, Long id);

    Long countByCompanyIdAndIdLessThanEqual(long cid, Long id);


    @Query(value = " select th.id as id " +
            ", th.transactionTypeId as transactionTypeId " +
            ", th.accountingDate as accountingDate  " +
            ", th.transactionNumber as transactionNumber  " +
            ", th.description as description  " +
            ", th.exchangeRateId as exchangeRateId  " +
            ", th.transactionStage as transactionStage  " +
            ", th.createBy as createBy  " +
            ", th.createDate as createDate  " +
            ", th.updateBy as updateBy  " +
            ", th.modifiedDate as modifiedDate " +
            ", th.salePersonId as salePersonId " +
            ", th.editFromId as editFromId " +
//            ", (select thp.transactionNumber from TransactionHeader thp " +
//            " where thp.id = th.editFromId " +
//            " and thp.status = 1) as editFromTransactionHeader " +
            " from TransactionHeader th" +
            " where th.status = 1 " +
            " and th.companyId = :companyId" +
            " and (lower(nspace.public.vietnamese_unaccent(concat(th.transactionNumber, '')))" +
            " like  lower(nspace.public.vietnamese_unaccent((concat('%',:search,'%')))) " +
            " or coalesce(:search, '#') = '#') "
    )
    Page<Map<String, Object>> search(
            @Param("companyId" ) Long cid
            , @Param("search" ) String search
            , Pageable pageable
    );

}