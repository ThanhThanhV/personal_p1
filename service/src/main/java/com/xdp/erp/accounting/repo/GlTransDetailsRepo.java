package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.GlTransDetails;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface GlTransDetailsRepo extends BaseRepo<GlTransDetails, Long> {

    Optional<GlTransDetails> findByCompanyIdAndId(long cid, Long id);

    List<GlTransDetails> findAllByCompanyIdAndGlTransHeaderIdAndStatus(Long cid, Long transactionHeaderId, Integer status);

    List<GlTransDetails> findAllByCompanyIdAndAccountIdInAndStatus(Long cid, List<Long> items, Integer status);

    @Query(value = "select ti " +
            " from GlTransDetails ti " +
            " where (ti.companyId = :companyId) " +
            " and (ti.status = :status or -1 = :status) "
    )
    List<GlTransDetails> getAll(
            @Param("companyId") Long cid
            ,@Param("status") Integer status);
}