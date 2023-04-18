package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.ArTransDetails;
import com.xdp.erp.accounting.model.ContraDetails;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ContraDetailsRepo extends BaseRepo<ContraDetails, Long> {

    Optional<ContraDetails> findByCompanyIdAndId(long cid, Long id);

    List<ContraDetails> findAllByCompanyIdAndContraHeaderIdAndStatus(Long cid, Long contraHeaderId, Integer status);

//    List<ContraDetails> findAllByCompanyIdAndArTransHeaderIdAndAccountIdNotInAndStatus(Long cid, Long arTransId, List<Long> accountIds, Integer status);
//    List<ContraDetails> findAllByCompanyIdAndArTransHeaderIdAndAccountIdInAndStatus(Long cid, Long arTransId, List<Long> accountIds, Integer status);
//
//
    @Query(value = "select c " +
            " from ContraDetails c " +
            " where (c.companyId = :companyId) " +
            " and (c.status = :status or -1 = :status) "
    )
    List<ContraDetails> getAll(
            @Param("companyId") Long cid
            ,@Param("status") Integer status);

}