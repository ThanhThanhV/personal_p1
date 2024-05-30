package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.FaTransDetails;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public interface FaTransDetailsRepo extends BaseRepo<FaTransDetails, Long> {

    Optional<FaTransDetails> findByCompanyIdAndId(long cid, Long id);

    List<FaTransDetails> findAllByCompanyIdAndFaTransHeaderIdAndStatus(Long cid, Long faTransHeaderId, Integer status);

    List<FaTransDetails> findAllByCompanyIdAndFaTransHeaderIdInAndStatus(Long cid, List<Long> arTransId, Integer status);
    List<FaTransDetails> findAllByCompanyIdAndFaTransHeaderIdInAndRecordTypeAndIsAutoAndStatus(Long cid, List<Long> arTransId, Integer recordType, Boolean isAuto, Integer status);

    List<FaTransDetails> findAllByCompanyIdAndFaTransHeaderIdAndAccountIdInAndStatus(Long cid, Long faTransId, List<Long> accountIds, Integer status);

    List<FaTransDetails> findAllByCompanyIdAndFaTransHeaderIdInAndAccountIdInAndStatus(Long cid, List<Long> arTransId, List<Long> accountIds, Integer status);

    @Query(value = "select a " +
            " from FaTransDetails a " +
            " where (a.companyId = :companyId) " +
            " and (a.status = :status or -1 = :status) "
    )
    List<FaTransDetails> getAll(
            @Param("companyId") Long cid
            ,@Param("status") Integer status);

    @Query(value = "select t1" +
            " from FaTransDetails t1 " +
            " where (t1.companyId = :companyId)" +
            " and t1.status = 1 " +
            " and t1.faTransHeaderId = :faTransHeaderId " +
            " and t1.id not in :inactiveIds "
    )
    List<FaTransDetails> getInactiveFadetails(
            @Param("companyId") Long companyId,
            @Param("faTransHeaderId") Long faTransHeaderId,
            @Param("inactiveIds") ArrayList<Long> inactiveIds
    );

}
