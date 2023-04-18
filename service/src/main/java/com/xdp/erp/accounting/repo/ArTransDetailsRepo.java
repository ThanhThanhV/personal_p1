package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.ArTransDetails;
import com.xdp.erp.accounting.model.TransactionItem;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ArTransDetailsRepo extends BaseRepo<ArTransDetails, Long> {

    Optional<ArTransDetails> findByCompanyIdAndId(long cid, Long id);

    List<ArTransDetails> findAllByCompanyIdAndArTransHeaderIdAndStatus(Long cid, Long arTransHeaderId, Integer status);
    List<ArTransDetails> findAllByCompanyIdAndArTransHeaderIdAndAccountIdNotInAndStatus(Long cid, Long arTransId, List<Long> accountIds, Integer status);
    List<ArTransDetails> findAllByCompanyIdAndArTransHeaderIdAndAccountIdInAndStatus(Long cid, Long arTransId, List<Long> accountIds, Integer status);


    @Query(value = "select a " +
            " from ArTransDetails a " +
            " where (a.companyId = :companyId) " +
            " and (a.status = :status or -1 = :status) "
    )
    List<ArTransDetails> getAll(
            @Param("companyId") Long cid
            ,@Param("status") Integer status);

    @Query(value = "select a " +
            " from ArTransDetails a " +
            " where (a.companyId = :companyId) " +
            " and (a.contraStatus = :contraStatus or -1 = :contraStatus) "
    )
    List<ArTransDetails> listByContraStatus(
            @Param("companyId") Long cid
            ,@Param("contraStatus") Integer contraStatus);

}