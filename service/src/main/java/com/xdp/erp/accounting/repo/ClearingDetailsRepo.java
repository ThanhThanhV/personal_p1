package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.ArTransDetails;
import com.xdp.erp.accounting.model.ArTransHeader;
import com.xdp.erp.accounting.model.ClearingDetails;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Date;
import java.util.List;
import java.util.Optional;

public interface ClearingDetailsRepo extends BaseRepo<ClearingDetails, Long> {

    Optional<ClearingDetails> findByCompanyIdAndId(long cid, Long id);

    List<ClearingDetails> findAllByCompanyIdAndClearingHeaderIdAndStatus(Long cid, Long clearingHeaderId, Integer status);

//    List<ClearingDetails> findAllByCompanyIdAndArTransHeaderIdAndAccountIdNotInAndStatus(Long cid, Long arTransId, List<Long> accountIds, Integer status);
//    List<ClearingDetails> findAllByCompanyIdAndArTransHeaderIdAndAccountIdInAndStatus(Long cid, Long arTransId, List<Long> accountIds, Integer status);
//
//
    @Query(value = "select c " +
            " from ClearingDetails c " +
            " where (c.companyId = :companyId) " +
            " and (c.status = :status or -1 = :status) "
    )
    List<ClearingDetails> getAll(
            @Param("companyId") Long cid
            ,@Param("status") Integer status);

}